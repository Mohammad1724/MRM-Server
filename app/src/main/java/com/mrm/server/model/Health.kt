package com.mrm.server.model

import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * Intelligence / alerts stage (2026-12-22). Everything here is derived
 * from one read-only SSH probe of the real server: resource use, failed
 * systemd units, panel/tunnel service states, pending updates, reboot
 * flag and the newest backup archive. Unknown values stay unknown and
 * lower the reported coverage instead of being invented. Nothing in
 * this file runs in tests; the probe is only generated and asserted.
 */
data class HealthSettings(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 30,
    val cpuWarnPercent: Int = 85,
    val ramWarnPercent: Int = 85,
    val diskWarnPercent: Int = 85,
    val backupMaxAgeDays: Int = 7,
    val updatesWarnCount: Int = 20,
    val notifyRecovery: Boolean = true
) {
    fun sanitized(): HealthSettings = copy(
        intervalMinutes = intervalMinutes.coerceIn(15, 24 * 60),
        cpuWarnPercent = cpuWarnPercent.coerceIn(50, 99),
        ramWarnPercent = ramWarnPercent.coerceIn(50, 99),
        diskWarnPercent = diskWarnPercent.coerceIn(50, 99),
        backupMaxAgeDays = backupMaxAgeDays.coerceIn(1, 90),
        updatesWarnCount = updatesWarnCount.coerceIn(1, 500)
    )
}

object HealthSettingsCodec {
    fun encode(s: HealthSettings): String = listOf(
        s.enabled, s.intervalMinutes, s.cpuWarnPercent, s.ramWarnPercent,
        s.diskWarnPercent, s.backupMaxAgeDays, s.updatesWarnCount, s.notifyRecovery
    ).joinToString("|")

    fun decode(text: String?): HealthSettings {
        val raw = text?.split("|") ?: return HealthSettings()
        if (raw.isEmpty() || raw.size > 8) return HealthSettings()
        // Tolerant decode: missing trailing fields (older record)
        // pad with defaults instead of resetting every threshold.
        val defaults = listOf("false", "30", "85", "85", "85", "7", "20", "true")
        val f = List(8) { i -> raw.getOrElse(i) { defaults[i] } }
        return HealthSettings(
            enabled = f[0].toBooleanStrictOrNull() ?: false,
            intervalMinutes = f[1].toIntOrNull() ?: 30,
            cpuWarnPercent = f[2].toIntOrNull() ?: 85,
            ramWarnPercent = f[3].toIntOrNull() ?: 85,
            diskWarnPercent = f[4].toIntOrNull() ?: 85,
            backupMaxAgeDays = f[5].toIntOrNull() ?: 7,
            updatesWarnCount = f[6].toIntOrNull() ?: 20,
            notifyRecovery = f[7].toBooleanStrictOrNull() ?: true
        ).sanitized()
    }
}

enum class HealthSeverity { CRITICAL, WARNING, INFO }

data class HealthIssue(
    val id: String,
    val severity: HealthSeverity,
    val title: String,
    val detail: String,
    val recommendation: String,
    /** Names the issue is about (down units/services), sorted. Part of
     *  the fingerprint so a second panel going down re-notifies
     *  instead of being deduped as "the same" panel-down issue. */
    val subject: String = ""
) {
    val fingerprint: String
        get() = if (subject.isBlank()) "$id:${severity.name}"
        else "$id:${severity.name}:$subject"
}

data class ServiceState(val name: String, val state: String, val kind: String)

data class HealthSnapshot(
    val stats: ServerStats,
    val serverEpochSeconds: Long? = null,
    val failedServices: List<String>? = null,
    val updatesAvailable: Int? = null,
    val rebootRequired: Boolean? = null,
    val newestBackupEpochSeconds: Long? = null,
    val backupChecked: Boolean = false,
    val panelServices: List<ServiceState> = emptyList(),
    val tunnelServices: List<ServiceState> = emptyList(),
    val tunnelChecked: Boolean = false,
    val containers: List<ServiceState> = emptyList(),
    val timeSyncActive: Boolean? = null,
    val swapTotalKb: Long? = null
)

