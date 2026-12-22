package com.mrm.server.model

import kotlin.math.roundToInt

/**
 * One read-only snapshot collected over SSH after a successful login.
 * Every field is nullable: a value the server did not report stays unknown
 * in the UI instead of being invented.
 */
data class ServerStats(
    val cpuPercent: Int? = null,
    val ramPercent: Int? = null,
    val ramUsedKb: Long? = null,
    val ramTotalKb: Long? = null,
    val diskPercent: Int? = null,
    val diskUsedKb: Long? = null,
    val diskTotalKb: Long? = null,
    val latencyMs: Int? = null,
    val uptimeSeconds: Long? = null,
    val osName: String? = null,
    val kernel: String? = null,
    val cpuCores: Int? = null,
    val loadAverage: Double? = null,
    /** Display name of a detected panel, or null when none was found. */
    val panel: String? = null,
    /** True only when the detection checks actually ran on the server. */
    val panelChecked: Boolean = false
)

/**
 * Safe, read-only probe. It only reads /proc, /etc/os-release, df output and
 * checks whether well-known panel install paths / processes exist. It never
 * writes, installs, restarts or signals anything, and needs no sudo.
 * Output is stable `key=value` lines so [ServerStatsParser] stays simple.
 */
object ServerStatsProbe {
    // CPU needs two /proc/stat samples; the sampler sleeps this long between
    // them, and the SSH layer subtracts it from the measured round trip.
    const val CPU_SAMPLE_MS = 700L

    val command: String = """
        LC_ALL=C; export LC_ALL
        os_name=""
        if [ -r /etc/os-release ]; then
          os_name=${'$'}(sed -n 's/^PRETTY_NAME=//p' /etc/os-release | head -n 1 | tr -d '"')
        fi
        [ -n "${'$'}os_name" ] || os_name=${'$'}(uname -s 2>/dev/null)
        printf 'os=%s\n' "${'$'}os_name"
        printf 'kernel=%s\n' "${'$'}(uname -r 2>/dev/null)"
        printf 'cores=%s\n' "${'$'}(nproc 2>/dev/null || grep -c '^processor' /proc/cpuinfo 2>/dev/null)"
        printf 'uptime=%s\n' "${'$'}(awk '{print int(${'$'}1)}' /proc/uptime 2>/dev/null)"
        printf 'load=%s\n' "${'$'}(awk '{print ${'$'}1}' /proc/loadavg 2>/dev/null)"
        cpu1=${'$'}(awk '/^cpu /{idle=${'$'}5+${'$'}6; total=0; for(i=2;i<=NF;i++) total+=${'$'}i; print idle, total}' /proc/stat 2>/dev/null)
        sleep 0.7
        cpu2=${'$'}(awk '/^cpu /{idle=${'$'}5+${'$'}6; total=0; for(i=2;i<=NF;i++) total+=${'$'}i; print idle, total}' /proc/stat 2>/dev/null)
        printf 'cpu=%s\n' "${'$'}(printf '%s %s\n' "${'$'}cpu1" "${'$'}cpu2" | awk '{dt=${'$'}4-${'$'}2; di=${'$'}3-${'$'}1; if (dt>0) printf "%d", (100*(dt-di)/dt)+0.5}')"
        printf 'mem_total_kb=%s\n' "${'$'}(awk '/^MemTotal:/{print ${'$'}2}' /proc/meminfo 2>/dev/null)"
        printf 'mem_available_kb=%s\n' "${'$'}(awk '/^MemAvailable:/{print ${'$'}2}' /proc/meminfo 2>/dev/null)"
        df -Pk / 2>/dev/null | awk 'NR==2{printf "disk_total_kb=%s\ndisk_used_kb=%s\ndisk_percent=%s\n", ${'$'}2, ${'$'}3, ${'$'}5}'
        containers=${'$'}(docker ps --format '{{.Names}}' 2>/dev/null)
        has_container() { printf '%s\n' "${'$'}containers" | grep -qi "${'$'}1"; }
        panel=""
        if [ -d /opt/pasarguard ] || [ -d /var/lib/pasarguard ] || [ -e /etc/systemd/system/pasarguard.service ] || has_container 'pasarguard'; then panel="PasarGuard";
        elif [ -d /opt/marzban ] || [ -d /var/lib/marzban ] || [ -e /etc/systemd/system/marzban.service ] || has_container 'marzban'; then panel="Marzban";
        elif [ -d /usr/local/x-ui ] || [ -d /etc/x-ui ] || [ -e /etc/systemd/system/x-ui.service ] || has_container 'x-ui'; then panel="3x-ui/TX-UI";
        elif [ -d /usr/local/s-ui ] || [ -d /etc/s-ui ] || [ -e /etc/systemd/system/s-ui.service ] || has_container 's-ui'; then panel="S-UI";
        elif [ -d /opt/hiddify-manager ] || [ -d /opt/hiddify ] || has_container 'hiddify'; then panel="Hiddify";
        elif [ -d /opt/remnawave ] || has_container 'remnawave'; then panel="Remnawave";
        elif [ -d /opt/rebecca ] || has_container 'rebecca'; then panel="Rebecca";
        elif [ -d /etc/opt/marzneshin ] || has_container 'marzneshin'; then panel="Marzneshin";
        elif [ -d /opt/outline ] || has_container 'shadowbox'; then panel="Outline";
        elif [ -d /opt/wg-easy ] || has_container 'wg-easy'; then panel="wg-easy";
        elif [ -d /opt/netbird ] || has_container 'netbird'; then panel="NetBird";
        fi
        printf 'panel=%s\n' "${'$'}panel"
        printf 'panel_checked=1\n'
    """.trimIndent()
}

