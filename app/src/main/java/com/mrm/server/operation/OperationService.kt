package com.mrm.server.operation

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mrm.server.MainActivity

/**
 * Keeper of the process for long-running server operations (H-12 groundwork).
 *
 * The work itself lives in [OperationCenter]; this service exists so Android
 * keeps the process alive while a ten-minute remote task is tracked and so the
 * user sees real progress outside the app, even after leaving the screen. It is
 * started only from a visible Activity (Android 12+ background-start rules),
 * updated through [ACTION_SYNC] and stopped as soon as nothing is running.
 *
 * Honest scope: a foreground service strongly reduces the chance of the process
 * being killed, but it does not survive process death or a reboot. Operations
 * that must outlive the process are a separate concern (WorkManager) and are
 * documented as remaining work, not claimed here.
 */
class OperationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                intent.getStringExtra(EXTRA_ID)?.let { id -> OperationCenter.cancel(id) }
                return START_NOT_STICKY
            }

            ACTION_STOP -> {
                finishService()
                return START_NOT_STICKY
            }

            else -> startOrUpdate(intent)
        }
        return START_NOT_STICKY
    }

    /**
     * `Service.onTimeout(int startId)` — **API 34 (Android 14)**, and it is the
     * timeout callback of `FOREGROUND_SERVICE_TYPE_SHORT_SERVICE` only.
     *
     * This service is declared as `dataSync`, never `shortService`, so the
     * platform does **not** deliver the `dataSync` quota timeout here. It is kept
     * deliberately (not as coverage for `dataSync`) because it is the only other
     * timeout entry point the platform can call on a foreground service, the
     * handler it routes to is the safe one, and deleting an OS callback is not a
     * decision worth taking quickly. The `dataSync` guarantee comes exclusively
     * from the two-argument overload below, and `tools/check.py` enforces that.
     */
    override fun onTimeout(startId: Int) {
        handleForegroundTimeout()
    }

    /**
     * `Service.onTimeout(int startId, int foregroundServiceType)` — **API 35
     * (Android 15)**: this is the callback that reports a `dataSync` timeout,
     * and `fgsType` tells which type ran out (here always
     * [ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC]).
     *
     * For apps targeting 35 (this app: `targetSdk = 35`) the platform ends a
     * `dataSync` foreground service once the app has used its six hours of
     * `dataSync` time inside a 24-hour window. After this callback returns the
     * app has only a short grace period (seconds, not minutes) to call
     * `stopSelf()`; otherwise the platform tears the process down with a timeout
     * exception. So the handler below does no I/O, no network and no blocking
     * work — only in-memory state — and then stops the service immediately.
     *
     * Stopping the foreground service does **not** stop the SSH command on the
     * server. This callback therefore never records SUCCEEDED and never claims
     * the remote task ended: the operation is marked UNKNOWN, keeps running in
     * this process while it can, and is re-checked by the user.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        handleForegroundTimeout()
    }

    /**
     * Safe shutdown shared by both timeout callbacks.
     *
     * Ordering matters: the state update first (pure in-memory map writes inside
     * [OperationCenter.onForegroundTimeout], no suspension, no SSH), then the
     * service stop. Both steps are bounded by CPU work and binder calls, so the
     * platform's grace period is respected no matter which callback fired. The
     * state update is wrapped in `runCatching` so an unexpected failure cannot
     * keep the service alive past its deadline.
     */
    private fun handleForegroundTimeout() {
        runCatching { OperationCenter.onForegroundTimeout() }
        finishService()
    }

    /**
     * A finished task must not leave a stale notification behind, so the
     * service stops itself; the UI task stays alive only while operations run.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!OperationCenter.registry.anyRunning()) finishService()
        // Otherwise keep running: the remote task is irreversible and the user
        // closed the window, not the operation.
    }

    private fun startOrUpdate(intent: Intent?) {
        val id = intent?.getStringExtra(EXTRA_ID)
        val running = OperationCenter.registry.runningCount()
        if (id == null || running == 0) {
            finishService()
            return
        }
        val snapshot = OperationCenter.snapshot(id)
        val notification = buildNotification(
            title = intent.getStringExtra(EXTRA_TITLE)
                ?: snapshot?.title
                ?: "عملیات سرور در حال اجراست",
            detail = intent.getStringExtra(EXTRA_DETAIL) ?: snapshot?.detail,
            progress = snapshot?.progress,
            cancellable = intent.getBooleanExtra(EXTRA_CANCELLABLE, false),
            operationId = id,
            running = running
        )
        val enteredForeground = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess
        if (!enteredForeground) {
            // D1 (phase 2.1): a service started through startForegroundService()
            // that never manages to call startForeground() is torn down by the
            // platform with RemoteServiceException. Surrender immediately
            // instead of staying in an inconsistent state, and tell the
            // notifier to stop retrying for this operation. The operation
            // itself is owned by OperationCenter and keeps running in-app.
            OperationCenter.onForegroundUnavailable()
            finishService()
        }
    }

    private fun finishService() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    private fun buildNotification(
        title: String,
        detail: String?,
        progress: Float?,
        cancellable: Boolean,
        operationId: String,
        running: Int
    ): android.app.Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "عملیات در حال اجرا",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "پیشرفت عملیات طولانی سرور"
                    setShowBadge(false)
                }
            )
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(detail ?: "روی سرور در حال انجام است…")
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail ?: title))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        val percent = progress?.let { (it.coerceIn(0f, 1f) * 100f).toInt() }
        if (percent != null) {
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        if (running > 1) {
            builder.setSubText("و ${running - 1} عملیات دیگر")
        }
        if (cancellable) {
            val cancel = PendingIntent.getService(
                this,
                1,
                Intent(this, OperationService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_ID, operationId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "لغو", cancel)
        }
        return builder.build()
    }

    companion object {
        const val ACTION_SYNC = "com.mrm.server.operation.SYNC"
        const val ACTION_STOP = "com.mrm.server.operation.STOP"
        const val ACTION_CANCEL = "com.mrm.server.operation.CANCEL"
        const val EXTRA_ID = "operation_id"
        const val EXTRA_TITLE = "operation_title"
        const val EXTRA_DETAIL = "operation_detail"
        const val EXTRA_CANCELLABLE = "operation_cancellable"
        private const val CHANNEL_ID = "mrm_operations"
        private const val NOTIFICATION_ID = 2001
    }
}

/** Bridge between the pure operation layer and Android notifications. */
interface OperationNotifier {
    fun sync(primary: OperationSnapshot?, running: Int)
    fun stop()

