package com.mrm.server.model

import java.util.Base64

enum class PanelAvailability { FULL_INSTALL, PREVIEW_ONLY, MANAGE_ONLY }

data class PanelInfo(
    val id: String,
    val name: String,
    val description: String,
    val availability: PanelAvailability,
    /** Official install command, shown verbatim for preview-only panels. */
    val officialCommand: String?,
    val panelPort: Int?,
    val minRamGb: Int,
    val minDiskGb: Int
) {
    val availabilityLabel: String
        get() = when (availability) {
            PanelAvailability.FULL_INSTALL -> "نصب کامل داخل اپ"
            PanelAvailability.PREVIEW_ONLY -> "پیش‌بررسی و دستور رسمی"
            PanelAvailability.MANAGE_ONLY -> "فقط مدیریت؛ نصب تازه پیشنهاد نمی‌شود"
        }
}

/**
 * Panel catalog. PasarGuard and 3x-ui have full in-app install wizards;
 * the others honestly offer a read-only precheck plus their official
 * install command preview instead of a dead install button. Marzban is
 * manage-only (unmaintained upstream; migration target is PasarGuard).
 * Commands verified against official docs/repos on 2026-12-22.
 */
object PanelCatalog {
    val all: List<PanelInfo> = listOf(
        PanelInfo(
            "pasarguard", "PasarGuard",
            "پنل اصلی فروش؛ نود جدا، گروه و اینباند، چند هسته. داشبورد با SSL روی پورت ۸۰۰۰ است.",
            PanelAvailability.FULL_INSTALL,
            "curl -fsSL https://github.com/PasarGuard/scripts/raw/main/pasarguard.sh -o /tmp/pg.sh && sudo bash /tmp/pg.sh install --database timescaledb",
            8000, 1, 10
        ),
        PanelInfo(
            "3x-ui", "3x-ui",
            "پنل سبک Xray روی همان سرور؛ برای یک سرور تکی ساده است.",
            PanelAvailability.FULL_INSTALL,
            "bash <(curl -Ls https://raw.githubusercontent.com/MHSanaei/3x-ui/master/install.sh)",
            null, 1, 5
        ),
        PanelInfo(
            "s-ui", "S-UI",
            "پنل sing-box؛ پورت پیش‌فرض پنل ۲۰۹۵ و مسیر /app/ است.",
            PanelAvailability.PREVIEW_ONLY,
            "bash <(curl -Ls https://raw.githubusercontent.com/alireza0/s-ui/master/install.sh)",
            2095, 1, 5
        ),
        PanelInfo(
            "rebecca", "Rebecca",
            "پنل هم‌خانوادهٔ PasarGuard با نصب باینری و سرویس systemd؛ داشبورد با SSL روی پورت ۸۰۰۰ است.",
            PanelAvailability.PREVIEW_ONLY,
            "curl -sL https://raw.githubusercontent.com/rebeccapanel/Rebecca/master/scripts/rebecca/rebecca-binary.sh | sudo bash -s -- install --database sqlite",
            8000, 1, 10
        ),
        PanelInfo(
            "marzban", "Marzban",
            "پروژهٔ قدیمی و بدون نگهداری؛ اگر روی سرور هست فقط وضعیتش را نشان می‌دهیم و مسیر درست، مهاجرت به PasarGuard است.",
            PanelAvailability.MANAGE_ONLY,
            null,
            8000, 1, 10
        ),
        PanelInfo(
            "hiddify", "Hiddify",
            "مدیر ضدسانسور همه‌کاره؛ اوبونتو ۲۲٫۰۴ تا ۲۶٫۰۴، حداقل ۱ گیگ رم.",
            PanelAvailability.PREVIEW_ONLY,
            "bash <(curl https://i.hiddify.com/release)",
            null, 1, 10
        ),
        PanelInfo(
            "remnawave", "Remnawave",
            "پنل داکری با ریورس‌پروکسی جدا؛ حداقل ۲ گیگ رم و دامنه لازم دارد.",
            PanelAvailability.PREVIEW_ONLY,
            "mkdir /opt/remnawave && cd /opt/remnawave && curl -o docker-compose.yml https://raw.githubusercontent.com/remnawave/backend/refs/heads/main/docker-compose-prod.yml && curl -o .env https://raw.githubusercontent.com/remnawave/backend/refs/heads/main/.env.sample",
            3000, 2, 20
        )
    )

