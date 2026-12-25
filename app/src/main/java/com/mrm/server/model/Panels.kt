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
 * Panel catalog. Every entry has a full in-app install wizard using the
 * project's official install method (verified 2026-12-22). Legacy or
 * category-different entries say so in their description instead of
 * hiding it: Marzban/Marzneshin are stale upstream, Outline is an API
 * server (no web panel), NetBird is a mesh VPN, wg-easy is WireGuard.
 */
object PanelCatalog {
    val all: List<PanelInfo> = listOf(
        PanelInfo(
            "pasarguard", "PasarGuard",
            "پنل اصلی فروش؛ نود جدا، گروه و اینباند، چند هسته. داشبورد با SSL روی پورت ۸۰۰۰ است.",
            PanelAvailability.FULL_INSTALL,
            "curl -fsSL https://github.com/PasarGuard/scripts/raw/1b3ed087b91508c9cc9c1517b7b3974d40bcc401/pasarguard.sh -o /tmp/pg.sh && sudo bash /tmp/pg.sh install --database timescaledb",
            8000, 1, 10
        ),
        PanelInfo(
            "3x-ui", "3x-ui",
            "پنل سبک Xray روی همان سرور؛ برای یک سرور تکی ساده است.",
            PanelAvailability.FULL_INSTALL,
            "bash <(curl -Ls https://raw.githubusercontent.com/MHSanaei/3x-ui/7907d5ef12152af6db006ef94f537a0f99586512/install.sh)",
            null, 1, 5
        ),
        PanelInfo(
            "s-ui", "S-UI",
            "پنل sing-box؛ پورت پیش‌فرض پنل ۲۰۹۵ و مسیر /app/ است.",
            PanelAvailability.FULL_INSTALL,
            "bash <(curl -Ls https://raw.githubusercontent.com/alireza0/s-ui/48eb34cf1e529e361fdc5e9dd8133bf1d4bcb0d1/install.sh)",
            2095, 1, 5
        ),
        PanelInfo(
            "rebecca", "Rebecca",
            "پنل هم‌خانوادهٔ PasarGuard با نصب باینری و سرویس systemd؛ داشبورد با SSL روی پورت ۸۰۰۰ است.",
            PanelAvailability.FULL_INSTALL,
            "curl -sL https://raw.githubusercontent.com/rebeccapanel/Rebecca/6b717b37e50c0cb7b2301b4d89f80f0d6b547300/scripts/rebecca/rebecca-binary.sh | sudo bash -s -- install --database sqlite",
            8000, 1, 10
        ),
        PanelInfo(
            "marzban", "Marzban",
            "پنل قدیمی؛ آخرین نسخهٔ رسمی‌اش v0.8.4 در ژانویهٔ ۲۰۲۵ است و نگهداری فعالی ندارد. نصبش ممکن است، ولی PasarGuard جایگزین زنده‌اش است.",
            PanelAvailability.FULL_INSTALL,
            "sudo bash -c \"$(curl -sL https://github.com/Gozargah/Marzban-scripts/raw/24a772d297c7518dae7650b8f106419e73813cda/marzban.sh)\" @ install --database sqlite --version v0.8.4",
            8000, 1, 10
        ),
        PanelInfo(
            "hiddify", "Hiddify",
            "مدیر ضدسانسور همه‌کاره؛ فقط سرور خالی اوبونتو ۲۲٫۰۴ تا ۲۶٫۰۴، کل سرور را می‌گیرد و پنل دیگری نباید رویش باشد.",
            PanelAvailability.FULL_INSTALL,
            "bash <(curl https://i.hiddify.com/v14.2.0)",
            null, 1, 10
        ),
        PanelInfo(
            "remnawave", "Remnawave",
            "پنل داکری با ریورس‌پروکسی Caddy؛ دامنه و حداقل ۲ گیگ رم لازم دارد و برای ترافیک، نود جدا هم می‌خواهد.",
            PanelAvailability.FULL_INSTALL,
            "mkdir /opt/remnawave && cd /opt/remnawave && curl -o docker-compose.yml https://raw.githubusercontent.com/remnawave/backend/6853666801d6d1925b6aec55824106100485777a/docker-compose-prod.yml && curl -o .env https://raw.githubusercontent.com/remnawave/backend/6853666801d6d1925b6aec55824106100485777a/.env.sample",
            // Backend 3000 stays inside Docker; Caddy publishes 80/443.
            null, 2, 20
        ),
        PanelInfo(
            "marzneshin", "Marzneshin",
            "پنل داکری با نود هم‌نشین؛ نسخهٔ پایدارش v0.7.4 در ژوئیهٔ ۲۰۲۵ است و پروژه کم‌تحرک شده؛ با هشدار نصب می‌شود.",
            PanelAvailability.FULL_INSTALL,
            "sudo bash -c \"$(curl -sSL https://github.com/marzneshin/marzneshin/raw/d3b25e23c4977c63eacc6aca591e0cdf0c2bcd68/script.sh)\" @ install --database sqlite",
            8000, 1, 10
        ),
        PanelInfo(
            "tx-ui", "TX-UI",
            "فورک فعال 3x-ui با همان مسیر و سرویس x-ui؛ اگر 3x-ui نصب باشد نصب دوباره انجام نمی‌شود.",
            PanelAvailability.FULL_INSTALL,
            "bash <(curl -Ls https://raw.githubusercontent.com/Incognito-Coder/tx-ui/167cf746b644d3c8a9253877137f469d9b930494/install.sh)",
            null, 1, 5
        ),
        PanelInfo(
            "outline", "Outline",
            "سرور Shadowsocks با API مدیریت، بدون پنل وب؛ کلید مدیریت بعد از نصب تحویل داده می‌شود.",
            PanelAvailability.FULL_INSTALL,
            "curl -fsSL https://raw.githubusercontent.com/OutlineFoundation/outline-apps/be1b02b9818cdb312f7cfcc761ec36c915c2091a/server_manager/install_scripts/install_server.sh -o /tmp/outline-install.sh && sudo bash /tmp/outline-install.sh",
            null, 1, 5
        ),
        PanelInfo(
            "wg-easy", "wg-easy",
            "پنل وب WireGuard و AmneziaWG روی داکر؛ رابط وب بدون دامنه روی HTTP است و باید محافظت شود.",
            PanelAvailability.FULL_INSTALL,
            "docker compose up -d # ghcr.io/wg-easy/wg-easy:15.5.0",
            null, 1, 5
        ),
        PanelInfo(
            "netbird", "NetBird",
            "VPN مش WireGuard با داشبورد؛ دامنه و حداقل ۲ گیگ رم لازم دارد و پنل فروش پروکسی نیست.",
            PanelAvailability.FULL_INSTALL,
            "curl -fsSL https://github.com/netbirdio/netbird/releases/download/v0.86.0/getting-started.sh | bash",
            443, 2, 10
        )
    )

    fun byId(id: String): PanelInfo? = all.firstOrNull { it.id == id }

    /** Match a detected panel display name (from the stats probe) to catalog.
     *  The ambiguous "3x-ui/TX-UI" detection matches neither on purpose:
     *  the shared x-ui paths cannot tell the two apart. */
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
    val jqAvailable: Boolean? = null,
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
    /** True when an existing-panel entry is this panel, counting the
     *  single ambiguous "3x-ui/TX-UI" entry for both x-ui panels. */
    fun matchesExisting(panel: PanelInfo): Boolean = existingPanels.any { entry ->
        entry.equals(panel.name, ignoreCase = true) ||
            (entry.equals("3x-ui/TX-UI", ignoreCase = true) &&
                panel.id in setOf("3x-ui", "tx-ui"))
    }

