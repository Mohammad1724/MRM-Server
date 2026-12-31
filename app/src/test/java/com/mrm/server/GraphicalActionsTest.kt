package com.mrm.server

import com.mrm.server.model.GraphicalActions
import com.mrm.server.model.MaintenanceRun
import com.mrm.server.model.MaintenanceState
import com.mrm.server.model.MaintenanceTask
import com.mrm.server.model.ServiceAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GraphicalActionsTest {
    @Test fun servicesParseSortAndLabels() {
        val units = GraphicalActions.parseServices(
            """
            cron.service loaded active running Regular background program
            broken.service loaded failed failed Broken thing
            ● bad.service loaded failed failed Bad unit
            idle.service loaded inactive dead Idle thing
            not-a-unit loaded active running Junk
            cron.service loaded active running Duplicate
            """.trimIndent()
        )
        assertEquals(listOf("bad.service", "broken.service", "cron.service", "idle.service"), units.map { it.name })
        assertEquals("خراب است", units[0].stateLabel)
        assertEquals("در حال اجرا", units[2].stateLabel)
        assertEquals("متوقف", units[3].stateLabel)
    }

    @Test fun unitValidationAndSshProtection() {
        assertTrue(GraphicalActions.isValidUnit("pasarguard.service"))
        assertTrue(GraphicalActions.isValidUnit("getty@tty1.service"))
        assertFalse(GraphicalActions.isValidUnit("x.service; rm -rf /"))
        assertFalse(GraphicalActions.isValidUnit("../ssh.service"))
        assertFalse(GraphicalActions.isValidUnit("-evil.service"))
        assertTrue(GraphicalActions.isHardBlocked("ssh.service", ServiceAction.STOP))
        assertFalse(GraphicalActions.isHardBlocked("ssh.service", ServiceAction.RESTART))
        try {
            GraphicalActions.actionCommand("ssh.service", ServiceAction.STOP)
            fail("ssh stop must be blocked")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        try {
            GraphicalActions.logCommand("x.service;id")
            fail("injected unit must be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun commandsAreGraphicalBackendOnly() {
        assertTrue(GraphicalActions.servicesCommand.contains("list-units"))
        assertTrue(GraphicalActions.servicesCommand.contains("|| exit \$?"))
        assertFalse(GraphicalActions.servicesCommand.contains("| head -n"))
        assertFalse(GraphicalActions.logCommand(null).contains("| tail -n"))
        assertTrue(GraphicalActions.actionCommand("cron.service", ServiceAction.RESTART)
            .contains("systemctl restart 'cron.service'"))
        assertTrue(GraphicalActions.logCommand("cron.service").contains("journalctl -u 'cron.service'"))
        assertTrue(GraphicalActions.logCommand(null).contains("journalctl -n 120"))
    }

    @Test fun updateAndUpgradeAreSeparateButtons() {
        assertEquals(32, MaintenanceTask.entries.size)
        assertEquals("آپدیت", MaintenanceTask.PACKAGE_REFRESH.label)
        assertEquals("آپگرید سرور", MaintenanceTask.UPDATE.label)
        val state = MaintenanceState(packageManager = "apt", isRoot = true)
        assertEquals("آپدیت", MaintenanceTask.PACKAGE_REFRESH.actionLabel(state))
        val refresh = MaintenanceRun.script(MaintenanceTask.PACKAGE_REFRESH, state, 22)
        assertTrue(refresh.contains("apt-get update"))
        assertFalse(refresh.contains("-y -o Dpkg::Options::=--force-confold upgrade"))
        val upgrade = MaintenanceRun.script(MaintenanceTask.UPDATE, state, 22)
        assertFalse(upgrade.contains("apt-get update"))
        assertTrue(upgrade.contains("upgrade"))
        val both = MaintenanceRun.script(MaintenanceTask.UPDATE_AND_UPGRADE, state, 22)
        assertTrue(both.contains("apt-get update"))
        assertTrue(both.contains("upgrade"))
    }
}
