package com.mrm.server.operation

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-scoped owner of every long-running server operation (CR-01).
 *
 * Before phase 2 the work ran in `rememberCoroutineScope()`, so rebuilding the
 * Activity (rotation, window resize, split screen) cancelled it and threw away
 * the progress, the live log and the result even though the remote task kept
 * running. Ownership now lives here:
 *
 *  - the coroutine runs on a process-scoped [scope], not on a composition;
 *  - the observable state lives in [OperationRegistry] as a StateFlow that any
 *    Activity instance can re-subscribe to after a rebuild;
 *  - single-flight rules ([OperationStart]) stop a second, unintended run of an
 *    irreversible task (update, restore, install, transfer);
 *  - a foreground service ([OperationService]) keeps the process alive and
 *    shows progress outside the app, so the operation also survives the user
 *    leaving the screen.
 *
 * Cancelled and failed operations get an explicit terminal phase; nothing can
 * be reported as a success after a cancellation.
 */
object OperationCenter {

    val registry = OperationRegistry()
    val snapshots: StateFlow<Map<String, OperationSnapshot>> get() = registry.snapshots

    /**
     * A process-wide scope: it outlives every Activity instance by design.
     * Blocks are expected to move their own IO onto Dispatchers.IO (the SSH
     * client already does this).
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private class Active(val job: Job, val session: OperationSession)

    private val active = ConcurrentHashMap<String, Active>()
    private val foregroundIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile private var notifier: OperationNotifier = OperationNotifier.None

    @Volatile private var lastPushed: String? = null

    /**
     * Wires the foreground-service notifier. Idempotent: every Activity
     * creation calls it, but replacing the notifier would drop its
     * "service already started" flag and could send a background
     * startForegroundService() on a later update.
     */
    fun install(context: Context) {
        if (notifier is ForegroundOperationNotifier) return
        notifier = ForegroundOperationNotifier(context.applicationContext)
    }

    /** Testing seam: lets a unit test observe notifications without Android. */
    fun attachNotifier(replacement: OperationNotifier) {
        notifier = replacement
        lastPushed = null
    }

    fun snapshot(id: String): OperationSnapshot? = registry.snapshot(id)

    fun isRunning(id: String): Boolean = registry.isRunning(id)

    fun familyBusy(family: String): Boolean = registry.activeOfFamily(family) != null