    fun byId(id: String): PanelInfo? = all.firstOrNull { it.id == id }

    /** Match a detected panel display name (from the stats probe) to catalog. */
    fun byDetectedName(name: String?): PanelInfo? =
        name?.let { detected -> all.firstOrNull { it.name.equals(detected, ignoreCase = true) } }
}

/** Read-only precheck snapshot; null = the server did not report it. */
data class PanelPrecheck(
    val osName: String? = null,
    val arch: String? = null,
    val isRoot: Boolean? = null,
    val passwordlessSudo: Boolean? = null,
    val dockerVersion: String? = null,
    val composeAvailable: Boolean? = null,
    val curlAvailable: Boolean? = null,
    val ramTotalKb: Long? = null,
    val diskFreeKb: Long? = null,
    val listeningPorts: Set<Int> = emptySet(),
    val existingPanels: List<String> = emptyList()
) {
    val canElevate: Boolean get() = isRoot == true || passwordlessSudo == true

    /**
     * Hard blockers for an in-app install. [chosenPort] overrides the
     * catalog port for panels whose port is picked in the wizard (3x-ui).
     * Warnings are separate so the UI can show both honestly instead of
     * one vague failure.
     */
    fun blockers(panel: PanelInfo, chosenPort: Int? = null): List<String> {
        val out = mutableListOf<String>()
        if (existingPanels.any { it.equals(panel.name, ignoreCase = true) }) {
            out += "${panel.name} همین حالا روی این سرور نصب است؛ نصب دوباره انجام نمی‌شود."
        }
        if (!canElevate) {
            out += "کاربر SSH نه root است و نه sudo بدون رمز دارد؛ نصب ممکن نیست."
        }
        if (curlAvailable == false) out += "curl روی سرور نیست و نصب‌کننده به آن نیاز دارد."
        (chosenPort ?: panel.panelPort)?.let { port ->
            if (port in listeningPorts && existingPanels.none { it.equals(panel.name, true) }) {
                out += "پورت پنل (${PersianFormat.isolate(port.toString())}) همین حالا اشغال است؛ پورت دیگری انتخاب کن."
            }
        }
        if (panel.id == "3x-ui") {
            val supportedArch = setOf("x86_64", "amd64", "aarch64", "arm64", "armv7l", "armv6l", "i386", "i686", "s390x")
            if (arch != null && arch.lowercase() !in supportedArch) {
                out += "معماری سرور (${PersianFormat.isolate(arch)}) برای 3x-ui پشتیبانی نمی‌شود."
            }
            if (osName == null) {
                out += "سیستم‌عامل سرور خوانده نشد؛ نصب‌کنندهٔ رسمی 3x-ui به لینوکس شناخته‌شده نیاز دارد."
            }
        }
        diskFreeKb?.let { free ->
            if (free < panel.minDiskGb * 1024L * 1024L) {
                out += "فضای آزاد دیسک کمتر از حداقل ${PersianFormat.isolate(panel.minDiskGb.toString())} گیگ است."
            }
        }
        return out
    }

    fun warnings(panel: PanelInfo): List<String> {
        val out = mutableListOf<String>()
        val others = existingPanels.filterNot { it.equals(panel.name, ignoreCase = true) }
        if (others.isNotEmpty()) {
            out += "پنل دیگری روی سرور هست: ${others.joinToString("، ")}؛ ممکن است پورت‌ها تداخل پیدا کنند."
        }
        ramTotalKb?.let { ram ->
            if (ram < panel.minRamGb * 1024L * 1024L) {
                out += "رم سرور کمتر از حداقل پیشنهادی ${PersianFormat.isolate(panel.minRamGb.toString())} گیگ است؛ نصب کند یا ناپایدار می‌شود."
            }
        }
        // Only Docker-based panels care; 3x-ui/S-UI are native binaries
        // and warning about Docker there was simply wrong on the phone.
        if (dockerVersion == null && panel.id in setOf("pasarguard", "rebecca", "hiddify", "remnawave")) {
            out += "داکر نصب نیست؛ نصب‌کنندهٔ رسمی خودش آن را نصب می‌کند و نصب طولانی‌تر می‌شود."
        }
        return out
    }
}

