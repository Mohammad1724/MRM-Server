package com.mrm.server.model

/**
 * Graphical OS-like actions (1.1.0): services and logs without the user
 * typing systemctl/journalctl. Probe is read-only; actions validate the
 * unit name strictly and refuse to stop SSH itself (that would cut the
 * very connection this app manages the server through).
 */
data class ServiceUnit(
    val name: String,
    val loadState: String,
    val activeState: String,
    val subState: String,
    val description: String
) {
    val isFailed: Boolean get() = activeState == "failed" || subState == "failed"
    val isRunning: Boolean get() = activeState == "active" && subState == "running"
    val stateLabel: String get() = when {
        isFailed -> "خراب است"
        isRunning -> "در حال اجرا"
        activeState == "active" -> "فعال"
        activeState == "inactive" -> "متوقف"
        activeState == "activating" -> "در حال روشن شدن"
        activeState == "deactivating" -> "در حال خاموش شدن"
        else -> "نامعلوم"
    }
}

enum class ServiceAction(val id: String, val label: String) {
    START("start", "روشن کردن"),
    RESTART("restart", "ری‌استارت"),
    STOP("stop", "خاموش کردن")
}

object GraphicalActions {
    private val unitPattern = Regex("^[A-Za-z0-9_.@:\\-]+\\.service$")

    fun isValidUnit(name: String): Boolean =
        name.length in 9..128 && unitPattern.matches(name) &&
            !name.contains("..") && !name.startsWith("-")

    /** Stopping/restarting these can cut this app's own access. */
    fun protectedReason(unit: String, action: ServiceAction): String? = when {
        unit in setOf("ssh.service", "sshd.service") && action == ServiceAction.STOP ->
            "خاموش کردن SSH یعنی قطع دسترسی خود این اپ به سرور؛ انجام نمی‌شود."
        unit in setOf("ssh.service", "sshd.service") && action == ServiceAction.RESTART ->
            "ری‌استارت SSH اتصال فعلی را لحظه‌ای قطع می‌کند؛ فقط اگر مطمئنی انجام بده."
        unit in setOf("networking.service", "systemd-networkd.service", "NetworkManager.service") &&
            action != ServiceAction.START ->
            "این سرویس شبکه است؛ خاموش یا ری‌استارتش ممکن است سرور را از دسترس خارج کند."
        else -> null
    }

    fun isHardBlocked(unit: String, action: ServiceAction): Boolean =
        unit in setOf("ssh.service", "sshd.service") && action == ServiceAction.STOP

    val servicesCommand: String = """
        LC_ALL=C; export LC_ALL
        units=${'$'}(systemctl list-units --type=service --all --no-legend --plain --no-pager 2>/dev/null) || exit ${'$'}?
        printf '%s\n' "${'$'}units" | sed -n '1,300p'
    """.trimIndent()

    fun parseServices(output: String): List<ServiceUnit> =
        output.lineSequence().mapNotNull { raw ->
            val line = raw.trim().removePrefix("●").trim()
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split(Regex("\\s+"), limit = 5)
            if (parts.size < 4 || !isValidUnit(parts[0])) return@mapNotNull null
            ServiceUnit(
                name = parts[0],
                loadState = parts[1],
                activeState = parts[2],
                subState = parts[3],
                description = parts.getOrNull(4)?.trim().orEmpty().take(160)
            )
        }.distinctBy { it.name }
            .sortedWith(
                compareBy<ServiceUnit> { when {
                    it.isFailed -> 0
                    it.isRunning -> 1
                    it.activeState == "active" -> 2
                    else -> 3
                } }.thenBy { it.name.lowercase() }
            ).toList()

    fun actionCommand(unit: String, action: ServiceAction): String {
        require(isValidUnit(unit)) { "invalid unit" }
        require(!isHardBlocked(unit, action)) { "protected unit" }
        val quoted = shellQuote(unit)
        return """
            LC_ALL=C; export LC_ALL
            if [ "${'$'}(id -u)" = "0" ]; then
              systemctl ${action.id} $quoted
            else
              sudo -n systemctl ${action.id} $quoted
            fi
            code=${'$'}?
            systemctl is-active $quoted 2>/dev/null || true
            exit ${'$'}code
        """.trimIndent()
    }

    /** Last log lines for one unit, or the whole system journal. */
    fun logCommand(unit: String?): String {
        if (unit == null) {
            return "LC_ALL=C; export LC_ALL\n" +
                "journalctl -n 120 --no-pager -o short-iso 2>/dev/null || " +
                "sudo -n journalctl -n 120 --no-pager -o short-iso 2>/dev/null"
        }
        require(isValidUnit(unit)) { "invalid unit" }
        val quoted = shellQuote(unit)
        return "LC_ALL=C; export LC_ALL\n" +
            "journalctl -u $quoted -n 120 --no-pager -o short-iso 2>/dev/null || " +
            "sudo -n journalctl -u $quoted -n 120 --no-pager -o short-iso 2>/dev/null"
    }
}