data class HealthReport(
    val score: Int,
    val coveragePercent: Int,
    val issues: List<HealthIssue>,
    val checkedAtEpochSeconds: Long
) {
    val worst: HealthSeverity? get() = issues.minByOrNull { it.severity.ordinal }?.severity
    val summary: String
        get() = when {
            issues.any { it.severity == HealthSeverity.CRITICAL } -> "مشکل جدی دارد"
            issues.any { it.severity == HealthSeverity.WARNING } -> "نیاز به توجه دارد"
            issues.isNotEmpty() -> "سالم است، چند نکتهٔ کوچک دارد"
            else -> "سالم است"
        }
}

object HealthProbe {
    // Read-only: stats probe + systemctl/docker listing + stat of backup
    // archives + package cache count. Writes, installs and restarts
    // nothing; apt list reads the existing cache only.
    val command: String = ServerStatsProbe.command + "\n" + """
        printf 'now=%s\n' "${'$'}(date +%s 2>/dev/null)"
        failed_list=${'$'}(systemctl --failed --no-legend --plain 2>/dev/null | awk '{print ${'$'}1}' | tr '\n' ',' | sed 's/,$//')
        if systemctl --failed --no-legend --plain >/dev/null 2>&1; then echo 'failed_checked=1'; else echo 'failed_checked=0'; fi
        printf 'failed=%s\n' "${'$'}failed_list"
        updates=""
        if [ -x /usr/lib/update-notifier/apt-check ]; then
          updates=${'$'}(/usr/lib/update-notifier/apt-check 2>&1 | cut -d';' -f1)
        elif command -v apt >/dev/null 2>&1; then
          updates=${'$'}(apt list --upgradable 2>/dev/null | tail -n +2 | wc -l)
        elif command -v dnf >/dev/null 2>&1; then
          updates=${'$'}(dnf -q check-update 2>/dev/null | grep -cE '^[A-Za-z0-9]')
        fi
        printf 'updates=%s\n' "${'$'}updates"
        if [ -f /var/run/reboot-required ]; then echo 'reboot=1'; else echo 'reboot=0'; fi
        # Freshness counts only real MRM archives, not any stray
        # file that happens to sit in a backup directory.
        backup_epoch=""
        backup_checked=1
        for bdir in /var/backups/mrm /var/lib/pasarguard/backups; do
          [ -d "${'$'}bdir" ] || continue
          found_raw=${'$'}(find "${'$'}bdir" -maxdepth 1 -type f \( -name 'mrm-backup-*.tar.gz' -o -name 'mrm-backup-*.tar.gz.enc' \) -printf '%T@\n' 2>/dev/null)
          find_code=${'$'}?
          found=${'$'}(printf '%s\n' "${'$'}found_raw" | sort -n | tail -n 1 | cut -d. -f1)
          if [ "${'$'}find_code" -ne 0 ]; then backup_checked=0; fi
          if [ -n "${'$'}found" ] && { [ -z "${'$'}backup_epoch" ] || [ "${'$'}found" -gt "${'$'}backup_epoch" ]; }; then backup_epoch=${'$'}found; fi
        done
        printf 'backup_epoch=%s\n' "${'$'}backup_epoch"
        printf 'backup_checked=%s\n' "${'$'}backup_checked"
        printf 'swap_kb=%s\n' "${'$'}(awk '/^SwapTotal:/{print ${'$'}2}' /proc/meminfo 2>/dev/null)"
        printf 'ntp=%s\n' "${'$'}(timedatectl show -p NTPSynchronized --value 2>/dev/null)"
        for unit in pasarguard x-ui s-ui rebecca hiddify-panel marzban marzneshin; do
          if systemctl cat "${'$'}unit" >/dev/null 2>&1; then
            printf 'panel_unit=%s:%s\n' "${'$'}unit" "${'$'}(systemctl is-active "${'$'}unit" 2>/dev/null)"
          fi
        done
        if systemctl list-unit-files >/dev/null 2>&1; then echo 'tunnel_checked=1'; else echo 'tunnel_checked=0'; fi
        for unit in wg-quick@mrmwg0 awg-quick@mrmag0 hysteria-server cloudflared tailscaled zerotier-one; do
          if systemctl cat "${'$'}unit" >/dev/null 2>&1; then
            printf 'tunnel_unit=%s:%s\n' "${'$'}unit" "${'$'}(systemctl is-active "${'$'}unit" 2>/dev/null)"
          fi
        done
        for f in /etc/systemd/system/mrm-tunnel-*.service; do
          [ -e "${'$'}f" ] || continue
          unit=${'$'}(basename "${'$'}f" .service)
          printf 'tunnel_unit=%s:%s\n' "${'$'}unit" "${'$'}(systemctl is-active "${'$'}unit" 2>/dev/null)"
        done
        docker ps -a --format 'container={{.Names}}={{.Status}}' 2>/dev/null
    """.trimIndent()