object PanelPrecheckProbe {
    // Read-only: reads os-release, df, meminfo, listening sockets and the
    // same install paths the stats probe checks. Writes nothing.
    val command: String = """
        LC_ALL=C; export LC_ALL
        os_name=""
        if [ -r /etc/os-release ]; then
          os_name=${'$'}(sed -n 's/^PRETTY_NAME=//p' /etc/os-release | head -n 1 | tr -d '"')
        fi
        printf 'os=%s\n' "${'$'}os_name"
        printf 'arch=%s\n' "${'$'}(uname -m 2>/dev/null)"
        printf 'uid=%s\n' "${'$'}(id -u 2>/dev/null)"
        if sudo -n true 2>/dev/null; then echo 'sudo=1'; else echo 'sudo=0'; fi
        printf 'docker=%s\n' "${'$'}(docker --version 2>/dev/null | head -n 1)"
        if docker compose version >/dev/null 2>&1; then echo 'compose=1'; else echo 'compose=0'; fi
        if command -v curl >/dev/null 2>&1; then echo 'curl=1'; else echo 'curl=0'; fi
        printf 'mem_total_kb=%s\n' "${'$'}(awk '/^MemTotal:/{print ${'$'}2}' /proc/meminfo 2>/dev/null)"
        df -Pk / 2>/dev/null | awk 'NR==2{printf "disk_free_kb=%s\n", ${'$'}4}'
        printf 'ports=%s\n' "${'$'}(ss -tlnH 2>/dev/null | awk '{print ${'$'}4}' | sed 's/.*://' | sort -un | tr '\n' ',' )"
        containers=${'$'}(docker ps --format '{{.Names}}' 2>/dev/null)
        has_container() { printf '%s\n' "${'$'}containers" | grep -qi "${'$'}1"; }
        panels=""
        if [ -d /opt/pasarguard ] || [ -d /var/lib/pasarguard ] || has_container 'pasarguard'; then panels="${'$'}panels PasarGuard"; fi
        if [ -d /opt/marzban ] || [ -d /var/lib/marzban ] || has_container 'marzban'; then panels="${'$'}panels Marzban"; fi
        if [ -d /usr/local/x-ui ] || [ -d /etc/x-ui ] || has_container 'x-ui'; then panels="${'$'}panels 3x-ui"; fi
        if [ -d /usr/local/s-ui ] || [ -d /etc/s-ui ] || has_container 's-ui'; then panels="${'$'}panels S-UI"; fi
        if [ -d /opt/hiddify-manager ] || [ -d /opt/hiddify ] || has_container 'hiddify'; then panels="${'$'}panels Hiddify"; fi
        if [ -d /opt/remnawave ] || has_container 'remnawave'; then panels="${'$'}panels Remnawave"; fi
        if [ -d /opt/rebecca ] || [ -d /var/lib/rebecca ] || has_container 'rebecca'; then panels="${'$'}panels Rebecca"; fi
        printf 'panels=%s\n' "${'$'}panels"
    """.trimIndent()

