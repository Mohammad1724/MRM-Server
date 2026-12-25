package com.mrm.server.health

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import androidx.work.WorkerParameters
import com.mrm.server.MainActivity
import com.mrm.server.model.HealthDiagnosis
import com.mrm.server.model.HealthHistoryCodec
import com.mrm.server.model.HealthKeys
import com.mrm.server.model.HealthLatestCodec
import com.mrm.server.model.HealthProbe
import com.mrm.server.model.HealthReport
import com.mrm.server.model.HealthSettings
import com.mrm.server.model.HealthSettingsCodec
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServerProfileCodec
import com.mrm.server.model.ServerStatus
import com.mrm.server.model.UpdateCountCodec
import com.mrm.server.model.UpdateCountKeys
import com.mrm.server.model.UpdateCountSnapshot
import com.mrm.server.security.CredentialVault
import com.mrm.server.security.VaultRead
import com.mrm.server.model.HostKeys
import com.mrm.server.model.simpleConnectionError
import com.mrm.server.ssh.HostKeyPins
import com.mrm.server.ssh.JschSshClient
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Background health checks. Android honesty: WorkManager periodic work
 * has a 15-minute floor and the OS (Doze, Samsung battery management)
 * may delay it well beyond the chosen interval; there is no server-side
 * agent, so a powered-off or offline phone checks nothing. Alerts are
 * deduplicated by issue fingerprint: the same problem notifies once,
 * a worsened one notifies again, and recovery notifies once if enabled.
 */
object HealthScheduler {
    private const val PERIODIC_NAME = "mrm-health-periodic"
    private const val ONETIME_NAME = "mrm-health-onetime"

    fun apply(context: Context, settings: HealthSettings) {
        val manager = WorkManager.getInstance(context.applicationContext)
        if (!settings.enabled) {
            manager.cancelUniqueWork(PERIODIC_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<HealthCheckWorker>(
            settings.sanitized().intervalMinutes.toLong(), TimeUnit.MINUTES
        ).setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        ).build()
        manager.enqueueUniquePeriodicWork(
            PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
        )
    }

    fun checkNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<HealthCheckWorker>()
            // Manual runs must work even when periodic checks are off;
            // the worker uses this flag to tell the two apart.
            .setInputData(workDataOf("manual" to true))
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            ).build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(ONETIME_NAME, androidx.work.ExistingWorkPolicy.REPLACE, request)
    }
}

class HealthCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val vault = CredentialVault(applicationContext)
        // Background checks enforce the same host-key pins as the UI;
        // a changed key reports unreachable with the full warning.
        HostKeyPins.register(
            // A corrupt pin fails closed: the sentinel never matches a
            // presented fingerprint, so the verdict is CHANGED and the
            // connection aborts instead of re-trusting on first use.
            provider = { serverId ->
                when (val read = vault.readState(HostKeys.vaultId(serverId))) {
                    is VaultRead.Ok -> read.value
                    VaultRead.Missing -> null
                    VaultRead.Corrupt -> "CORRUPT"
                }
            },
            learner = { serverId, fingerprint, _ ->
                vault.put(HostKeys.vaultId(serverId), fingerprint)
            }
        )
        val settings = HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
        // Periodic work enqueued before the user switched checks off
        // must not keep probing; an explicit manual run still may.
        if (!settings.enabled && !inputData.getBoolean("manual", false)) {
            return Result.success()
        }
        val servers = ServerProfileCodec.decode(vault.get(PROFILE_STORE_ID))
        if (servers.isEmpty()) return Result.success()
        val checked = servers.map { server -> server to checkServer(vault, settings, server) }
        // Merge into a freshly re-read list by id: servers edited or
        // deleted in the UI while checks ran keep their fresh state
        // (deletes stay deleted, new servers stay untouched), and only
        // the measured stats/status land on the fresh copy. If the
        // connection identity changed mid-check, the stats belong to
        // the old endpoint and are dropped.
        val fresh = ServerProfileCodec.decode(vault.get(PROFILE_STORE_ID))
        val merged = fresh.map { current ->
            val (original, updated) = checked.firstOrNull { it.first.id == current.id }
                ?: return@map current
            if (current.host != original.host || current.port != original.port ||
                current.username != original.username
            ) {
                current
            } else {
                current.copy(
                    status = updated.status,
                    cpuPercent = updated.cpuPercent ?: current.cpuPercent,
                    ramPercent = updated.ramPercent ?: current.ramPercent,
                    diskPercent = updated.diskPercent ?: current.diskPercent,
                    latencyMs = updated.latencyMs ?: current.latencyMs,
                    panel = updated.panel ?: current.panel,
                    panelChecked = current.panelChecked || updated.panelChecked,
                    osName = updated.osName ?: current.osName,
                    kernel = updated.kernel ?: current.kernel,
                    uptimeSeconds = updated.uptimeSeconds ?: current.uptimeSeconds,
                    cpuCores = updated.cpuCores ?: current.cpuCores,
                    loadAverage = updated.loadAverage ?: current.loadAverage,
                    ramUsedKb = updated.ramUsedKb ?: current.ramUsedKb,
                    ramTotalKb = updated.ramTotalKb ?: current.ramTotalKb,
                    diskUsedKb = updated.diskUsedKb ?: current.diskUsedKb,
                    diskTotalKb = updated.diskTotalKb ?: current.diskTotalKb,
                    lastCheckedLabel = updated.lastCheckedLabel
                )
            }
        }
        vault.put(PROFILE_STORE_ID, ServerProfileCodec.encode(merged))
        return Result.success()
    }

    private suspend fun checkServer(
        vault: CredentialVault,
        settings: HealthSettings,
        server: ServerProfile
    ): ServerProfile {
        val now = System.currentTimeMillis() / 1000
        val password = vault.get(server.id)
        val snapshotAndReport = if (password == null) {
            null to HealthDiagnosis.unreachable("رمز این سرور روی گوشی پیدا نشد", now)
        } else {
            val started = System.nanoTime()
            val result = JschSshClient().exec(server, password, HealthProbe.command)
            result.fold(
                { r ->
                    val latency = ((System.nanoTime() - started) / 1_000_000 - 700)
                        .coerceAtLeast(0).toInt()
                    val snapshot = HealthProbe.parse(r.stdout, latency)
                    snapshot to HealthDiagnosis.evaluate(snapshot, settings, now)
                },
                { e -> null to HealthDiagnosis.unreachable(simpleConnectionError(e), now) }
            )
        }
        val (snapshot, report) = snapshotAndReport
        // If the server was edited to another endpoint or deleted
        // while this check ran, its results belong to the old identity:
        // persist nothing and notify nothing.
        if (persist(vault, server, report, snapshot)) {
            notifyIfNeeded(vault, settings, server, report)
        }
        val cal = Calendar.getInstance()
        val label = PersianFormat.checkedAt(
            cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)
        )
        return if (snapshot != null) {
            server.withStats(snapshot.stats, label).copy(
                status = when {
                    report.issues.any { it.severity.name == "CRITICAL" } -> ServerStatus.WARNING
                    else -> ServerStatus.ONLINE
                }
            )
        } else {
            server.copy(status = ServerStatus.OFFLINE, lastCheckedLabel = label)
        }
    }

    private fun persist(
        vault: CredentialVault,
        server: ServerProfile,
        report: HealthReport,
        snapshot: com.mrm.server.model.HealthSnapshot?
    ): Boolean {
        val current = ServerProfileCodec.decode(vault.get(PROFILE_STORE_ID))
            .firstOrNull { it.id == server.id } ?: return false
        if (current.host != server.host || current.port != server.port ||
            current.username != server.username
        ) return false
        val history = HealthHistoryCodec.decode(vault.get(HealthKeys.history(server.id)))
        vault.put(
            HealthKeys.history(server.id),
            HealthHistoryCodec.encode(
                HealthHistoryCodec.append(
                    history, HealthHistoryCodec.recordOf(report, snapshot)
                )
            )
        )
        vault.put(HealthKeys.latest(server.id), HealthLatestCodec.encode(report))
        // Same shared count the home card and health page read.
        snapshot?.updatesAvailable?.let { updates ->
            val existing = UpdateCountCodec.decode(
                vault.get(UpdateCountKeys.vaultId(server.id))
            )
            val winner = UpdateCountCodec.newer(
                existing,
                UpdateCountSnapshot(updates, report.checkedAtEpochSeconds)
            )
            vault.put(
                UpdateCountKeys.vaultId(server.id),
                UpdateCountCodec.encode(winner)
            )
        }
        return true
    }

    private fun notifyIfNeeded(
        vault: CredentialVault,
        settings: HealthSettings,
        server: ServerProfile,
        report: HealthReport
    ) {
        val previous = vault.get(HealthKeys.alerts(server.id))
            ?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        val fresh = HealthDiagnosis.newIssues(previous, report)
        val recovered = settings.notifyRecovery &&
            HealthDiagnosis.recovered(previous, report)
        // Fingerprints are consumed only once the user has actually
        // been told. Without notification permission (or if posting
        // fails) they stay unrecorded, so the same problem still
        // alerts after permission is granted instead of vanishing.
        val delivered = when {
            fresh.isNotEmpty() -> {
                val title = "هشدار سلامت ${server.name} — امتیاز ${PersianFormat.digits(report.score)}"
                val body = fresh.joinToString("\n") { "• ${it.title}: ${it.detail}" }
                notify(server.id, title, body)
            }
            recovered -> notify(
                server.id,
                "سرور ${server.name} سالم شد",
                "مشکل‌های قبلی رفع شده‌اند؛ امتیاز سلامت ${PersianFormat.digits(report.score)} از ۱۰۰ است."
            )
            else -> true
        }
        if (delivered) {
            vault.put(
                HealthKeys.alerts(server.id),
                report.issues.filter { it.severity.name != "INFO" }
                    .joinToString(",") { it.fingerprint }
            )
        }
    }

    /** Returns true only when the notification was actually posted. */
    private fun notify(serverId: String, title: String, body: String): Boolean {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID, "هشدارهای سلامت سرور", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "مشکل‌های سرور، پنل و تانل" }
        )
        val intent = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title)
            .setContentText(body.lineSequence().firstOrNull().orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        // Tag = server id, fixed numeric id: per-server notifications
        // can never collide or replace each other, and a newer alert
        // for the same server replaces its own previous one.
        return runCatching {
            NotificationManagerCompat.from(context)
                .notify(serverId, NOTIFICATION_ID, notification)
        }.isSuccess
    }

    companion object {
        private const val CHANNEL_ID = "mrm_health_alerts"
        private const val NOTIFICATION_ID = 1001
        private const val PROFILE_STORE_ID = "server_profiles_v1"
    }
}
