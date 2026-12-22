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
        return lines.drop(1).mapNotNull { runCatching { decodeOne(it) }.getOrNull() }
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

    private fun decodeOne(line: String): ServerProfile {
        val f = line.split("|").map { URLDecoder.decode(it, "UTF-8") }
        require(f.size == 27)
        return ServerProfile(
            id = f[0], name = f[1], host = f[2], port = f[3].toInt(),
            username = f[4],
            // A proxy type with no host is unusable legacy/corrupt state;
            // never resurrect it as an ON switch with empty fields.
            proxy = ProxyConfig(
                type = ProxyType.valueOf(f[5]).takeIf { f[6].isNotBlank() }
                    ?: ProxyType.NONE,
                host = f[6],
                port = f[7].toInt(), username = f[8], password = f[9]
            ),
            status = ServerStatus.valueOf(f[10]),
            cpuPercent = f[11].toIntOrNull(), ramPercent = f[12].toIntOrNull(),
            diskPercent = f[13].toIntOrNull(), latencyMs = f[14].toIntOrNull(),
            panel = f[15].takeIf { it.isNotEmpty() },
            panelChecked = f[16].toBooleanStrict(),
            osName = f[17].takeIf { it.isNotEmpty() },
            kernel = f[18].takeIf { it.isNotEmpty() },
            uptimeSeconds = f[19].toLongOrNull(),
            cpuCores = f[20].toIntOrNull(), loadAverage = f[21].toDoubleOrNull(),
            ramUsedKb = f[22].toLongOrNull(), ramTotalKb = f[23].toLongOrNull(),
            diskUsedKb = f[24].toLongOrNull(), diskTotalKb = f[25].toLongOrNull(),
            lastCheckedLabel = f[26]
        )
    }
}