    fun parse(output: String, latencyMs: Int? = null): HealthSnapshot {
        val values = linkedMapOf<String, String>()
        val panelServices = mutableListOf<ServiceState>()
        val tunnelServices = mutableListOf<ServiceState>()
        val containers = mutableListOf<ServiceState>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep <= 0) return@forEach
            val key = line.substring(0, sep).trim()
            val value = line.substring(sep + 1).trim()
            when (key) {
                "panel_unit" -> value.split(":", limit = 2).takeIf { it.size == 2 }
                    ?.let { panelServices += ServiceState(it[0], it[1], "پنل") }
                "tunnel_unit" -> value.split(":", limit = 2).takeIf { it.size == 2 }
                    ?.let { tunnelServices += ServiceState(it[0], it[1], "تانل") }
                "container" -> value.split("=", limit = 2).takeIf { it.size == 2 }
                    ?.let { containers += ServiceState(it[0], it[1], "کانتینر") }
                else -> values[key] = value
            }
        }
        return HealthSnapshot(
            stats = ServerStatsParser.parse(output, latencyMs),
            serverEpochSeconds = values["now"]?.toLongOrNull()?.takeIf { it > 0 },
            failedServices = if (values["failed_checked"] == "1") {
                values["failed"].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
            } else null,
            updatesAvailable = values["updates"]?.trim()?.toIntOrNull()?.takeIf { it >= 0 },
            rebootRequired = when (values["reboot"]) { "1" -> true; "0" -> false; else -> null },
            newestBackupEpochSeconds = values["backup_epoch"]?.toLongOrNull()?.takeIf { it > 0 },
            backupChecked = values["backup_checked"] == "1",
            panelServices = panelServices,
            tunnelServices = tunnelServices,
            tunnelChecked = values["tunnel_checked"] == "1",
            containers = containers,
            timeSyncActive = when (values["ntp"]?.lowercase()) {
                "yes" -> true; "no" -> false; else -> null
            },
            swapTotalKb = values["swap_kb"]?.toLongOrNull()?.takeIf { it >= 0 }
        )
    }
}

object HealthDiagnosis {
    private const val DAY = 86_400L

    fun unreachable(error: String?, nowEpochSeconds: Long): HealthReport = HealthReport(
        score = 0,
        coveragePercent = 100,
        issues = listOf(
            HealthIssue(
                "unreachable", HealthSeverity.CRITICAL,
                "سرور در دسترس نیست",
                "اتصال SSH برقرار نشد" + (error?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "."),
                "اول اینترنت گوشی و پروکسی را چک کن؛ بعد از پنل ارائه‌دهنده وضعیت سرور و فایروال را ببین."
            )
        ),
        checkedAtEpochSeconds = nowEpochSeconds
    )