object ServerStatsParser {
    fun parse(output: String, latencyMs: Int? = null): ServerStats {
        val values = linkedMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep > 0) values[line.substring(0, sep).trim()] = line.substring(sep + 1).trim()
        }
        fun long(key: String) = values[key]?.toLongOrNull()
        fun percent(key: String) = values[key]?.removeSuffix("%")?.toDoubleOrNull()
            ?.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 100)

        val memTotal = long("mem_total_kb")?.takeIf { it > 0 }
        val memAvailable = long("mem_available_kb")?.takeIf { it >= 0 }
        val ramUsed = if (memTotal != null && memAvailable != null && memAvailable <= memTotal) {
            memTotal - memAvailable
        } else null
        val ramPercent = if (memTotal != null && ramUsed != null) {
            (ramUsed * 100.0 / memTotal).roundToInt().coerceIn(0, 100)
        } else null

        val diskTotal = long("disk_total_kb")?.takeIf { it > 0 }
        // Used can never exceed total; a corrupt df line must not
        // render as e.g. 900 GiB used of 80 GiB.
        val diskUsed = long("disk_used_kb")?.takeIf { it >= 0 }
            ?.let { used -> if (diskTotal != null) minOf(used, diskTotal) else used }

        return ServerStats(
            cpuPercent = percent("cpu"),
            ramPercent = ramPercent,
            ramUsedKb = ramUsed,
            ramTotalKb = memTotal,
            diskPercent = percent("disk_percent"),
            diskUsedKb = diskUsed,
            diskTotalKb = diskTotal,
            latencyMs = latencyMs?.coerceIn(0, 600_000),
            uptimeSeconds = long("uptime")?.takeIf { it >= 0 },
            osName = values["os"]?.takeIf { it.isNotBlank() },
            kernel = values["kernel"]?.takeIf { it.isNotBlank() },
            cpuCores = values["cores"]?.toIntOrNull()?.takeIf { it > 0 }
                ?.coerceAtMost(4096),
            loadAverage = values["load"]?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 },
            panel = values["panel"]?.takeIf { it.isNotBlank() },
            panelChecked = values["panel_checked"] == "1"
        )
    }
}
