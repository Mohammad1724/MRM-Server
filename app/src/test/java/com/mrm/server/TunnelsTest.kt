package com.mrm.server

import com.mrm.server.model.TunnelCatalog
import com.mrm.server.model.TunnelInstall
import com.mrm.server.model.TunnelOptions
import com.mrm.server.model.TunnelPrecheck
import com.mrm.server.model.TunnelPrecheckProbe
import com.mrm.server.model.TunnelRole
import com.mrm.server.model.TunnelSetup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TunnelsTest {

    private fun tunnel(id: String) = TunnelCatalog.byId(id)!!

    private fun validOptions(id: String, role: TunnelRole): TunnelOptions {
        val t = tunnel(id)
        return TunnelOptions(
            role = role,
            port = if (t.defaultPort == 0) 443 else t.defaultPort,
            secondaryPort = TunnelSetup.defaultSecondaryPort(t),
            remoteHost = "exit.example.com",
            remotePort = if (t.defaultPort == 0) 443 else t.defaultPort,
            localPort = 443,
            domain = when (id) {
                "xray", "sing-box" -> "www.cloudflare.com"
                "tailscale" -> "mrm-server"
                else -> ""
            },
            email = "",
            username = if (id in setOf("xray", "sing-box")) {
                "11111111-2222-3333-4444-555555555555"
            } else {
                "mrm"
            },
            secret = when (id) {
                "cloudflare" -> "cloudflare-tunnel-token-1234567890"
                "tailscale" -> "tskey-auth-example123456"
                "xray", "sing-box" -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
                else -> "0123456789abcdef0123456789abcdef"
            },
            extra = when (id) {
                "zerotier" -> "0123456789abcdef"
                "rathole", "chisel" -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
                else -> "11111111-2222-3333-4444-555555555555"
            },
            path = "a1b2c3d4",
            exitNode = false
        )
    }

    @Test
    fun catalogHasAllTunnelsWithHonestNotes() {
        assertEquals(20, TunnelCatalog.all.size)
        assertEquals(
            listOf(
                "frp", "backpack", "kariz", "backhaul", "rathole", "gost",
                "chisel", "wstunnel",
                "bore", "wireguard", "amneziawg", "hysteria2", "tuic",
                "xray", "sing-box", "shadowsocks", "cloudflare",
                "tailscale", "zerotier", "nebula"
            ),
            TunnelCatalog.all.map { it.id }
        )
        // Stale upstreams and category differences are said out loud.
        assertTrue(tunnel("backpack").description.contains("رمزنگاری ندارد"))
        assertTrue(tunnel("kariz").description.contains("متن‌باز نیست"))
        assertTrue(tunnel("backhaul").description.contains("آپدیت نشده"))
        assertTrue(tunnel("rathole").description.contains("۲۰۲۳"))
        assertTrue(tunnel("bore").description.contains("TLS ندارد"))
        assertTrue(tunnel("gost").description.contains("تونل معکوس نیست"))
        assertTrue(tunnel("tuic").description.contains("sing-box"))
        assertTrue(tunnel("cloudflare").description.contains("توکن"))
    }

    @Test
    fun everyRoleValidatesWithGoodInput() {
        TunnelCatalog.all.forEach { t ->
            TunnelSetup.roles(t).forEach { (role, _) ->
                val errors = TunnelSetup.validate(t, validOptions(t.id, role))
                assertTrue("${t.id}/$role: $errors", errors.isEmpty())
            }
        }
    }

    @Test
    fun validationRejectsBadInput() {
        val frp = tunnel("frp")
        val bad = validOptions("frp", TunnelRole.SERVER).copy(
            port = 7000, secondaryPort = 7000, secret = "short"
        )
        val errors = TunnelSetup.validate(frp, bad)
        assertTrue(errors.containsKey("secondaryPort"))
        assertTrue(errors.containsKey("secret"))

        val client = validOptions("frp", TunnelRole.CLIENT)
            .copy(remoteHost = "https://exit.example.com/path")
        assertTrue(
            TunnelSetup.validate(frp, client).containsKey("remoteHost")
        )

        val bore = validOptions("bore", TunnelRole.SERVER).copy(port = 9999)
        assertTrue(
            TunnelSetup.validate(tunnel("bore"), bore).containsKey("port")
        )

        val zt = validOptions("zerotier", TunnelRole.JOIN).copy(extra = "xyz")
        assertTrue(
            TunnelSetup.validate(tunnel("zerotier"), zt).containsKey("extra")
        )

        val ts = validOptions("tailscale", TunnelRole.JOIN)
            .copy(secret = "not-a-key")
        assertTrue(
            TunnelSetup.validate(tunnel("tailscale"), ts).containsKey("secret")
        )
    }

    @Test
    fun scriptsArePinnedOfficialSystemdAndSecretFree() {
        val secret = "0123456789abcdef0123456789abcdef"
        TunnelCatalog.all.forEach { t ->
            val script = TunnelInstall.installScript(t)
            assertTrue("${t.id} background", script.contains("echo running >"))
            assertTrue("${t.id} trap", script.contains("trap finish EXIT"))
            assertTrue("${t.id} handover", script.contains("HAND="))
            // The secret value itself never enters the script; it travels
            // in the 0600 credentials file only.
            assertFalse("${t.id} secret in script", script.contains(secret))
            val opts = validOptions(t.id, TunnelSetup.defaultRole(t))
            val launch = TunnelInstall.launchSpec(t, opts, "203.0.113.10")
            assertTrue("${t.id} detached", launch.command.contains("nohup"))
            assertTrue(
                "${t.id} creds via stdin 600",
                launch.command.contains(
                    "install -m 600 /dev/stdin ${TunnelInstall.credentialsPath(t)}"
                )
            )
            // Secret only on stdin: not in the command plaintext, and
            // not base64 either (remote ps argv must stay clean).
            assertFalse("${t.id} secret in launch", launch.command.contains(secret))
            assertFalse(
                "${t.id} secret b64 in launch",
                launch.command.contains(
                    java.util.Base64.getEncoder()
                        .encodeToString(secret.toByteArray(Charsets.UTF_8))
                )
            )
            assertEquals(
                "${t.id} stdin is the credentials file",
                TunnelInstall.credentialsFile(opts, "203.0.113.10"),
                launch.stdinText
            )
        }
        // Pinned official sources.
        val all = TunnelCatalog.all.joinToString("\n") {
            TunnelInstall.installScript(it)
        }
        listOf(
            "fatedier/frp/releases/download/v0.72.1",
            "frp_sha256_checksums.txt",
            "AminMGMT/BackPack/releases/download/v2.1.0",
            "peer_auth = \"required\"",
            "Erfan-XRay/Kariz/1687cd88d038fec925878a9d6ad17bac86392d5d/scripts/kariz.sh",
            "install --version v2.9.1",
            "Musixal/Backhaul/releases/download/v0.7.2",
            "rathole-org/rathole v0.5.0",
            "go-gost/gost/releases/download/v3.3.3",
            "jpillora/chisel/releases/download/v1.13.1",
            "erebe/wstunnel/releases/download/v11.1.0",
            "ekzhang/bore v0.6.0",
            "ppa:amnezia/ppa",
            "apernet/hysteria/9e099131c474a699d2c310bab676d0d717c497f0/scripts/install_server.sh",
            "--version v2.14.1",
            "SagerNet/sing-box/releases/download/v1.14.10",
            "XTLS/Xray-core/releases/download/v26.11.9",
            "shadowsocks/shadowsocks-rust v1.25.0",
            "cloudflare/cloudflared/releases/download/2026.12.2",
            "tailscale.com/install.sh",
            "install.zerotier.com",
            "slackhq/nebula/releases/download/v1.12.0",
            "systemctl enable",
            "journalctl"
        ).forEach { needle ->
            assertTrue("missing $needle", all.contains(needle))
        }
        // Dangerous defaults stay off.
        assertTrue(all.contains("web_port = 0"))
        assertTrue(all.contains("--restrict-to"))
        assertFalse(all.contains("curl -fsSL https://i.jpillora.com"))
    }

    @Test
    fun precheckParsesAndBlocksHonestly() {
        val parsed = TunnelPrecheckProbe.parse(
            """
            os=Ubuntu 24.04.5 LTS
            arch=x86_64
            uid=0
            sudo=1
            curl=1
            systemd=1
            apt=1
            tun=1
            tcp_ports=22,443,
            udp_ports=51820,
            units= mrm-tunnel-frp.service
            """.trimIndent()
        )
        assertEquals("Ubuntu 24.04.5 LTS", parsed.osName)
        assertTrue(parsed.canElevate)
        assertTrue(443 in parsed.tcpPorts)
        assertTrue("mrm-tunnel-frp.service" in parsed.installedUnits)

        // Occupied public port blocks a fresh FRP server...
        val frpOptions = validOptions("frp", TunnelRole.SERVER)
        val fresh = parsed.copy(installedUnits = emptySet())
        assertTrue(fresh.blockers(tunnel("frp"), frpOptions).isNotEmpty())
        // ...but reconfiguring our own installed unit is allowed.
        assertTrue(parsed.blockers(tunnel("frp"), frpOptions).isEmpty())
        assertTrue(parsed.warnings(tunnel("frp"), frpOptions).isNotEmpty())

        // No elevation blocks everything.
        val weak = TunnelPrecheck(
            osName = "Ubuntu 24.04", arch = "x86_64", isRoot = false,
            passwordlessSudo = false, curlAvailable = true,
            systemdAvailable = true, aptAvailable = true, tunAvailable = true
        )
        assertTrue(
            weak.blockers(
                tunnel("wireguard"),
                validOptions("wireguard", TunnelRole.EXIT)
            ).isNotEmpty()
        )
        // AmneziaWG refuses non-apt systems honestly.
        val fedora = weak.copy(
            isRoot = true, osName = "Fedora Linux 41", aptAvailable = false
        )
        assertTrue(
            fedora.blockers(
                tunnel("amneziawg"),
                validOptions("amneziawg", TunnelRole.EXIT)
            ).any { it.contains("اوبونتو") }
        )
    }

    @Test
    fun deadFieldsAndServerLocalPort() {
        // GOST raw forward: no secret/username dead fields.
        assertFalse(TunnelSetup.needsSecret(tunnel("gost"), TunnelRole.FORWARD))
        assertFalse(TunnelSetup.needsUsername(tunnel("gost"), TunnelRole.FORWARD))
        assertTrue(TunnelSetup.needsSecret(tunnel("gost"), TunnelRole.SOCKS))
        assertEquals(
            com.mrm.server.model.TunnelCategory.PROXY, tunnel("gost").category
        )
        // bore client: host yes, remotePort dead (fixed control port).
        assertTrue(TunnelSetup.needsRemote(tunnel("bore"), TunnelRole.CLIENT))
        assertFalse(TunnelSetup.needsRemotePort(tunnel("bore"), TunnelRole.CLIENT))
        val boreClient = validOptions("bore", TunnelRole.CLIENT)
            .copy(remotePort = -1)
        assertTrue(
            TunnelSetup.validate(tunnel("bore"), boreClient)
                .keys.none { it == "remotePort" }
        )
        // Every reverse SERVER asks the service port for its handover.
        for (id in listOf("frp", "rathole", "chisel", "wstunnel", "bore")) {
            assertTrue(id, TunnelSetup.needsLocalPort(tunnel(id), TunnelRole.SERVER))
        }
        // Exempted secrets still get a strict charset.
        val badToken = validOptions("cloudflare", TunnelRole.CLIENT)
            .copy(secret = "token with spaces and ;rm")
        assertTrue(
            TunnelSetup.validate(tunnel("cloudflare"), badToken)
                .containsKey("secret")
        )
        val badKey = validOptions("rathole", TunnelRole.CLIENT)
            .copy(extra = "key with spaces!!!!!!")
        assertTrue(
            TunnelSetup.validate(tunnel("rathole"), badKey).containsKey("extra")
        )
        // Credentials shell-quoted; extract dirs are mktemp, not /tmp-fixed.
        val creds = TunnelInstall.credentialsFile(
            validOptions("frp", TunnelRole.SERVER).copy(secret = "a'b"),
            "server.example.com"
        )
        assertTrue(creds.contains("MRM_SECRET='a'\\''b'"))
        val script = TunnelInstall.installScript(tunnel("frp"))
        assertTrue(script.contains("mktemp -d /tmp/.mrm-tunnel.XXXXXX"))
        assertFalse(script.contains("/tmp/frp-extract"))
        assertTrue(script.contains("yaml_dq"))
        assertTrue(TunnelInstall.installScript(tunnel("gost")).contains("yaml_dq"))
        assertTrue(TunnelInstall.installScript(tunnel("tuic")).contains("json_dq"))
        assertTrue(
            TunnelInstall.installScript(tunnel("amneziawg"))
                .contains("rand_range")
        )
    }

    @Test
    fun healthMultiPortAndBothProtocols() {
        val frp = validOptions("frp", TunnelRole.SERVER)
        val cmd = TunnelInstall.healthCommand(tunnel("frp"), frp)
        assertTrue(cmd.contains("listening_${frp.port}_tcp"))
        assertTrue(cmd.contains("listening_${frp.secondaryPort}_tcp"))
        // One socket down = not listening, even if the other is up.
        assertFalse(
            TunnelInstall.parseHealth(
                "service=active\nlistening_7000_tcp=1\nlistening_443_tcp=0\n"
            ).listening
        )
        assertTrue(
            TunnelInstall.parseHealth(
                "service=active\nlistening_7000_tcp=1\nlistening_443_tcp=1\n"
            ).listening
        )
        // both = TCP and UDP checks.
        val ss = validOptions("shadowsocks", TunnelRole.EXIT)
        val ssCmd = TunnelInstall.healthCommand(tunnel("shadowsocks"), ss)
        assertTrue(ssCmd.contains("listening_${ss.port}_tcp"))
        assertTrue(ssCmd.contains("listening_${ss.port}_udp"))
        // GOST SOCKS is TCP-only.
        val socks = TunnelInstall.healthCommand(
            tunnel("gost"), validOptions("gost", TunnelRole.SOCKS)
        )
        assertFalse(socks.contains("_udp"))
    }

    @Test
    fun healthAndManageCommands() {
        val health = TunnelInstall.parseHealth(
            "service=active\nlistening=1\nunit=mrm-tunnel-frp.service\n"
        )
        assertTrue(health.serviceActive)
        assertTrue(health.listening)
        assertEquals("mrm-tunnel-frp.service", health.unit)
        assertEquals(
            "wg-quick@mrmwg0.service", TunnelInstall.unitName(tunnel("wireguard"))
        )
        assertTrue(
            TunnelInstall.manageCommand(
                tunnel("frp"), TunnelInstall.ManageAction.LOGS
            ).contains("journalctl")
        )
        assertTrue(
            TunnelInstall.manageCommand(
                tunnel("frp"), TunnelInstall.ManageAction.STOP
            ).contains("disable --now")
        )
    }
}
