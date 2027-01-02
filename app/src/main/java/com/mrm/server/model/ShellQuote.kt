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

/** Download an immutable installer into a private temp file and fail closed on mismatch. */
val VERIFIED_DOWNLOAD_HELPER: String = """
download_checked() {
  local url=${'$'}1 file=${'$'}2 expected=${'$'}3 actual
  [ "${'$'}{#expected}" -eq 64 ] || return 1
  case "${'$'}expected" in *[!0-9a-f]*) return 1 ;; esac
  rm -f "${'$'}file" || return 1
  curl -fsSL "${'$'}url" -o "${'$'}file" || { rm -f "${'$'}file"; return 1; }
  actual=${'$'}(sha256sum < "${'$'}file" 2>/dev/null) || { rm -f "${'$'}file"; return 1; }
  actual=${'$'}{actual%% *}
  if [ "${'$'}actual" != "${'$'}expected" ]; then
    printf '%s\n' '[mrm] installer checksum mismatch' >&2
    rm -f "${'$'}file"
    return 1
  fi
  return 0
}
# Change only exact, reviewed references in an already checksum-verified file.
# A failed match must abort instead of silently leaving a mutable reference.
pin_installer_ref() {
  local file=${'$'}1 old=${'$'}2 new=${'$'}3 escaped_old escaped_new
  [ -n "${'$'}old" ] && [ -n "${'$'}new" ] && [ -f "${'$'}file" ] || return 1
  case "${'$'}old${'$'}new" in *${'$'}'\n'*|*${'$'}'\r'*) return 1 ;; esac
  grep -Fq -- "${'$'}old" "${'$'}file" || return 1
  # BRE metacharacters are literal on the left; only backslash, ampersand
  # and our delimiter are special on the replacement side.
  escaped_old=${'$'}(printf '%s' "${'$'}old" | sed 's/[][\\.^$*|]/\\&/g') || return 1
  escaped_new=${'$'}(printf '%s' "${'$'}new" | sed 's/[\\&|]/\\&/g') || return 1
  sed -i "s|${'$'}escaped_old|${'$'}escaped_new|g" "${'$'}file" || return 1
  grep -Fq -- "${'$'}new" "${'$'}file" || return 1
  case "${'$'}new" in *"${'$'}old"*) return 0 ;; esac
  ! grep -Fq -- "${'$'}old" "${'$'}file"
}
"""

/**
 * Panel bootstrap helpers. The installer-generated password is disposable;
 * the chosen password is sent only in a local HTTP form read from 0600
 * files (never in curl/CLI argv or a log). 3x-ui rotates CSRF on login.
 */
