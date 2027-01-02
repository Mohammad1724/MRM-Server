package com.mrm.server.model

import java.util.Base64

/**
 * Backup / restore stage (2026-12-22). Same contract as panels, tunnels
 * and maintenance: a read-only probe first, an explicit confirmation
 * that names the risk, a detached background script with a live log, and
 * a fresh probe afterwards. Nothing here runs in tests; scripts are
 * only generated and asserted as text.
 *
 * What a backup is: one tar.gz archive in /var/backups/mrm (mode 700
 * dir, 600 files) holding the known config/data directories of the
 * panels and tunnels this app installs, plus a manifest. Optional
 * AES-256 encryption via openssl (PBKDF2); the passphrase travels
 * only on the SSH channel's stdin (never inside the exec command,
 * where it would show in remote ps argv) into a 0600 temp file that
 * the script deletes by trap, never in the script text or the log.
 *
 * Honest limits, also stated in the UI:
 *  - Database data that lives in a Docker named volume (PasarGuard
 *    TimescaleDB, Remnawave, wg-easy, NetBird) is NOT inside the file
 *    archive; only the on-disk config/data dirs are. PasarGuard's own
 *    official backup button covers its database.
 *  - A live database file can change while tar reads it; tar exit 1 is
 *    treated as a warning, and a quiet moment is the safest time.
 *  - Restore replaces current files. It first takes an automatic
 *    pre-restore safety backup, validates every archive entry against
 *    the allowed path list (no traversal, no arbitrary paths), then
 *    extracts and best-effort restarts known services.
 *  - A forgotten encryption passphrase means the archive is gone;
 *    there is no recovery key.
 *  - Scheduled encrypted backups need the passphrase stored on the
 *    server (/etc/mrm-backup.pass, root-only 600); root on that server
 *    can read it. The UI says so before enabling.
 */
enum class BackupKind(val label: String) {
    PANEL("پنل"), TUNNEL("تانل")
}

data class BackupTarget(
    val id: String,
    val label: String,
    val kind: BackupKind,
    /** Paths relative to / that go into the archive when they exist. */
    val paths: List<String>,
    /** Honest per-target limit shown in the UI. */
    val note: String
)

object BackupCatalog {
    val targets: List<BackupTarget> = listOf(
        BackupTarget(
            "pasarguard", "PasarGuard", BackupKind.PANEL,
            listOf("opt/pasarguard", "var/lib/pasarguard"),
            "دیتابیس TimescaleDB داخل Volume داکر است و در این آرشیو نیست؛ برای دیتابیس از دکمهٔ «بکاپ پنل» در تب پنل‌ها استفاده کن. پوشهٔ بکاپ‌های رسمی داخل آرشیو نمی‌آید تا بکاپ توی بکاپ نشود."
        ),
        BackupTarget(
            "x-ui", "3x-ui / TX-UI", BackupKind.PANEL,
            listOf("etc/x-ui"),
            "دیتابیس و تنظیمات x-ui همین‌جاست؛ هر دو پنل یک مسیر مشترک دارند."
        ),
        BackupTarget(
            "s-ui", "S-UI", BackupKind.PANEL,
            listOf("etc/s-ui", "usr/local/s-ui/db"),
            "دیتابیس S-UI و تنظیماتش گرفته می‌شود؛ خود باینری گرفته نمی‌شود."
        ),
        BackupTarget(
            "rebecca", "Rebecca", BackupKind.PANEL,
            listOf("opt/rebecca", "var/lib/rebecca"),
            "با SQLite دیتابیس داخل همین مسیرهاست؛ اگر دیتابیس خارجی وصل کرده‌ای، آن جدا بکاپ می‌خواهد."
        ),
        BackupTarget(
            "marzban", "Marzban", BackupKind.PANEL,
            listOf("opt/marzban", "var/lib/marzban"),
            "با SQLite دیتابیس داخل همین مسیرهاست؛ با MySQL داخل Volume داکر است و در آرشیو نیست."
        ),
        BackupTarget(
            "hiddify", "Hiddify", BackupKind.PANEL,
            listOf("opt/hiddify-manager"),
            "کل پوشهٔ مدیر Hiddify گرفته می‌شود و ممکن است بزرگ باشد."
        ),
        BackupTarget(
            "remnawave", "Remnawave", BackupKind.PANEL,
            listOf("opt/remnawave"),
            "فقط compose و .env و Caddy گرفته می‌شود؛ دیتابیس داخل Volume داکر است و در آرشیو نیست."
        ),
        BackupTarget(
            "marzneshin", "Marzneshin", BackupKind.PANEL,
            listOf("etc/opt/marzneshin", "var/lib/marzneshin"),
            "با SQLite دیتابیس داخل همین مسیرهاست."
        ),
        BackupTarget(
            "outline", "Outline", BackupKind.PANEL,
            listOf("opt/outline"),
            "تنظیمات و کلیدهای Outline همین‌جاست."
        ),
        BackupTarget(
            "wg-easy", "wg-easy", BackupKind.PANEL,
            listOf("opt/wg-easy"),
            "فقط compose گرفته می‌شود؛ کانفیگ WireGuard داخل Volume داکر (etc_wireguard) است و در آرشیو نیست."
        ),
        BackupTarget(
            "netbird", "NetBird", BackupKind.PANEL,
            listOf("opt/netbird"),
            "فقط فایل‌های نصب گرفته می‌شود؛ دادهٔ مدیریت داخل Volumeهای داکر است و در آرشیو نیست."
        ),
        BackupTarget(
            "tunnels", "تانل‌ها", BackupKind.TUNNEL,
            listOf(
                "etc/mrm-tunnels", "etc/wireguard", "etc/amnezia/amneziawg",
                "etc/hysteria", "etc/cloudflared", "var/lib/tailscale",
                "var/lib/zerotier-one", "etc/sysctl.d/99-mrm-tunnel.conf"
            ),
            "کانفیگ همهٔ تانل‌های MRM و یونیت‌های systemd آن‌ها، به‌همراه وضعیت Cloudflare و Tailscale و ZeroTier گرفته می‌شود؛ کانفیگ‌ها رمز و کلید و توکن دارند، پس آرشیو را مثل رمز نگه دار."
        )
    )

    fun byId(id: String): BackupTarget? = targets.firstOrNull { it.id == id }