    fun evaluate(
        snapshot: HealthSnapshot,
        settings: HealthSettings,
        nowEpochSeconds: Long
    ): HealthReport {
        val s = settings.sanitized()
        val stats = snapshot.stats
        val issues = mutableListOf<HealthIssue>()
        var known = 0
        var total = 0
        fun check(present: Boolean) { total++; if (present) known++ }

        fun resource(
            id: String, label: String, percent: Int?, warn: Int, recommendation: String
        ) {
            check(percent != null)
            if (percent == null) return
            val safePercent = percent.coerceIn(0, 100)
            val criticalAt = minOf(97, warn + 10)
            when {
                safePercent >= criticalAt -> issues += HealthIssue(
                    id, HealthSeverity.CRITICAL,
                    "$label بحرانی است",
                    "$label روی ${PersianFormat.percent(safePercent)} است.",
                    recommendation
                )
                safePercent >= warn -> issues += HealthIssue(
                    id, HealthSeverity.WARNING,
                    "$label بالاست",
                    "$label روی ${PersianFormat.percent(safePercent)} است و از آستانهٔ ${PersianFormat.percent(warn)} رد شده.",
                    recommendation
                )
            }
        }
        resource(
            "cpu", "پردازنده", stats.cpuPercent, s.cpuWarnPercent,
            "در ترمینال با top ببین چه فرایندی پردازنده را گرفته؛ اگر پنل یا تانل است لاگش را در همان تب ببین."
        )
        resource(
            "ram", "رم", stats.ramPercent, s.ramWarnPercent,
            "اگر Swap ندارد از بخش آپدیت و اپتیمایز Swap بساز؛ سرویس پرمصرف را از لاگ پنل و تانل پیدا کن."
        )
        resource(
            "disk", "دیسک", stats.diskPercent, s.diskWarnPercent,
            "از بخش آپدیت و اپتیمایز پاک‌سازی بسته‌ها، سقف لاگ و پاک‌سازی داکر را اجرا کن و بکاپ‌های قدیمی را حذف کن."
        )

        val load = stats.loadAverage?.takeIf { it.isFinite() && it >= 0.0 }
        val cores = stats.cpuCores?.takeIf { it > 0 }
        check(load != null && cores != null)
        if (load != null && cores != null) {
            when {
                load >= cores.toDouble() * 2.0 -> issues += HealthIssue(
                    "load", HealthSeverity.CRITICAL, "بار سیستم خیلی بالاست",
                    "Load روی ${PersianFormat.isolate(PersianFormat.digits(load.toString().replace('.', '·')))} با ${PersianFormat.cores(cores)} است.",
                    "صف پردازش‌ها شلوغ است؛ در ترمینال top و لاگ سرویس‌ها را ببین."
                )
                load >= cores.toDouble() -> issues += HealthIssue(
                    "load", HealthSeverity.WARNING, "بار سیستم بالاست",
                    "Load روی ${PersianFormat.isolate(PersianFormat.digits(load.toString().replace('.', '·')))} با ${PersianFormat.cores(cores)} است.",
                    "اگر ادامه‌دار شد، فرایند پرمصرف را در ترمینال با top پیدا کن."
                )
            }
        }

        check(snapshot.failedServices != null)
        snapshot.failedServices?.takeIf { it.isNotEmpty() }?.let { failed ->
            issues += HealthIssue(
                "failed-services", HealthSeverity.CRITICAL,
                "${PersianFormat.digits(failed.size)} سرویس خراب شده",
                "سرویس‌های failed: ${failed.joinToString("، ")}",
                "در ترمینال journalctl -u <نام سرویس> -n 50 لاگش را ببین؛ بعد از رفع علت ری‌استارتش کن.",
                subject = failed.sorted().joinToString(",")
            )
        }

        fun downServices(services: List<ServiceState>, id: String, kind: String, recommendation: String) {
            val down = services.filter { it.state != "active" }
            if (down.isNotEmpty()) {
                issues += HealthIssue(
                    id, HealthSeverity.CRITICAL,
                    "$kind پایین است",
                    down.joinToString("، ") { "${it.name} (${it.state})" },
                    recommendation,
                    subject = down.map { it.name }.sorted().joinToString(",")
                )
            }
        }
        check(snapshot.panelServices.isNotEmpty() || stats.panelChecked)
        downServices(
            snapshot.panelServices, "panel-down", "پنل",
            "از تب پنل‌ها لاگ پنل را ببین و اگر لازم بود ری‌استارتش کن."
        )
        check(snapshot.tunnelChecked)
        downServices(
            snapshot.tunnelServices, "tunnel-down", "تانل",
            "از تب تانل‌ها لاگ همان تانل را ببین و ری‌استارتش کن؛ سمت مقابل را هم چک کن."
        )

        val stoppedContainers = snapshot.containers.filter {
            it.state.startsWith("Exited") || it.state.contains("unhealthy", ignoreCase = true)
        }
        if (stoppedContainers.isNotEmpty()) {
            issues += HealthIssue(
                "containers-down", HealthSeverity.WARNING,
                "کانتینر متوقف یا ناسالم هست",
                stoppedContainers.joinToString("، ") { PersianFormat.latinPhrase("${it.name} (${it.state})") },
                "اگر پنل داکری است از تب پنل‌ها لاگ بگیر؛ کانتینر عمداً متوقف را می‌شود نادیده گرفت.",
                subject = stoppedContainers.map { it.name }.sorted().joinToString(",")
            )
        }

        check(snapshot.updatesAvailable != null)
        snapshot.updatesAvailable?.let { updates ->
            updatesIssue(updates, s)?.let { issues += it }
        }

        check(snapshot.rebootRequired != null)
        if (snapshot.rebootRequired == true) {
            issues += HealthIssue(
                "reboot", HealthSeverity.WARNING,
                "ری‌استارت لازم است",
                "کرنل یا کتابخانهٔ تازه نصب شده ولی هنوز فعال نشده.",
                "در ساعت خلوت از بخش آپدیت و اپتیمایز سرور را ری‌استارت کن."
            )
        }

        check(snapshot.backupChecked)
        if (snapshot.backupChecked) {
            val newest = snapshot.newestBackupEpochSeconds
            val serverNow = snapshot.serverEpochSeconds ?: nowEpochSeconds
            when {
                newest == null -> issues += HealthIssue(
                    "backup-missing", HealthSeverity.WARNING,
                    "بکاپی روی سرور پیدا نشد",
                    "در پوشهٔ بکاپ MRM آرشیو mrm-backup پیدا نشد.",
                    "از بخش بکاپ و ریستور یک بکاپ بساز، دانلودش کن و بکاپ خودکار را روشن کن."
                )
                serverNow - newest > s.backupMaxAgeDays.toLong() * DAY -> issues += HealthIssue(
                    "backup-old", HealthSeverity.WARNING,
                    "بکاپ قدیمی است",
                    "آخرین بکاپ ${PersianFormat.digits(((serverNow - newest) / DAY).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())} روز پیش گرفته شده و سقف تو ${PersianFormat.digits(s.backupMaxAgeDays)} روز است.",
                    "بکاپ تازه بگیر و بکاپ خودکار روزانه را از بخش بکاپ و ریستور روشن کن."
                )
            }
        }

        check(snapshot.timeSyncActive != null)
        if (snapshot.timeSyncActive == false) {
            issues += HealthIssue(
                "time-sync", HealthSeverity.WARNING,
                "ساعت سرور همگام نیست",
                "ساعت غلط گواهی SSL و توکن‌ها را خراب می‌کند.",
                "از بخش آپدیت و اپتیمایز همگام‌سازی ساعت را اجرا کن."
            )
        }

        val swapTotalKb = snapshot.swapTotalKb?.takeIf { it >= 0 }
        check(swapTotalKb != null)
        if ((stats.ramPercent?.coerceIn(0, 100) ?: 0) >= s.ramWarnPercent &&
            swapTotalKb == 0L
        ) {
            issues += HealthIssue(
                "no-swap", HealthSeverity.INFO,
                "سرور Swap ندارد",
                "زیر فشار رم، پنل یا تانل ممکن است کشته شود.",
                "از بخش آپدیت و اپتیمایز Swap دو گیگی بساز."
            )
        }

        val sorted = issues.sortedWith(
            compareBy<HealthIssue> { it.severity.ordinal }.thenBy { it.id }
        )
        // Explicit Int fold: sumOf's numeric overloads are ambiguous here
        // because the lambda has no expected result type.
        val deduction: Int = sorted.fold(0) { totalDeduction, issue ->
            totalDeduction + when (issue.severity) {
                HealthSeverity.CRITICAL -> 25
                HealthSeverity.WARNING -> 10
                HealthSeverity.INFO -> 3
            }
        }
        return HealthReport(
            score = (100 - deduction).coerceIn(0, 100),
            coveragePercent = if (total == 0) 0 else (known * 100.0 / total).roundToInt(),
            issues = sorted,
            checkedAtEpochSeconds = nowEpochSeconds
        )
    }