    /**
     * Starts [block] unless the same operation, or an exclusive sibling family,
     * is already running. Returns what happened so the caller can explain it
     * instead of silently doing nothing.
     */
    fun launch(
        id: String,
        family: String,
        title: String,
        serverId: String? = null,
        cancellable: Boolean = true,
        exclusive: Boolean = true,
        foreground: Boolean = true,
        onCancelled: (() -> Unit)? = null,
        impact: OperationImpact = OperationImpact.REVERSIBLE,
        block: suspend OperationSession.() -> Unit
    ): OperationStart {
        val start = registry.begin(
            id = id,
            family = family,
            title = title,
            serverId = serverId,
            cancellable = cancellable,
            exclusive = exclusive,
            impact = impact
        )
        if (start !is OperationStart.Started) return start

        if (foreground) foregroundIds += id
        val session = OperationSession(id, registry, background = !foreground)
        // R2: lazy start. The coroutine must not be able to reach its own
        // `finally` before `active[id]` exists, otherwise the removal is a
        // no-op and a dead entry stays behind (and cancel() targets a finished
        // job). Registering the slot first removes the race entirely.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                session.block()
                // D3: returning normally is *not* proof of success. A block that
                // did not record a terminal phase leaves the real outcome
                // unknown, and an unverified operation must never look green.
                // Every block records its outcome with succeed()/fail()/
                // markUnknown(); finish() is a no-op once a phase is recorded.
                // D2: a block that swallowed its own cancellation and returned
                // normally must still be recorded as CANCELLED, never UNKNOWN
                // and never SUCCEEDED.
                if (session.isCancelled) {
                    registry.finish(
                        id,
                        OperationPhase.CANCELLED,
                        detail = "عملیات لغو شد؛ نتیجهٔ واقعی روی سرور نامعلوم است و باید دوباره بررسی شود."
                    )
                } else {
                    registry.finish(
                        id,
                        OperationPhase.UNKNOWN,
                        detail = "نتیجهٔ این عملیات ثبت نشد؛ وضعیت واقعی نامعلوم است. با «بررسی دوباره» نتیجه را بگیر."
                    )
                }
            } catch (cancelled: CancellationException) {
                // Never convert a cancellation into a success, and never
                // swallow it: the scope must see the cancellation too.
                registry.finish(
                    id,
                    OperationPhase.CANCELLED,
                    detail = "عملیات لغو شد؛ نتیجهٔ واقعی روی سرور نامعلوم است و باید دوباره بررسی شود."
                )
                onCancelled?.let { callback -> runCatching { callback() } }
                throw cancelled
            } catch (failure: Throwable) {
                registry.finish(
                    id,
                    OperationPhase.FAILED,
                    error = failure.message ?: failure::class.simpleName
                )
            } finally {
                active.remove(id)
                foregroundIds -= id
                syncNotifier(force = true)
            }
        }
        active[id] = Active(job, session)
        syncNotifier(force = true)
        job.start()
        return OperationStart.Started
    }

    /**
     * Cooperative cancellation. The session flag is set *before* the job is
     * cancelled so blocking SFTP loops (which only poll a boolean) can stop and
     * still run their temp-file cleanup path.
     */
    fun cancel(id: String): Boolean {
        val running = active[id] ?: return false
        running.session.markCancelled()
        registry.update(id, detail = "در حال لغو عملیات…")
        running.job.cancel(CancellationException(USER_CANCELLED))
        return true
    }

    /** Cancels everything; used when the last server is deleted. */
    fun cancelServer(serverId: String) {
        registry.snapshots.value.values
            .filter { it.serverId == serverId && it.isRunning }
            .forEach { cancel(it.id) }
        registry.forgetServer(serverId)
    }

    /**
     * R9: releases the UNKNOWN lock of a family after a trustworthy fresh
     * check. Called from the probe path, never from a guess.
     */
    fun clearUnknown(family: String, serverId: String?): Int =
        registry.resolveUnknown(family, serverId)

    /**
     * Phase 2.2 (R9): a fresh, trustworthy read of the whole server (maintenance
     * probe, backup probe, health check) releases the **server-wide** UNKNOWN
     * lock, so a destructive operation can start again after the user re-checks
     * the previous one.
     */
    fun clearUnknownForServer(serverId: String?): Int =
        registry.resolveUnknownForServer(serverId)

    /** Drops a finished operation once its screen showed the result. */
    fun forget(id: String) = registry.forget(id)

    internal fun notifyProgress() = syncNotifier(force = false)

    /**
     * D1: the service could not enter the foreground (permission/type/background
     * restriction). Mark the notifier degraded so progress updates stop trying —
     * the operation itself never depends on the notification and keeps running.
     */
    internal fun onForegroundUnavailable() {
        runCatching { notifier.unavailable() }
    }

    /**
     * Android 15 (API 35) dataSync limit: the platform ends a dataSync
     * foreground service after the 24-hour quota is used up and expects
     * `stopSelf()` almost immediately.
     *
     * The remote work is **not** cancelled here (it may be irreversible and it
     * keeps running in this process), but the app can no longer claim the
     * foreground guarantee that made the operation observable. Recording
     * UNKNOWN is the honest state: no success is invented, and because every
     * block records its own outcome, a late `succeed()` cannot repaint it. The
     * server-wide lock plus the explicit re-check is the recovery path.
     */
    internal fun onForegroundTimeout() {
        val detail = "سیستم‌عامل سرویس پس‌زمینه را بست (محدودیت ۶ ساعت Android 15)؛ " +
            "نتیجهٔ واقعی نامعلوم است. با «بررسی دوباره» تعیین تکلیف کن."
        registry.snapshots.value.values
            .filter { it.isRunning && it.id in foregroundIds }
            .forEach { snapshot -> registry.finish(snapshot.id, OperationPhase.UNKNOWN, detail = detail) }
        // A timed-out dataSync service must not be started again for the same
        // operation: the quota is spent, so a retry would only throw.
        runCatching { notifier.unavailable() }
    }

    private fun syncNotifier(force: Boolean) {
        val running = registry.snapshots.value.values.filter { it.isRunning && it.id in foregroundIds }
        val primary = running.minByOrNull { it.startedAtMillis }
        val signature = buildString {
            append(primary?.id ?: "-")
            append('|').append(primary?.phase?.name ?: "-")
            append('|').append(primary?.title ?: "-")
            append('|').append(primary?.detail ?: "-")
            append('|').append(primary?.progress?.toString() ?: "-")
            append('|').append(running.size)
        }
        if (!force && signature == lastPushed) return
        lastPushed = signature
        runCatching { notifier.sync(primary, running.size) }
    }

    private const val USER_CANCELLED = "cancelled by user"
}

/**
 * Handle given to an operation block: it writes progress, the live log and the
 * screen payload into the durable registry, and can see a cooperative cancel
 * request even while it is blocked in a JSch callback.
 */
class OperationSession internal constructor(
    val id: String,
    private val registry: OperationRegistry,
    private val background: Boolean
) {
    @Volatile private var cancelled: Boolean = false

    /** True once the user (or the notification action) asked to stop. */
    val isCancelled: Boolean get() = cancelled

    internal fun markCancelled() {
        cancelled = true
    }

    /** Reports progress. [payload] carries the screen's own domain result. */
    fun update(
        detail: String? = null,
        log: String? = null,
        progress: Float? = null,
        payload: Any? = null
    ) {
        registry.update(id, detail = detail, log = log, progress = progress, payload = payload)
        if (!background) OperationCenter.notifyProgress()
    }

    /** Throws when a cancellation was requested, for suspend-aware loops. */
    fun ensureActive() {
        if (cancelled) throw CancellationException("Operation $id was cancelled")
    }

    /** The operation finished and its result was verified. */
    fun succeed(detail: String? = null) = finishAs(OperationPhase.SUCCEEDED, detail = detail)

    /** The operation ran and failed; [error] is the user-facing reason. */
    fun fail(error: String? = null, detail: String? = null) =
        finishAs(OperationPhase.FAILED, detail = detail, error = error)

    /** The real state could not be established (link lost, poll exhausted). */
    fun markUnknown(detail: String? = null) =
        finishAs(OperationPhase.UNKNOWN, detail = detail)

    /** Records a terminal outcome the block reached on its own (for example UNKNOWN). */
    fun finishAs(
        phase: OperationPhase,
        detail: String? = null,
        error: String? = null,
        payload: Any? = null
    ) {
        registry.finish(id, phase, detail = detail, error = error, payload = payload)
    }
}