    /** Every path a restore is allowed to write, across all targets. */
    val allowedPaths: List<String> = targets.flatMap { it.paths }.distinct()
}

enum class BackupSchedule(val id: String, val label: String, val onCalendar: String?) {
    OFF("off", "خاموش", null),
    DAILY("daily", "روزانه", "*-*-* 03:30:00"),
    WEEKLY("weekly", "هفتگی", "Sun *-*-* 03:30:00");

    companion object {
        fun fromId(id: String?): BackupSchedule =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

data class BackupFile(
    val name: String,
    val sizeBytes: Long,
    val modifiedEpochSeconds: Long
) {
    val encrypted: Boolean get() = name.endsWith(".enc")
    val sizeLabel: String get() = BackupFormat.bytes(sizeBytes)
}

object BackupFormat {
    fun bytes(value: Long): String {
        if (value < 0) return "—"
        val units = listOf("بایت", "کیلوبایت", "مگابایت", "گیگابایت", "ترابایت")
        var unit = 0
        var divisor = 1L
        while (unit < units.lastIndex && value >= divisor * 1024) {
            divisor *= 1024
            unit++
        }
        // One decimal, rounded half-up, in integer arithmetic so a
        // value like 1.25 MiB shows ۱·۳ (not truncated ۱·۲) and huge
        // archives cannot overflow a Double-to-Long cast.
        val tenths = if (unit == 0) {
            value * 10
        } else {
            (value / divisor) * 10 +
                ((value % divisor) * 10 + divisor / 2) / divisor
        }
        val number = if (unit == 0 || tenths >= 1000) {
            PersianFormat.digits((tenths + 5) / 10)
        } else {
            "${PersianFormat.digits(tenths / 10)}·${PersianFormat.digits((tenths % 10).toInt())}"
        }
        return "\u200F${PersianFormat.isolate(number)} ${units[unit]}"
    }
}

/** Read-only backup snapshot; null = the server did not report it. */
data class BackupState(
    val isRoot: Boolean? = null,
    val passwordlessSudo: Boolean? = null,
    val diskFreeKb: Long? = null,
    val opensslAvailable: Boolean? = null,
    val presentTargetIds: Set<String> = emptySet(),
    val files: List<BackupFile> = emptyList(),
    val schedule: BackupSchedule = BackupSchedule.OFF,
    val keepCount: Int = 7,
    val scheduledEncrypted: Boolean = false
) {
    val canElevate: Boolean get() = isRoot == true || passwordlessSudo == true
    val presentTargets: List<BackupTarget>
        get() = BackupCatalog.targets.filter { it.id in presentTargetIds }
}

object BackupProbe {
    // Read-only: uid/sudo, df, openssl presence, which known config dirs
    // exist, the backup dir listing (name|size|mtime) and the schedule
    // timer state. Writes nothing, creates nothing.
    val command: String = buildString {
        appendLine("LC_ALL=C; export LC_ALL")
        appendLine("printf 'uid=%s\\n' \"\$(id -u 2>/dev/null)\"")
        appendLine("if sudo -n true 2>/dev/null; then echo 'sudo=1'; else echo 'sudo=0'; fi")
        appendLine("df -Pk / 2>/dev/null | awk 'NR==2{printf \"disk_free_kb=%s\\n\", \$4}'")
        appendLine("if command -v openssl >/dev/null 2>&1; then echo 'openssl=1'; else echo 'openssl=0'; fi")
        for (target in BackupCatalog.targets) {
            val checks = target.paths.joinToString(" || ") { "[ -e /$it ]" }
            val extra = if (target.id == "tunnels") {
                " || ls /etc/systemd/system/mrm-tunnel-*.service >/dev/null 2>&1"
            } else ""
            appendLine("if $checks$extra; then echo 'target=${target.id}'; fi")
        }
        appendLine("BDIR=/var/backups/mrm")
        appendLine("names=\$(ls -1 \"\$BDIR\" 2>/dev/null || sudo -n ls -1 \"\$BDIR\" 2>/dev/null)")
        appendLine("printf '%s\\n' \"\$names\" | while IFS= read -r name; do")
        appendLine("  case \"\$name\" in mrm-backup-*.tar.gz|mrm-backup-*.tar.gz.enc) ;; *) continue;; esac")
        appendLine("  meta=\$(stat -c '%s|%Y' \"\$BDIR/\$name\" 2>/dev/null || sudo -n stat -c '%s|%Y' \"\$BDIR/\$name\" 2>/dev/null)")
        appendLine("  [ -n \"\$meta\" ] && printf 'file=%s|%s\\n' \"\$name\" \"\$meta\"")
        appendLine("done")
        appendLine("if systemctl is-enabled --quiet mrm-backup.timer 2>/dev/null; then")
        appendLine("  if grep -q '^OnCalendar=Sun' /etc/systemd/system/mrm-backup.timer 2>/dev/null; then echo 'schedule=weekly'; else echo 'schedule=daily'; fi")
        appendLine("else echo 'schedule=off'; fi")
        appendLine("keep=\$(sed -n 's/^KEEP=//p' /etc/mrm-backup.conf 2>/dev/null | head -n 1)")
        appendLine("printf 'keep=%s\\n' \"\$keep\"")
        appendLine("if [ -f /etc/mrm-backup.pass ]; then echo 'sched_enc=1'; else echo 'sched_enc=0'; fi")
    }.trimEnd()

    fun parse(output: String): BackupState {
        val values = linkedMapOf<String, String>()
        val targets = linkedSetOf<String>()
        val files = mutableListOf<BackupFile>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep <= 0) return@forEach
            val key = line.substring(0, sep).trim()
            val value = line.substring(sep + 1).trim()
            when (key) {
                "target" -> if (BackupCatalog.byId(value) != null) targets += value
                "file" -> {
                    val parts = value.split('|')
                    if (parts.size == 3 && BackupNames.isValid(parts[0])) {
                        files += BackupFile(
                            parts[0],
                            parts[1].toLongOrNull() ?: 0L,
                            parts[2].toLongOrNull() ?: 0L
                        )
                    }
                }
                else -> values[key] = value
            }
        }
        fun bool(key: String) = when (values[key]) { "1" -> true; "0" -> false; else -> null }
        return BackupState(
            isRoot = values["uid"]?.toIntOrNull()?.let { it == 0 },
            passwordlessSudo = bool("sudo"),
            diskFreeKb = values["disk_free_kb"]?.toLongOrNull(),
            opensslAvailable = bool("openssl"),
            presentTargetIds = targets,
            files = files.sortedByDescending { it.modifiedEpochSeconds },
            schedule = BackupSchedule.fromId(values["schedule"]),
            keepCount = values["keep"]?.toIntOrNull()?.takeIf { it in 1..90 } ?: 7,
            scheduledEncrypted = bool("sched_enc") == true
        )
    }
}

