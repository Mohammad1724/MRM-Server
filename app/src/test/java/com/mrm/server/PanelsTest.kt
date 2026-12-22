package com.mrm.server

import com.mrm.server.model.PanelAvailability
import com.mrm.server.model.PanelCatalog
import com.mrm.server.model.PanelPrecheckProbe
import com.mrm.server.model.PasarGuardDatabase
import com.mrm.server.model.PasarGuardInstall
import com.mrm.server.model.PasarGuardAction
import com.mrm.server.model.PasarGuardInstallOptions
import com.mrm.server.model.PasarGuardManage
import com.mrm.server.model.ThreeXUiInstall
import com.mrm.server.model.ThreeXUiInstallOptions
import com.mrm.server.model.GenericPanelInstall
import com.mrm.server.model.GenericPanelInstallOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelsTest {
    @Test
    fun catalogHasAllPanelsWithHonestAvailability() {
        assertEquals(
            listOf(
                "PasarGuard", "3x-ui", "S-UI", "Rebecca", "Marzban", "Hiddify",
                "Remnawave", "Marzneshin", "TX-UI", "Outline", "wg-easy", "NetBird"
            ),
            PanelCatalog.all.map { it.name }
        )
        // Every catalog panel has a full in-app wizard; legacy/category
        // limits are stated in descriptions, not hidden behind preview.
        assertTrue(
            PanelCatalog.all.all { it.availability == PanelAvailability.FULL_INSTALL }
        )
        PanelCatalog.all.forEach {
            assertTrue(it.name, !it.officialCommand.isNullOrBlank())
        }
        assertEquals(
            setOf(
                "s-ui", "rebecca", "marzban", "hiddify", "remnawave",
                "marzneshin", "tx-ui", "outline", "wg-easy", "netbird"
            ),
            GenericPanelInstall.supportedIds
        )
        assertEquals("3x-ui", PanelCatalog.byDetectedName("3x-ui")?.name)
        assertEquals(null, PanelCatalog.byDetectedName("nope"))
    }

    @Test
    fun precheckParsesAndBlocksHonestly() {
        val parsed = PanelPrecheckProbe.parse(
            """
            os=Ubuntu 24.04.5 LTS
            arch=x86_64
            uid=0
            sudo=1
            docker=Docker version 27.0.3
            compose=1
            curl=1
            mem_total_kb=8075264
            disk_free_kb=62914560
            ports=22,8000,443,
            panels= Marzban
            """.trimIndent()
        )
        assertEquals(true, parsed.isRoot)
        assertEquals(setOf(22, 8000, 443), parsed.listeningPorts)
        assertEquals(listOf("Marzban"), parsed.existingPanels)
        val pg = PanelCatalog.byId("pasarguard")!!
        // Port 8000 busy + another panel present: blocked, with a warning.
        assertTrue(parsed.blockers(pg).any { it.contains("اشغال") })
        assertTrue(parsed.warnings(pg).any { it.contains("Marzban") })

        val clean = PanelPrecheckProbe.parse(
            "os=Ubuntu\nuid=0\nsudo=0\ndocker=\ncompose=0\ncurl=1\n" +
                "mem_total_kb=8075264\ndisk_free_kb=62914560\nports=22,\npanels=\n"
        )
        assertTrue(clean.blockers(pg).isEmpty())
        assertTrue(clean.warnings(pg).any { it.contains("داکر") })

        val installed = PanelPrecheckProbe.parse(
            "uid=1000\nsudo=0\ncurl=0\nports=22,8000,\npanels= PasarGuard\n"
        )
        val blockers = installed.blockers(pg)
        assertTrue(blockers.any { it.contains("نصب است") })
        assertTrue(blockers.any { it.contains("sudo") })
        assertTrue(blockers.any { it.contains("curl") })
    }

    @Test
    fun installValidation() {
        val ok = PasarGuardInstallOptions("panel.example.com", PasarGuardDatabase.TIMESCALEDB, "admin", "secret123")
        assertTrue(PasarGuardInstall.validate(ok, "secret123").isEmpty())
        val noDomain = ok.copy(domain = "")
        assertTrue(PasarGuardInstall.validate(noDomain, "secret123").isEmpty())
        val bad = PasarGuardInstallOptions("https://panel.example.com/x", PasarGuardDatabase.SQLITE, "a b", "short")
        val errors = PasarGuardInstall.validate(bad, "different")
        assertTrue(errors.containsKey("domain"))
        assertTrue(errors.containsKey("adminUsername"))
        assertTrue(errors.containsKey("adminPassword"))
        val mismatch = PasarGuardInstall.validate(ok, "other1234")
        assertTrue(mismatch.containsKey("confirmPassword"))
    }

    @Test
    fun installScriptIsOfficialBackgroundAndPasswordFree() {
        val options = PasarGuardInstallOptions(
            "panel.example.com", PasarGuardDatabase.TIMESCALEDB, "admin", "secret123"
        )
        val script = PasarGuardInstall.installScript(options)
        assertTrue(script.contains(PasarGuardInstall.OFFICIAL_SCRIPT_URL))
        assertTrue(script.contains("install --database timescaledb"))
        assertTrue(script.contains(PasarGuardInstall.STATUS_PATH))
        assertTrue(script.contains(PasarGuardInstall.LOG_PATH))
        // The admin password must never reach the server script.
        assertFalse(script.contains("secret123"))
        assertEquals(listOf("1", "panel.example.com", "n"), PasarGuardInstall.promptAnswers(options))
        assertEquals(
            listOf("4", "n"),
            PasarGuardInstall.promptAnswers(options.copy(domain = ""))
        )
        val launch = PasarGuardInstall.launchCommand(options)
        assertTrue(launch.contains("nohup"))
        assertFalse(launch.contains("secret123"))
        val sqlite = PasarGuardInstall.installScript(
            options.copy(database = PasarGuardDatabase.SQLITE)
        )
        assertFalse(sqlite.contains("--database"))
    }

    @Test
    fun manageActionsUseOfficialCommandsSafely() {
        assertEquals(
            listOf("restart", "logs", "update", "backup"),
            PasarGuardAction.values().map { it.id }
        )
        // Official management-script commands; sudo -n never prompts.
        assertEquals("sudo -n pasarguard restart", PasarGuardAction.RESTART.command)
        assertEquals("sudo -n pasarguard update", PasarGuardAction.UPDATE.command)
        assertEquals("sudo -n pasarguard backup", PasarGuardAction.BACKUP.command)
        assertTrue(PasarGuardAction.LOGS.command.contains("pasarguard logs"))
        assertTrue(PasarGuardAction.LOGS.command.contains("timeout"))
        assertTrue(PasarGuardAction.LOGS.command.contains("tail -n 120"))
        // Destructive/long actions confirm first; logs are read-only.
        assertTrue(PasarGuardAction.RESTART.needsConfirmation)
        assertTrue(PasarGuardAction.UPDATE.needsConfirmation)
        assertTrue(PasarGuardAction.BACKUP.needsConfirmation)
        assertFalse(PasarGuardAction.LOGS.needsConfirmation)
        // Detached background runner with log/status + polling.
        val script = PasarGuardManage.script(PasarGuardAction.UPDATE)
        assertTrue(script.contains("sudo -n pasarguard update"))
        assertTrue(script.contains(PasarGuardManage.statusPath(PasarGuardAction.UPDATE)))
        assertTrue(script.contains(PasarGuardManage.logPath(PasarGuardAction.UPDATE)))
        val launch = PasarGuardManage.launchCommand(PasarGuardAction.BACKUP)
        assertTrue(launch.contains("nohup"))
        assertTrue(PasarGuardManage.pollCommand(PasarGuardAction.RESTART).contains("---LOG---"))
        assertEquals(
            PasarGuardInstall.InstallState.DONE,
            PasarGuardManage.parseProgress("done\n---LOG---\nok").state
        )
    }

    @Test
    fun progressAndHealthParsing() {
        val running = PasarGuardInstall.parseProgress("running\n---LOG---\ninstalling docker")
        assertEquals(PasarGuardInstall.InstallState.RUNNING, running.state)
        val done = PasarGuardInstall.parseProgress("done\n---LOG---\nok")
        assertEquals(PasarGuardInstall.InstallState.DONE, done.state)
        val failed = PasarGuardInstall.parseProgress("failed:10\n---LOG---\nboom")
        assertEquals(PasarGuardInstall.InstallState.FAILED, failed.state)
        assertEquals(10, failed.exitCode)
        assertEquals(
            PasarGuardInstall.InstallState.NOT_STARTED,
            PasarGuardInstall.parseProgress("").state
        )

        val health = PasarGuardInstall.parseHealth(
            "files=1\ncontainers=pasarguard,pasarguard-db,\nhttp=200\nhttp_plain=000\n"
        )
        assertTrue(health.filesPresent)
        assertTrue(health.dashboardReachable)
        assertEquals(listOf("pasarguard", "pasarguard-db"), health.containers)
        val down = PasarGuardInstall.parseHealth("files=0\ncontainers=\nhttp=000\nhttp_plain=000\n")
        assertFalse(down.dashboardReachable)
    }

    @Test
    fun threeXUiValidationAndBlockers() {
        val ok = ThreeXUiInstallOptions(24567, "aB3xY9kLmN2p", "admin", "secret123")
        assertTrue(ThreeXUiInstall.validate(ok, "secret123").isEmpty())
        assertEquals("aB3xY9kLmN2p", ok.copy(webBasePath = "/aB3xY9kLmN2p/").normalizedPath)
        val bad = ThreeXUiInstallOptions(80, "ab/c", "a b", "short")
        val errors = ThreeXUiInstall.validate(bad, "different")
        assertTrue(errors.containsKey("port"))
        assertTrue(errors.containsKey("webBasePath"))
        assertTrue(errors.containsKey("adminUsername"))
        assertTrue(errors.containsKey("adminPassword"))
        assertTrue(
            ThreeXUiInstall.validate(ok, "other1234").containsKey("confirmPassword")
        )
        assertTrue(
            ThreeXUiInstall.validate(ok.copy(adminPassword = "bad pass1"), "bad pass1")
                .containsKey("adminPassword")
        )

        val panel = PanelCatalog.byId("3x-ui")!!
        val busy = PanelPrecheckProbe.parse(
            "os=Ubuntu 24.04\narch=x86_64\nuid=0\nsudo=0\ncurl=1\n" +
                "mem_total_kb=8075264\ndisk_free_kb=62914560\nports=22,24567,\npanels= PasarGuard\n"
        )
        // Chosen port busy blocks; a free chosen port does not, and the
        // other installed panel is only a warning.
        assertTrue(busy.blockers(panel, 24567).any { it.contains("اشغال") })
        assertTrue(busy.blockers(panel, 24568).isEmpty())
        assertTrue(busy.warnings(panel).any { it.contains("PasarGuard") })
        // No Docker warning for a native-binary panel.
        assertFalse(busy.warnings(panel).any { it.contains("داکر") })

        val installed = PanelPrecheckProbe.parse(
            "os=Ubuntu\narch=ppc64le\nuid=1000\nsudo=0\ncurl=0\nports=22,\npanels= 3x-ui\n"
        )
        val blockers = installed.blockers(panel, 24567)
        assertTrue(blockers.any { it.contains("نصب است") })
        assertTrue(blockers.any { it.contains("sudo") })
        assertTrue(blockers.any { it.contains("curl") })
        assertTrue(blockers.any { it.contains("معماری") })
    }

    @Test
    fun threeXUiScriptIsOfficialBackgroundAndPasswordSafe() {
        val options = ThreeXUiInstallOptions(24567, "aB3xY9kLmN2p", "admin", "secret123")
        val script = ThreeXUiInstall.installScript()
        assertTrue(script.contains(ThreeXUiInstall.OFFICIAL_SCRIPT_URL))
        assertTrue(script.contains("XUI_NONINTERACTIVE=1"))
        assertTrue(script.contains("x-ui setting"))
        assertTrue(script.contains("-webBasePath"))
        assertTrue(script.contains(ThreeXUiInstall.STATUS_PATH))
        assertTrue(script.contains(ThreeXUiInstall.LOG_PATH))
        assertTrue(script.contains("trap cleanup EXIT"))
        // Password lives only in the 0600 credentials file, never in the
        // script, the launch command plaintext, or the log.
        assertFalse(script.contains("secret123"))
        val launch = ThreeXUiInstall.launchCommand(options)
        assertTrue(launch.contains("nohup"))
        assertTrue(launch.contains("chmod 600 ${ThreeXUiInstall.CREDENTIALS_PATH}"))
        assertFalse(launch.contains("secret123"))
        assertTrue(ThreeXUiInstall.credentialsFile(options).contains("secret123"))
        assertEquals(
            "http://server.example.com:24567/aB3xY9kLmN2p/",
            ThreeXUiInstall.dashboardUrl(options, "server.example.com")
        )
        val health = ThreeXUiInstall.parseHealth("files=1\nservice=active\nhttp=200\n")
        assertTrue(health.filesPresent)
        assertTrue(health.serviceActive)
        assertTrue(health.dashboardReachable)
        val down = ThreeXUiInstall.parseHealth("files=0\nservice=inactive\nhttp=000\n")
        assertFalse(down.dashboardReachable)
        assertTrue(ThreeXUiInstall.healthCommand(options).contains("24567/aB3xY9kLmN2p/"))
    }

    @Test
    fun genericValidationPerPanel() {
        fun panel(id: String) = PanelCatalog.byId(id)!!
        val creds = GenericPanelInstallOptions(
            port = 24567, secondaryPort = 24568, path = "aB3xY9kLmN2p",
            adminUsername = "admin", adminPassword = "secret123"
        )
        assertTrue(GenericPanelInstall.validate(panel("s-ui"), creds, "secret123").isEmpty())
        assertTrue(GenericPanelInstall.validate(panel("tx-ui"), creds, "secret123").isEmpty())
        assertTrue(
            GenericPanelInstall.validate(panel("s-ui"), creds.copy(port = 80), "secret123")
                .containsKey("port")
        )
        assertTrue(
            GenericPanelInstall.validate(
                panel("s-ui"), creds.copy(secondaryPort = 24567), "secret123"
            ).containsKey("secondaryPort")
        )
        // Domain-gated panels refuse blank domain; NetBird also email.
        val noDomain = GenericPanelInstallOptions()
        assertTrue(
            GenericPanelInstall.validate(panel("remnawave"), noDomain, "")
                .containsKey("domain")
        )
        assertTrue(
            GenericPanelInstall.validate(panel("netbird"), noDomain, "")
                .containsKey("email")
        )
        assertTrue(
            GenericPanelInstall.validate(
                panel("netbird"),
                GenericPanelInstallOptions(
                    domain = "netbird.example.com", email = "admin@example.com"
                ), ""
            ).isEmpty()
        )
        assertTrue(
            GenericPanelInstall.validate(
                panel("hiddify"), GenericPanelInstallOptions(), ""
            ).isEmpty()
        )
        assertTrue(
            GenericPanelInstall.validate(
                panel("rebecca"),
                creds.copy(domain = "panel.example.com"), "secret123"
            ).isEmpty()
        )
    }

    @Test
    fun genericScriptsAreOfficialBackgroundAndPasswordSafe() {
        val options = GenericPanelInstallOptions(
            domain = "panel.example.com", email = "admin@example.com",
            port = 24567, secondaryPort = 24568, path = "aB3xY9kLmN2p",
            adminUsername = "admin", adminPassword = "secret123"
        )
        val markers = mapOf(
            "s-ui" to "alireza0/s-ui/v1.6.12/install.sh",
            "rebecca" to "rebecca-binary.sh",
            "marzban" to "--version v0.8.4",
            "hiddify" to "i.hiddify.com/v14.2.0",
            "remnawave" to "remnawave/backend",
            "marzneshin" to "marzneshin/marzneshin/raw/master/script.sh",
            "tx-ui" to "Incognito-Coder/tx-ui/master/install.sh",
            "outline" to "OutlineFoundation/outline-apps",
            "wg-easy" to "ghcr.io/wg-easy/wg-easy:15.5.0",
            "netbird" to "netbirdio/netbird/releases/latest/download/getting-started.sh"
        )
        for ((id, marker) in markers) {
            val panel = PanelCatalog.byId(id)!!
            val script = GenericPanelInstall.installScript(panel)
            assertTrue(id, script.contains(marker))
            assertTrue(id, script.contains(GenericPanelInstall.statusPath(panel)))
            assertTrue(id, script.contains("trap cleanup EXIT"))
            assertFalse(id, script.contains("secret123"))
            val launch = GenericPanelInstall.launchCommand(panel, options, "server.example.com")
            assertTrue(id, launch.contains("nohup"))
            assertTrue(id, launch.contains("chmod 600 ${GenericPanelInstall.credentialsPath(panel)}"))
            assertFalse(id, launch.contains("secret123"))
        }
        // Log-following installers are health-polled, not waited on forever.
        for (id in listOf("rebecca", "marzban", "marzneshin")) {
            assertTrue(
                id,
                GenericPanelInstall.installScript(PanelCatalog.byId(id)!!)
                    .contains("run_until_healthy")
            )
        }
        val health = GenericPanelInstall.parseHealth(
            "files=1\ncontainers=remnawave,caddy,\nhttp=200\n"
        )
        assertTrue(health.filesPresent)
        assertTrue(health.dashboardReachable)
        assertEquals(listOf("remnawave", "caddy"), health.containers)
        assertEquals(
            "https://panel.example.com/setup",
            GenericPanelInstall.dashboardUrl(
                PanelCatalog.byId("netbird")!!, options, "server.example.com"
            )
        )
    }

    @Test
    fun genericPrecheckBlockers() {
        val debian = PanelPrecheckProbe.parse(
            "os=Debian GNU/Linux 12\narch=x86_64\nuid=0\nsudo=0\ncurl=1\njq=1\n" +
                "mem_total_kb=1048576\ndisk_free_kb=62914560\nports=22,443,\npanels=\n"
        )
        val hiddify = PanelCatalog.byId("hiddify")!!
        assertTrue(debian.blockers(hiddify).any { it.contains("اوبونتو") })
        assertTrue(debian.blockers(hiddify).any { it.contains("۴۴۳") })
        val remnawave = PanelCatalog.byId("remnawave")!!
        assertTrue(debian.blockers(remnawave).any { it.contains("۲ گیگ") })
        val ubuntu = PanelPrecheckProbe.parse(
            "os=Ubuntu 24.04.5 LTS\narch=x86_64\nuid=0\nsudo=0\ncurl=1\njq=1\n" +
                "mem_total_kb=8075264\ndisk_free_kb=62914560\nports=22,\npanels=\n"
        )
        assertTrue(ubuntu.blockers(hiddify).isEmpty())
        assertTrue(ubuntu.blockers(remnawave).isEmpty())
        // x-ui paths mean 3x-ui/TX-UI ambiguity: both block reinstall.
        val xui = PanelPrecheckProbe.parse(
            "os=Ubuntu\nuid=0\ncurl=1\nports=22,\npanels= 3x-ui TX-UI\n"
        )
        assertTrue(
            xui.blockers(PanelCatalog.byId("tx-ui")!!).any { it.contains("نصب است") }
        )
    }
}
