package com.mrm.server.model

import java.util.Base64

enum class RemoteEntryKind { DIRECTORY, FILE, SYMLINK, OTHER }

data class RemoteEntry(
    val name: String,
    val kind: RemoteEntryKind,
    val sizeBytes: Long,
    val modifiedEpochSeconds: Long,
    val modeOctal: String,
    val owner: String,
    val group: String,
    val ownerId: Long,
    val groupId: Long,
    val readable: Boolean,
    val writable: Boolean,
    val executable: Boolean
) {
    val isDirectory: Boolean get() = kind == RemoteEntryKind.DIRECTORY
    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()
            .takeIf { name.contains('.') && !name.startsWith(".") } ?: ""
}

data class RemoteListing(
    val path: String,
    val homePath: String,
    val uid: Long,
    val groupIds: Set<Long>,
    val sudoAvailable: Boolean,
    val diskTotalKb: Long?,
    val diskUsedKb: Long?,
    val diskAvailableKb: Long?,
    val entries: List<RemoteEntry>,
    val truncated: Boolean,
    val currentWritable: Boolean = false,
    val privileged: Boolean = false
) {
    val diskPercent: Int?
        get() {
            val total = diskTotalKb ?: return null
            val used = diskUsedKb ?: return null
            if (total <= 0) return null
            return (used * 100 / total).toInt().coerceIn(0, 100)
        }
}

data class RemoteProperties(
    val path: String,
    val kindLabel: String,
    val sizeBytes: Long?,
    val directorySizeBytes: Long?,
    val modeOctal: String,
    val modeSymbolic: String,
    val owner: String,
    val group: String,
    val inode: String,
    val links: Long?,
    val modifiedEpochSeconds: Long?,
    val accessedEpochSeconds: Long?,
    val changedEpochSeconds: Long?,
    val symlinkTarget: String?,
    val filesystem: String?,
    val diskTotalKb: Long?,
    val diskAvailableKb: Long?
)

enum class FileConflictMode { FAIL, REPLACE, KEEP_BOTH }

/**
 * Graphical file-manager model. Every path/name that reaches SSH is
 * shell-quoted; listing records are NUL-delimited with the filename as
 * the last field, so spaces, tabs and newlines in names survive.
 */
object FileManager {
    const val MAX_ENTRIES = 2_000
    const val DOWNLOAD_CHUNK_BYTES = 512 * 1024
    const val UPLOAD_CHUNK_BYTES = 48 * 1024
    const val MAX_PRIVILEGED_UPLOAD_BYTES = 100L * 1024 * 1024

    fun normalizePath(path: String): String? {
        if (path.contains('\u0000')) return null
        val raw = path.trim()
        if (raw.isEmpty()) return null
        if (raw == "~") return "~"
        if (raw.startsWith("~/")) {
            val rest = normalizeAbsolute("/" + raw.removePrefix("~/")) ?: return null
            return if (rest == "/") "~" else "~$rest"
        }
        return normalizeAbsolute(raw)
    }

