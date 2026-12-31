package com.mrm.server.operation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * Small bounded, key-keyed registry.
 *
 * Pure Kotlin so the eviction and keying rules are unit-testable without
 * Android or Compose. Eviction is oldest-first; a hit refreshes recency.
 */
class KeyedRegistry<K, V>(private val maxEntries: Int = 512) {

    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val lock = Any()
    private val entries = LinkedHashMap<K, V>()

    val size: Int get() = synchronized(lock) { entries.size }

    fun getOrPut(key: K, create: () -> V): V {
        val existing = synchronized(lock) {
            val hit = entries.remove(key)
            if (hit != null) {
                entries[key] = hit
                hit
            } else {
                val created = create()
                entries[key] = created
                while (entries.size > maxEntries) {
                    val oldest = entries.keys.firstOrNull() ?: break
                    entries.remove(oldest)
                }
                created
            }
        }
        return existing
    }

    fun contains(key: K): Boolean = synchronized(lock) { entries.containsKey(key) }

    fun remove(key: K): Boolean = synchronized(lock) { entries.remove(key) != null }

    fun clearIf(predicate: (K) -> Boolean): Int = synchronized(lock) {
        val victims = entries.keys.filter(predicate)
        victims.forEach { key -> entries.remove(key) }
        victims.size
    }

    fun clear() = synchronized(lock) { entries.clear() }

    fun keys(): List<K> = synchronized(lock) { entries.keys.toList() }
}

/**
 * Screen view-state that must outlive an Activity rebuild (CR-01).
 *
 * A plain `remember { mutableStateOf(...) }` is destroyed with the composition,
 * which is why rotation used to wipe a running operation's log, progress and
 * result. These states are keyed by server/screen and kept for the process
 * lifetime, so the rebuilt composition reads the same [MutableState] instances
 * the still-running operation is writing to.
 *
 * Deliberately *not* a `rememberSaveable`: the values (byte counters, live logs,
 * in-memory domain results) have no meaningful on-disk form. Anything that truly
 * must survive process death belongs in the vault, not here.
 */
object ProcessStateRegistry {

    /**
     * Generous on purpose: evicting the slot of a *running* operation would
     * bring the lost-state bug back (the rebuild would create a fresh state
     * while the live coroutine keeps writing to the evicted one). One server
     * owns roughly sixty slots, so this only guards against unbounded growth.
     *
     * Declared before use: an object initializes properties in declaration
     * order, so a forward reference here does not compile.
     */
    private const val MAX_ENTRIES = 2_000

    private val states = KeyedRegistry<String, MutableState<Any?>>(maxEntries = MAX_ENTRIES)

    @Suppress("UNCHECKED_CAST")
    fun <T> state(key: String, initial: () -> T): MutableState<T> =
        states.getOrPut(key) { mutableStateOf<Any?>(initial()) } as MutableState<T>

    /** Drops every screen state of a server that was deleted. */
    fun clearForServer(serverId: String): Int = states.clearIf { key -> key.contains(":$serverId:") }

    /**
     * Drops every state whose key starts with [prefix]. Used when a wizard is
     * closed on purpose: the operation state must survive a rotation, but a
     * fresh visit must start clean (never with someone else's passwords).
     */
    fun clearPrefix(prefix: String): Int = states.clearIf { key -> key.startsWith(prefix) }

    fun clearAll() = states.clear()

    fun keys(): List<String> = states.keys()

}

/**
 * Process-scoped equivalent of `remember { mutableStateOf(...) }`.
 *
 * The key must identify the same logical slot across Activity rebuilds, so it
 * has to include the server id (and any other identity the old `remember(key)`
 * used). Values are shared with the still-running operation via [OperationHost].
 */
@Composable
fun <T> rememberProcessState(key: String, initial: () -> T): MutableState<T> =
    remember(key) { ProcessStateRegistry.state(key, initial) }

/**
 * The durable launch point for a screen's operations.
 *
 * Call sites keep their existing `scope.launch { ... }` shape (so `return@launch`
 * keeps working) but the coroutine now belongs to the process, not to the
 * composition:
 *
 * ```
 * val ops = rememberOperationHost("maint", server.id, OperationImpact.IRREVERSIBLE)
 * ops.launch("run:${task.id}", title) { ... }
 * ```
 *
 * [defaultImpact] is required on purpose (Phase 2.2, R9): every host states how
 * much its operations can change on the server, and a mixed host overrides the
 * value per launch instead of classifying the whole family by its worst member.
 */
class OperationHost internal constructor(
    private val family: String,
    private val serverId: String?,
    private val defaultImpact: OperationImpact
) {

    fun key(suffix: String): String = "$family:${serverId ?: "-"}:$suffix"

    fun snapshot(suffix: String): OperationSnapshot? = OperationCenter.snapshot(key(suffix))

    fun isRunning(suffix: String): Boolean = OperationCenter.isRunning(key(suffix))

    /**
     * Starts [block] on the process scope and returns what happened:
     * [OperationStart.Started], [OperationStart.AlreadyRunning] (same operation
     * still running, so a second tap cannot re-run it) or
     * [OperationStart.FamilyBusy] (an irreversible sibling is running).
     */
    fun launch(
        suffix: String,
        title: String,
        cancellable: Boolean = true,
        exclusive: Boolean = true,
        foreground: Boolean = true,
        onCancelled: (() -> Unit)? = null,
        impact: OperationImpact = defaultImpact,
        block: suspend OperationSession.() -> Unit
    ): OperationStart = OperationCenter.launch(
        id = key(suffix),
        family = family,
        title = title,
        serverId = serverId,
        cancellable = cancellable,
        exclusive = exclusive,
        foreground = foreground,
        onCancelled = onCancelled,
        impact = impact,
        block = block
    )

    fun cancel(suffix: String): Boolean = OperationCenter.cancel(key(suffix))

    /**
     * D2: cancels whatever this host is running, without the caller having to
     * know which suffix is in flight. The ids come from the registry itself, so
     * the in-app cancel button and the notification action address exactly the
     * same operation.
     */
    fun cancelRunning(): Boolean {
        val running = OperationCenter.registry.snapshots.value.values
            .filter { it.isRunning && it.family == family && it.serverId == serverId }
        var cancelled = false
        running.forEach { snapshot ->
            if (OperationCenter.cancel(snapshot.id)) cancelled = true
        }
        return cancelled
    }

    /**
     * R9: releases the UNKNOWN lock of this family after a trustworthy fresh
     * check. Returns how many records were resolved.
     */
    fun clearUnknown(): Int = OperationCenter.clearUnknown(family, serverId)

    /**
     * Phase 2.2 (R9): a fresh read of the whole server releases the server-wide
     * UNKNOWN lock, so a later destructive operation is not blocked forever.
     */
    fun clearUnknownForServer(): Int = OperationCenter.clearUnknownForServer(serverId)

    fun forget(suffix: String) = OperationCenter.forget(key(suffix))
}

@Composable
fun rememberOperationHost(
    family: String,
    serverId: String?,
    impact: OperationImpact
): OperationHost =
    remember(family, serverId, impact) { OperationHost(family, serverId, impact) }