    fun parse(output: String): PanelPrecheck {
        val values = linkedMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep > 0) values[line.substring(0, sep).trim()] = line.substring(sep + 1).trim()
        }
        fun bool(key: String) = when (values[key]) { "1" -> true; "0" -> false; else -> null }
        return PanelPrecheck(
            osName = values["os"]?.takeIf { it.isNotBlank() },
            arch = values["arch"]?.takeIf { it.isNotBlank() },
            isRoot = values["uid"]?.toIntOrNull()?.let { it == 0 },
            passwordlessSudo = bool("sudo"),
            dockerVersion = values["docker"]?.takeIf { it.isNotBlank() },
            composeAvailable = bool("compose"),
            curlAvailable = bool("curl"),
            ramTotalKb = values["mem_total_kb"]?.toLongOrNull()?.takeIf { it > 0 },
            diskFreeKb = values["disk_free_kb"]?.toLongOrNull()?.takeIf { it >= 0 },
            listeningPorts = values["ports"].orEmpty().split(',')
                .mapNotNull { it.trim().toIntOrNull() }.toSet(),
            existingPanels = values["panels"].orEmpty().split(' ')
                .map { it.trim() }.filter { it.isNotBlank() }
        )
    }
}

enum class PasarGuardDatabase(val flag: String?, val label: String) {
    TIMESCALEDB("timescaledb", "TimescaleDB (پیشنهاد رسمی)"),
    SQLITE(null, "SQLite (سبک، برای شروع)")
}

data class PasarGuardInstallOptions(
    val domain: String = "",
    val database: PasarGuardDatabase = PasarGuardDatabase.TIMESCALEDB,
    val adminUsername: String = "",
    val adminPassword: String = ""
)

object PasarGuardInstall {
    const val LOG_PATH = "/root/.mrm/pasarguard-install.log"
    const val STATUS_PATH = "/root/.mrm/pasarguard-install.status"
    const val OFFICIAL_SCRIPT_URL =
        "https://github.com/PasarGuard/scripts/raw/main/pasarguard.sh"