    private fun normalizeAbsolute(path: String): String? {
        if (!path.startsWith("/")) return null
        val parts = mutableListOf<String>()
        for (part in path.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return "/" + parts.joinToString("/")
    }

    fun joinPath(directory: String, name: String): String? {
        val dir = normalizePath(directory) ?: return null
        if (validateName(name) != null) return null
        return when (dir) {
            "/" -> "/$name"
            "~" -> "~/$name"
            else -> "$dir/$name"
        }
    }

    /** Join an existing entry name (spaces at the edges are legal). */
    fun joinExistingPath(directory: String, name: String): String? {
        val dir = normalizePath(directory) ?: return null
        if (name.isEmpty() || name == "." || name == ".." ||
            '/' in name || '\u0000' in name
        ) return null
        return when (dir) {
            "/" -> "/$name"
            "~" -> "~/$name"
            else -> "$dir/$name"
        }
    }

    private val protectedPaths = setOf(
        "/", "/bin", "/boot", "/dev", "/etc", "/home", "/lib", "/lib64",
        "/proc", "/root", "/run", "/sbin", "/sys", "/usr", "/var"
    )

    fun isProtectedPath(path: String): Boolean =
        normalizePath(path) in protectedPaths

    fun parentPath(path: String): String? {
        val normalized = normalizePath(path) ?: return null
        if (normalized == "/" || normalized == "~") return null
        if (normalized.startsWith("~/")) {
            val rest = normalized.removePrefix("~/")
            return if ('/' !in rest) "~" else "~/" + rest.substringBeforeLast('/')
        }
        val parent = normalized.substringBeforeLast('/', "")
        return parent.ifEmpty { "/" }
    }

    fun baseName(path: String): String {
        val normalized = normalizePath(path) ?: return path
        if (normalized == "/") return "/"
        if (normalized == "~") return "~"
        return normalized.substringAfterLast('/')
    }

    /** Returns a Persian validation error, or null when the name is safe. */
    fun validateName(name: String): String? = when {
        name.isBlank() -> "نام را وارد کن."
        name != name.trim() -> "نام نباید با فاصله شروع یا تمام شود."
        name == "." || name == ".." -> "این نام مجاز نیست."
        '/' in name || '\u0000' in name -> "نام نباید اسلش داشته باشد."
        name.toByteArray(Charsets.UTF_8).size > 255 -> "نام بیش از حد طولانی است."
        else -> null
    }

    fun breadcrumbs(path: String, homePath: String): List<Pair<String, String>> {
        val normalized = normalizePath(path) ?: return listOf("خانه" to "~")
        if (normalized == "~") return listOf("خانه" to "~")
        val home = normalizePath(homePath)
        val crumbs = mutableListOf<Pair<String, String>>()
        var remaining = normalized
        if (home != null && home != "/" &&
            (normalized == home || normalized.startsWith("$home/"))
        ) {
            crumbs += "خانه" to home
            if (normalized == home) return crumbs
            remaining = normalized.removePrefix("$home/")
            var current = home
            for (part in remaining.split('/').filter { it.isNotEmpty() }) {
                current = if (current == "/") "/$part" else "$current/$part"
                crumbs += part to current
            }
            return crumbs
        }
        crumbs += "ریشه" to "/"
        var current = ""
        for (part in normalized.split('/').filter { it.isNotEmpty() }) {
            current += "/$part"
            crumbs += part to current
        }
        return crumbs
    }

    fun isInside(child: String, parent: String): Boolean {
        val c = normalizePath(child) ?: return false
        val p = normalizePath(parent) ?: return false
        return c == p || c.startsWith(if (p == "/") "/" else "$p/")
    }

    private fun privileged(script: String, useSudo: Boolean): String =
        if (useSudo) "sudo -n /bin/bash -c ${shellQuote(script)}"
        else "/bin/bash -c ${shellQuote(script)}"

    private fun expandHome(variable: String): String = """
        case "${'$'}$variable" in
          "~") $variable="${'$'}HOME" ;;
          "~/"*) $variable="${'$'}HOME/${'$'}{$variable#~/}" ;;
        esac
    """.trimIndent()

    fun listCommand(path: String, useSudo: Boolean = false): String {
        val normalized = requireNotNull(normalizePath(path)) { "invalid path" }
        val script = """
            dir=${shellQuote(normalized)}
            case "${'$'}dir" in
              "~") dir="${'$'}HOME" ;;
              "~/"*) dir="${'$'}HOME/${'$'}{dir#~/}" ;;
            esac
            find . -maxdepth 0 -printf '' >/dev/null 2>&1 || { echo 'GNU find is required' >&2; exit 24; }
            printf 'x\0' | head -z -n 1 >/dev/null 2>&1 || { echo 'GNU head is required' >&2; exit 24; }
            [ -d "${'$'}dir" ] || exit 20
            cd -- "${'$'}dir" || exit 21
            canonical=${'$'}PWD
            printf 'MRM_FILES_V1\n'
            printf 'path_b64=%s\n' "${'$'}(printf %s "${'$'}canonical" | base64 -w0)"
            printf 'home_b64=%s\n' "${'$'}(printf %s "${'$'}HOME" | base64 -w0)"
            printf 'uid=%s\n' "${'$'}(id -u)"
            printf 'groups=%s\n' "${'$'}(id -G)"
            if sudo -n true 2>/dev/null; then echo 'sudo=1'; else echo 'sudo=0'; fi
            if [ -w . ]; then echo 'writable=1'; else echo 'writable=0'; fi
            df -Pk -- "${'$'}canonical" 2>/dev/null | awk 'NR==2 {print "disk_total_kb=" ${'$'}(NF-4); print "disk_used_kb=" ${'$'}(NF-3); print "disk_available_kb=" ${'$'}(NF-2)}'
            printf 'ENTRIES\n'
            find . -mindepth 1 -maxdepth 1 -printf '%y\t%s\t%T@\t%m\t%U\t%G\t%u\t%g\t%f\0' 2>/dev/null | head -z -n ${MAX_ENTRIES + 1}
            exit 0
        """.trimIndent()
        return privileged(script, useSudo)
    }

    fun parseListing(output: String, privileged: Boolean = false): RemoteListing? {
        val marker = "\nENTRIES\n"
        val markerAt = output.indexOf(marker)
        if (!output.startsWith("MRM_FILES_V1\n") || markerAt < 0) return null
        val header = output.substring(0, markerAt)
            .lineSequence()
            .mapNotNull { line ->
                val eq = line.indexOf('=')
                if (eq <= 0) null else line.substring(0, eq) to line.substring(eq + 1)
            }
            .toMap()
        fun b64(key: String): String? = header[key]?.let {
            runCatching { String(Base64.getDecoder().decode(it), Charsets.UTF_8) }.getOrNull()
        }
        val path = b64("path_b64") ?: return null
        val home = b64("home_b64") ?: path
        val uid = header["uid"]?.toLongOrNull() ?: -1L
        val groups = header["groups"].orEmpty().split(' ')
            .mapNotNull { it.toLongOrNull() }.toSet()
        val records = output.substring(markerAt + marker.length)
            .split('\u0000')
            .filter { it.isNotEmpty() }
        val entries = records.take(MAX_ENTRIES).mapNotNull { record ->
            val fields = record.split('\t', limit = 9)
            if (fields.size < 9) return@mapNotNull null
            val name = fields[8]
            if (name.isEmpty() || name == "." || name == "..") return@mapNotNull null
            val mode = fields[3]
            val ownerId = fields[6].toLongOrNull() ?: -1L
            val groupId = fields[7].toLongOrNull() ?: -1L
            val access = accessBits(mode, uid, groups, ownerId, groupId)
            RemoteEntry(
                name = name,
                kind = when (fields[0]) {
                    "d" -> RemoteEntryKind.DIRECTORY
                    "f" -> RemoteEntryKind.FILE
                    "l" -> RemoteEntryKind.SYMLINK
                    else -> RemoteEntryKind.OTHER
                },
                sizeBytes = fields[1].toLongOrNull()?.coerceAtLeast(0) ?: 0L,
                modifiedEpochSeconds = fields[2].substringBefore('.')
                    .toLongOrNull()?.coerceAtLeast(0) ?: 0L,
                modeOctal = mode,
                owner = fields[4],
                group = fields[5],
                ownerId = ownerId,
                groupId = groupId,
                readable = access and 4 != 0,
                writable = access and 2 != 0,
                executable = access and 1 != 0
            )
        }.sortedWith(
            compareBy<RemoteEntry> { if (it.isDirectory) 0 else 1 }
                .thenBy { it.name.lowercase() }
        )
        return RemoteListing(
            path = path,
            homePath = home,
            uid = uid,
            groupIds = groups,
            sudoAvailable = header["sudo"] == "1",
            diskTotalKb = header["disk_total_kb"]?.toLongOrNull(),
            diskUsedKb = header["disk_used_kb"]?.toLongOrNull(),
            diskAvailableKb = header["disk_available_kb"]?.toLongOrNull(),
            entries = entries,
            truncated = records.size > MAX_ENTRIES,
            // Privileged listing runs as root, so its writable bit says
            // nothing about the login user; UI must keep using sudo.
            currentWritable = !privileged && header["writable"] == "1",
            privileged = privileged
        )
    }

    private fun accessBits(
        modeOctal: String,
        uid: Long,
        groups: Set<Long>,
        ownerId: Long,
        groupId: Long
    ): Int {
        if (uid == 0L) return 7
        val mode = modeOctal.toIntOrNull(8) ?: return 0
        return when {
            uid == ownerId -> (mode shr 6) and 7
            groupId in groups -> (mode shr 3) and 7
            else -> mode and 7
        }
    }

    fun propertiesCommand(path: String, useSudo: Boolean = false): String {
        val normalized = requireNotNull(normalizePath(path)) { "invalid path" }
        val script = """
            p=${shellQuote(normalized)}
            ${expandHome("p")}
            case "${'$'}p" in
              "~") p="${'$'}HOME" ;;
              "~/"*) p="${'$'}HOME/${'$'}{p#~/}" ;;
            esac
            [ -e "${'$'}p" ] || [ -L "${'$'}p" ] || exit 20
            printf 'MRM_PROPERTIES_V1\n'
            printf 'path_b64=%s\n' "${'$'}(printf %s "${'$'}p" | base64 -w0)"
            stat -c 'kind=%F
            size=%s
            mode=%a
            symbolic=%A
            owner=%U
            group=%G
            inode=%i
            links=%h
            modified=%Y
            accessed=%X
            changed=%Z' -- "${'$'}p" || exit 21
            if [ -L "${'$'}p" ]; then
              printf 'target_b64=%s\n' "${'$'}(printf %s "${'$'}(readlink -- "${'$'}p")" | base64 -w0)"
            fi
            if [ -d "${'$'}p" ] && [ ! -L "${'$'}p" ]; then
              size=${'$'}(timeout 8s du -sb -- "${'$'}p" 2>/dev/null | awk '{print ${'$'}1}')
              [ -n "${'$'}size" ] && printf 'directory_size=%s\n' "${'$'}size"
            fi
            df -Pk -- "${'$'}p" 2>/dev/null | awk 'NR==2 {fs=${'$'}1; for (i=2;i<=NF-5;i++) fs=fs" "${'$'}i; print "filesystem=" fs; print "disk_total_kb=" ${'$'}(NF-4); print "disk_available_kb=" ${'$'}(NF-2)}'
            exit 0
        """.trimIndent()
        return privileged(script, useSudo)
    }

    fun parseProperties(output: String): RemoteProperties? {
        if (!output.startsWith("MRM_PROPERTIES_V1\n")) return null
        val values = output.lineSequence().mapNotNull { line ->
            val eq = line.indexOf('=')
            if (eq <= 0) null else line.substring(0, eq) to line.substring(eq + 1)
        }.toMap()
        fun b64(key: String): String? = values[key]?.let {
            runCatching { String(Base64.getDecoder().decode(it), Charsets.UTF_8) }.getOrNull()
        }
        val path = b64("path_b64") ?: return null
        return RemoteProperties(
            path = path,
            kindLabel = when (values["kind"]) {
                "directory" -> "پوشه"
                "regular file", "regular empty file" -> "فایل"
                "symbolic link" -> "پیوند نمادین"
                else -> values["kind"] ?: "نامشخص"
            },
            sizeBytes = values["size"]?.toLongOrNull(),
            directorySizeBytes = values["directory_size"]?.toLongOrNull(),
            modeOctal = values["mode"] ?: "—",
            modeSymbolic = values["symbolic"] ?: "—",
            owner = values["owner"] ?: "—",
            group = values["group"] ?: "—",
            inode = values["inode"] ?: "—",
            links = values["links"]?.toLongOrNull(),
            modifiedEpochSeconds = values["modified"]?.toLongOrNull(),
            accessedEpochSeconds = values["accessed"]?.toLongOrNull(),
            changedEpochSeconds = values["changed"]?.toLongOrNull(),
            symlinkTarget = b64("target_b64"),
            filesystem = values["filesystem"],
            diskTotalKb = values["disk_total_kb"]?.toLongOrNull(),
            diskAvailableKb = values["disk_available_kb"]?.toLongOrNull()
        )
    }

    fun mkdirCommand(parent: String, name: String, useSudo: Boolean): String {
        val target = requireNotNull(joinPath(parent, name)) { "invalid folder name" }
        val script = """
            p=${shellQuote(target)}
            ${expandHome("p")}
            mkdir -- "${'$'}p" && printf 'done\n'
        """.trimIndent()
        return privileged(script, useSudo)
    }

    fun renameCommand(source: String, newName: String, useSudo: Boolean): String {
        val normalized = requireNotNull(normalizePath(source)) { "invalid source" }
        require(normalized != "~" && !isProtectedPath(normalized)) {
            "protected path cannot be renamed"
        }
        val parent = requireNotNull(parentPath(normalized)) { "invalid parent" }
        val target = requireNotNull(joinPath(parent, newName)) { "invalid name" }
        val script = """
            src=${shellQuote(normalized)}
            dest=${shellQuote(target)}
            ${expandHome("src")}
            ${expandHome("dest")}
            [ -e "${'$'}src" ] || [ -L "${'$'}src" ] || exit 20
            if [ -e "${'$'}dest" ] || [ -L "${'$'}dest" ]; then exit 17; fi
            mv -- "${'$'}src" "${'$'}dest" && printf 'done\n'
        """.trimIndent()
        return privileged(script, useSudo)
    }

    fun deleteCommand(path: String, useSudo: Boolean): String {
        val normalized = requireNotNull(normalizePath(path)) { "invalid path" }
        require(normalized != "~" && !isProtectedPath(normalized)) {
            "protected path cannot be deleted"
        }
        val script = """
            p=${shellQuote(normalized)}
            ${expandHome("p")}
            case "${'$'}p" in
              "/"|"//"|"") exit 19 ;;
            esac
            [ -e "${'$'}p" ] || [ -L "${'$'}p" ] || exit 20
            rm -rf -- "${'$'}p" && printf 'done\n'
        """.trimIndent()
        return privileged(script, useSudo)
    }

    fun copyMoveCommand(
        source: String,
        destinationDirectory: String,
        move: Boolean,
        conflict: FileConflictMode,
        useSudo: Boolean
    ): String {
        val src = requireNotNull(normalizePath(source)) { "invalid source" }
        val destDir = requireNotNull(normalizePath(destinationDirectory)) {
            "invalid destination"
        }
        require(src != "~" && !(move && isProtectedPath(src))) {
            "protected path cannot be moved"
        }
        require(!isProtectedPath(joinExistingPath(destDir, baseName(src)) ?: "")) {
            "protected path cannot be replaced"
        }
        val script = transferScript(
            sourceExpression = shellQuote(src),
            destinationDirectoryExpression = shellQuote(destDir),
            move = move,
            conflict = conflict,
            sourceIsUploadTemp = false
        )
        return privileged(script, useSudo)
    }

    fun finalizeUploadCommand(
        tempPath: String,
        destinationDirectory: String,
        fileName: String,
        conflict: FileConflictMode,
        useSudo: Boolean
    ): String {
        val temp = requireNotNull(normalizePath(tempPath)) { "invalid temp path" }
        val destDir = requireNotNull(normalizePath(destinationDirectory)) {
            "invalid destination"
        }
        require(validateName(fileName) == null) { "invalid file name" }
        require(!isProtectedPath(joinExistingPath(destDir, fileName) ?: "")) {
            "protected path cannot be replaced"
        }
        val script = transferScript(
            sourceExpression = shellQuote(temp),
            destinationDirectoryExpression = shellQuote(destDir),
            move = true,
            conflict = conflict,
            sourceIsUploadTemp = true,
            destinationName = fileName
        )
        return privileged(script, useSudo)
    }

    private fun transferScript(
        sourceExpression: String,
        destinationDirectoryExpression: String,
        move: Boolean,
        conflict: FileConflictMode,
        sourceIsUploadTemp: Boolean,
        destinationName: String? = null
    ): String {
        val nameAssignment = if (destinationName == null) {
            "base=\${src##*/}"
        } else {
            "base=${shellQuote(destinationName)}"
        }
        val keepBothBlock = """
            stem=${'$'}base
            ext=
            case "${'$'}base" in
              .*.*)
                stem=${'$'}{base%.*}
                ext=.${'$'}{base##*.}
                ;;
              .*) ;;
              *.*)
                stem=${'$'}{base%.*}
                ext=.${'$'}{base##*.}
                ;;
            esac
            candidate="${'$'}dest_dir/${'$'}stem (کپی)${'$'}ext"
            n=2
            while [ -e "${'$'}candidate" ] || [ -L "${'$'}candidate" ]; do
              candidate="${'$'}dest_dir/${'$'}stem (کپی ${'$'}n)${'$'}ext"
              n=${'$'}((n + 1))
            done
            dest=${'$'}candidate
            if [ "${'$'}(printf %s "${'$'}{dest##*/}" | wc -c)" -gt 255 ]; then exit 25; fi
        """.trimIndent()
        val allowSame = if (!move && conflict == FileConflictMode.KEEP_BOTH) 1 else 0
        return """
            src=$sourceExpression
            dest_dir=$destinationDirectoryExpression
            ${expandHome("src")}
            ${expandHome("dest_dir")}
            [ -e "${'$'}src" ] || [ -L "${'$'}src" ] || exit 20
            [ -d "${'$'}dest_dir" ] || exit 21
            dest_dir=${'$'}(cd -- "${'$'}dest_dir" && pwd -P) || exit 21
            $nameAssignment
            dest="${'$'}dest_dir/${'$'}base"
            src_parent=${'$'}(cd -- "${'$'}(dirname -- "${'$'}src")" && pwd -P) || exit 20
            src_resolved="${'$'}src_parent/${'$'}{src##*/}"
            if [ "${'$'}src_resolved" = "${'$'}dest" ] && [ $allowSame -eq 0 ]; then exit 19; fi
            if [ -d "${'$'}src" ] && [ ! -L "${'$'}src" ] && [ ${if (sourceIsUploadTemp) "0" else "1"} -eq 1 ]; then
              src_canonical=${'$'}(cd -- "${'$'}src" && pwd -P) || exit 20
              case "${'$'}dest_dir/" in
                "${'$'}src_canonical"/*) exit 18 ;;
              esac
              if [ "${'$'}dest_dir" = "${'$'}src_canonical" ] && [ $allowSame -eq 0 ]; then exit 19; fi
            fi
            if [ -e "${'$'}dest" ] || [ -L "${'$'}dest" ]; then
              case "${conflict.name}" in
                FAIL) exit 17 ;;
                KEEP_BOTH)
                  $keepBothBlock
                  ;;
              esac
            fi
            staging="${'$'}dest_dir/.mrm-stage-${'$'}${'$'}-${'$'}(date +%s%N)"
            backup="${'$'}dest_dir/.mrm-backup-${'$'}${'$'}-${'$'}(date +%s%N)"
            cleanup_stage() { rm -rf -- "${'$'}staging"; }
            trap cleanup_stage EXIT
            if [ ${if (sourceIsUploadTemp) "1" else "0"} -eq 1 ]; then
              mv -- "${'$'}src" "${'$'}staging" || exit 23
            else
              cp -a -- "${'$'}src" "${'$'}staging" || exit 23
            fi
            # Re-check after staging: a destination created meanwhile
            # must not turn the final mv into "move into that folder".
            if [ -e "${'$'}dest" ] || [ -L "${'$'}dest" ]; then
              case "${conflict.name}" in
                FAIL) exit 17 ;;
                KEEP_BOTH)
                  $keepBothBlock
                  ;;
                REPLACE)
                  old_mode=${'$'}(stat -c %a -- "${'$'}dest" 2>/dev/null || true)
                  old_owner=${'$'}(stat -c %u:%g -- "${'$'}dest" 2>/dev/null || true)
                  [ -n "${'$'}old_mode" ] && chmod "${'$'}old_mode" "${'$'}staging" 2>/dev/null || true
                  [ -n "${'$'}old_owner" ] && chown "${'$'}old_owner" "${'$'}staging" 2>/dev/null || true
                  mv -- "${'$'}dest" "${'$'}backup" || exit 22
                  ;;
              esac
            fi
            if ! mv -- "${'$'}staging" "${'$'}dest"; then
              if [ -e "${'$'}backup" ] || [ -L "${'$'}backup" ]; then
                mv -- "${'$'}backup" "${'$'}dest" 2>/dev/null || true
              fi
              exit 23
            fi
            trap - EXIT
            rm -rf -- "${'$'}backup"
            if [ ${if (move && !sourceIsUploadTemp) "1" else "0"} -eq 1 ]; then
              rm -rf -- "${'$'}src" || exit 26
            fi
            printf 'dest_b64=%s\n' "${'$'}(printf %s "${'$'}dest" | base64 -w0)"
            printf 'done\n'
        """.trimIndent()
    }

    fun parseDestination(output: String): String? =
        output.lineSequence()
            .firstOrNull { it.startsWith("dest_b64=") }
            ?.removePrefix("dest_b64=")
            ?.let {
                runCatching {
                    String(Base64.getDecoder().decode(it), Charsets.UTF_8)
                }.getOrNull()
            }

    fun downloadChunkCommand(
        path: String,
        index: Int,
        useSudo: Boolean
    ): String {
        val normalized = requireNotNull(normalizePath(path)) { "invalid path" }
        require(index >= 0) { "invalid chunk index" }
        val script = """
            set -o pipefail
            p=${shellQuote(normalized)}
            ${expandHome("p")}
            dd if="${'$'}p" bs=$DOWNLOAD_CHUNK_BYTES skip=$index count=1 2>/dev/null | base64 -w0
        """.trimIndent()
        return privileged(script, useSudo)
    }

    fun uploadChunkCommand(
        tempPath: String,
        base64Chunk: String,
        first: Boolean,
        useSudo: Boolean
    ): String {
        val normalized = requireNotNull(normalizePath(tempPath)) { "invalid temp path" }
        require(base64Chunk.all {
            it.isLetterOrDigit() || it == '+' || it == '/' || it == '='
        }) { "invalid base64 chunk" }
        val redirect = if (first) ">" else ">>"
        val script = """
            set -o pipefail
            p=${shellQuote(normalized)}
            ${expandHome("p")}
            printf '%s' '$base64Chunk' | base64 -d $redirect "${'$'}p" && printf 'ok\n'
        """.trimIndent()
        return privileged(script, useSudo)
    }

    /**
     * Phase 2 (CR-01 file-transfer correctness): reports the byte size of an
     * upload temp file. The upload path compares it with the local byte count
     * before finalizing, so a truncated transfer can never be renamed into the
     * destination name — the temp file is deleted instead.
     */
    fun tempSizeCommand(path: String, useSudo: Boolean): String {
        val normalized = requireNotNull(normalizePath(path)) { "invalid temp path" }
        require(baseName(normalized).startsWith(".mrm-upload-")) {
            "refusing to measure a non-upload temp file"
        }
        val script = """
            p=${shellQuote(normalized)}
            ${expandHome("p")}
            [ -f "${'$'}p" ] || exit 20
            s=${'$'}(stat -c %s -- "${'$'}p" 2>/dev/null) || exit 21
            printf 'size=%s\n' "${'$'}s"
        """.trimIndent()
        return privileged(script, useSudo)
    }

    fun removeTempCommand(path: String, useSudo: Boolean): String {
        val normalized = requireNotNull(normalizePath(path)) { "invalid temp path" }
        require(baseName(normalized).startsWith(".mrm-upload-")) {
            "refusing to remove a non-upload temp file"
        }
        val script = """
            p=${shellQuote(normalized)}
            ${expandHome("p")}
            rm -f -- "${'$'}p"
        """.trimIndent()
        return privileged(script, useSudo)
    }
}
