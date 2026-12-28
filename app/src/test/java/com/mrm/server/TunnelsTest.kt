package com.mrm.server

import com.mrm.server.model.InstallerSources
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
import org.junit.Assume.assumeTrue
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
            InstallerSources.KARIZ_URL,
            "install --version v2.9.1",
            InstallerSources.BACKHAUL_AMD64_URL,
            InstallerSources.RATHOLE_AMD64_ASSET,
            InstallerSources.GOST_AMD64_URL,
            InstallerSources.CHISEL_AMD64_URL,
            InstallerSources.WSTUNNEL_AMD64_URL,
            InstallerSources.BORE_AMD64_URL,
            "ppa:amnezia/ppa",
            InstallerSources.HYSTERIA_URL,
            "--version v2.14.1",
            InstallerSources.SING_BOX_AMD64_URL,
            InstallerSources.XRAY_AMD64_URL,
            InstallerSources.SHADOWSOCKS_AMD64_URL,
            "cloudflare/cloudflared/releases/download/2026.12.2",
            InstallerSources.TAILSCALE_URL,
            "TAILSCALE_VERSION=${InstallerSources.TAILSCALE_VERSION}",
            InstallerSources.ZEROTIER_URL,
            InstallerSources.NEBULA_AMD64_URL,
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
    fun tunnelBinariesUseArchitectureSpecificDigests() {
        val assets = mapOf(
            "frp" to listOf(InstallerSources.FRP_AMD64_SHA256, InstallerSources.FRP_ARM64_SHA256),
            "backpack" to listOf(InstallerSources.BACKPACK_AMD64_SHA256, InstallerSources.BACKPACK_ARM64_SHA256),
            "backhaul" to listOf(InstallerSources.BACKHAUL_AMD64_SHA256, InstallerSources.BACKHAUL_ARM64_SHA256),
            "gost" to listOf(InstallerSources.GOST_AMD64_SHA256, InstallerSources.GOST_ARM64_SHA256),
            "chisel" to listOf(InstallerSources.CHISEL_AMD64_SHA256, InstallerSources.CHISEL_ARM64_SHA256),
            "wstunnel" to listOf(InstallerSources.WSTUNNEL_AMD64_SHA256, InstallerSources.WSTUNNEL_ARM64_SHA256),
            "bore" to listOf(InstallerSources.BORE_AMD64_SHA256, InstallerSources.BORE_ARM64_SHA256),
            "sing-box" to listOf(InstallerSources.SING_BOX_AMD64_SHA256, InstallerSources.SING_BOX_ARM64_SHA256),
            "tuic" to listOf(InstallerSources.SING_BOX_AMD64_SHA256, InstallerSources.SING_BOX_ARM64_SHA256),
            "xray" to listOf(InstallerSources.XRAY_AMD64_SHA256, InstallerSources.XRAY_ARM64_SHA256),
            "shadowsocks" to listOf(InstallerSources.SHADOWSOCKS_AMD64_SHA256, InstallerSources.SHADOWSOCKS_ARM64_SHA256),
            "nebula" to listOf(InstallerSources.NEBULA_AMD64_SHA256, InstallerSources.NEBULA_ARM64_SHA256)
        )
        assets.forEach { (id, digests) ->
            val script = TunnelInstall.installScript(tunnel(id))
            assertTrue(script.contains("download_arch()"))
            assertTrue(script.contains("download_checked"))
            digests.forEach { assertTrue(it, script.contains(it)) }
        }
        val rathole = TunnelInstall.installScript(tunnel("rathole"))
        assertTrue(rathole.contains(InstallerSources.RATHOLE_AMD64_ASSET))
        assertTrue(rathole.contains(InstallerSources.RATHOLE_ARM64_ASSET))
        assertFalse(rathole.contains("github_asset"))
    }

    @Test
    fun chiselAndBoreServicesUseNativeEnvironmentAuth() {
        val chisel = TunnelInstall.installScript(tunnel("chisel"))
        val bore = TunnelInstall.installScript(tunnel("bore"))
        for (script in listOf(chisel, bore)) {
            assertTrue(script.contains("write_auth_env() {"))
            assertTrue(script.contains("[ -n \"\$value\" ] || fail 9"))
            assertTrue(script.contains("sudo -n install -m 600 /dev/stdin \"\$CFG/env\""))
            assertTrue(script.contains("sudo -n test -s \"\$2\" || fail 13"))
            assertTrue(script.contains("env_line=\"EnvironmentFile=\$2\""))
            assertTrue(script.contains("sudo -n tee"))
            assertTrue(script.contains("<<UNIT_EOF || fail 21"))
        }
        assertTrue(chisel.contains("write_auth_env AUTH \"\$MRM_USERNAME:\$MRM_SECRET\""))
        assertTrue(chisel.contains("[ -n \"\$MRM_USERNAME\" ] || fail 9"))
        assertTrue(chisel.contains("[ -n \"\$MRM_SECRET\" ] || fail 9"))
        assertTrue(bore.contains("write_auth_env BORE_SECRET \"\$MRM_SECRET\""))

        val chiselUnits = chisel.lineSequence().filter {
            it.contains("write_unit ") && it.contains("/chisel ")
        }.toList()
        val boreUnits = bore.lineSequence().filter {
            it.contains("write_unit ") && it.contains("/bore ")
        }.toList()
        assertEquals(2, chiselUnits.size)
        assertEquals(2, boreUnits.size)
        for (line in chiselUnits) {
            assertTrue(line, line.contains("\"\$CFG/env\""))
            assertTrue(line, line.contains("test -n \"\$\$AUTH\""))
            assertFalse(line, line.contains("--auth"))
        }
        for (line in boreUnits) {
            assertTrue(line, line.contains("\"\$CFG/env\""))
            assertTrue(line, line.contains("test -n \"\$\$BORE_SECRET\""))
            assertFalse(line, line.contains("--secret"))
        }
        assertFalse(chisel.contains("\$MRM_SECONDARY_PORT}"))
        assertTrue(chisel.contains("R:0.0.0.0:\$MRM_SECONDARY_PORT:127.0.0.1:\$MRM_LOCAL_PORT"))
        // Handover remains explicit for manual clients; only service argv is secret-free.
        assertTrue(chisel.contains("--auth \$MRM_USERNAME:\$MRM_SECRET"))
        assertTrue(bore.contains("--secret \$MRM_SECRET"))
    }

    @Test
    fun chiselAndBoreGeneratedScriptsHaveValidBashSyntax() {
        val bashAvailable = runCatching {
            ProcessBuilder("bash", "--version").start().waitFor() == 0
        }.getOrDefault(false)
        assumeTrue("Bash unavailable", bashAvailable)
        for (id in listOf("chisel", "bore")) {
            val script = TunnelInstall.installScript(tunnel(id))
            val process = ProcessBuilder("bash", "-n").redirectErrorStream(true).start()
            process.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(script) }
            val output = process.inputStream.bufferedReader(Charsets.UTF_8).readText()
            assertEquals("$id: $output", 0, process.waitFor())
        }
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
    fun cloudflareAndTailscaleSecretsUseFilesNotArgv() {
        val cloudflare = TunnelInstall.installScript(tunnel("cloudflare"))
        assertTrue(cloudflare.contains(InstallerSources.CLOUDFLARE_AMD64_SHA256))
        assertTrue(cloudflare.contains(InstallerSources.CLOUDFLARE_ARM64_SHA256))
        assertTrue(cloudflare.contains("printf '%s' \"\$MRM_SECRET\" | sudo -n install -m 600 /dev/stdin /etc/cloudflared/token"))
        assertTrue(cloudflare.contains("--token-file /etc/cloudflared/token"))
        assertFalse(cloudflare.contains("service install \"\$MRM_SECRET\""))
        val tailscale = TunnelInstall.installScript(tunnel("tailscale"))
        assertTrue(tailscale.contains("TAILSCALE_VERSION=${InstallerSources.TAILSCALE_VERSION}"))
        assertTrue(tailscale.contains("chmod 600 \"\$WORK/tailscale.key\""))
        assertTrue(tailscale.contains("--auth-key=\"file:\$WORK/tailscale.key\""))
        assertFalse(tailscale.contains("--auth-key=\"\$MRM_SECRET\""))
    }

    @Test
    fun externalUnitsAreDetectedHonestly() {
        // BackPack installed outside MRM (the user's real units).
        val units = setOf(
            "backpack-iran-3090-kharej.service",
            "backpack-monitor.service",
            "backpack-webui.service",
            "ssh.service", "docker.service"
        )
        assertTrue(TunnelInstall.isInstalled(tunnel("backpack"), units))
        assertEquals(
            "backpack-iran-3090-kharej.service",
            TunnelInstall.primaryUnit(tunnel("backpack"), units)
        )
        assertFalse(TunnelInstall.isInstalled(tunnel("kariz"), units))
        // Similar real-world unit names for other tunnels.
        assertTrue(TunnelInstall.isInstalled(
            tunnel("frp"), setOf("frps.service")))
        assertTrue(TunnelInstall.isInstalled(
            tunnel("wireguard"), setOf("wg-quick@wg0.service")))
        assertTrue(TunnelInstall.isInstalled(
            tunnel("tailscale"), setOf("tailscaled.service")))
        assertTrue(TunnelInstall.isInstalled(
            tunnel("cloudflare"), setOf("cloudflared.service")))
        // Panel cores are never claimed as the MRM tunnel.
        assertFalse(TunnelInstall.isInstalled(
            tunnel("xray"), setOf("xray.service")))
        assertFalse(TunnelInstall.isInstalled(
            tunnel("sing-box"), setOf("sing-box.service")))
        // Manage actions act on the detected real unit.
        assertTrue(
            TunnelInstall.manageCommand(
                tunnel("backpack"), TunnelInstall.ManageAction.RESTART,
                "backpack-iran-3090-kharej.service"
            ).contains("restart backpack-iran-3090-kharej.service")
        )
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