    /** The platform refused to put the service in the foreground (D1). */
    fun unavailable() = Unit

    object None : OperationNotifier {
        override fun sync(primary: OperationSnapshot?, running: Int) = Unit
        override fun stop() = Unit
    }
}

/**
 * Starts/updates/stops [OperationService]. Every call is best-effort: a device
 * that refuses a foreground service must degrade to an in-app-only progress
 * view, never lose the operation itself.
 */
class ForegroundOperationNotifier(private val context: Context) : OperationNotifier {

    @Volatile private var started: Boolean = false

    /** Operation whose foreground attempt is in flight, used to attribute a refusal. */
    @Volatile private var lastAttemptId: String? = null

    /** Operation whose foreground attempt was refused; never retried in a loop. */
    @Volatile private var refusedId: String? = null

    override fun sync(primary: OperationSnapshot?, running: Int) {
        if (primary == null || running == 0) {
            stop()
            return
        }
        // D1: a device that refuses the foreground service must not be retried
        // on every progress tick. One attempt per operation; a later operation
        // (different id) tries once again, so the app recovers by itself.
        if (primary.id == refusedId) return
        lastAttemptId = primary.id
        val intent = Intent(context, OperationService::class.java).apply {
            action = OperationService.ACTION_SYNC
            putExtra(OperationService.EXTRA_ID, primary.id)
            putExtra(OperationService.EXTRA_TITLE, primary.title)
            putExtra(OperationService.EXTRA_DETAIL, primary.detail ?: primary.title)
            putExtra(OperationService.EXTRA_CANCELLABLE, primary.cancellable)
        }
        val delivered = runCatching {
            if (started) {
                context.startService(intent)
            } else {
                ContextCompat.startForegroundService(context, intent)
            }
            true
        }.getOrDefault(false)
        if (delivered) {
            started = true
        } else {
            // Android 12+ rejects a foreground-service start from the background
            // with ForegroundServiceStartNotAllowedException when the app has no
            // exemption. The operation itself is unaffected: it runs in
            // OperationCenter and the screen still shows real progress, so the
            // fallback is "in-app only, no notification". The refusal is recorded
            // for this operation id, so a progress tick cannot start an infinite
            // retry loop; a later, different operation tries again once.
            refusedId = lastAttemptId
            started = false
        }
    }

    override fun unavailable() {
        refusedId = lastAttemptId
        started = false
    }

    override fun stop() {
        // If the service already surrendered after a refusal there is nothing
        // to stop; sending ACTION_STOP would restart it just to kill it (and is
        // not allowed from the background).
        val surrendered = refusedId != null
        started = false
        lastAttemptId = null
        refusedId = null
        if (surrendered) return
        runCatching {
            context.startService(
                Intent(context, OperationService::class.java).apply {
                    action = OperationService.ACTION_STOP
                }
            )
        }
    }
}
