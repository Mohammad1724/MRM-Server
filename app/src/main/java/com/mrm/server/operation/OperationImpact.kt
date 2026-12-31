package com.mrm.server.operation

/**
 * Phase 2.2 (R9): how much a single operation can change on the server.
 *
 * The classification is deliberately **not** inferred from a title, a UI string
 * or a variable name. It is supplied at the launch site, where the concrete
 * command is known, and the value is a required argument of
 * [com.mrm.server.operation.rememberOperationHost] so a new host cannot be added
 * without deciding its impact.
 *
 * Why not per family: several hosts mix kinds of work (a wizard launches both a
 * read-only precheck and an irreversible install; the panel screen launches both
 * a log read and an upgrade). Classifying a whole family by its worst member
 * would over-lock read-only actions, which R9 explicitly forbids, so the mixed
 * hosts pass an override per launch.
 */
enum class OperationImpact {
    /** Only reads remote state (probes, listings, logs, health). Never locks. */
    READ_ONLY,

    /** Changes remote state but is undoable by the user (restart, start/stop). */
    REVERSIBLE,

    /** Deletes or overwrites data; undo needs a backup the app does not keep. */
    DESTRUCTIVE,

    /** Cannot be undone even with a backup (package upgrade, reboot, install). */
    IRREVERSIBLE;

    /**
     * The operation can leave the server in a state that must be re-checked
     * before irreversible work is allowed again, so while it is running or
     * unresolved it holds the **server-wide** lock.
     *
     * Destructive-but-undoable work (delete a file, restart a service) holds
     * that lock too: an install on top of a half-finished delete is exactly the
     * conflict R9 is about.
     */
    val isSensitive: Boolean
        get() = this == DESTRUCTIVE || this == IRREVERSIBLE

    /**
     * Phase 2.2.1 (R9): must the server be free of any sensitive operation —
     * none running, none unresolved — before this one may start?
     *
     * Every mutating class needs that proof, not only [IRREVERSIBLE]:
     *
     *  - [DESTRUCTIVE] deletes or overwrites data. Running a delete on top of an
     *    upgrade that may still be executing is exactly the unrecoverable
     *    combination R9 is about (phase 2.2 wrongly allowed it).
     *  - [REVERSIBLE] cannot be allowed either while a sensitive command may
     *    still be executing, because "undoable" only covers its *own* effect; it
     *    says nothing about the unknown command it would collide with. We cannot
     *    prove non-conflict, so conservatism wins and the limitation is
     *    documented instead of guessed away.
     *
     * [READ_ONLY] never requires a clean server: probes, listings, logs and the
     * health check are the recovery path and must always stay usable.
     *
     * Over-locking is bounded by: read-only is always free, other servers are
     * unaffected, a fresh server read releases the lock immediately, and the
     * 30-minute TTL stops a forgotten UNKNOWN from blocking forever.
     */
    val requiresCleanServer: Boolean
        get() = this != READ_ONLY
}