    /** The one updates issue, shared by diagnosis and reconciliation. */
    fun updatesIssue(updates: Int, settings: HealthSettings): HealthIssue? {
        val safeUpdates = updates.coerceIn(0, UpdateCountCodec.MAX_COUNT)
        val warnAt = settings.sanitized().updatesWarnCount
        return when {
            safeUpdates >= warnAt -> HealthIssue(
                "updates", HealthSeverity.WARNING,
                "${PersianFormat.digits(safeUpdates)} بسته در فهرست آپدیت است",
                "بعضی ممکن است الان نصب شوند و بعضی مرحله‌ای یا نگه‌داشته‌شده باشند.",
                "در بخش آپدیت و اپتیمایز فهرست جدا شده را ببین؛ فقط بسته‌های قابل نصب با آپگرید معمولی نصب می‌شوند."
            )
            safeUpdates > 0 -> HealthIssue(
                "updates", HealthSeverity.INFO,
                "${PersianFormat.digits(safeUpdates)} بسته در فهرست آپدیت است",
                "تعدادشان کم است؛ بعضی ممکن است مرحله‌ای یا نگه‌داشته‌شده باشند.",
                "در فرصت مناسب فهرست جدا شده را در بخش آپدیت و اپتیمایز ببین."
            )
            else -> null
        }
    }

