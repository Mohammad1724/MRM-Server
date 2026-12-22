package com.mrm.server.model

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Stable, dependency-free serialization for the persisted server list.
 * The encoded text is only ever stored inside CredentialVault encryption,
 * because it contains proxy credentials and server addresses.
 */
object ServerProfileCodec {
    private const val VERSION = "v1"

    fun encode(profiles: List<ServerProfile>): String =
        (listOf(VERSION) + profiles.map(::encodeOne)).joinToString("\n")

    fun decode(text: String?): List<ServerProfile> {
        if (text.isNullOrBlank()) return emptyList()
        val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
        if (lines.firstOrNull() != VERSION) return emptyList()
        val seenIds = mutableSetOf<String>()
        return lines.drop(1)
            .mapNotNull { runCatching { decodeOne(it) }.getOrNull() }
            // Blank ids cannot be keyed in the vault and duplicate ids
            // would shadow each other; drop blanks, keep the first.
            .filter { it.id.isNotBlank() && seenIds.add(it.id) }
    }

    private fun encodeOne(p: ServerProfile): String = listOf(
        p.id, p.name, p.host, p.port.toString(), p.username,
        p.proxy.type.name, p.proxy.host, p.proxy.port.toString(),
        p.proxy.username, p.proxy.password, p.status.name,
        p.cpuPercent?.toString().orEmpty(), p.ramPercent?.toString().orEmpty(),
        p.diskPercent?.toString().orEmpty(), p.latencyMs?.toString().orEmpty(),
        p.panel.orEmpty(), p.panelChecked.toString(), p.osName.orEmpty(),
        p.kernel.orEmpty(), p.uptimeSeconds?.toString().orEmpty(),
        p.cpuCores?.toString().orEmpty(), p.loadAverage?.toString().orEmpty(),
        p.ramUsedKb?.toString().orEmpty(), p.ramTotalKb?.toString().orEmpty(),
        p.diskUsedKb?.toString().orEmpty(), p.diskTotalKb?.toString().orEmpty(),
        p.lastCheckedLabel
    ).joinToString("|") { URLEncoder.encode(it, "UTF-8") }

    private fun decodeOne(line: String): ServerProfile? {
        val raw = line.split("|").map { URLDecoder.decode(it, "UTF-8") }
        // Tolerant versioned decode: a record written by an older build
        // pads its missing trailing fields with defaults instead of
        // vanishing. A line too short to hold id/name/host/port/user
        // is corrupt, not old, and is dropped.
        if (raw.size < 5) return null
        val defaults = listOf(
            "", "", "", "22", "root", "NONE", "", "1080", "", "",
            "UNKNOWN", "", "", "", "", "", "false", "", "", "", "",
            "", "", "", "", "", "بررسی نشده"
        )
        val f = List(27) { i -> raw.getOrElse(i) { defaults[i] } }
        if (f[0].isBlank() || f[2].isBlank()) return null
        fun percent(v: String) = v.toIntOrNull()?.coerceIn(0, 100)
        fun nonNegative(v: String) = v.toLongOrNull()?.takeIf { it >= 0 }
        val ramTotal = nonNegative(f[23])
        val diskTotal = nonNegative(f[25])
        return ServerProfile(
            id = f[0], name = f[1], host = f[2],
            port = f[3].toIntOrNull()?.takeIf { it in 1..65535 } ?: 22,
            username = f[4].ifBlank { "root" },
            // A proxy type with no host is unusable legacy/corrupt state;
            // never resurrect it as an ON switch with empty fields.
            proxy = ProxyConfig(
                type = runCatching { ProxyType.valueOf(f[5]) }.getOrNull()
                    ?.takeIf { f[6].isNotBlank() } ?: ProxyType.NONE,
                host = f[6],
                port = f[7].toIntOrNull()?.takeIf { it in 1..65535 } ?: 1080,
                username = f[8], password = f[9]
            ),
            status = runCatching { ServerStatus.valueOf(f[10]) }.getOrNull()
                ?: ServerStatus.UNKNOWN,
            cpuPercent = percent(f[11]), ramPercent = percent(f[12]),
            diskPercent = percent(f[13]),
            latencyMs = f[14].toIntOrNull()?.coerceIn(0, 600_000),
            panel = f[15].takeIf { it.isNotEmpty() },
            panelChecked = f[16].toBooleanStrictOrNull() ?: false,
            osName = f[17].takeIf { it.isNotEmpty() },
            kernel = f[18].takeIf { it.isNotEmpty() },
            uptimeSeconds = nonNegative(f[19]),
            cpuCores = f[20].toIntOrNull()?.takeIf { it > 0 }?.coerceAtMost(4096),
            // NaN/Infinity load must never reach the UI or health maths.
            loadAverage = f[21].toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 },
            ramUsedKb = nonNegative(f[22])?.let { used ->
                if (ramTotal != null) minOf(used, ramTotal) else used
            },
            ramTotalKb = ramTotal,
            diskUsedKb = nonNegative(f[24])?.let { used ->
                if (diskTotal != null) minOf(used, diskTotal) else used
            },
            diskTotalKb = diskTotal,
            lastCheckedLabel = f[26].ifBlank { "بررسی نشده" }
        )
    }
}