object BackupNames {
    private val valid = Regex("^mrm-backup-[A-Za-z0-9][A-Za-z0-9._-]*\\.tar\\.gz(\\.enc)?$")

    fun isValid(name: String): Boolean =
        valid.matches(name) && !name.contains("..")

    /** Uploaded archives get a fresh server-side name; the original
     *  filename never reaches a shell command. */
    fun uploadName(originalName: String, stamp: String): String? {
        val lower = originalName.lowercase()
        val suffix = when {
            lower.endsWith(".tar.gz.enc") -> ".tar.gz.enc"
            lower.endsWith(".tar.gz") -> ".tar.gz"
            lower.endsWith(".tgz") -> ".tar.gz"
            else -> return null
        }
        val safeStamp = stamp.filter { it.isLetterOrDigit() || it == '-' }
        return "mrm-backup-upload-$safeStamp$suffix"
    }
}

enum class BackupOp(val id: String, val label: String) {
    CREATE("create", "ساخت بکاپ"),
    RESTORE("restore", "ریستور بکاپ"),
    SCHEDULE("schedule", "تنظیم بکاپ خودکار")
}

object BackupRun {
    const val BACKUP_DIR = "/var/backups/mrm"
    const val DOWNLOAD_CHUNK_BYTES = 524_288
    const val UPLOAD_CHUNK_BYTES = 49_152
    const val MAX_UPLOAD_BYTES = 100L * 1024 * 1024
    private const val SCHEDULED_PASS_PATH = "/etc/mrm-backup.pass"

    fun logPath(op: BackupOp) = "/tmp/.mrm-backup-${op.id}.log"
    fun statusPath(op: BackupOp) = "/tmp/.mrm-backup-${op.id}.status"

    /** Minimum for a NEW archive passphrase (create/schedule). */
    const val MIN_PASSPHRASE_LENGTH = 12

    /**
     * Passphrase rules shared by create / restore / schedule. A new
     * passphrase (confirm given) must be at least
     * [MIN_PASSPHRASE_LENGTH] chars; restoring an old archive only
     * requires a non-empty passphrase, so archives made under the old
     * 8-char rule stay restorable.
     */
    fun passphraseError(passphrase: String, confirm: String? = null): String? = when {
        confirm != null && passphrase.length < MIN_PASSPHRASE_LENGTH ->
            "رمز بکاپ حداقل ۱۲ حرف باشد."
        confirm == null && passphrase.isEmpty() -> "رمز بکاپ را وارد کن."
        passphrase.any { it == '\n' || it == '\r' } -> "رمز بکاپ نباید خط تازه داشته باشد."
        confirm != null && passphrase != confirm -> "رمز و تکرارش یکی نیستند."
        else -> null
    }

    fun blocker(state: BackupState, encrypted: Boolean): String? = when {
        !state.canElevate ->
            "کاربر SSH نه root است و نه sudo بدون رمز دارد؛ خواندن کانفیگ‌ها و نوشتن بکاپ ممکن نیست."
        encrypted && state.opensslAvailable == false ->
            "openssl روی این سرور نیست؛ بکاپ رمزگذاری‌شده ممکن نیست. بدون رمز بگیر یا اول openssl نصب کن."
        else -> null
    }

    private fun collectPaths(targets: List<BackupTarget>): String = buildString {
        appendLine("PATHS=()")
        appendLine("add_path() { if [ -e \"/\$1\" ]; then PATHS+=(\"\$1\"); echo \"[mrm] include /\$1\"; else echo \"[mrm] skip missing /\$1\"; fi; }")
        for (target in targets) {
            for (path in target.paths) appendLine("add_path $path")
            if (target.id == "tunnels") {
                appendLine("for f in /etc/systemd/system/mrm-tunnel-*.service; do [ -e \"\$f\" ] && PATHS+=(\"\${f#/}\"); done")
                appendLine("for u in hysteria-server cloudflared tailscaled zerotier-one; do [ -e \"/etc/systemd/system/\$u.service\" ] && PATHS+=(\"etc/systemd/system/\$u.service\"); done")
            }
        }
    }.trimEnd()