    /**
     * Reconcile a stored health report with the shared update count.
     * Home, maintenance, manual health and the background worker all
     * write that one count; without this, an older health report could
     * keep showing a different number from the home update card.
     * An unreachable report stays untouched: its score is about the
     * failed connection, not a stale package count.
     */
    fun withUpdateCount(
        report: HealthReport,
        updates: Int,
        settings: HealthSettings
    ): HealthReport {
        if (report.issues.any { it.id == "unreachable" }) return report
        val reconciled = (report.issues.filterNot { it.id == "updates" } +
            listOfNotNull(updatesIssue(updates, settings)))
            .sortedWith(compareBy<HealthIssue> { it.severity.ordinal }.thenBy { it.id })
        val deduction: Int = reconciled.fold(0) { total, issue ->
            total + when (issue.severity) {
                HealthSeverity.CRITICAL -> 25
                HealthSeverity.WARNING -> 10
                HealthSeverity.INFO -> 3
            }
        }
        return report.copy(
            score = (100 - deduction).coerceIn(0, 100),
            issues = reconciled
        )
    }

    /** Issues that are new or worsened versus the previous fingerprints. */
    fun newIssues(previousFingerprints: Set<String>, report: HealthReport): List<HealthIssue> =
        report.issues.filter {
            it.severity != HealthSeverity.INFO && it.fingerprint !in previousFingerprints
        }

    fun recovered(previousFingerprints: Set<String>, report: HealthReport): Boolean =
        previousFingerprints.isNotEmpty() &&
            report.issues.none { it.severity != HealthSeverity.INFO }
}

data class HealthHistoryRecord(
    val epochSeconds: Long,
    val score: Int,
    val issueCount: Int,
    val cpuPercent: Int?,
    val ramPercent: Int?,
    val diskPercent: Int?,
    val worstSeverity: String
)

object HealthHistoryCodec {
    const val MAX_RECORDS = 200

    fun append(existing: List<HealthHistoryRecord>, record: HealthHistoryRecord): List<HealthHistoryRecord> =
        (existing + record).sortedBy { it.epochSeconds }.takeLast(MAX_RECORDS)

    fun encode(records: List<HealthHistoryRecord>): String =
        records.joinToString("\n") { r ->
            listOf(
                r.epochSeconds.toString(), r.score.toString(), r.issueCount.toString(),
                r.cpuPercent?.toString().orEmpty(), r.ramPercent?.toString().orEmpty(),
                r.diskPercent?.toString().orEmpty(), r.worstSeverity
            ).joinToString("|") { URLEncoder.encode(it, "UTF-8") }
        }

    fun decode(text: String?): List<HealthHistoryRecord> =
        text?.lineSequence()?.filter { it.isNotBlank() }
            // Bound the work and the result: a corrupt/huge stored
            // history can never balloon memory or the chart.
            ?.toList()?.takeLast(MAX_RECORDS * 4)
            ?.mapNotNull { line ->
                runCatching {
                    val f = line.split("|").map { URLDecoder.decode(it, "UTF-8") }
                    require(f.size == 7)
                    HealthHistoryRecord(
                        epochSeconds = f[0].toLong().coerceAtLeast(0),
                        score = f[1].toInt().coerceIn(0, 100),
                        issueCount = f[2].toInt().coerceIn(0, 10_000),
                        cpuPercent = f[3].toIntOrNull()?.coerceIn(0, 100),
                        ramPercent = f[4].toIntOrNull()?.coerceIn(0, 100),
                        diskPercent = f[5].toIntOrNull()?.coerceIn(0, 100),
                        worstSeverity = f[6].takeIf {
                            it in setOf("CRITICAL", "WARNING", "INFO", "OK")
                        } ?: "OK"
                    )
                }.getOrNull()
            }
            ?.sortedBy { it.epochSeconds }
            ?.takeLast(MAX_RECORDS)
            ?: emptyList()