    fun validate(options: PasarGuardInstallOptions, confirmPassword: String): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        val domain = options.domain.trim()
        if (domain.isNotEmpty()) {
            val ok = domain.contains('.') && !domain.contains("://") &&
                !domain.contains('/') && domain.none { it.isWhitespace() } &&
                domain.all { it.isLetterOrDigit() || it == '.' || it == '-' }
            if (!ok) errors["domain"] = "دامنه را مثل panel.example.com بنویس؛ بدون https و بدون مسیر. خالی هم می‌شود."
        }
        val user = options.adminUsername.trim()
        when {
            user.isBlank() -> errors["adminUsername"] = "نام کاربری مدیر پنل را وارد کن."
            user.any { it.isWhitespace() } -> errors["adminUsername"] = "نام کاربری مدیر نباید فاصله داشته باشد."
        }
        when {
            options.adminPassword.length < 8 ->
                errors["adminPassword"] = "رمز مدیر پنل حداقل ۸ حرف باشد."
            options.adminPassword != confirmPassword ->
                errors["confirmPassword"] = "تکرار رمز با رمز مدیر یکی نیست."
        }
        return errors
    }

    /**
     * Answers fed to the official installer's interactive prompts:
     * SSL choice (1 = Let's Encrypt for the domain, 4 = no SSL yet),
     * the domain when asked, then "n" for installing a node on this same
     * server (node install is its own later step, never a surprise).
     */
    fun promptAnswers(options: PasarGuardInstallOptions): List<String> {
        val domain = options.domain.trim()
        return if (domain.isEmpty()) listOf("4", "n")
        else listOf("1", domain, "n")
    }

    /**
     * Background install script. The admin password is deliberately NOT in
     * here: it stays in the phone vault and the owner account is created
     * with the one-time temp key after the health check. The script only
     * runs the official installer and records its exit code.
     */
    fun installScript(options: PasarGuardInstallOptions): String {
        val dbArg = options.database.flag?.let { " --database $it" } ?: ""
        val answers = promptAnswers(options).joinToString("\n")
        return """
            #!/bin/bash
            mkdir -p /root/.mrm
            echo running > $STATUS_PATH
            {
              echo "[mrm] downloading official PasarGuard installer"
              curl -fsSL $OFFICIAL_SCRIPT_URL -o /tmp/pg.sh || exit 10
              echo "[mrm] running installer (database=${options.database.name.lowercase()})"
              printf '%s\n' ${answers.split("\n").joinToString(" ") { "'$it'" }} | sudo bash /tmp/pg.sh install$dbArg
              code=${'$'}?
              echo "[mrm] installer exit code: ${'$'}code"
              if [ "${'$'}code" -eq 0 ]; then echo done > $STATUS_PATH; else echo "failed:${'$'}code" > $STATUS_PATH; fi
              exit ${'$'}code
            } >> $LOG_PATH 2>&1
        """.trimIndent()
    }

    /** One SSH command that uploads (base64) and launches the script detached. */
    fun launchCommand(options: PasarGuardInstallOptions): String {
        val encoded = Base64.getEncoder()
            .encodeToString(installScript(options).toByteArray(Charsets.UTF_8))
        return "mkdir -p /root/.mrm && printf '%s' '$encoded' | base64 -d > /root/.mrm/pasarguard-install.sh" +
            " && chmod +x /root/.mrm/pasarguard-install.sh" +
            " && : > $LOG_PATH" +
            " && nohup bash /root/.mrm/pasarguard-install.sh >/dev/null 2>&1 & echo launched"
    }

    /** Poll: status line first, then the log tail. */
    val pollCommand: String =
        "cat $STATUS_PATH 2>/dev/null; echo ---LOG---; tail -n 60 $LOG_PATH 2>/dev/null"

    enum class InstallState { NOT_STARTED, RUNNING, DONE, FAILED }

    data class InstallProgress(val state: InstallState, val exitCode: Int?, val logTail: String)

    fun parseProgress(output: String): InstallProgress {
        val parts = output.split("---LOG---", limit = 2)
        val status = parts.firstOrNull()?.trim().orEmpty()
        val log = parts.getOrNull(1)?.trim().orEmpty()
        return when {
            status == "done" -> InstallProgress(InstallState.DONE, 0, log)
            status.startsWith("failed:") ->
                InstallProgress(InstallState.FAILED, status.removePrefix("failed:").toIntOrNull(), log)
            status == "running" -> InstallProgress(InstallState.RUNNING, null, log)
            else -> InstallProgress(InstallState.NOT_STARTED, null, log)
        }
    }

    /** Read-only health check after install: files, containers, dashboard. */
    val healthCommand: String = """
        if [ -d /opt/pasarguard ]; then echo 'files=1'; else echo 'files=0'; fi
        printf 'containers=%s\n' "${'$'}(docker ps --format '{{.Names}}' 2>/dev/null | tr '\n' ',')"
        printf 'http=%s\n' "${'$'}(curl -sk -o /dev/null -w '%{http_code}' --max-time 8 https://127.0.0.1:8000/dashboard/ 2>/dev/null)"
        printf 'http_plain=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:8000/dashboard/ 2>/dev/null)"
    """.trimIndent()

    data class Health(val filesPresent: Boolean, val containers: List<String>, val dashboardReachable: Boolean)

    fun parseHealth(output: String): Health {
        val values = linkedMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep > 0) values[line.substring(0, sep).trim()] = line.substring(sep + 1).trim()
        }
        val codes = listOfNotNull(values["http"], values["http_plain"])
        return Health(
            filesPresent = values["files"] == "1",
            containers = values["containers"].orEmpty().split(',')
                .map { it.trim() }.filter { it.isNotBlank() },
            dashboardReachable = codes.any { it.isNotBlank() && it != "000" }
        )
    }

    fun dashboardUrl(options: PasarGuardInstallOptions, serverHost: String): String {
        val domain = options.domain.trim()
        return if (domain.isNotEmpty()) "https://$domain:8000/dashboard/"
        else "http://127.0.0.1:8000/dashboard/ (با تونل SSH: ssh -L 8000:localhost:8000 root@$serverHost)"
    }
}


data class ThreeXUiInstallOptions(
    val port: Int = 2053,
    val webBasePath: String = "",
    val adminUsername: String = "",
    val adminPassword: String = ""
) {
    /** Path without slashes, as stored by x-ui setting -webBasePath. */
    val normalizedPath: String get() = webBasePath.trim().trim('/')
}