val PANEL_CREDENTIAL_HELPERS: String = """
panel_bootstrap_password() {
  local value
  value=${'$'}(od -An -N24 -tx1 /dev/urandom 2>/dev/null | tr -d ' \n') || return 1
  [ "${'$'}{#value}" -eq 48 ] || return 1
  case "${'$'}value" in *[!0-9a-f]*) return 1 ;; esac
  printf '%s' "${'$'}value"
}
panel_log_sanitized() {
  local line
  while IFS= read -r line || [ -n "${'$'}line" ]; do
    case "${'$'}line" in
      *[Uu]sername:*|*[Pp]assword:*|*[Pp][Aa][Ss][Ss][Ww][Oo][Rr][Dd]=*|*[Tt][Oo][Kk][Ee][Nn]=*|*[Aa][Pp][Ii]\ [Tt]oken:*|*XUI_PASSWORD=*|*XUI_API_TOKEN=*|*PGADMIN_PASSWORD=*|*DB_PASSWORD=*|*accessUrl*|*[Aa]dmin*[Ll]ink*|*[Aa]dmin*[Uu][Rr][Ll]*|*admin/*)
        printf '%s\n' '[mrm] installer credential output redacted' ;;
      *) printf '%s\n' "${'$'}line" ;;
    esac
  done
  return 0
}
panel_json_success() {
  grep -Eq '"success"[[:space:]]*:[[:space:]]*true' "${'$'}1"
}
panel_csrf() {
  local cookie=${'$'}1 output=${'$'}2 url=${'$'}3 token
  curl -fks --max-time 10 -b "${'$'}cookie" -c "${'$'}cookie" -o "${'$'}output" "${'$'}url" || return 1
  token=${'$'}(sed -nE 's/.*"obj"[[:space:]]*:[[:space:]]*"([^"]+)".*/\1/p' "${'$'}output")
  [ -n "${'$'}token" ] || return 1
  printf 'X-CSRF-Token: %s\n' "${'$'}token" > "${'$'}WORK/panel-csrf-header"
}
panel_change_credentials() (
  local kind=${'$'}1 port=${'$'}2 path=${'$'}3 old_user=${'$'}4 old_pass=${'$'}5 new_user=${'$'}6 new_pass=${'$'}7
  local origin base scheme code cookie="${'$'}WORK/panel-cookies" i
  local -a headers csrf_headers=()
  [ -n "${'$'}old_user" ] && [ -n "${'$'}old_pass" ] && [ -n "${'$'}new_user" ] && [ -n "${'$'}new_pass" ] || return 1
  case "${'$'}port" in ''|*[!0-9]*) return 1 ;; esac
  [ "${'$'}port" -ge 1 ] && [ "${'$'}port" -le 65535 ] || return 1
  path=${'$'}{path#/}; path=${'$'}{path%/}
  case "${'$'}path" in ''|*[!A-Za-z0-9_-]*) return 1 ;; esac
  trap 'rm -f "${'$'}WORK/panel-cookies" "${'$'}WORK/panel-csrf.json" "${'$'}WORK/panel-csrf-header" "${'$'}WORK/panel-old-user" "${'$'}WORK/panel-old-pass" "${'$'}WORK/panel-new-user" "${'$'}WORK/panel-new-pass" "${'$'}WORK/panel-response.json"' EXIT
  printf '%s' "${'$'}old_user" > "${'$'}WORK/panel-old-user" &&
    printf '%s' "${'$'}old_pass" > "${'$'}WORK/panel-old-pass" &&
    printf '%s' "${'$'}new_user" > "${'$'}WORK/panel-new-user" &&
    printf '%s' "${'$'}new_pass" > "${'$'}WORK/panel-new-pass" || return 1
  chmod 600 "${'$'}WORK/panel-old-user" "${'$'}WORK/panel-old-pass" "${'$'}WORK/panel-new-user" "${'$'}WORK/panel-new-pass" || return 1
  : > "${'$'}cookie" && chmod 600 "${'$'}cookie" || return 1
  for i in ${'$'}(seq 1 30); do
    for scheme in https http; do
      # TX-UI may install a self-signed cert. TLS verification is disabled
      # only for this loopback bootstrap, never for a remote connection.
      [ "${'$'}kind" = tx-ui ] || [ "${'$'}scheme" = http ] || continue
      origin="${'$'}scheme://127.0.0.1:${'$'}port"
      base="${'$'}origin/${'$'}path"
      code=${'$'}(curl -ks -o /dev/null -w '%{http_code}' --max-time 3 "${'$'}base/" 2>/dev/null)
      case "${'$'}code" in 200|301|302|303|307|308|401|403) break 2 ;; esac
    done
    sleep 2
  done
  case "${'$'}code" in 200|301|302|303|307|308|401|403) ;; *) return 1 ;; esac
  headers=(-H "Origin: ${'$'}origin" -H 'X-Requested-With: XMLHttpRequest')
  if [ "${'$'}kind" = 3x-ui ]; then
    panel_csrf "${'$'}cookie" "${'$'}WORK/panel-csrf.json" "${'$'}base/csrf-token" || return 1
    csrf_headers=(-H "@${'$'}WORK/panel-csrf-header")
  fi
  case "${'$'}kind" in
    s-ui)
      curl -fks --max-time 10 -b "${'$'}cookie" -c "${'$'}cookie" "${'$'}{headers[@]}" \
        --data-urlencode "user@${'$'}WORK/panel-old-user" --data-urlencode "pass@${'$'}WORK/panel-old-pass" \
        -o "${'$'}WORK/panel-response.json" "${'$'}base/api/login" || return 1 ;;
    3x-ui|tx-ui)
      curl -fks --max-time 10 -b "${'$'}cookie" -c "${'$'}cookie" "${'$'}{headers[@]}" "${'$'}{csrf_headers[@]}" \
        --data-urlencode "username@${'$'}WORK/panel-old-user" --data-urlencode "password@${'$'}WORK/panel-old-pass" \
        -o "${'$'}WORK/panel-response.json" "${'$'}base/login" || return 1 ;;
    *) return 1 ;;
  esac
  panel_json_success "${'$'}WORK/panel-response.json" || return 1
  if [ "${'$'}kind" = 3x-ui ]; then
    panel_csrf "${'$'}cookie" "${'$'}WORK/panel-csrf.json" "${'$'}base/panel/csrf-token" || return 1
  fi
  case "${'$'}kind" in
    s-ui)
      curl -fks --max-time 10 -b "${'$'}cookie" -c "${'$'}cookie" "${'$'}{headers[@]}" \
        --data-urlencode "oldPass@${'$'}WORK/panel-old-pass" --data-urlencode "newUsername@${'$'}WORK/panel-new-user" \
        --data-urlencode "newPass@${'$'}WORK/panel-new-pass" -o "${'$'}WORK/panel-response.json" "${'$'}base/api/changePass" || return 1 ;;
    3x-ui|tx-ui)
      if [ "${'$'}kind" = 3x-ui ]; then base="${'$'}base/panel/api"; else base="${'$'}base/panel"; fi
      curl -fks --max-time 10 -b "${'$'}cookie" -c "${'$'}cookie" "${'$'}{headers[@]}" "${'$'}{csrf_headers[@]}" \
        --data-urlencode "oldUsername@${'$'}WORK/panel-old-user" --data-urlencode "oldPassword@${'$'}WORK/panel-old-pass" \
        --data-urlencode "newUsername@${'$'}WORK/panel-new-user" --data-urlencode "newPassword@${'$'}WORK/panel-new-pass" \
        -o "${'$'}WORK/panel-response.json" "${'$'}base/setting/updateUser" || return 1 ;;
  esac
  panel_json_success "${'$'}WORK/panel-response.json"
)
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
 * Detached launch for maintenance/backup (F-02): the executable
 * script never lives at a predictable /tmp path. Setup creates a
 * unique private directory (mktemp -d, mode 700, owner verified to
 * be the SSH user), installs the script inside it with
 * install -m 700, and only then backgrounds it; the script removes
 * its own run directory when it finishes, and a setup failure
 * removes it via trap so no script/secret orphan stays behind.
 * The fixed status/log paths are replaced, never truncated in
 * place: rm first (which fails closed under /tmp's sticky bit
 * when a local attacker pre-planted the file), then exclusive
 * creation (set -C) so a file planted in the race window fails
 * the launch instead of being truncated or receiving status/log
 * writes. [secretSetup] runs last, after status/log (its pipe
 * does not consume the channel stdin), and may contain at most
 * one exclusiveStdinSecretFile fragment inside the run directory.
 */
fun privateDetachedLaunch(
    encodedScript: String,
    statusPath: String,
    logPath: String,
    secretSetup: String = ""
): String =
    "umask 077 && run_dir=" +
        " && trap '[ -n \"\$run_dir\" ] && rm -rf \"\$run_dir\"' EXIT" +
        " && run_dir=\$(mktemp -d /tmp/.mrm-run.XXXXXX)" +
        " && chmod 700 \"\$run_dir\"" +
        " && [ ! -L \"\$run_dir\" ]" +
        " && [ \"\$(stat -c %u \"\$run_dir\")\" = \"\$(id -u)\" ]" +
        " && printf '%s' '$encodedScript' | base64 -d" +
        " | install -m 700 /dev/stdin \"\$run_dir/script.sh\"" +
        " && rm -f $statusPath $logPath" +
        " && (set -C; : > $statusPath) && chmod 600 $statusPath" +
        " && (set -C; : > $logPath) && chmod 600 $logPath" +
        secretSetup +
        " && trap - EXIT" +
        " && { nohup bash \"\$run_dir/script.sh\" >/dev/null 2>&1 </dev/null & }" +
        " && echo launched"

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

/**
 * Secret file inside the private run directory (F-02): exclusive
 * creation (set -C) under umask 077, so a file planted between the
 * rm and the write fails the launch instead of receiving the
 * secret. [path] is removed with the run directory. Consumes
 * stdin once, so a launch setup may contain at most one.
 */
fun exclusiveStdinSecretFile(path: String): String =
    "rm -f $path && (umask 077; set -C; cat > $path) && chmod 600 $path"

/** Synchronous guard: refuse to follow a pre-planted symlink at [path]. */
fun noSymlink(path: String): String = "[ ! -L $path ]"

/**
 * Parses the `size=<bytes>` line emitted by the upload temp-file probes.
 * Returns null when the server did not report a usable size, so a caller can
 * treat "unknown" differently from "zero".
 */
fun parseSizeLine(stdout: String): Long? =
    stdout.lineSequence()
        .firstOrNull { it.startsWith("size=") }
        ?.removePrefix("size=")
        ?.trim()
        ?.toLongOrNull()
        ?.takeIf { it >= 0 }
