package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import java.io.File

private val procNetDevFile = File("/proc/net/dev")
private val procNetWirelessFile = File("/proc/net/wireless")

internal actual fun currentProcessRxBytes(): Long? {
    if (!procNetDevFile.exists()) return null
    return runCatching {
        var total = 0L
        var foundAny = false
        procNetDevFile.useLines { lines ->
            lines.drop(2).forEach { line ->
                val colon = line.indexOf(':')
                if (colon <= 0) return@forEach
                val iface = line.substring(0, colon).trim()
                if (iface == "lo") return@forEach
                val rxToken = line.substring(colon + 1).trim().split(Regex("\\s+")).firstOrNull()
                val rx = rxToken?.toLongOrNull() ?: return@forEach
                total += rx
                foundAny = true
            }
        }
        if (foundAny) total else null
    }.getOrNull()
}

@Composable
internal actual fun rememberPlayerNetworkSignalReader(): () -> PlayerNetworkSignal? = {
    readLinuxWirelessSignal()
}

private fun readLinuxWirelessSignal(): PlayerNetworkSignal? {
    if (!procNetWirelessFile.exists()) return null
    return runCatching {
        val dataLine = procNetWirelessFile.useLines { lines ->
            lines.drop(2).firstOrNull { it.contains(':') }
        } ?: return@runCatching null
        val fields = dataLine.substringAfter(':').trim().split(Regex("\\s+"))
        val levelDbm = fields.getOrNull(1)?.trimEnd('.')?.toIntOrNull()
        val quality = fields.getOrNull(0)?.trimEnd('.')?.toIntOrNull()
        val bars = when {
            levelDbm != null && levelDbm < 0 -> rssiToSignalBars(levelDbm)
            quality != null -> ((quality.coerceIn(0, 70) * 4) / 70).coerceIn(0, 4)
            else -> return@runCatching null
        }
        PlayerNetworkSignal(PlayerSignalTransport.Wifi, bars)
    }.getOrNull()
}