/**
 * Full 3x-ui install, same shape as PasarGuard: read-only precheck,
 * form, confirmation, detached background install with polled log,
 * health check, encrypted credential handover.
 *
 * Official path (docs.sanaei.dev installation + env-vars, verified
 * 2026-12-22): the official installer runs unattended with
 * XUI_NONINTERACTIVE=1 and generates random credentials into
 * /etc/x-ui/install-result.env. We then apply the user's chosen
 * port/path/username/password with the panel's own CLI
 * (`x-ui setting -username … -password … -port … -webBasePath …`)
 * and restart the service, so the handover matches the form exactly.
 *
 * The admin password never appears in the install script or the log:
 * it travels in a separate root-only (0600) credentials file that the
 * script reads, unsets and deletes (trap) even on failure. The launch
 * command only carries it base64-encoded over the SSH channel.
 */
object ThreeXUiInstall {
    const val LOG_PATH = "/root/.mrm/3x-ui-install.log"
    const val STATUS_PATH = "/root/.mrm/3x-ui-install.status"
    const val SCRIPT_PATH = "/root/.mrm/3x-ui-install.sh"
    const val CREDENTIALS_PATH = "/root/.mrm/3x-ui-credentials.env"
    const val OFFICIAL_SCRIPT_URL =
        "https://raw.githubusercontent.com/MHSanaei/3x-ui/master/install.sh"

