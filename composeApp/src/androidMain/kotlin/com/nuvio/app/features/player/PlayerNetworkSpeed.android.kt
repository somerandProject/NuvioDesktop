package com.nuvio.app.features.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import android.telephony.TelephonyManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

internal actual fun currentProcessRxBytes(): Long? =
    TrafficStats.getUidRxBytes(Process.myUid())
        .takeIf { it >= 0L && it != TrafficStats.UNSUPPORTED.toLong() }

@Composable
internal actual fun rememberPlayerNetworkSignalReader(): () -> PlayerNetworkSignal? {
    val appContext = LocalContext.current.applicationContext
    return remember(appContext) {
        { readAndroidNetworkSignal(appContext) }
    }
}

private fun readAndroidNetworkSignal(context: Context): PlayerNetworkSignal? = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return@runCatching null
    val network = cm.activeNetwork
        ?: return@runCatching PlayerNetworkSignal(PlayerSignalTransport.None, 0)
    val caps = cm.getNetworkCapabilities(network)
        ?: return@runCatching PlayerNetworkSignal(PlayerSignalTransport.None, 0)

    when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
            PlayerNetworkSignal(PlayerSignalTransport.Ethernet, 4)

        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
            val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps.signalStrength.takeIf { it != Int.MIN_VALUE }
            } else {
                null
            } ?: run {
                val wm = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                wm?.connectionInfo?.rssi
            } ?: Int.MIN_VALUE
            PlayerNetworkSignal(PlayerSignalTransport.Wifi, rssiToSignalBars(rssi))
        }

        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
            val level = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                tm?.signalStrength?.level?.coerceIn(0, 4) ?: 2
            } else {
                2
            }
            PlayerNetworkSignal(PlayerSignalTransport.Cellular, level)
        }

        else -> PlayerNetworkSignal(PlayerSignalTransport.None, 0)
    }
}.getOrNull()
