package com.mrm.server.model

/**
 * Quoting helpers for values interpolated into generated shell scripts,
 * credentials files, YAML and JSON configs. Anything user-typed that
 * reaches the server goes through one of these (or a strict charset
 * validation) so a quote or metacharacter can never break out of its
 * value and become shell/YAML/JSON syntax.
 */

/** POSIX shell single-quote: safe for any value except NUL. */
fun shellQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

/** Strict email shape: one @, dotted domain, no spaces or metacharacters. */
fun isValidEmail(email: String): Boolean {
    val e = email.trim()
    if (e.length !in 3..254) return false
    return Regex(
        "^[A-Za-z0-9!#\$%&'*+/=?^_`{|}~-]+(\\.[A-Za-z0-9!#\$%&'*+/=?^_`{|}~-]+)*" +
            "@[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?" +
            "(\\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)+$"
    ).matches(e)
}

/** Hostname / IPv4 / IPv6 literal charset; no shell or URL metacharacters. */
fun isValidHost(host: String): Boolean {
    val h = host.trim()
    if (h.isEmpty() || h.length > 253) return false
    if (h.contains(':')) {
        // IPv6 literal, optionally bracketed; hex groups and colons only.
        val bare = h.removeSurrounding("[", "]")
        return bare.contains(':') &&
            bare.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' } &&
            (!bare.startsWith(":") || bare.startsWith("::")) &&
            (!bare.endsWith(":") || bare.endsWith("::"))
    }
    if (h.startsWith(".") || h.endsWith(".") || h.startsWith("-") || h.endsWith("-")) {
        return false
    }
    if (h.contains("..")) return false
    return h.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }
}

/** Domain name (must contain a dot, no underscore/port/path). */
fun isValidDomain(domain: String): Boolean {
    val d = domain.trim()
    return d.contains('.') && !d.contains(':') && !d.contains('_') && isValidHost(d)
}

/**
 * Bash helper definitions embedded in install scripts: yaml_dq and
 * json_dq print a double-quoted, escaped YAML/JSON string for "$1", so
 * secrets with quotes/backslashes cannot break the generated config.
 */
val YAML_JSON_DQ_HELPERS: String = """
yaml_dq() { printf '"%s"' "${'$'}(printf '%s' "${'$'}1" | sed 's/\\/\\\\/g; s/"/\\"/g')"; }
json_dq() { printf '"%s"' "${'$'}(printf '%s' "${'$'}1" | tr -d '\n\r' | sed 's/\\/\\\\/g; s/"/\\"/g')"; }
"""

/**
 * Detached launch with honest failure: [setup] runs synchronously in
 * the SSH command (mkdir/chmod/status-clear/credentials), and only if
 * every step succeeds is the script backgrounded and "launched"
 * echoed. The old form backgrounded the whole chain, so setup
 * failures were invisible and "launched" always printed.
 */
fun detachedLaunch(setup: String, scriptPath: String): String =
    "umask 077 && $setup && { nohup bash $scriptPath >/dev/null 2>&1 </dev/null & } && echo launched"

/**
 * One detached launch: the SSH exec [command] plus bytes delivered on
 * the channel's stdin (see SshClient.execWithStdin). Credentials and
 * passphrases travel ONLY in [stdin], never inside [command], so they
 * cannot appear in the remote process list (ps argv) or shell history.
 * The install script itself may stay base64 inside [command]: it holds
 * no secret. Launches without secrets carry empty [stdin].
 */
class LaunchSpec(val command: String, val stdin: ByteArray = ByteArray(0)) {
    /** [stdin] as text, for tests. Never log this: it may hold secrets. */
    val stdinText: String get() = stdin.toString(Charsets.UTF_8)
}

/**
 * Synchronous setup fragment that writes the launch's stdin payload to
 * [path] as a root-only file. Runs under detachedLaunch's umask 077;
 * the rm first drops any pre-planted symlink (install would replace it
 * anyway) and install -m 600 sets the mode atomically with creation,
 * so the secret is never briefly world-readable. Consumes stdin once,
 * so a launch setup may contain at most one of these.
 */
fun stdinSecretFile(path: String): String =
    "rm -f $path && install -m 600 /dev/stdin $path"

/** Synchronous guard: refuse to follow a pre-planted symlink at [path]. */
fun noSymlink(path: String): String = "[ ! -L $path ]"