    fun validate(options: ThreeXUiInstallOptions, confirmPassword: String): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        when {
            options.port !in 1024..65535 ->
                errors["port"] = "پورت پنل عددی بین ۱۰۲۴ تا ۶۵۵۳۵ باشد؛ پورت تصادفی امن‌تر است."
        }
        val path = options.normalizedPath
        when {
            path.length < 4 ->
                errors["webBasePath"] = "مسیر مخفی پنل حداقل ۴ حرف باشد؛ تصادفی و طولانی امن‌تر است."
            path.any { !(it.isLetterOrDigit() || it == '-' || it == '_') } ->
                errors["webBasePath"] = "مسیر مخفی فقط حرف انگلیسی، عدد، خط تیره و زیرخط باشد؛ بدون اسلش."
        }
        val user = options.adminUsername.trim()
        when {
            user.isBlank() -> errors["adminUsername"] = "نام کاربری مدیر پنل را وارد کن."
            user.any { !(it.isLetterOrDigit() || it == '.' || it == '-' || it == '_') } ->
                errors["adminUsername"] = "نام کاربری مدیر فقط حرف انگلیسی، عدد، نقطه، خط تیره و زیرخط باشد."
        }
        when {
            options.adminPassword.length < 8 ->
                errors["adminPassword"] = "رمز مدیر پنل حداقل ۸ حرف باشد."
            options.adminPassword.any { it == '\'' || it == '"' || it == '\\' || it == '$' || it == '`' || it.isWhitespace() } ->
                errors["adminPassword"] = "رمز مدیر نباید فاصله یا نویسه‌های ' \" \\ $ ` داشته باشد."
            options.adminPassword != confirmPassword ->
                errors["confirmPassword"] = "تکرار رمز با رمز مدیر یکی نیست."
        }
        return errors
    }

    /** Root-only credentials file content; deleted by the script's trap. */
    fun credentialsFile(options: ThreeXUiInstallOptions): String = """
        MRM_XUI_USERNAME='${options.adminUsername.trim()}'
        MRM_XUI_PASSWORD='${options.adminPassword}'
        MRM_XUI_PORT='${options.port}'
        MRM_XUI_PATH='${options.normalizedPath}'
    """.trimIndent() + "\n"

    fun installScript(): String = """
        #!/bin/bash
        mkdir -p /root/.mrm
        echo running > $STATUS_PATH
        cleanup() { rm -f $CREDENTIALS_PATH /tmp/3x-ui-install.sh; }
        trap cleanup EXIT
        {
          echo "[mrm] downloading official 3x-ui installer"
          curl -fsSL $OFFICIAL_SCRIPT_URL -o /tmp/3x-ui-install.sh || exit 10
          echo "[mrm] running installer unattended (XUI_NONINTERACTIVE=1)"
          XUI_NONINTERACTIVE=1 sudo -E bash /tmp/3x-ui-install.sh
          code=${'$'}?
          echo "[mrm] installer exit code: ${'$'}code"
          if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > $STATUS_PATH; exit ${'$'}code; fi
          if [ ! -x /usr/local/x-ui/x-ui ]; then
            echo "[mrm] x-ui binary missing after install"
            echo "failed:11" > $STATUS_PATH
            exit 11
          fi
          # Apply the chosen port/path/credentials with the panel CLI.
          # Sourced from the 0600 file, never echoed to the log.
          set -a
          . $CREDENTIALS_PATH
          set +a
          echo "[mrm] applying chosen panel port, path and admin credentials"
          sudo /usr/local/x-ui/x-ui setting -username "${'$'}MRM_XUI_USERNAME" -password "${'$'}MRM_XUI_PASSWORD" -port "${'$'}MRM_XUI_PORT" -webBasePath "${'$'}MRM_XUI_PATH" >/dev/null 2>&1
          code=${'$'}?
          unset MRM_XUI_USERNAME MRM_XUI_PASSWORD MRM_XUI_PORT MRM_XUI_PATH
          if [ "${'$'}code" -ne 0 ]; then
            echo "[mrm] applying settings failed"
            echo "failed:12" > $STATUS_PATH
            exit 12
          fi
          sudo systemctl restart x-ui 2>/dev/null || sudo service x-ui restart 2>/dev/null || true
          sleep 2
          echo "[mrm] install finished"
          echo done > $STATUS_PATH
          exit 0
        } >> $LOG_PATH 2>&1
    """.trimIndent()

    /** Uploads script + 0600 credentials (base64) and launches detached. */
    fun launchCommand(options: ThreeXUiInstallOptions): String {
        val script = Base64.getEncoder()
            .encodeToString(installScript().toByteArray(Charsets.UTF_8))
        val credentials = Base64.getEncoder()
            .encodeToString(credentialsFile(options).toByteArray(Charsets.UTF_8))
        return "mkdir -p /root/.mrm" +
            " && printf '%s' '$script' | base64 -d > $SCRIPT_PATH" +
            " && printf '%s' '$credentials' | base64 -d > $CREDENTIALS_PATH" +
            " && chmod 700 $SCRIPT_PATH && chmod 600 $CREDENTIALS_PATH" +
            " && : > $LOG_PATH" +
            " && nohup bash $SCRIPT_PATH >/dev/null 2>&1 & echo launched"
    }

    val pollCommand: String =
        "cat $STATUS_PATH 2>/dev/null; echo ---LOG---; tail -n 60 $LOG_PATH 2>/dev/null"

    fun parseProgress(output: String): PasarGuardInstall.InstallProgress =
        PasarGuardInstall.parseProgress(output)

    /** Read-only health check: binary, service state, dashboard HTTP. */
    fun healthCommand(options: ThreeXUiInstallOptions): String = """
        if [ -x /usr/local/x-ui/x-ui ]; then echo 'files=1'; else echo 'files=0'; fi
        printf 'service=%s\n' "${'$'}(systemctl is-active x-ui 2>/dev/null)"
        printf 'http=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:${options.port}/${options.normalizedPath}/ 2>/dev/null)"
    """.trimIndent()

    data class Health(
        val filesPresent: Boolean,
        val serviceActive: Boolean,
        val dashboardReachable: Boolean
    )

    fun parseHealth(output: String): Health {
        val values = linkedMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep > 0) values[line.substring(0, sep).trim()] = line.substring(sep + 1).trim()
        }
        val http = values["http"].orEmpty()
        return Health(
            filesPresent = values["files"] == "1",
            serviceActive = values["service"] == "active",
            dashboardReachable = http.isNotBlank() && http != "000"
        )
    }

    fun dashboardUrl(options: ThreeXUiInstallOptions, serverHost: String): String =
        "http://$serverHost:${options.port}/${options.normalizedPath}/"
}

