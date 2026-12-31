package com.mrm.server.operation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Phase-2 (CR-01) durable operation state.
 *
 * Pure Kotlin on purpose: no Android, no Compose, no coroutines beyond a
 * StateFlow, so the whole state machine is unit-testable. The Android glue
 * (goroutine scope, foreground service, notification) lives in
 * [OperationCenter] / [OperationService]; the composition-facing bridge
 * lives in [ProcessStateRegistry].
 *
 * Why not a ViewModel: a ViewModel survives configuration changes but dies
 * with its Activity's ViewModelStore, so closing the window (or a process
 * that finishes the task) still drops the operation. The owner here is
 * process-scoped and additionally backed by a foreground service, which is
 * the only combination that keeps a ten-minute, irreversible remote task
 * observable. A ViewModel can wrap this later without changing this API.
 */

/** Terminal phases are explicit so a cancelled or unknown operation can never be shown as a success. */
enum class OperationPhase {
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    UNKNOWN;

    val isTerminal: Boolean get() = this != RUNNING
}

/**
 * One operation as the UI needs it. [payload] carries the owning screen's
 * domain result object (for example a MaintenanceOperationResult) so the
 * screen can re-render the real result after an Activity rebuild instead of
 * inventing a summary.
 */
data class OperationSnapshot(
    val id: String,
    /** Coarse operation class (for example "maint-run") used for single-flight rules. */
    val family: String,
    val title: String,
    val serverId: String?,
    val phase: OperationPhase,
    val detail: String? = null,
    val log: String = "",
    /** 0f..1f, or null when the real percentage is unknown (never invented). */
    val progress: Float? = null,
    val payload: Any? = null,
    val error: String? = null,
    val cancellable: Boolean = true,
    val startedAtMillis: Long = 0L,
    val finishedAtMillis: Long? = null,
    /** Phase 2.2 (R9): see [OperationImpact]; supplied at the launch site. */
    val impact: OperationImpact = OperationImpact.READ_ONLY,
    /**
     * Phase 2.2 (R9): set when a fresh, trustworthy check read the server after
     * this operation ended UNKNOWN. The phase stays UNKNOWN on purpose — the
     * *outcome* is still unknown — but the family/server lock is released,
     * because the release is backed by evidence instead of a timer.
     */
    val reviewedAtMillis: Long? = null
) {
    val isRunning: Boolean get() = phase == OperationPhase.RUNNING

    fun elapsedSeconds(nowMillis: Long): Long {
        val end = finishedAtMillis ?: nowMillis
        return ((end - startedAtMillis) / 1_000L).coerceAtLeast(0L)
    }

    /**
     * Phase 2.1 (R9): does this record still have to keep an exclusive family
     * locked?
     *
     * Running obviously does. So does UNKNOWN: the remote task may still be
     * mutating the server while the app lost the link, and letting another
     * irreversible operation start on top of it is the exact hazard CR-01/H-12
     * were about. The UNKNOWN window is bounded by [unknownTtlMillis] so a
     * forgotten operation can never lock a family forever; a fresh, successful
     * check resolves it earlier via [OperationRegistry.resolveUnknown].
     *
     * This answers only "does *this record* still lock its family"; callers must
     * also match the server, because a lock describes one server's state.
     */
    fun keepsFamilyLocked(nowMillis: Long, unknownTtlMillis: Long): Boolean {
        if (isRunning) return true
        if (phase != OperationPhase.UNKNOWN) return false
        if (reviewedAtMillis != null) return false
        val finished = finishedAtMillis ?: return true
        return nowMillis - finished < unknownTtlMillis
    }

    /**
     * Phase 2.2 (R9): does this record block a *destructive or irreversible*
     * operation of a **different** family on the same server?
     *
     * Yes when it is sensitive and either still running (the remote command may
     * be mutating the server right now) or ended UNKNOWN and has not been
     * re-checked yet. Read-only and reversible records never block another
     * server operation, and a reviewed record stops blocking while still
     * reporting its real phase.
     *
     * The TTL only bounds how long a forgotten UNKNOWN can block: it is **not**
     * evidence that the previous command finished, which is why the phase stays
     * UNKNOWN and only an explicit fresh check marks it reviewed.
     */
    fun keepsServerLocked(nowMillis: Long, unknownTtlMillis: Long): Boolean {
        if (!impact.isSensitive) return false
        if (reviewedAtMillis != null) return false
        if (isRunning) return true
        if (phase != OperationPhase.UNKNOWN) return false
        val finished = finishedAtMillis ?: return true
        return nowMillis - finished < unknownTtlMillis
    }
}