    fun blockers(panel: PanelInfo, chosenPort: Int? = null): List<String> {
        val out = mutableListOf<String>()
        if (matchesExisting(panel)) {
            out += "${panel.name} همین حالا روی این سرور نصب است؛ نصب دوباره انجام نمی‌شود."
        }
        if (!canElevate) {
            out += "کاربر SSH نه root است و نه sudo بدون رمز دارد؛ نصب ممکن نیست."
        }
        if (curlAvailable == false) out += "curl روی سرور نیست و نصب‌کننده به آن نیاز دارد."
        (chosenPort ?: panel.panelPort)?.let { port ->
            if (port in listeningPorts && !matchesExisting(panel)) {
                out += "پورت پنل (${PersianFormat.isolate(port.toString())}) همین حالا اشغال است؛ پورت دیگری انتخاب کن."
            }
        }
        if (panel.id == "3x-ui") {
            val supportedArch = setOf("x86_64", "amd64", "aarch64", "arm64", "armv7l", "armv6l", "i386", "i686", "s390x")
            if (arch == null) {
                out += "معماری سرور خوانده نشد؛ نصب‌کنندهٔ 3x-ui به معماری شناخته‌شده نیاز دارد."
            } else if (arch.lowercase() !in supportedArch) {
                out += "معماری سرور (${PersianFormat.isolate(arch)}) برای 3x-ui پشتیبانی نمی‌شود."
            }
            if (osName == null) {
                out += "سیستم‌عامل سرور خوانده نشد؛ نصب‌کنندهٔ رسمی 3x-ui به لینوکس شناخته‌شده نیاز دارد."
            }
        }
        // Panel-specific hard requirements from official docs.
        when (panel.id) {
            "hiddify" -> {
                val os = osName.orEmpty()
                if (!os.contains("Ubuntu 22.04") && !os.contains("Ubuntu 24.04") &&
                    !os.contains("Ubuntu 26.04")) {
                    out += "Hiddify فقط روی اوبونتو ۲۲٫۰۴، ۲۴٫۰۴ یا ۲۶٫۰۴ نصب می‌شود؛ سیستم این سرور ${PersianFormat.isolate(os.ifBlank { "نامعلوم" })} است."
                }
                if (arch == null) {
                    out += "معماری سرور خوانده نشد؛ Hiddify به معماری شناخته‌شده نیاز دارد."
                } else if (arch.lowercase() !in setOf("x86_64", "amd64", "aarch64", "arm64")) {
                    out += "معماری سرور برای Hiddify پشتیبانی نمی‌شود."
                }
                if (80 in listeningPorts || 443 in listeningPorts) {
                    out += "پورت ۸۰ یا ۴۴۳ اشغال است؛ Hiddify به هر دو آزاد نیاز دارد و کل سرور را می‌گیرد."
                }
                if (existingPanels.any { !it.equals(panel.name, true) }) {
                    out += "پنل دیگری روی سرور هست؛ Hiddify فقط روی سرور خالی نصب می‌شود."
                }
            }
            "remnawave", "netbird" -> {
                if (80 in listeningPorts || 443 in listeningPorts) {
                    out += "پورت ۸۰ یا ۴۴۳ اشغال است؛ ریورس‌پروکسی و گواهی SSL به هر دو آزاد نیاز دارند."
                }
                ramTotalKb?.let { if (it < 2L * 1024 * 1024) out += "رم سرور کمتر از حداقل رسمی ۲ گیگ است." }
            }
            "outline" -> {
                if (arch == null) {
                    out += "معماری سرور خوانده نشد؛ Outline به معماری شناخته‌شده نیاز دارد."
                } else if (arch.lowercase() !in setOf("x86_64", "amd64", "aarch64", "arm64")) {
                    out += "معماری سرور برای Outline پشتیبانی نمی‌شود."
                }
            }
            "s-ui", "tx-ui" -> {
                if (arch == null) {
                    out += "معماری سرور خوانده نشد؛ این پنل به معماری شناخته‌شده نیاز دارد."
                } else if (arch.lowercase() !in setOf("x86_64", "amd64", "aarch64", "arm64", "armv7l", "armv6l", "i386", "i686", "s390x")) {
                    out += "معماری سرور برای این پنل پشتیبانی نمی‌شود."
                }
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
        val others = existingPanels.filterNot { entry ->
            entry.equals(panel.name, ignoreCase = true) ||
                (entry.equals("3x-ui/TX-UI", ignoreCase = true) &&
                    panel.id in setOf("3x-ui", "tx-ui"))
        }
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
        if (dockerVersion == null && panel.id in setOf("pasarguard", "rebecca", "hiddify", "remnawave", "marzban", "marzneshin", "outline", "wg-easy", "netbird")) {
            out += "داکر نصب نیست؛ نصب‌کنندهٔ رسمی خودش آن را نصب می‌کند و نصب طولانی‌تر می‌شود."
        }
        if (panel.id in setOf("marzban", "marzneshin")) {
            out += "این پروژه نگهداری فعالی ندارد؛ نصب با مسئولیت خودت است و برای فروش، پنل زنده امن‌تر است."
        }
        if (panel.id == "netbird" && jqAvailable == false) {
            out += "jq روی سرور نیست؛ نصب‌کننده تلاش می‌کند آن را نصب کند."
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
        if command -v jq >/dev/null 2>&1; then echo 'jq=1'; else echo 'jq=0'; fi
        printf 'mem_total_kb=%s\n' "${'$'}(awk '/^MemTotal:/{print ${'$'}2}' /proc/meminfo 2>/dev/null)"
        df -Pk / 2>/dev/null | awk 'NR==2{printf "disk_free_kb=%s\n", ${'$'}4}'
        printf 'ports=%s\n' "${'$'}(ss -tlnH 2>/dev/null | awk '{print ${'$'}4}' | sed 's/.*://' | sort -un | tr '\n' ',' )"
        containers=${'$'}(docker ps --format '{{.Names}}' 2>/dev/null)
        has_container() { printf '%s\n' "${'$'}containers" | grep -qi "${'$'}1"; }
        panels=""
        if [ -d /opt/pasarguard ] || [ -d /var/lib/pasarguard ] || has_container 'pasarguard'; then panels="${'$'}panels PasarGuard"; fi
        if [ -d /opt/marzban ] || [ -d /var/lib/marzban ] || has_container 'marzban'; then panels="${'$'}panels Marzban"; fi
        if [ -d /usr/local/x-ui ] || [ -d /etc/x-ui ] || has_container 'x-ui'; then panels="${'$'}panels 3x-ui/TX-UI"; fi
        if [ -d /usr/local/s-ui ] || [ -d /etc/s-ui ] || has_container 's-ui'; then panels="${'$'}panels S-UI"; fi
        if [ -d /opt/hiddify-manager ] || [ -d /opt/hiddify ] || has_container 'hiddify'; then panels="${'$'}panels Hiddify"; fi
        if [ -d /opt/remnawave ] || has_container 'remnawave'; then panels="${'$'}panels Remnawave"; fi
        if [ -d /opt/rebecca ] || [ -d /var/lib/rebecca ] || has_container 'rebecca'; then panels="${'$'}panels Rebecca"; fi
        if [ -d /etc/opt/marzneshin ] || [ -d /var/lib/marzneshin ] || has_container 'marzneshin'; then panels="${'$'}panels Marzneshin"; fi
        if [ -d /opt/outline ] || has_container 'shadowbox'; then panels="${'$'}panels Outline"; fi
        if [ -d /opt/wg-easy ] || has_container 'wg-easy'; then panels="${'$'}panels wg-easy"; fi
        if [ -d /opt/netbird ] || has_container 'netbird'; then panels="${'$'}panels NetBird"; fi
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
            jqAvailable = bool("jq"),
            ramTotalKb = values["mem_total_kb"]?.toLongOrNull()?.takeIf { it > 0 },
            diskFreeKb = values["disk_free_kb"]?.toLongOrNull()?.takeIf { it >= 0 },
            listeningPorts = values["ports"].orEmpty().split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..65535 }.toSet(),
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
        "https://github.com/PasarGuard/scripts/raw/1b3ed087b91508c9cc9c1517b7b3974d40bcc401/pasarguard.sh"
    // SHA-256 of pasarguard.sh at the pinned commit above (audit S1);
    // verified on the server before the script runs as root.
    const val OFFICIAL_SCRIPT_SHA256 = "8125699258ba272b1fce5915c0f18f593fe1734a9961f2fad3579af3a8969743"

    fun validate(options: PasarGuardInstallOptions, confirmPassword: String): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        val domain = options.domain.trim()
        if (domain.isNotEmpty() && !isValidDomain(domain)) {
            errors["domain"] = "دامنه را مثل panel.example.com بنویس؛ بدون https و بدون مسیر. خالی هم می‌شود."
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
        val answers = promptAnswers(options)
        return """
            #!/bin/bash
            umask 077
            mkdir -p /root/.mrm && chmod 700 /root/.mrm || exit 11
            echo running > $STATUS_PATH
            WORK=${'$'}(mktemp -d /tmp/.mrm-panel.XXXXXX) || { echo "failed:11" > $STATUS_PATH; exit 11; }
            finish() {
              code=${'$'}?
              rm -rf "${'$'}WORK"
              if [ "${'$'}code" -eq 0 ]; then echo done > $STATUS_PATH; else echo "failed:${'$'}code" > $STATUS_PATH; fi
            }
            trap finish EXIT
            {
              echo "[mrm] downloading official PasarGuard installer"
              curl -fsSL $OFFICIAL_SCRIPT_URL -o "${'$'}WORK/pg.sh" || exit 10
              echo "$OFFICIAL_SCRIPT_SHA256  ${'$'}WORK/pg.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              echo "[mrm] running installer (database=${options.database.name.lowercase()})"
              printf '%s\n' ${answers.joinToString(" ") { shellQuote(it) }} | sudo bash "${'$'}WORK/pg.sh" install$dbArg
              code=${'$'}?
              echo "[mrm] installer exit code: ${'$'}code"
              exit ${'$'}code
            } >> $LOG_PATH 2>&1
        """.trimIndent()
    }

    /**
     * Uploads the (secret-free) script base64 in the command and
     * launches it detached. No stdin payload: the admin password never
     * leaves the phone vault for this install.
     */
    fun launchSpec(options: PasarGuardInstallOptions): LaunchSpec {
        val encoded = Base64.getEncoder()
            .encodeToString(installScript(options).toByteArray(Charsets.UTF_8))
        val setup = "${noSymlink("/root/.mrm")} && mkdir -p /root/.mrm && chmod 700 /root/.mrm" +
            " && printf '%s' '$encoded' | base64 -d > /root/.mrm/pasarguard-install.sh" +
            " && chmod 700 /root/.mrm/pasarguard-install.sh" +
            " && : > $LOG_PATH && chmod 600 $LOG_PATH" +
            " && : > $STATUS_PATH && chmod 600 $STATUS_PATH"
        return LaunchSpec(detachedLaunch(setup, "/root/.mrm/pasarguard-install.sh"))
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
            // A 404/500 from something else on the port is not the
            // dashboard; only 2xx/3xx counts as reachable.
            dashboardReachable = codes.any {
                (it.toIntOrNull() ?: 0) in 200..399
            }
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
 * The admin password never appears in the install script or the log,
 * and never inside the SSH exec command either (visible in remote
 * ps argv): it travels on the channel's stdin into a separate
 * root-only (0600) credentials file that the script reads, unsets
 * and deletes (trap) even on failure.
 */
object ThreeXUiInstall {
    const val LOG_PATH = "/root/.mrm/3x-ui-install.log"
    const val STATUS_PATH = "/root/.mrm/3x-ui-install.status"
    const val SCRIPT_PATH = "/root/.mrm/3x-ui-install.sh"
    const val CREDENTIALS_PATH = "/root/.mrm/3x-ui-credentials.env"
    const val OFFICIAL_SCRIPT_URL =
        "https://raw.githubusercontent.com/MHSanaei/3x-ui/7907d5ef12152af6db006ef94f537a0f99586512/install.sh"
    // SHA-256 of install.sh at the pinned commit above (audit S1);
    // verified on the server before the script runs as root.
    const val OFFICIAL_SCRIPT_SHA256 = "0f8de91ccfd4e09654fbd181face977dff5b2fb5185aa3703d9dfd8752b49d5f"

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
    fun credentialsFile(options: ThreeXUiInstallOptions): String = listOf(
        "MRM_XUI_USERNAME=${shellQuote(options.adminUsername.trim())}",
        "MRM_XUI_PASSWORD=${shellQuote(options.adminPassword)}",
        "MRM_XUI_PORT=${shellQuote(options.port.toString())}",
        "MRM_XUI_PATH=${shellQuote(options.normalizedPath)}"
    ).joinToString("\n") + "\n"

    fun installScript(): String = """
        #!/bin/bash
        umask 077
        mkdir -p /root/.mrm && chmod 700 /root/.mrm || exit 11
        echo running > $STATUS_PATH
        WORK=${'$'}(mktemp -d /tmp/.mrm-panel.XXXXXX) || { echo "failed:11" > $STATUS_PATH; rm -f $CREDENTIALS_PATH; exit 11; }
        finish() {
          code=${'$'}?
          rm -f $CREDENTIALS_PATH
          rm -rf "${'$'}WORK"
          if [ "${'$'}code" -eq 0 ]; then echo done > $STATUS_PATH; else echo "failed:${'$'}code" > $STATUS_PATH; fi
        }
        trap finish EXIT
        {
          [ -s $CREDENTIALS_PATH ] || { echo "[mrm] credentials file missing"; exit 9; }
          echo "[mrm] downloading official 3x-ui installer"
          curl -fsSL $OFFICIAL_SCRIPT_URL -o "${'$'}WORK/3x-ui-install.sh" || exit 10
          echo "$OFFICIAL_SCRIPT_SHA256  ${'$'}WORK/3x-ui-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
          echo "[mrm] running installer unattended (XUI_NONINTERACTIVE=1)"
          XUI_NONINTERACTIVE=1 sudo -E bash "${'$'}WORK/3x-ui-install.sh"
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
          exit 0
        } >> $LOG_PATH 2>&1
    """.trimIndent()

    /**
     * Script base64 in the command; credentials only on stdin, written
     * server-side to the 0600 credentials file before launch.
     */
    fun launchSpec(options: ThreeXUiInstallOptions): LaunchSpec {
        val script = Base64.getEncoder()
            .encodeToString(installScript().toByteArray(Charsets.UTF_8))
        val setup = "${noSymlink("/root/.mrm")} && mkdir -p /root/.mrm && chmod 700 /root/.mrm" +
            " && printf '%s' '$script' | base64 -d > $SCRIPT_PATH" +
            " && ${stdinSecretFile(CREDENTIALS_PATH)}" +
            " && chmod 700 $SCRIPT_PATH" +
            " && : > $LOG_PATH && chmod 600 $LOG_PATH" +
            " && : > $STATUS_PATH && chmod 600 $STATUS_PATH"
        return LaunchSpec(
            detachedLaunch(setup, SCRIPT_PATH),
            credentialsFile(options).toByteArray(Charsets.UTF_8)
        )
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
            dashboardReachable = (http.toIntOrNull() ?: 0) in 200..399
        )
    }

    fun dashboardUrl(options: ThreeXUiInstallOptions, serverHost: String): String =
        "http://$serverHost:${options.port}/${options.normalizedPath}/"
}


data class GenericPanelInstallOptions(
    val domain: String = "",
    val email: String = "",
    val port: Int = 0,
    val secondaryPort: Int = 0,
    val path: String = "",
    val adminUsername: String = "",
    val adminPassword: String = ""
) {
    val normalizedPath: String get() = path.trim().trim('/')
}

/**
 * Full install wizards for every remaining catalog panel, same shape as
 * PasarGuard/3x-ui: precheck, form, confirmation, detached background
 * install with polled log, health check, encrypted credential handover.
 *
 * Official methods verified 2026-12-22 (see catalog descriptions):
 * S-UI pinned v1.6.12 + `sui admin/setting` CLI; Rebecca binary
 * installer v1.12.0 sqlite + `rebecca cli admin create`; Hiddify
 * pinned v14.2.0 one-liner (admin link handover, Quick Setup sets the
 * password); Remnawave official compose/.env + Caddy (first registered
 * user becomes super-admin); Marzban pinned v0.8.4 sqlite (stale);
 * Marzneshin sqlite script (stale); TX-UI official installer +
 * `x-ui setting` CLI; Outline official install_server.sh (API JSON
 * handover, no web panel); wg-easy 15.5.0 compose with INIT_*
 * unattended setup; NetBird official getting-started.sh with
 * NETBIRD_* non-interactive env (first admin at /setup).
 *
 * Installers that follow logs forever (Rebecca/Marzban/Marzneshin)
 * run in the background while the script polls the panel health and
 * then stops only the installer process, never the panel service.
 * The admin password never appears in the install script or log, and
 * never inside the SSH exec command (remote ps argv): it travels on
 * stdin into a root-only 0600 credentials file deleted by trap.
 */
object GenericPanelInstall {
    fun logPath(panel: PanelInfo) = "/root/.mrm/${panel.id}-install.log"
    fun statusPath(panel: PanelInfo) = "/root/.mrm/${panel.id}-install.status"
    fun scriptPath(panel: PanelInfo) = "/root/.mrm/${panel.id}-install.sh"
    fun credentialsPath(panel: PanelInfo) = "/root/.mrm/${panel.id}-credentials.env"

    // Pinned installer integrity (audit S1): every script URL below
    // points at an exact commit (or the v0.86.0 release asset, whose
    // bytes match the repo file at that tag), and its SHA-256 is
    // verified on the server before anything runs as root. Hiddify
    // is the exception: i.hiddify.com/v14.2.0 is a version-pinned
    // bootstrap that clones the repo at that version (its
    // scripts/install.sh needs the checkout), so there is no single
    // downloaded file to hash.
    const val SUI_INSTALLER_SHA256 = "dd006096233be273514f476fcc804b17c158d9133de5192f86a61c80415abcdb"
    const val TXUI_INSTALLER_SHA256 = "bffefedd474a6257d13fce12ecaa1167a90a20e0ae9971d55f3dd9fbddf34f3f"
    const val REBECCA_INSTALLER_SHA256 = "91c79baabd4bed622fed28a401c3273511703707ddd380d8444b4d34f2096e2f"
    const val MARZBAN_INSTALLER_SHA256 = "1bc6f669a54e98a648100f2ffd6995ea76341afe9b94499b1d61957133eda45d"
    const val MARZNESHIN_INSTALLER_SHA256 = "76ee1771184397120eacb437212226359a78a78cc6105061dbf3792fcfeb8199"
    const val OUTLINE_INSTALLER_SHA256 = "e7f91bf141723f64bfffa228ce6f43b221fe0ac22ce08434d2c5225b36124b7b"
    const val NETBIRD_INSTALLER_SHA256 = "4adf89892b2806521f36ea20cf985d04695314d6a5a7b2112253db90dee28b11"
    const val REMNAWAVE_COMPOSE_SHA256 = "4f9ca29cbb19c389a1cd6c10e378259dd2ec6bab8e7e06b78851207c2395b8a5"
    const val REMNAWAVE_ENV_SHA256 = "45be9ce2071db59a50321994607bcb22280425572d0b6c7fb68f8878cbcbb2b7"
    const val DOCKER_INSTALLER_SHA256 = "77f623a9f23857ebc45a50e37696fc406e3a60bda4ef17399444f792ecf8895d"

    val supportedIds = setOf(
        "s-ui", "rebecca", "marzban", "hiddify", "remnawave",
        "marzneshin", "tx-ui", "outline", "wg-easy", "netbird"
    )

    fun needsDomain(panel: PanelInfo) = panel.id in setOf("rebecca", "remnawave", "netbird")
    fun optionalDomain(panel: PanelInfo) =
        panel.id in setOf("marzban", "marzneshin", "hiddify", "outline", "wg-easy")
    fun needsEmail(panel: PanelInfo) = panel.id in setOf("netbird", "rebecca")
    fun emailRequired(panel: PanelInfo) = panel.id == "netbird"
    fun needsCredentials(panel: PanelInfo) =
        panel.id in setOf("s-ui", "rebecca", "marzban", "marzneshin", "tx-ui", "wg-easy")
    fun needsPort(panel: PanelInfo) = panel.id in setOf("s-ui", "tx-ui", "outline", "wg-easy")
    fun needsSecondaryPort(panel: PanelInfo) = panel.id in setOf("s-ui", "outline", "wg-easy")
    fun needsPath(panel: PanelInfo) = panel.id in setOf("s-ui", "tx-ui")

    fun portLabel(panel: PanelInfo) = when (panel.id) {
        "outline" -> "پورت API مدیریت"
        "wg-easy" -> "پورت WireGuard (UDP)"
        else -> "پورت پنل"
    }

    fun secondaryPortLabel(panel: PanelInfo) = when (panel.id) {
        "s-ui" -> "پورت اشتراک"
        "outline" -> "پورت کلیدهای دسترسی"
        "wg-easy" -> "پورت رابط وب"
        else -> "پورت دوم"
    }

    fun validate(
        panel: PanelInfo,
        options: GenericPanelInstallOptions,
        confirmPassword: String
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        val domain = options.domain.trim()
        if (needsDomain(panel) && domain.isBlank()) {
            errors["domain"] = "این پنل بدون دامنه کار نمی‌کند؛ دامنه‌ای که به همین سرور اشاره می‌کند وارد کن."
        } else if (domain.isNotEmpty() && !isValidDomain(domain)) {
            errors["domain"] = "دامنه را مثل panel.example.com بنویس؛ بدون https و بدون مسیر."
        }
        val email = options.email.trim()
        if (emailRequired(panel) && email.isBlank()) {
            errors["email"] = "ایمیل برای گواهی SSL لازم است."
        } else if (email.isNotEmpty() && !isValidEmail(email)) {
            errors["email"] = "ایمیل معتبر وارد کن."
        }
        if (needsPort(panel) && options.port !in 1024..65535) {
            errors["port"] = "پورت عددی بین ۱۰۲۴ تا ۶۵۵۳۵ باشد."
        }
        if (needsSecondaryPort(panel)) {
            if (options.secondaryPort !in 1024..65535) {
                errors["secondaryPort"] = "پورت دوم عددی بین ۱۰۲۴ تا ۶۵۵۳۵ باشد."
            } else if (options.secondaryPort == options.port) {
                errors["secondaryPort"] = "دو پورت نباید یکی باشند."
            }
        }
        if (needsPath(panel)) {
            val path = options.normalizedPath
            when {
                path.length < 4 ->
                    errors["path"] = "مسیر مخفی پنل حداقل ۴ حرف باشد؛ تصادفی و طولانی امن‌تر است."
                path.any { !(it.isLetterOrDigit() || it == '-' || it == '_') } ->
                    errors["path"] = "مسیر مخفی فقط حرف انگلیسی، عدد، خط تیره و زیرخط باشد؛ بدون اسلش."
            }
        }
        if (needsCredentials(panel)) {
            val user = options.adminUsername.trim()
            when {
                user.isBlank() -> errors["adminUsername"] = "نام کاربری مدیر پنل را وارد کن."
                user.any { !(it.isLetterOrDigit() || it == '.' || it == '-' || it == '_') } ->
                    errors["adminUsername"] = "نام کاربری مدیر فقط حرف انگلیسی، عدد، نقطه، خط تیره و زیرخط باشد."
            }
            when {
                options.adminPassword.length < 8 ->
                    errors["adminPassword"] = "رمز مدیر پنل حداقل ۸ حرف باشد."
                options.adminPassword.any {
                    it == '\'' || it == '"' || it == '\\' || it == '$' || it == '`' || it.isWhitespace()
                } -> errors["adminPassword"] = "رمز مدیر نباید فاصله یا نویسه‌های ' \" \\ $ ` داشته باشد."
                options.adminPassword != confirmPassword ->
                    errors["confirmPassword"] = "تکرار رمز با رمز مدیر یکی نیست."
            }
        }
        return errors
    }

    /** Root-only credentials file; deleted by the script's trap. */
    fun credentialsFile(
        panel: PanelInfo,
        options: GenericPanelInstallOptions,
        serverHost: String
    ): String = listOf(
        "MRM_DOMAIN=${shellQuote(options.domain.trim())}",
        "MRM_EMAIL=${shellQuote(options.email.trim())}",
        "MRM_HOST=${shellQuote(options.domain.trim().ifBlank { serverHost })}",
        "MRM_PORT=${shellQuote(options.port.toString())}",
        "MRM_SECONDARY_PORT=${shellQuote(options.secondaryPort.toString())}",
        "MRM_PATH=${shellQuote(options.normalizedPath)}",
        "MRM_USERNAME=${shellQuote(options.adminUsername.trim())}",
        "MRM_PASSWORD=${shellQuote(options.adminPassword)}"
    ).joinToString("\n") + "\n"

    fun installScript(panel: PanelInfo): String {
        val body = when (panel.id) {
            "s-ui" -> """
              curl -fsSL https://raw.githubusercontent.com/alireza0/s-ui/48eb34cf1e529e361fdc5e9dd8133bf1d4bcb0d1/install.sh -o ${'$'}WORK/s-ui-install.sh || exit 10
              echo "$SUI_INSTALLER_SHA256  ${'$'}WORK/s-ui-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              sudo bash ${'$'}WORK/s-ui-install.sh v1.6.12 </dev/null
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              sudo /usr/local/s-ui/sui admin -username "${'$'}MRM_USERNAME" -password "${'$'}MRM_PASSWORD" >/dev/null 2>&1 || { echo "failed:12" > ${statusPath(panel)}; exit 12; }
              sudo /usr/local/s-ui/sui setting -port "${'$'}MRM_PORT" -path "/${'$'}MRM_PATH/" -subPort "${'$'}MRM_SECONDARY_PORT" -subPath "/sub/" >/dev/null 2>&1 || { echo "failed:13" > ${statusPath(panel)}; exit 13; }
              sudo systemctl restart s-ui 2>/dev/null || true
              sleep 2
            """.trimIndent()
            "tx-ui" -> """
              curl -fsSL https://raw.githubusercontent.com/Incognito-Coder/tx-ui/167cf746b644d3c8a9253877137f469d9b930494/install.sh -o ${'$'}WORK/tx-ui-install.sh || exit 10
              echo "$TXUI_INSTALLER_SHA256  ${'$'}WORK/tx-ui-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              sudo bash ${'$'}WORK/tx-ui-install.sh </dev/null
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              if [ ! -x /usr/local/x-ui/x-ui ]; then echo "failed:11" > ${statusPath(panel)}; exit 11; fi
              sudo /usr/local/x-ui/x-ui setting -username "${'$'}MRM_USERNAME" -password "${'$'}MRM_PASSWORD" -port "${'$'}MRM_PORT" -webBasePath "${'$'}MRM_PATH" >/dev/null 2>&1 || { echo "failed:12" > ${statusPath(panel)}; exit 12; }
              sudo systemctl restart x-ui 2>/dev/null || true
              sleep 2
            """.trimIndent()
            "rebecca" -> """
              curl -fsSL https://raw.githubusercontent.com/rebeccapanel/Rebecca/6b717b37e50c0cb7b2301b4d89f80f0d6b547300/scripts/rebecca/rebecca-binary.sh -o ${'$'}WORK/rebecca-install.sh || exit 10
              echo "$REBECCA_INSTALLER_SHA256  ${'$'}WORK/rebecca-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              run_until_healthy "sudo bash ${'$'}WORK/rebecca-install.sh install --database sqlite --version v1.12.0 </dev/null" "systemctl is-active --quiet rebecca"
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              sudo rebecca cli admin create "${'$'}MRM_USERNAME" --role full_access --password "${'$'}MRM_PASSWORD" >/dev/null 2>&1 || { echo "failed:12" > ${statusPath(panel)}; exit 12; }
              if [ -n "${'$'}MRM_EMAIL" ] && [ -n "${'$'}MRM_DOMAIN" ]; then
                sudo rebecca ssl issue --email "${'$'}MRM_EMAIL" --domains "${'$'}MRM_DOMAIN" --provider auto --non-interactive || echo "[mrm] SSL issue failed; dashboard stays tunnel-only until SSL is set"
              fi
            """.trimIndent()
            "marzban" -> """
              curl -fsSL https://github.com/Gozargah/Marzban-scripts/raw/24a772d297c7518dae7650b8f106419e73813cda/marzban.sh -o ${'$'}WORK/marzban-install.sh || exit 10
              echo "$MARZBAN_INSTALLER_SHA256  ${'$'}WORK/marzban-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              run_until_healthy "sudo bash ${'$'}WORK/marzban-install.sh install --database sqlite --version v0.8.4 </dev/null" "curl -fs -o /dev/null --max-time 5 http://127.0.0.1:8000/dashboard/"
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              printf '%s\n%s\n' "${'$'}MRM_PASSWORD" "${'$'}MRM_PASSWORD" | sudo marzban cli admin create --sudo -u "${'$'}MRM_USERNAME" >/dev/null 2>&1 || { echo "failed:12" > ${statusPath(panel)}; exit 12; }
            """.trimIndent()
            "marzneshin" -> """
              curl -fsSL https://github.com/marzneshin/marzneshin/raw/d3b25e23c4977c63eacc6aca591e0cdf0c2bcd68/script.sh -o ${'$'}WORK/marzneshin-install.sh || exit 10
              echo "$MARZNESHIN_INSTALLER_SHA256  ${'$'}WORK/marzneshin-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              run_until_healthy "sudo bash ${'$'}WORK/marzneshin-install.sh install --database sqlite </dev/null" "curl -fs -o /dev/null --max-time 5 http://127.0.0.1:8000/dashboard/"
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              printf '%s\ny\n%s\n%s\n' "${'$'}MRM_USERNAME" "${'$'}MRM_PASSWORD" "${'$'}MRM_PASSWORD" | sudo marzneshin cli admin create >/dev/null 2>&1 || { echo "failed:12" > ${statusPath(panel)}; exit 12; }
            """.trimIndent()
            "hiddify" -> """
              # Version-pinned bootstrap: clones Hiddify-Manager at v14.2.0, then runs its scripts/install.sh (needs the checkout), so no single-file sha256 pin applies.
              curl -fsSL https://i.hiddify.com/v14.2.0 -o ${'$'}WORK/hiddify-install.sh || exit 10
              sudo bash ${'$'}WORK/hiddify-install.sh </dev/null
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              sleep 3
            """.trimIndent()
            "remnawave" -> """
              ensure_docker || exit 14
              sudo mkdir -p /opt/remnawave/caddy
              sudo curl -fsSL https://raw.githubusercontent.com/remnawave/backend/6853666801d6d1925b6aec55824106100485777a/docker-compose-prod.yml -o /opt/remnawave/docker-compose.yml || exit 10
              echo "$REMNAWAVE_COMPOSE_SHA256  /opt/remnawave/docker-compose.yml" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              sudo curl -fsSL https://raw.githubusercontent.com/remnawave/backend/6853666801d6d1925b6aec55824106100485777a/.env.sample -o /opt/remnawave/.env || exit 10
              echo "$REMNAWAVE_ENV_SHA256  /opt/remnawave/.env" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              cd /opt/remnawave
              APP_SECRET=${'$'}(openssl rand -hex 32); METRICS_PASS=${'$'}(openssl rand -hex 16)
              WEBHOOK_SECRET=${'$'}(openssl rand -hex 32); DB_PASS=${'$'}(openssl rand -hex 16)
              sudo sed -i "s|^APP_SECRET=.*|APP_SECRET=${'$'}APP_SECRET|" .env
              sudo sed -i "s|^METRICS_PASS=.*|METRICS_PASS=${'$'}METRICS_PASS|" .env
              sudo sed -i "s|^WEBHOOK_SECRET_HEADER=.*|WEBHOOK_SECRET_HEADER=${'$'}WEBHOOK_SECRET|" .env
              sudo sed -i "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=${'$'}DB_PASS|" .env
              sudo sed -i "s|postgres://[^:]*:[^@]*@|postgres://postgres:${'$'}DB_PASS@|" .env
              sudo sed -i "s|^PANEL_DOMAIN=.*|PANEL_DOMAIN=${'$'}MRM_DOMAIN|" .env
              sudo sed -i "s|^FRONT_END_DOMAIN=.*|FRONT_END_DOMAIN=${'$'}MRM_DOMAIN|" .env
              sudo sed -i "s|^SUB_PUBLIC_DOMAIN=.*|SUB_PUBLIC_DOMAIN=${'$'}MRM_DOMAIN/api/sub|" .env
              sudo chmod 600 .env
              # Verify every sed actually landed; a renamed upstream
              # key must fail loudly, not boot with sample secrets.
              for key in APP_SECRET METRICS_PASS WEBHOOK_SECRET_HEADER POSTGRES_PASSWORD PANEL_DOMAIN FRONT_END_DOMAIN SUB_PUBLIC_DOMAIN; do
                sudo grep -q "^${'$'}key=." .env || { echo "[mrm] .env key missing after sed: ${'$'}key"; exit 18; }
              done
              sudo grep -Fq "PANEL_DOMAIN=${'$'}MRM_DOMAIN" .env || { echo "[mrm] PANEL_DOMAIN not set in .env"; exit 18; }
              printf 'https://%s {\n encode\n reverse_proxy * http://remnawave:3000\n}\n:443 {\n tls internal\n respond 204\n}\n' "${'$'}MRM_DOMAIN" | sudo tee caddy/Caddyfile >/dev/null
              printf 'services:\n  caddy:\n    image: caddy:2.9\n    container_name: caddy\n    restart: unless-stopped\n    ports:\n      - "80:80"\n      - "443:443"\n    volumes:\n      - ./Caddyfile:/etc/caddy/Caddyfile\n      - caddy-ssl-data:/data\n    networks:\n      - remnawave-network\nvolumes:\n  caddy-ssl-data:\nnetworks:\n  remnawave-network:\n    external: true\n' | sudo tee caddy/docker-compose.yml >/dev/null
              sudo docker compose up -d || { echo "failed:15" > ${statusPath(panel)}; exit 15; }
              sudo docker compose -f caddy/docker-compose.yml up -d || { echo "failed:16" > ${statusPath(panel)}; exit 16; }
              sleep 5
            """.trimIndent()
            "outline" -> """
              curl -fsSL https://raw.githubusercontent.com/OutlineFoundation/outline-apps/be1b02b9818cdb312f7cfcc761ec36c915c2091a/server_manager/install_scripts/install_server.sh -o ${'$'}WORK/outline-install.sh || exit 10
              echo "$OUTLINE_INSTALLER_SHA256  ${'$'}WORK/outline-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              printf 'y\n' | sudo bash ${'$'}WORK/outline-install.sh --hostname "${'$'}MRM_HOST" --api-port "${'$'}MRM_PORT" --keys-port "${'$'}MRM_SECONDARY_PORT"
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              sleep 3
            """.trimIndent()
            "wg-easy" -> """
              ensure_docker || exit 14
              sudo mkdir -p /opt/wg-easy
              cd /opt/wg-easy
              printf 'INIT_PASSWORD=%s\n' "${'$'}MRM_PASSWORD" | sudo tee .env >/dev/null
              sudo chmod 600 .env
              printf 'services:\n  wg-easy:\n    image: ghcr.io/wg-easy/wg-easy:15.5.0\n    container_name: wg-easy\n    restart: unless-stopped\n    cap_add:\n      - NET_ADMIN\n      - SYS_MODULE\n    sysctls:\n      - net.ipv4.ip_forward=1\n      - net.ipv4.conf.all.src_valid_mark=1\n    ports:\n      - "%s:%s/udp"\n      - "0.0.0.0:%s:51821/tcp"\n    volumes:\n      - etc_wireguard:/etc/wireguard\n      - /lib/modules:/lib/modules:ro\n    environment:\n      INSECURE: "true"\n      INIT_ENABLED: "true"\n      INIT_USERNAME: "%s"\n      INIT_PASSWORD: "${'$'}{INIT_PASSWORD}"\n      INIT_HOST: "%s"\n      INIT_PORT: "%s"\nvolumes:\n  etc_wireguard:\n' "${'$'}MRM_PORT" "${'$'}MRM_PORT" "${'$'}MRM_SECONDARY_PORT" "${'$'}MRM_USERNAME" "${'$'}MRM_HOST" "${'$'}MRM_PORT" | sudo tee docker-compose.yml >/dev/null
              sudo docker compose up -d || { echo "failed:15" > ${statusPath(panel)}; exit 15; }
              healthy=0
              for i in ${'$'}(seq 1 60); do
                if curl -fs -o /dev/null --max-time 3 "http://127.0.0.1:${'$'}MRM_SECONDARY_PORT/"; then healthy=1; break; fi
                sleep 3
              done
              # Unattended-setup password must not stay in .env/compose.
              printf '' | sudo tee .env >/dev/null
              sudo docker compose up -d >/dev/null 2>&1 || true
              sleep 3
              if [ "${'$'}healthy" -ne 1 ]; then
                echo "[mrm] wg-easy web UI never became healthy"
                echo "failed:17" > ${statusPath(panel)}
                exit 17
              fi
            """.trimIndent()
            "netbird" -> """
              ensure_docker || exit 14
              if ! command -v jq >/dev/null 2>&1; then
                if command -v apt-get >/dev/null 2>&1; then sudo apt-get update -qq && sudo apt-get install -y -qq jq || exit 14;
                elif command -v dnf >/dev/null 2>&1; then sudo dnf install -y jq || exit 14;
                elif command -v yum >/dev/null 2>&1; then sudo yum install -y jq || exit 14; fi
              fi
              sudo mkdir -p /opt/netbird && cd /opt/netbird
              curl -fsSL https://github.com/netbirdio/netbird/releases/download/v0.86.0/getting-started.sh -o ${'$'}WORK/netbird-install.sh || exit 10
              echo "$NETBIRD_INSTALLER_SHA256  ${'$'}WORK/netbird-install.sh" | sha256sum -c - >/dev/null || { echo "[mrm] installer checksum mismatch"; exit 10; }
              sudo env NETBIRD_DOMAIN="${'$'}MRM_DOMAIN" NETBIRD_LETSENCRYPT_EMAIL="${'$'}MRM_EMAIL" NETBIRD_NON_INTERACTIVE=true NETBIRD_REVERSE_PROXY_TYPE=0 NETBIRD_ENABLE_PROXY=false bash ${'$'}WORK/netbird-install.sh </dev/null
              code=${'$'}?
              if [ "${'$'}code" -ne 0 ]; then echo "failed:${'$'}code" > ${statusPath(panel)}; exit ${'$'}code; fi
              sleep 5
            """.trimIndent()
            else -> "echo unsupported; exit 20"
        }
        return """
            #!/bin/bash
            umask 077
            mkdir -p /root/.mrm && chmod 700 /root/.mrm || exit 11
            echo running > ${statusPath(panel)}
            WORK=${'$'}(mktemp -d /tmp/.mrm-panel.XXXXXX) || { echo "failed:11" > ${statusPath(panel)}; rm -f ${credentialsPath(panel)}; exit 11; }
            finish() {
              code=${'$'}?
              rm -f ${credentialsPath(panel)}
              rm -rf "${'$'}WORK"
              if [ "${'$'}code" -eq 0 ]; then echo done > ${statusPath(panel)}; else echo "failed:${'$'}code" > ${statusPath(panel)}; fi
            }
            trap finish EXIT
            ensure_docker() {
              if command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then return 0; fi
              curl -fsSL https://raw.githubusercontent.com/docker/docker-install/8ad27bd3ac871feabe62f1d926c4067800c1732f/install.sh -o "${'$'}WORK/get-docker.sh" || return 1
              echo "$DOCKER_INSTALLER_SHA256  ${'$'}WORK/get-docker.sh" | sha256sum -c - >/dev/null || return 1
              sudo sh "${'$'}WORK/get-docker.sh" || return 1
              sudo systemctl enable --now docker 2>/dev/null || true
              docker compose version >/dev/null 2>&1
            }
            # Installers that end following logs never exit: run detached,
            # poll health, then stop only the installer process group.
            run_until_healthy() {
              setsid bash -c "${'$'}1" &
              pid=${'$'}!
              for i in ${'$'}(seq 1 300); do
                if eval "${'$'}2" >/dev/null 2>&1; then
                  sleep 3
                  kill -TERM -${'$'}pid 2>/dev/null || true
                  wait ${'$'}pid 2>/dev/null
                  return 0
                fi
                if ! kill -0 ${'$'}pid 2>/dev/null; then
                  wait ${'$'}pid; return ${'$'}?
                fi
                sleep 3
              done
              kill -TERM -${'$'}pid 2>/dev/null || true
              return 17
            }
            {
              [ -s ${credentialsPath(panel)} ] || { echo "[mrm] credentials file missing"; exit 9; }
              set -a
              . ${credentialsPath(panel)}
              set +a
              echo "[mrm] installing ${panel.name} with the official method"
            ${body.prependIndent("  ")}
              unset MRM_DOMAIN MRM_EMAIL MRM_HOST MRM_PORT MRM_SECONDARY_PORT MRM_PATH MRM_USERNAME MRM_PASSWORD
              echo "[mrm] install finished"
              exit 0
            } >> ${logPath(panel)} 2>&1
        """.trimIndent()
    }

    /** Script base64 in the command; credentials only on stdin (0600). */
    fun launchSpec(
        panel: PanelInfo,
        options: GenericPanelInstallOptions,
        serverHost: String
    ): LaunchSpec {
        val script = Base64.getEncoder()
            .encodeToString(installScript(panel).toByteArray(Charsets.UTF_8))
        val setup = "${noSymlink("/root/.mrm")} && mkdir -p /root/.mrm && chmod 700 /root/.mrm" +
            " && printf '%s' '$script' | base64 -d > ${scriptPath(panel)}" +
            " && ${stdinSecretFile(credentialsPath(panel))}" +
            " && chmod 700 ${scriptPath(panel)}" +
            " && : > ${logPath(panel)} && chmod 600 ${logPath(panel)}" +
            " && : > ${statusPath(panel)} && chmod 600 ${statusPath(panel)}"
        return LaunchSpec(
            detachedLaunch(setup, scriptPath(panel)),
            credentialsFile(panel, options, serverHost).toByteArray(Charsets.UTF_8)
        )
    }

    fun pollCommand(panel: PanelInfo): String =
        "cat ${statusPath(panel)} 2>/dev/null; echo ---LOG---; tail -n 60 ${logPath(panel)} 2>/dev/null"

    fun parseProgress(output: String): PasarGuardInstall.InstallProgress =
        PasarGuardInstall.parseProgress(output)

    fun healthCommand(panel: PanelInfo, options: GenericPanelInstallOptions): String =
        when (panel.id) {
            "s-ui" -> """
                if [ -x /usr/local/s-ui/sui ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'service=%s\n' "${'$'}(systemctl is-active s-ui 2>/dev/null)"
                printf 'http=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:${options.port}/${options.normalizedPath}/ 2>/dev/null)"
            """.trimIndent()
            "tx-ui" -> """
                if [ -x /usr/local/x-ui/x-ui ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'service=%s\n' "${'$'}(systemctl is-active x-ui 2>/dev/null)"
                printf 'http=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:${options.port}/${options.normalizedPath}/ 2>/dev/null)"
            """.trimIndent()
            "rebecca" -> """
                if [ -d /opt/rebecca ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'service=%s\n' "${'$'}(systemctl is-active rebecca 2>/dev/null)"
                printf 'http=%s\n' "${'$'}(curl -sk -o /dev/null -w '%{http_code}' --max-time 8 --resolve ${options.domain.trim()}:8000:127.0.0.1 https://${options.domain.trim()}:8000/dashboard/ 2>/dev/null)"
            """.trimIndent()
            "marzban" -> """
                if [ -d /opt/marzban ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'containers=%s\n' "${'$'}(docker ps --format '{{.Names}}' 2>/dev/null | grep -i marzban | tr '\n' ',')"
                printf 'http=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:8000/dashboard/ 2>/dev/null)"
            """.trimIndent()
            "marzneshin" -> """
                if [ -d /etc/opt/marzneshin ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'containers=%s\n' "${'$'}(docker ps --format '{{.Names}}' 2>/dev/null | grep -i marz | tr '\n' ',')"
                printf 'http=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:8000/dashboard/ 2>/dev/null)"
            """.trimIndent()
            "hiddify" -> """
                if [ -d /opt/hiddify-manager ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'service=%s\n' "${'$'}(systemctl is-active hiddify-panel 2>/dev/null)"
                printf 'http=%s\n' "${'$'}(curl -sk -o /dev/null -w '%{http_code}' --max-time 8 https://127.0.0.1/ 2>/dev/null)"
            """.trimIndent()
            "remnawave" -> """
                if [ -d /opt/remnawave ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'containers=%s\n' "${'$'}(docker ps --format '{{.Names}}' 2>/dev/null | grep -Ei 'remnawave|caddy' | tr '\n' ',')"
                printf 'http=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:3001/health 2>/dev/null)"
            """.trimIndent()
            "outline" -> """
                if [ -d /opt/outline ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'containers=%s\n' "${'$'}(docker ps --format '{{.Names}}' 2>/dev/null | grep -Ei 'shadowbox|watchtower' | tr '\n' ',')"
                printf 'http=%s\n' "${'$'}(curl -sk -o /dev/null -w '%{http_code}' --max-time 8 https://127.0.0.1:${options.port}/ 2>/dev/null)"
            """.trimIndent()
            "wg-easy" -> """
                if [ -d /opt/wg-easy ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'containers=%s\n' "${'$'}(docker ps --format '{{.Names}}' 2>/dev/null | grep -i wg-easy | tr '\n' ',')"
                printf 'http=%s\n' "${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 8 http://127.0.0.1:${options.secondaryPort}/ 2>/dev/null)"
            """.trimIndent()
            "netbird" -> """
                if [ -d /opt/netbird ]; then echo 'files=1'; else echo 'files=0'; fi
                printf 'containers=%s\n' "${'$'}(docker ps --format '{{.Names}}' 2>/dev/null | grep -i netbird | tr '\n' ',')"
                printf 'http=%s\n' "${'$'}(curl -sk -o /dev/null -w '%{http_code}' --max-time 8 --resolve ${options.domain.trim()}:443:127.0.0.1 https://${options.domain.trim()}/ 2>/dev/null)"
            """.trimIndent()
            else -> "echo 'files=0'"
        }

    data class Health(
        val filesPresent: Boolean,
        val serviceActive: Boolean,
        val containers: List<String>,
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
            containers = values["containers"].orEmpty().split(',')
                .map { it.trim() }.filter { it.isNotBlank() },
            dashboardReachable = (http.toIntOrNull() ?: 0) in 200..399
        )
    }

    /** Extra secret handover read once after install, if the panel has one. */
    fun handoverCommand(panel: PanelInfo): String? = when (panel.id) {
        "hiddify" -> "sudo -n hiddify admin 2>/dev/null || hiddify admin 2>/dev/null"
        "outline" -> "grep -o '{.*apiUrl.*}' ${logPath(panel)} 2>/dev/null | tail -n 1"
        else -> null
    }

    fun handoverLabel(panel: PanelInfo): String = when (panel.id) {
        "hiddify" -> "لینک مخفی مدیر"
        "outline" -> "کلید مدیریت Outline (JSON)"
        else -> "اطلاعات تحویل"
    }

    fun dashboardUrl(
        panel: PanelInfo,
        options: GenericPanelInstallOptions,
        serverHost: String
    ): String {
        val domain = options.domain.trim()
        val host = domain.ifBlank { serverHost }
        return when (panel.id) {
            "s-ui", "tx-ui" -> "http://$host:${options.port}/${options.normalizedPath}/"
            // Rebecca gets SSL only when an email was given and the
            // issue step ran; otherwise the dashboard is tunnel-only.
            "rebecca" ->
                if (domain.isNotBlank() && options.email.isNotBlank()) {
                    "https://$domain:8000/dashboard/"
                } else {
                    "http://127.0.0.1:8000/dashboard/ (با تونل SSH: ssh -L 8000:localhost:8000 root@$serverHost)"
                }
            // The optional domain is never wired into Marzban/
            // Marzneshin or given a certificate by the installer, so
            // claiming an https domain URL would be a lie.
            "marzban", "marzneshin" -> "http://$serverHost:8000/dashboard/"
            "hiddify" -> "لینک مخفی مدیر پایین آمده است؛ همان را باز کن."
            "remnawave" -> "https://$domain/"
            "outline" -> "پنل وب ندارد؛ کلید مدیریت پایین را در Outline Manager وارد کن."
            "wg-easy" -> "http://$host:${options.secondaryPort}/"
            "netbird" -> "https://$domain/setup"
            else -> host
        }
    }

    fun resultNote(panel: PanelInfo): String = when (panel.id) {
        "hiddify" -> "لینک مدیر مثل رمز است؛ بازش کن و در راه‌اندازی سریع، رمز مدیر را خودت بگذار. دامنه را هم همان‌جا یا بعداً اضافه کن."
        "remnawave" -> "همین حالا در داشبورد ثبت‌نام کن؛ اولین کاربر، مدیر کل می‌شود. پنل برای ترافیک به نود جدا نیاز دارد که از داخل پنل ساخته می‌شود."
        "netbird" -> "همین حالا مدیر را در صفحهٔ setup بساز؛ اولین مدیر مالک شبکه است. پورت UDP 3478 هم باید در فایروال ارائه‌دهنده باز باشد."
        "outline" -> "کلید مدیریت مثل رمز است و رمزگذاری‌شده روی گوشی ذخیره شد؛ پورت کلیدها باید TCP و UDP در فایروال ارائه‌دهنده باز باشد."
        "wg-easy" -> "رابط وب روی HTTP است؛ رمز مدیر را نگه دار و اگر دامنه داری، پشت ریورس‌پروکسی HTTPS ببرش. پورت WireGuard باید UDP در فایروال ارائه‌دهنده باز باشد."
        "rebecca" -> "داشبورد با IP باز نمی‌شود؛ با دامنه و SSL وارد شو. نود Rebecca جدا نصب می‌شود."
        "marzban", "marzneshin" -> "این پروژه نگهداری فعالی ندارد؛ بکاپ بگیر و برای فروش، مهاجرت به پنل زنده را در نظر داشته باش."
        "s-ui", "tx-ui" -> "پنل فعلاً روی HTTP است؛ برای امنیت، داخل پنل گواهی SSL بگیر و ورود دومرحله‌ای را روشن کن."
        else -> "اطلاعات ورود رمزگذاری‌شده روی گوشی ذخیره شد."
    }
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
            umask 077
            mkdir -p /root/.mrm && chmod 700 /root/.mrm || exit 11
            echo running > ${statusPath(action)}
            finish() {
              code=${'$'}?
              if [ "${'$'}code" -eq 0 ]; then echo done > ${statusPath(action)}; else echo "failed:${'$'}code" > ${statusPath(action)}; fi
            }
            trap finish EXIT
            {
              echo "[mrm] ${'$'}(date '+%F %T') ${action.command}"
              ${action.command}
              code=${'$'}?
              echo "[mrm] exit code: ${'$'}code"
              exit ${'$'}code
            } >> ${logPath(action)} 2>&1
        """.trimIndent()
    }

    /** Uploads the (secret-free) script base64 and launches detached. */
    fun launchSpec(action: PasarGuardAction): LaunchSpec {
        val encoded = Base64.getEncoder()
            .encodeToString(script(action).toByteArray(Charsets.UTF_8))
        val scriptPath = "/root/.mrm/pasarguard-${action.id}.sh"
        val setup = "${noSymlink("/root/.mrm")} && mkdir -p /root/.mrm && chmod 700 /root/.mrm" +
            " && printf '%s' '$encoded' | base64 -d > $scriptPath" +
            " && chmod 700 $scriptPath" +
            " && : > ${logPath(action)} && chmod 600 ${logPath(action)}" +
            " && : > ${statusPath(action)} && chmod 600 ${statusPath(action)}"
        return LaunchSpec(detachedLaunch(setup, scriptPath))
    }

    /** Poll: status line first, then the log tail (same shape as install). */
    fun pollCommand(action: PasarGuardAction): String =
        "cat ${statusPath(action)} 2>/dev/null; echo ---LOG---; tail -n 60 ${logPath(action)} 2>/dev/null"

    fun parseProgress(output: String): PasarGuardInstall.InstallProgress =
        PasarGuardInstall.parseProgress(output)
}
