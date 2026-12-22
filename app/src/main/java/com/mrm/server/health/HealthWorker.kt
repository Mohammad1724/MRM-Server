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
import com.mrm.server.security.CredentialVault
import com.mrm.server.model.HostKeys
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
            provider = { serverId -> vault.get(HostKeys.vaultId(serverId)) },
            learner = { serverId, fingerprint, _ ->
                vault.put(HostKeys.vaultId(serverId), fingerprint)
            }
        )
        val settings = HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
        val servers = ServerProfileCodec.decode(vault.get(PROFILE_STORE_ID))
        if (servers.isEmpty()) return Result.success()
        val updated = servers.map { server -> checkServer(vault, settings, server) }
        vault.put(PROFILE_STORE_ID, ServerProfileCodec.encode(updated))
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
                { e -> null to HealthDiagnosis.unreachable(e.message, now) }
            )
        }
        val (snapshot, report) = snapshotAndReport
        persist(vault, server, report, snapshot)
        notifyIfNeeded(vault, settings, server, report)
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
    ) {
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
        vault.put(
            HealthKeys.alerts(server.id),
            report.issues.filter { it.severity.name != "INFO" }
                .joinToString(",") { it.fingerprint }
        )
        if (fresh.isNotEmpty()) {
            val title = "هشدار سلامت ${server.name} — امتیاز ${PersianFormat.digits(report.score)}"
            val body = fresh.joinToString("\n") { "• ${it.title}: ${it.detail}" }
            notify(server.id.hashCode(), title, body)
        } else if (recovered) {
            notify(
                server.id.hashCode(),
                "سرور ${server.name} سالم شد",
                "مشکل‌های قبلی رفع شده‌اند؛ امتیاز سلامت ${PersianFormat.digits(report.score)} از ۱۰۰ است."
            )
        }
    }

    private fun notify(id: Int, title: String, body: String) {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID, "هشدارهای سلامت سرور", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "مشکل‌های سرور، پنل و تانل" }
        )
        val intent = PendingIntent.getActivity(
            context, id,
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
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    companion object {
        private const val CHANNEL_ID = "mrm_health_alerts"
        private const val PROFILE_STORE_ID = "server_profiles_v1"
    }
}