/** Result of asking the registry/center to start something. */
sealed interface OperationStart {
    data object Started : OperationStart
    data class AlreadyRunning(val snapshot: OperationSnapshot) : OperationStart

    /**
     * Another operation of the same exclusive family is still running.
     * Irreversible families (update, restore, install, transfer) use this so
     * a second, unintended run can never be launched.
     */
    data class FamilyBusy(val snapshot: OperationSnapshot) : OperationStart
}

/**
 * Thread-safe registry of operation snapshots.
 *
 * Mutation is serialised on one lock; readers get an immutable map through
 * [snapshots]. Terminal snapshots are kept so a rebuilt screen can show the
 * last result, and are evicted by [clearTerminal] / [forget].
 */
class OperationRegistry(
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val maxTerminalKept: Int = 40,
    /** How long an UNKNOWN operation keeps its exclusive family locked. */
    private val unknownTtlMillis: Long = DEFAULT_UNKNOWN_TTL_MILLIS
) {
    private val lock = Any()
    private val _snapshots = MutableStateFlow<Map<String, OperationSnapshot>>(emptyMap())
    val snapshots: StateFlow<Map<String, OperationSnapshot>> = _snapshots.asStateFlow()

    fun snapshot(id: String): OperationSnapshot? = _snapshots.value[id]

    fun activeOfFamily(family: String): OperationSnapshot? =
        _snapshots.value.values.firstOrNull { it.family == family && it.isRunning }

    fun isRunning(id: String): Boolean = snapshot(id)?.isRunning == true

    fun anyRunning(): Boolean = _snapshots.value.values.any { it.isRunning }

    fun runningCount(): Int = _snapshots.value.values.count { it.isRunning }

    /**
     * Reserves [id] unless it (or, for exclusive families, any sibling) is
     * still running. Must be called before the work is launched so two taps,
     * or a tap that races the Activity rebuild, can never double-start an
     * irreversible task.
     */
    fun begin(
        id: String,
        family: String,
        title: String,
        serverId: String?,
        cancellable: Boolean,
        exclusive: Boolean,
        impact: OperationImpact = OperationImpact.REVERSIBLE
    ): OperationStart = synchronized(lock) {
        val existing = _snapshots.value[id]
        if (existing != null && existing.isRunning) return@synchronized OperationStart.AlreadyRunning(existing)
        if (exclusive) {
            // R9: a sibling that ended UNKNOWN keeps the family locked until a
            // fresh check resolves it (or the bounded window expires).
            val now = clock()
            // Phase B/H6: the lock is scoped to the same server. A lock exists
            // because *that server's* state is unknown; an unresolved upgrade on
            // server A says nothing about server B, so the same family must stay
            // startable there. Before this, the family alone matched and one
            // server's UNKNOWN blocked the same action on every server, which
            // contradicts the refusal message shown to the user.
            val busy = _snapshots.value.values.firstOrNull {
                it.family == family && it.serverId == serverId &&
                    it.keepsFamilyLocked(now, unknownTtlMillis)
            }
            if (busy != null) return@synchronized OperationStart.FamilyBusy(busy)
        }
        if (impact.requiresCleanServer && serverId != null) {
            // Phase 2.2.1 (R9): any *mutating* operation needs a server that is
            // free of sensitive work — nothing running, nothing unresolved — so
            // a destructive delete can never land on top of an upgrade that may
            // still be executing. Read-only work is exempt and therefore always
            // usable as the recovery path (probe/log/health).
            val now = clock()
            val serverBlocker = _snapshots.value.values.firstOrNull {
                it.id != id && it.serverId == serverId &&
                    it.keepsServerLocked(now, unknownTtlMillis)
            }
            if (serverBlocker != null) {
                return@synchronized OperationStart.FamilyBusy(serverBlocker)
            }
        }
        val snapshot = OperationSnapshot(
            id = id,
            family = family,
            title = title,
            serverId = serverId,
            phase = OperationPhase.RUNNING,
            cancellable = cancellable,
            startedAtMillis = clock(),
            impact = impact
        )
        _snapshots.value = _snapshots.value + (id to snapshot)
        trimTerminal()
        OperationStart.Started
    }

    /** Applies a partial update to a running operation; ignored once terminal. */
    fun update(
        id: String,
        detail: String? = null,
        log: String? = null,
        progress: Float? = null,
        payload: Any? = null
    ) {
        synchronized(lock) {
            val current = _snapshots.value[id] ?: return
            if (!current.isRunning) return
            _snapshots.value = _snapshots.value + (id to current.copy(
                detail = detail ?: current.detail,
                log = log ?: current.log,
                progress = progress ?: current.progress,
                payload = payload ?: current.payload
            ))
        }
    }

    /**
     * Moves an operation to a terminal phase. Only a running operation can
     * finish, so a late "success" callback can never overwrite a recorded
     * cancellation or failure.
     */
    fun finish(
        id: String,
        phase: OperationPhase,
        detail: String? = null,
        error: String? = null,
        payload: Any? = null
    ): OperationSnapshot? = synchronized(lock) {
        val current = _snapshots.value[id] ?: return@synchronized null
        if (!current.isRunning) return@synchronized current
        val terminal = current.copy(
            phase = if (phase == OperationPhase.RUNNING) OperationPhase.UNKNOWN else phase,
            detail = detail ?: current.detail,
            error = error ?: current.error,
            payload = payload ?: current.payload,
            finishedAtMillis = clock()
        )
        _snapshots.value = _snapshots.value + (id to terminal)
        trimTerminal()
        terminal
    }

    /** Terminal snapshots that already told the user everything, oldest first. */
    fun clearTerminal(family: String? = null) {
        synchronized(lock) {
            _snapshots.value = _snapshots.value.filterValues { snapshot ->
                snapshot.isRunning || (family != null && snapshot.family != family)
            }
        }
    }

    fun forget(id: String) {
        synchronized(lock) {
            val current = _snapshots.value[id] ?: return
            if (current.isRunning) return
            _snapshots.value = _snapshots.value - id
        }
    }

    /**
     * Phase 2.1 (R9): releases the UNKNOWN lock of a family once the app has a
     * trustworthy fresh state again (a successful re-check). Clearing is
     * explicit so the lock is never released by a guess.
     */
    fun resolveUnknown(family: String, serverId: String?): Int = synchronized(lock) {
        reviewUnknown { it.family == family && it.serverId == serverId }
    }

    /**
     * Phase 2.2 (R9): releases the server-wide UNKNOWN lock after a fresh,
     * trustworthy read of this server. Every family is reviewed, because the
     * check observed the server itself, not one operation's log.
     */
    fun resolveUnknownForServer(serverId: String?): Int = synchronized(lock) {
        if (serverId == null) return@synchronized 0
        reviewUnknown { it.serverId == serverId }
    }

    /**
     * Marks matching UNKNOWN records as reviewed. The record is **kept** — the
     * outcome really is unknown, and hiding it would pretend the command was
     * accounted for — but it stops holding the family/server lock.
     */
    private fun reviewUnknown(predicate: (OperationSnapshot) -> Boolean): Int {
        val now = clock()
        val pending = _snapshots.value.values
            .filter { it.phase == OperationPhase.UNKNOWN && it.reviewedAtMillis == null }
            .filter(predicate)
        if (pending.isEmpty()) return 0
        var reviewed = _snapshots.value
        pending.forEach { snapshot ->
            reviewed = reviewed + (snapshot.id to snapshot.copy(reviewedAtMillis = now))
        }
        _snapshots.value = reviewed
        return pending.size
    }

    /** Drops finished operations of one server, used when the server is deleted. */
    fun forgetServer(serverId: String) {
        synchronized(lock) {
            _snapshots.value = _snapshots.value.filterValues { snapshot ->
                snapshot.isRunning || snapshot.serverId != serverId
            }
        }
    }

    companion object {
        /**
         * Bounded so a user who never checks again is not locked out forever;
         * thirty minutes is longer than any maintenance task this app launches.
         */
        const val DEFAULT_UNKNOWN_TTL_MILLIS: Long = 30 * 60 * 1_000L
    }

    private fun trimTerminal() {
        // UNKNOWN is terminal by phase but is deliberately NOT trimmed: it is
        // the only record that a detached remote task may still be mutating the
        // server, so releasing it through eviction would silently unlock a
        // server the user was never shown evidence about. It is bounded by
        // unknownTtlMillis + review instead.
        val terminal = _snapshots.value.values.filter {
            it.phase.isTerminal && it.phase != OperationPhase.UNKNOWN
        }
        if (terminal.size <= maxTerminalKept) return
        val drop = terminal
            .sortedBy { it.finishedAtMillis ?: 0L }
            .take(terminal.size - maxTerminalKept)
            .map { it.id }
            .toSet()
        _snapshots.value = _snapshots.value.filterKeys { it !in drop }
    }
}