    fun recordOf(report: HealthReport, snapshot: HealthSnapshot?): HealthHistoryRecord =
        HealthHistoryRecord(
            epochSeconds = report.checkedAtEpochSeconds,
            score = report.score.coerceIn(0, 100),
            issueCount = report.issues.size,
            cpuPercent = snapshot?.stats?.cpuPercent?.coerceIn(0, 100),
            ramPercent = snapshot?.stats?.ramPercent?.coerceIn(0, 100),
            diskPercent = snapshot?.stats?.diskPercent?.coerceIn(0, 100),
            worstSeverity = report.worst?.name ?: "OK"
        )
}

/** Latest report summary persisted per server for the detail screen. */
object HealthLatestCodec {
    fun encode(report: HealthReport): String =
        (listOf(
            "v2", report.checkedAtEpochSeconds.toString(), report.score.toString(),
            report.coveragePercent.toString()
        ) + report.issues.flatMap {
            listOf(it.id, it.severity.name, it.title, it.detail, it.recommendation, it.subject)
        }).joinToString("|") { URLEncoder.encode(it, "UTF-8") }

    fun decode(text: String?): HealthReport? {
        if (text.isNullOrBlank()) return null
        // URLDecoder throws on a malformed % escape; a corrupt stored
        // value must decode to null, never crash the detail screen.
        val f = runCatching {
            text.split("|").map { URLDecoder.decode(it, "UTF-8") }
        }.getOrNull() ?: return null
        return runCatching {
            if (f.firstOrNull() == "v2") {
                require(f.size >= 4 && (f.size - 4) % 6 == 0)
                HealthReport(
                    score = f[2].toInt().coerceIn(0, 100),
                    coveragePercent = f[3].toInt().coerceIn(0, 100),
                    issues = (4 until f.size step 6).map { i ->
                        HealthIssue(
                            f[i], HealthSeverity.valueOf(f[i + 1]),
                            f[i + 2], f[i + 3], f[i + 4], f[i + 5]
                        )
                    },
                    checkedAtEpochSeconds = f[1].toLong().coerceAtLeast(0)
                )
            } else {
                // v1 records (no subject) still decode.
                require(f.size >= 3 && (f.size - 3) % 5 == 0)
                HealthReport(
                    score = f[1].toInt().coerceIn(0, 100),
                    coveragePercent = f[2].toInt().coerceIn(0, 100),
                    issues = (3 until f.size step 5).map { i ->
                        HealthIssue(
                            f[i], HealthSeverity.valueOf(f[i + 1]),
                            f[i + 2], f[i + 3], f[i + 4]
                        )
                    },
                    checkedAtEpochSeconds = f[0].toLong().coerceAtLeast(0)
                )
            }
        }.getOrNull()
    }
}

object HealthKeys {
    const val SETTINGS = "health_settings_v1"
    fun history(serverId: String) = "health_history_$serverId"
    fun latest(serverId: String) = "health_latest_$serverId"
    fun alerts(serverId: String) = "health_alerts_$serverId"
}

/**
 * The single pending-update count for a server. Every probe that
 * learns the count (home, maintenance page, manual health check and
 * the background worker) writes here, and every surface that shows
 * it reads here, so the app can never show two different numbers.
 */
data class UpdateCountSnapshot(
    val count: Int,
    val checkedAtEpochSeconds: Long
)

object UpdateCountKeys {
    fun vaultId(serverId: String) = "updates_count_$serverId"
}

object UpdateCountCodec {
    const val MAX_COUNT = 100_000

    fun encode(snapshot: UpdateCountSnapshot): String =
        "${snapshot.count.coerceIn(0, MAX_COUNT)}|${snapshot.checkedAtEpochSeconds.coerceAtLeast(0)}"

    /**
     * Writers timestamp a count by when its probe STARTED. A slow
     * background check that began before an upgrade therefore cannot
     * resurrect the pre-upgrade count by finishing after the fresh
     * post-upgrade probe.
     */
    fun newer(
        existing: UpdateCountSnapshot?,
        candidate: UpdateCountSnapshot
    ): UpdateCountSnapshot =
        if (existing == null ||
            candidate.checkedAtEpochSeconds >= existing.checkedAtEpochSeconds
        ) candidate else existing

    fun decode(text: String?): UpdateCountSnapshot? {
        val fields = text?.split("|") ?: return null
        if (fields.size != 2) return null
        val count = fields[0].toIntOrNull()?.takeIf { it in 0..MAX_COUNT } ?: return null
        val checkedAt = fields[1].toLongOrNull()?.takeIf { it >= 0 } ?: return null
        return UpdateCountSnapshot(count, checkedAt)
    }
}