    /**
     * Archive-creation body, shared by the manual create op and the
     * scheduled /usr/local/lib/mrm/backup.sh. [passFile] is where the
     * encryption passphrase is read from when [encrypted]; the caller
     * owns that file's lifetime (manual: trap-deleted temp; scheduled:
     * root-only stored file, warned about in the UI).
     */
    fun createBody(
        targets: List<BackupTarget>,
        encrypted: Boolean,
        passFile: String = "\$MRM_PASS_FILE",
        pruneFromConf: Boolean = false
    ): String {
        val targetIds = targets.joinToString(",") { it.id }
        return """
            BDIR=$BACKUP_DIR
            mkdir -p "${'$'}BDIR" || exit 11
            chmod 700 "${'$'}BDIR"
            ${collectPaths(targets)}
            if [ "${'$'}{#PATHS[@]}" -eq 0 ]; then echo "[mrm] nothing to back up"; exit 12; fi
            TMP=${'$'}(mktemp -d /tmp/.mrm-backup.XXXXXX) || exit 13
            trap 'rm -rf "${'$'}TMP"' EXIT
            STAMP=${'$'}(date +%Y%m%d-%H%M%S)
            # Unique even for two creates in the same second.
            RAND=${'$'}(head -c 3 /dev/urandom | od -An -tx1 | tr -d ' \n')
            NAME="mrm-backup-${'$'}STAMP-${'$'}${'$'}-${'$'}RAND.tar.gz"
            {
              echo "created=${'$'}(date -Is)"
              echo "hostname=${'$'}(hostname)"
              echo "targets=$targetIds"
              printf 'path=%s\n' "${'$'}{PATHS[@]}"
            } > "${'$'}TMP/mrm-backup-manifest.txt"
            tar --exclude='var/lib/pasarguard/backups' --exclude='var/backups/mrm' \
              -czf "${'$'}TMP/archive.tar.gz" -C "${'$'}TMP" mrm-backup-manifest.txt -C / "${'$'}{PATHS[@]}"
            tar_code=${'$'}?
            if [ "${'$'}tar_code" -gt 1 ]; then echo "[mrm] tar failed: ${'$'}tar_code"; exit 14; fi
            if [ "${'$'}tar_code" -eq 1 ]; then echo "[mrm] warning: some files changed while reading (live database?)"; fi
            ${if (encrypted) """
            command -v openssl >/dev/null 2>&1 || { echo "[mrm] openssl missing"; exit 15; }
            [ -s "$passFile" ] || { echo "[mrm] passphrase file missing"; exit 16; }
            NAME="${'$'}NAME.enc"
            # Encrypt to a hidden temp name and rename into place, so a
            # half-written .enc is never listed as a valid archive.
            openssl enc -aes-256-cbc -pbkdf2 -iter 200000 -salt \
              -in "${'$'}TMP/archive.tar.gz" -out "${'$'}BDIR/.${'$'}NAME.part" \
              -pass "file:$passFile" || { rm -f "${'$'}BDIR/.${'$'}NAME.part"; exit 17; }
            chmod 600 "${'$'}BDIR/.${'$'}NAME.part"
            mv "${'$'}BDIR/.${'$'}NAME.part" "${'$'}BDIR/${'$'}NAME" || exit 17
            """.trimIndent() else """
            mv "${'$'}TMP/archive.tar.gz" "${'$'}BDIR/.${'$'}NAME.part" || exit 17
            chmod 600 "${'$'}BDIR/.${'$'}NAME.part"
            mv "${'$'}BDIR/.${'$'}NAME.part" "${'$'}BDIR/${'$'}NAME" || exit 17
            """.trimIndent()}
            chmod 600 "${'$'}BDIR/${'$'}NAME"
            (cd "${'$'}BDIR" && sha256sum "${'$'}NAME" > ".${'$'}NAME.sha256.part" && mv ".${'$'}NAME.sha256.part" "${'$'}NAME.sha256") || exit 18
            chmod 600 "${'$'}BDIR/${'$'}NAME.sha256"
            echo "[mrm] created ${'$'}BDIR/${'$'}NAME"
            ls -lh "${'$'}BDIR/${'$'}NAME"
            ${if (pruneFromConf) """
            KEEP=${'$'}(sed -n 's/^KEEP=//p' /etc/mrm-backup.conf 2>/dev/null | head -n 1)
            case "${'$'}KEEP" in ''|*[!0-9]*) KEEP=7;; esac
            if [ "${'$'}KEEP" -lt 1 ]; then KEEP=1; fi
            if [ "${'$'}KEEP" -gt 90 ]; then KEEP=90; fi
            # Retention never touches pre-restore safety archives or
            # uploaded archives; only scheduled/manual creates prune.
            ls -t "${'$'}BDIR"/mrm-backup-*.tar.gz "${'$'}BDIR"/mrm-backup-*.tar.gz.enc 2>/dev/null \
              | grep -v 'mrm-backup-prerestore-' | grep -v 'mrm-backup-upload-' \
              | tail -n +${'$'}((KEEP + 1)) | while IFS= read -r old; do
                  echo "[mrm] prune ${'$'}old"
                  rm -f "${'$'}old" "${'$'}old.sha256"
                done
            """.trimIndent() else ""}
        """.trimIndent()
    }

    /**
     * Destructive restore body. Requires and validates the checksum sidecar,
     * decrypts when needed, rejects any archive entry outside
     * the allowed path list, takes an automatic pre-restore safety
     * backup of the current state, extracts over /, then best-effort
     * restarts known services and docker compose stacks.
     */
    fun restoreBody(file: BackupFile): String {
        require(BackupNames.isValid(file.name)) { "invalid backup name" }
        val allowedPatterns = BackupCatalog.allowedPaths
            .joinToString("|") { "$it|$it/*" } +
            "|etc/systemd/system/mrm-tunnel-*.service" +
            "|etc/systemd/system/hysteria-server.service" +
            "|etc/systemd/system/cloudflared.service" +
            "|etc/systemd/system/tailscaled.service" +
            "|etc/systemd/system/zerotier-one.service" +
            "|mrm-backup-manifest.txt"
        return """
            BDIR=$BACKUP_DIR
            NAME='${file.name}'
            SRC="${'$'}BDIR/${'$'}NAME"
            [ ! -L "${'$'}SRC" ] && [ -f "${'$'}SRC" ] || { echo "[mrm] backup file missing or symlink, refusing restore"; exit 11; }
            [ -s "${'$'}SRC" ] || { echo "[mrm] backup file is empty, refusing restore"; exit 11; }
            [ ! -L "${'$'}SRC.sha256" ] && [ -f "${'$'}SRC.sha256" ] || { echo "[mrm] checksum sidecar missing or symlink; re-upload through MRM"; exit 12; }
            checksum=${'$'}(sed -n '1p' "${'$'}SRC.sha256")
            case "${'$'}checksum" in *"  ${'$'}NAME") hash=${'$'}{checksum%% *} ;; *) echo "[mrm] invalid checksum sidecar"; exit 12 ;; esac
            [ "${'$'}{#hash}" -eq 64 ] || { echo "[mrm] invalid checksum sidecar"; exit 12; }
            case "${'$'}hash" in *[!0-9a-f]*) echo "[mrm] invalid checksum sidecar"; exit 12 ;; esac
            actual=${'$'}(sha256sum < "${'$'}SRC") || exit 12
            [ "${'$'}{actual%% *}" = "${'$'}hash" ] || { echo "[mrm] checksum mismatch, refusing restore"; exit 12; }
            (cd "${'$'}BDIR" && sha256sum -c "${'$'}NAME.sha256") || { echo "[mrm] checksum mismatch, refusing restore"; exit 12; }
            TMP=${'$'}(mktemp -d /tmp/.mrm-restore.XXXXXX) || exit 13
            trap 'rm -rf "${'$'}TMP"' EXIT
            ${if (file.encrypted) """
            command -v openssl >/dev/null 2>&1 || { echo "[mrm] openssl missing"; exit 14; }
            [ -s "${'$'}MRM_PASS_FILE" ] || { echo "[mrm] passphrase file missing"; exit 15; }
            openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 \
              -in "${'$'}SRC" -out "${'$'}TMP/archive.tar.gz" \
              -pass "file:${'$'}MRM_PASS_FILE" || { echo "[mrm] decrypt failed (wrong passphrase?)"; exit 16; }
            ARCH="${'$'}TMP/archive.tar.gz"
            """.trimIndent() else """
            ARCH="${'$'}SRC"
            """.trimIndent()}
            tar -tzf "${'$'}ARCH" > "${'$'}TMP/list.txt" || { echo "[mrm] archive is not a readable tar.gz"; exit 17; }
            [ -s "${'$'}TMP/list.txt" ] || { echo "[mrm] archive is empty, refusing restore"; exit 17; }
            while IFS= read -r entry; do
              case "${'$'}entry" in
                *..*|/*) echo "[mrm] unsafe entry: ${'$'}entry"; exit 18;;
                $allowedPatterns) ;;
                *) echo "[mrm] entry outside allowed paths: ${'$'}entry"; exit 18;;
              esac
              parent="${'$'}entry"
              while [ -n "${'$'}parent" ]; do
                [ ! -L "/${'$'}parent" ] || { echo "[mrm] unsafe symlink target: ${'$'}parent"; exit 18; }
                case "${'$'}parent" in */*) parent=${'$'}{parent%/*} ;; *) parent= ;; esac
              done
            done < "${'$'}TMP/list.txt"
            # Entry types: only regular files and directories. Symlinks,
            # hardlinks, devices, fifos and setuid/setgid files are
            # refused even under an allowed path.
            tar -tvzf "${'$'}ARCH" > "${'$'}TMP/types.txt" || { echo "[mrm] archive listing failed"; exit 17; }
            if ! awk '{ t=substr(${'$'}1,1,1); u=substr(${'$'}1,4,1); g=substr(${'$'}1,7,1);
                        if (t != "-" && t != "d") exit 1;
                        if (u == "s" || u == "S" || g == "s" || g == "S") exit 1 }' "${'$'}TMP/types.txt"; then
              echo "[mrm] unsafe entry type in archive (link/device/setuid)"; exit 18
            fi
            echo "[mrm] archive entries validated"
            # Allowed roots the archive carries but that do not exist
            # yet: rollback removes exactly these again, so a failed
            # restore on a fresh server leaves no half-restored tree.
            ABSENT_PATHS=""
            for root_path in ${BackupCatalog.allowedPaths.joinToString(" ")}; do
              if awk -v r="${'$'}root_path" '${'$'}0 == r || index(${'$'}0, r"/") == 1 { found=1 } END { exit !found }' "${'$'}TMP/list.txt" && [ ! -e "/${'$'}root_path" ] && [ ! -L "/${'$'}root_path" ]; then
                ABSENT_PATHS="${'$'}ABSENT_PATHS ${'$'}root_path"
              fi
            done
            while IFS= read -r entry; do
              case "${'$'}entry" in
                etc/systemd/system/mrm-tunnel-*.service|etc/systemd/system/hysteria-server.service|etc/systemd/system/cloudflared.service|etc/systemd/system/tailscaled.service|etc/systemd/system/zerotier-one.service)
                  if [ ! -e "/${'$'}entry" ] && [ ! -L "/${'$'}entry" ]; then
                    ABSENT_PATHS="${'$'}ABSENT_PATHS ${'$'}entry"
                  fi
                  ;;
              esac
            done < "${'$'}TMP/list.txt"
            ${collectPaths(BackupCatalog.targets)}
            PRE=""
            if [ "${'$'}{#PATHS[@]}" -gt 0 ]; then
              STAMP=${'$'}(date +%Y%m%d-%H%M%S)
              RAND=${'$'}(head -c 3 /dev/urandom | od -An -tx1 | tr -d ' \n')
              PRE="mrm-backup-prerestore-${'$'}STAMP-${'$'}${'$'}-${'$'}RAND.tar.gz"
              tar --exclude='var/lib/pasarguard/backups' --exclude='var/backups/mrm' \
                -czf "${'$'}BDIR/.${'$'}PRE.part" -C / "${'$'}{PATHS[@]}"
              pre_code=${'$'}?
              # The safety backup is the rollback basis: even tar
              # exit 1 (files changed while reading) makes it
              # untrustworthy, so abort before touching anything.
              if [ "${'$'}pre_code" -ne 0 ]; then rm -f "${'$'}BDIR/.${'$'}PRE.part"; echo "[mrm] pre-restore safety backup failed: ${'$'}pre_code; restore aborted, nothing changed"; exit 19; fi
              chmod 600 "${'$'}BDIR/.${'$'}PRE.part"
              mv "${'$'}BDIR/.${'$'}PRE.part" "${'$'}BDIR/${'$'}PRE" || exit 19
              (cd "${'$'}BDIR" && sha256sum "${'$'}PRE" > ".${'$'}PRE.sha256.part" && mv ".${'$'}PRE.sha256.part" "${'$'}PRE.sha256") || { echo "[mrm] safety backup checksum failed"; exit 19; }
              chmod 600 "${'$'}BDIR/${'$'}PRE.sha256" || exit 19
              echo "[mrm] safety backup: ${'$'}PRE"
            fi
            # F-01: remember exactly which services and compose
            # stacks were running, so restore restarts only those
            # (explicit restart, never the try variant on a stopped
            # service) and never starts something that was down.
            ACTIVE_SERVICES=""
            add_active() {
              case " ${'$'}ACTIVE_SERVICES " in
                *" ${'$'}1 "*) ;;
                *) ACTIVE_SERVICES="${'$'}ACTIVE_SERVICES ${'$'}1" ;;
              esac
            }
            for svc in x-ui s-ui rebecca hysteria-server cloudflared tailscaled zerotier-one wg-quick@mrmwg0 awg-quick@mrmag0; do
              if systemctl is-active --quiet "${'$'}svc" 2>/dev/null; then add_active "${'$'}svc"; fi
            done
            for svc in ${'$'}(systemctl list-units 'wg-quick@*' 'awg-quick@*' --state=active --no-legend --plain 2>/dev/null | awk '{print ${'$'}1}'); do
              add_active "${'$'}svc"
            done
            for unit in /etc/systemd/system/mrm-tunnel-*.service; do
              [ -e "${'$'}unit" ] || continue
              name=${'$'}(basename "${'$'}unit")
              if systemctl is-active --quiet "${'$'}name" 2>/dev/null; then add_active "${'$'}name"; fi
            done
            COMPOSE_DIRS=""
            for dir in /opt/pasarguard /opt/marzban /opt/remnawave /etc/opt/marzneshin /opt/wg-easy /opt/netbird; do
              if [ -f "${'$'}dir/docker-compose.yml" ] && command -v docker >/dev/null 2>&1; then
                if ! ps_out=${'$'}(cd "${'$'}dir" && docker compose ps -q 2>/dev/null); then
                  echo "[mrm] compose state unknown in ${'$'}dir; restore aborted, nothing changed"
                  exit 19
                fi
                if [ -n "${'$'}ps_out" ]; then
                  COMPOSE_DIRS="${'$'}COMPOSE_DIRS ${'$'}dir"
                fi
              fi
            done
            restart_services() {
              fail=0
              systemctl daemon-reload 2>/dev/null || fail=1
              for svc in ${'$'}ACTIVE_SERVICES; do
                if ! systemctl restart "${'$'}svc" 2>/dev/null; then
                  echo "[mrm] service restart failed: ${'$'}svc"; fail=1
                elif ! systemctl is-active --quiet "${'$'}svc" 2>/dev/null; then
                  echo "[mrm] service not active after restart: ${'$'}svc"; fail=1
                fi
              done
              return ${'$'}fail
            }
            compose_up() {
              fail=0
              for dir in ${'$'}COMPOSE_DIRS; do
                echo "[mrm] docker compose up in ${'$'}dir"
                (cd "${'$'}dir" && docker compose up -d) || { echo "[mrm] compose up failed in ${'$'}dir"; fail=1; }
              done
              return ${'$'}fail
            }
            # Roll back to the pre-restore state: stop compose,
            # re-extract the checksum-verified safety backup with
            # owner/mode preserved, remove roots that did not exist
            # before, then restart only what was running before.
            # Overlay limit: a brand-new file created inside a
            # directory that already existed is not removed.
            rollback_restore() {
              rolled_back=0
              rollback_fail=0
              for dir in ${'$'}COMPOSE_DIRS; do
                (cd "${'$'}dir" && docker compose stop) >/dev/null 2>&1 || true
              done
              if [ -n "${'$'}{PRE:-}" ] && [ -f "${'$'}BDIR/${'$'}PRE" ]; then
                if (cd "${'$'}BDIR" && sha256sum -c "${'$'}PRE.sha256" >/dev/null 2>&1); then
                  if tar -xzf "${'$'}BDIR/${'$'}PRE" --same-owner --same-permissions --numeric-owner --delay-directory-restore -C /; then
                    rolled_back=1
                    echo "[mrm] rollback extract finished from ${'$'}PRE"
                  else
                    echo "[mrm] rollback extract also failed; safety backup kept at ${'$'}BDIR/${'$'}PRE"
                    rollback_fail=1
                  fi
                else
                  echo "[mrm] safety backup checksum failed; rollback refused, archive kept at ${'$'}BDIR/${'$'}PRE"
                  rollback_fail=1
                fi
              else
                echo "[mrm] no pre-restore safety backup existed (no current paths); removing restored roots"
                rolled_back=1
              fi
              for absent_path in ${'$'}ABSENT_PATHS; do
                if [ -L "/${'$'}absent_path" ]; then
                  echo "[mrm] rollback refused to remove symlink: /${'$'}absent_path"
                  rollback_fail=1
                elif [ -e "/${'$'}absent_path" ]; then
                  rm -rf "/${'$'}absent_path" || rollback_fail=1
                fi
              done
              rm -f /mrm-backup-manifest.txt
              restart_services || rollback_fail=1
              compose_up || rollback_fail=1
              [ "${'$'}rolled_back" = 1 ] && [ "${'$'}rollback_fail" = 0 ]
            }
            stop_fail=0
            for svc in ${'$'}ACTIVE_SERVICES; do
              systemctl stop "${'$'}svc" 2>/dev/null || stop_fail=1
              if systemctl is-active --quiet "${'$'}svc" 2>/dev/null; then
                echo "[mrm] service still active after stop: ${'$'}svc"
                stop_fail=1
              fi
            done
            for dir in ${'$'}COMPOSE_DIRS; do
              (cd "${'$'}dir" && docker compose stop) || { echo "[mrm] compose stop failed in ${'$'}dir"; stop_fail=1; }
            done
            if [ "${'$'}stop_fail" -ne 0 ]; then
              echo "[mrm] could not stop everything that was running; restore aborted before extract"
              restart_services || echo "[mrm] some services did not restart after abort; check them yourself"
              compose_up || echo "[mrm] some compose stacks did not come back after abort; check them yourself"
              exit 23
            fi
            # Preserve owner and mode from the archive (numeric
            # owner, so a container uid is not remapped by name):
            # the entry validation above already refused
            # links/devices/setuid, and the old owner/mode-stripping
            # flags left every restored file root-owned 600/700.
            tar -xzf "${'$'}ARCH" --same-owner --same-permissions --numeric-owner --delay-directory-restore -C /
            tar_code=${'$'}?
            if [ "${'$'}tar_code" -ne 0 ]; then
              echo "[mrm] extract failed: ${'$'}tar_code; rolling back from the pre-restore safety backup"
              if rollback_restore; then
                echo "[mrm] restore failed and was rolled back"
              else
                echo "[mrm] restore failed and rollback did not complete"
              fi
              exit 20
            fi
            rm -f /mrm-backup-manifest.txt
            if ! restart_services; then
              echo "[mrm] restore extracted but a previously running service did not restart; rolling back"
              rollback_restore || echo "[mrm] rollback did not complete; check services yourself"
              exit 21
            fi
            if ! compose_up; then
              echo "[mrm] restore extracted but a previously running compose stack did not come back; rolling back"
              rollback_restore || echo "[mrm] rollback did not complete; check compose stacks yourself"
              exit 22
            fi
            echo "[mrm] restore finished; check the panel/tunnels yourself, Docker volumes were not restored"
        """.trimIndent()
    }

    /**
     * Schedule body: installs /usr/local/lib/mrm/backup.sh (the same
     * create body over all targets, with retention pruning), a
     * systemd service+timer, and optionally the stored passphrase.
     * OFF removes the timer and the stored passphrase.
     */
    fun scheduleBody(schedule: BackupSchedule, keepCount: Int, encrypted: Boolean): String {
        val keep = keepCount.coerceIn(1, 90)
        if (schedule == BackupSchedule.OFF) {
            return """
                systemctl disable --now mrm-backup.timer 2>/dev/null || true
                rm -f /etc/systemd/system/mrm-backup.timer /etc/systemd/system/mrm-backup.service
                rm -f $SCHEDULED_PASS_PATH
                systemctl daemon-reload || exit 11
                echo "[mrm] scheduled backup off; existing archives kept"
            """.trimIndent()
        }
        val backupScript = "#!/bin/bash\numask 077\nset -u\n" + createBody(
            BackupCatalog.targets,
            encrypted = encrypted,
            passFile = SCHEDULED_PASS_PATH,
            pruneFromConf = true
        ) + "\n"
        val encoded = Base64.getEncoder()
            .encodeToString(backupScript.toByteArray(Charsets.UTF_8))
        return """
            mkdir -p /usr/local/lib/mrm || exit 11
            printf '%s' '$encoded' | base64 -d > /usr/local/lib/mrm/backup.sh || exit 12
            chmod 700 /usr/local/lib/mrm/backup.sh
            printf 'KEEP=%s\n' '$keep' > /etc/mrm-backup.conf
            chmod 600 /etc/mrm-backup.conf
            ${if (encrypted) """
            [ -s "${'$'}MRM_PASS_FILE" ] || { echo "[mrm] passphrase file missing"; exit 13; }
            install -m 600 "${'$'}MRM_PASS_FILE" $SCHEDULED_PASS_PATH || exit 14
            echo "[mrm] passphrase stored root-only at $SCHEDULED_PASS_PATH"
            """.trimIndent() else """
            rm -f $SCHEDULED_PASS_PATH
            """.trimIndent()}
            cat > /etc/systemd/system/mrm-backup.service <<'UNIT_EOF'
            [Unit]
            Description=MRM scheduled backup
            After=network.target
            [Service]
            Type=oneshot
            ExecStart=/bin/bash /usr/local/lib/mrm/backup.sh
            UNIT_EOF
            cat > /etc/systemd/system/mrm-backup.timer <<'UNIT_EOF'
            [Unit]
            Description=MRM scheduled backup timer
            [Timer]
            OnCalendar=${schedule.onCalendar}
            Persistent=true
            Unit=mrm-backup.service
            [Install]
            WantedBy=timers.target
            UNIT_EOF
            systemctl daemon-reload || exit 15
            systemctl enable --now mrm-backup.timer || exit 16
            systemctl list-timers mrm-backup.timer --no-pager 2>/dev/null | head -n 4 || true
            echo "[mrm] scheduled backup ${schedule.id}, keep $keep"
        """.trimIndent()
    }

    /** Detached wrapper, same shape as maintenance: self-elevating,
     *  status + log files; the passphrase lives inside the private
     *  run directory (F-02) and is removed with it. */
    fun script(op: BackupOp, body: String): String = """
        #!/bin/bash
        umask 077
        MRM_PASS_FILE="${'$'}(dirname "${'$'}0")/pass"; export MRM_PASS_FILE
        if [ "${'$'}(id -u)" != "0" ]; then
          sudo -n bash "${'$'}0" "${'$'}@"
          code=${'$'}?
          if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(op)} 2>/dev/null; case "${'$'}0" in /tmp/.mrm-run.*/script.sh) rm -rf "${'$'}(dirname "${'$'}0")";; esac; fi
          exit ${'$'}code
        fi
        echo running > ${statusPath(op)}
        finish() {
          code=${'$'}?
          case "${'$'}0" in /tmp/.mrm-run.*/script.sh) rm -rf "${'$'}(dirname "${'$'}0")";; esac
          if [ "${'$'}code" -eq 0 ]; then echo done > ${statusPath(op)}; else echo "failed:${'$'}code" > ${statusPath(op)}; fi
        }
        trap finish EXIT
        {
          echo "[mrm] backup ${op.id} started"
          (
        $body
          )
          code=${'$'}?
          echo "[mrm] exit code: ${'$'}code"
          exit ${'$'}code
        } >> ${logPath(op)} 2>&1
    """.trimIndent()

    /**
     * Uploads the (secret-free) script base64 in the command and
     * launches detached. The passphrase, when present, travels only
     * on stdin and lands in the 0600 file inside the private run
     * directory; without one no passphrase file exists and stdin
     * stays empty.
     */
    fun launchSpec(op: BackupOp, body: String, passphrase: String? = null): LaunchSpec {
        val encoded = Base64.getEncoder()
            .encodeToString(script(op, body).toByteArray(Charsets.UTF_8))
        val passPart = if (passphrase.isNullOrEmpty()) {
            ""
        } else {
            " && ${exclusiveStdinSecretFile("\"\$run_dir/pass\"")}"
        }
        // F-02: script and passphrase in a unique private run
        // directory; fixed status/log paths are replaced
        // fail-closed, never truncated in place.
        return LaunchSpec(
            privateDetachedLaunch(
                encoded, statusPath(op), logPath(op),
                secretSetup = passPart
            ),
            passphrase.orEmpty().toByteArray(Charsets.UTF_8)
        )
    }

    fun pollCommand(op: BackupOp): String =
        "cat ${statusPath(op)} 2>/dev/null; echo ---LOG---; tail -n 60 ${logPath(op)} 2>/dev/null"

    fun parseProgress(output: String): PasarGuardInstall.InstallProgress =
        PasarGuardInstall.parseProgress(output)

    fun deleteCommand(name: String): String {
        require(BackupNames.isValid(name)) { "invalid backup name" }
        return "rm -f $BACKUP_DIR/$name $BACKUP_DIR/$name.sha256 2>/dev/null" +
            " || sudo -n rm -f $BACKUP_DIR/$name $BACKUP_DIR/$name.sha256" +
            "; echo deleted"
    }

    fun chunkCount(sizeBytes: Long): Int =
        if (sizeBytes <= 0) 0
        else minOf(
            (sizeBytes - 1) / DOWNLOAD_CHUNK_BYTES + 1,
            Int.MAX_VALUE.toLong()
        ).toInt()

    /** One base64 chunk of a backup file; the app reassembles chunks
     *  in order. Chunked because one SSH exec is capped at 30s. */
    fun downloadChunkCommand(name: String, index: Int): String {
        require(BackupNames.isValid(name)) { "invalid backup name" }
        require(index >= 0) { "invalid chunk index" }
        val file = "$BACKUP_DIR/$name"
        return "if [ -r $file ]; then dd if=$file bs=$DOWNLOAD_CHUNK_BYTES skip=$index count=1 2>/dev/null;" +
            " else sudo -n dd if=$file bs=$DOWNLOAD_CHUNK_BYTES skip=$index count=1 2>/dev/null; fi | base64 -w0"
    }

    /** Append one base64 chunk of an uploaded archive to a temp file. */
    fun uploadChunkCommand(name: String, base64Chunk: String, first: Boolean): String {
        require(BackupNames.isValid(name)) { "invalid backup name" }
        require(base64Chunk.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' }) {
            "invalid base64 chunk"
        }
        val redirect = if (first) ">" else ">>"
        val guard = if (first) "umask 077 && [ ! -L /tmp/$name.part ] && " else ""
        return guard +
            "printf '%s' '$base64Chunk' | base64 -d $redirect /tmp/$name.part && echo ok"
    }

    /** Byte size of the staged upload, so a truncated archive is never finalized. */
    fun tempSizeCommand(name: String): String {
        require(BackupNames.isValid(name)) { "invalid backup name" }
        return "if [ -L /tmp/$name.part ]; then echo symlink; exit 12; fi; " +
            "if [ ! -f /tmp/$name.part ]; then echo missing; exit 20; fi; " +
            "printf 'size=%s\\n' \"\$(stat -c %s /tmp/$name.part)\""
    }

    /** Deletes a staged upload after a failed or cancelled transfer. */
    fun cleanupUploadCommand(name: String): String {
        require(BackupNames.isValid(name)) { "invalid backup name" }
        return "rm -f /tmp/$name.part && echo cleaned"
    }

    /**
     * Move a fully uploaded archive into the backup dir, root-owned.
     *
     * Phase 2.1 (D5): /tmp and the backup directory are usually different
     * filesystems, so `install` there is a *copy* — an interruption used to be
     * able to leave a truncated file under the final backup name. The archive is
     * now copied into a hidden staging name **inside the destination
     * directory**, its byte count is verified there, and only then renamed with
     * `mv`, which is atomic because both names are on the same filesystem.
     * Failure at any step removes the staging file, and the staging name never
     * matches the backup listing/retention patterns (`mrm-backup-*.tar.gz`).
     */
    fun finalizeUploadCommand(name: String): String {
        require(BackupNames.isValid(name)) { "invalid backup name" }
        return """
            part=/tmp/$name.part
            final=$BACKUP_DIR/$name
            side=$BACKUP_DIR/$name.sha256
            stage=$BACKUP_DIR/.$name.staging
            size_of() { stat -c %s -- "${'$'}1" 2>/dev/null; }
            if [ -L "${'$'}part" ]; then echo symlink; exit 12; fi
            if [ ! -s "${'$'}part" ]; then echo empty; exit 11; fi
            if [ -e "${'$'}final" ] || [ -L "${'$'}final" ] || [ -e "${'$'}side" ] || [ -L "${'$'}side" ] ||
               sudo -n test -e "${'$'}final" 2>/dev/null || sudo -n test -L "${'$'}final" 2>/dev/null ||
               sudo -n test -e "${'$'}side" 2>/dev/null || sudo -n test -L "${'$'}side" 2>/dev/null; then
              echo exists; exit 12
            fi
            if mkdir -p "$BACKUP_DIR" 2>/dev/null && install -m 600 "${'$'}part" "${'$'}stage" 2>/dev/null; then
              want=${'$'}(size_of "${'$'}part") || { rm -f "${'$'}stage"; exit 23; }
              got=${'$'}(size_of "${'$'}stage") || { rm -f "${'$'}stage"; exit 23; }
              if [ "${'$'}want" != "${'$'}got" ]; then rm -f "${'$'}stage"; echo partial; exit 14; fi
              if mv -f "${'$'}stage" "${'$'}final"; then
                (cd "$BACKUP_DIR" && sha256sum "$name" > ".$name.sha256.part" && mv ".$name.sha256.part" "$name.sha256") || exit 13
                chmod 600 "${'$'}side" || exit 13
                rm -f "${'$'}part"
                echo done
                exit 0
              fi
              rm -f "${'$'}stage"
              exit 23
            fi
            ok=1
            sudo -n mkdir -p "$BACKUP_DIR" && sudo -n chmod 700 "$BACKUP_DIR" || ok=0
            [ "${'$'}ok" = 1 ] && { sudo -n install -m 600 "${'$'}part" "${'$'}stage" || ok=0; }
            if [ "${'$'}ok" = 1 ]; then
              want=${'$'}(size_of "${'$'}part")
              got=${'$'}(sudo -n stat -c %s -- "${'$'}stage" 2>/dev/null)
              [ -n "${'$'}want" ] && [ "${'$'}want" = "${'$'}got" ] || ok=0
            fi
            [ "${'$'}ok" = 1 ] && { sudo -n mv -f "${'$'}stage" "${'$'}final" || ok=0; }
            if [ "${'$'}ok" = 1 ]; then
              sudo -n sh -c 'cd "${'$'}1" && sha256sum "${'$'}2" > ".${'$'}2.sha256.part" && mv ".${'$'}2.sha256.part" "${'$'}2.sha256" && chmod 600 "${'$'}2.sha256"' _ "$BACKUP_DIR" "$name" || ok=0
            fi
            if [ "${'$'}ok" = 1 ]; then
              rm -f "${'$'}part"
              echo done
            else
              sudo -n rm -f "${'$'}stage" 2>/dev/null
              echo failed
              exit 15
            fi
        """.trimIndent()
    }

}