/**
 * Management actions for an already-installed PasarGuard, using the
 * official management script commands (docs.pasarguard.org backup &
 * restore / CLI pages, verified 2026-12-22): `pasarguard restart`,
 * `pasarguard logs`, `pasarguard update`, `pasarguard backup`
 * (archives land in /var/lib/pasarguard/backups/).
 *
 * Restart/update/backup can outlast the 30s SSH exec cap, so they run
 * detached on the server (nohup + log/status files, same pattern as the
 * installer) and the app polls the log. Logs are read-only and bounded
 * with `timeout` + tail so a follow-style log stream cannot hang the UI.
 * `sudo -n` never prompts: root works, passwordless sudo works, and a
 * password sudo fails fast with a readable log instead of hanging.
 */
enum class PasarGuardAction(
    val id: String,
    val label: String,
    val command: String,
    val needsConfirmation: Boolean,
    val confirmText: String
) {
    RESTART(
        "restart", "ری‌استارت پنل", "sudo -n pasarguard restart", true,
        "پنل و کانتینرهایش ری‌استارت می‌شوند؛ چند لحظه داشبورد و کانفیگ‌ها قطع می‌شوند."
    ),
    LOGS(
        "logs", "لاگ پنل",
        "timeout 15 sudo -n pasarguard logs 2>&1 | tail -n 120", false, ""
    ),
    UPDATE(
        "update", "آپدیت پنل", "sudo -n pasarguard update", true,
        "پنل به آخرین نسخه آپدیت می‌شود؛ اول از پنل بکاپ بگیر. هنگام آپدیت سرویس قطع می‌شود."
    ),
    BACKUP(
        "backup", "بکاپ پنل", "sudo -n pasarguard backup", true,
        "از دیتابیس و تنظیمات پنل روی خود سرور بکاپ گرفته می‌شود."
    )
}

object PasarGuardManage {
    fun logPath(action: PasarGuardAction) = "/root/.mrm/pasarguard-${action.id}.log"
    fun statusPath(action: PasarGuardAction) = "/root/.mrm/pasarguard-${action.id}.status"

    /** Detached runner for restart/update/backup; records exit code. */
    fun script(action: PasarGuardAction): String {
        require(action != PasarGuardAction.LOGS) { "logs are read directly, not detached" }
        return """
            #!/bin/bash
            mkdir -p /root/.mrm
            echo running > ${statusPath(action)}
            {
              echo "[mrm] ${'$'}(date '+%F %T') ${action.command}"
              ${action.command}
              code=${'$'}?
              echo "[mrm] exit code: ${'$'}code"
              if [ "${'$'}code" -eq 0 ]; then echo done > ${statusPath(action)}; else echo "failed:${'$'}code" > ${statusPath(action)}; fi
              exit ${'$'}code
            } >> ${logPath(action)} 2>&1
        """.trimIndent()
    }

    /** One SSH command that uploads (base64) and launches it detached. */
    fun launchCommand(action: PasarGuardAction): String {
        val encoded = Base64.getEncoder()
            .encodeToString(script(action).toByteArray(Charsets.UTF_8))
        val scriptPath = "/root/.mrm/pasarguard-${action.id}.sh"
        return "mkdir -p /root/.mrm && printf '%s' '$encoded' | base64 -d > $scriptPath" +
            " && chmod +x $scriptPath" +
            " && : > ${logPath(action)}" +
            " && nohup bash $scriptPath >/dev/null 2>&1 & echo launched"
    }

    /** Poll: status line first, then the log tail (same shape as install). */
    fun pollCommand(action: PasarGuardAction): String =
        "cat ${statusPath(action)} 2>/dev/null; echo ---LOG---; tail -n 60 ${logPath(action)} 2>/dev/null"

    fun parseProgress(output: String): PasarGuardInstall.InstallProgress =
        PasarGuardInstall.parseProgress(output)
}
