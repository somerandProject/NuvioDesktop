package com.nuvio.app.features.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.TimeSource

internal enum class PlayerSignalTransport { Wifi, Cellular, Ethernet, None }

internal data class PlayerNetworkSignal(
    val transport: PlayerSignalTransport,
    val bars: Int,
)

internal expect fun currentProcessRxBytes(): Long?

@Composable
internal expect fun rememberPlayerNetworkSignalReader(): () -> PlayerNetworkSignal?

private const val KB_BYTES = 1024L
private const val MB_BYTES = 1024L * 1024L
private const val SLOW_THRESHOLD_BPS = 512L * KB_BYTES
private const val FAST_THRESHOLD_BPS = (5L * MB_BYTES) / 2L // 2.5 MB/s

private val SpeedPillShape = RoundedCornerShape(50)
private val SignalBarShape = RoundedCornerShape(1.dp)
private val SpeedPillFill = Color(0xFF0B0E14).copy(alpha = 0.62f)
private val SpeedPillBorderBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.24f),
        Color.White.copy(alpha = 0.06f),
    ),
)
private val SpeedPillDividerColor = Color.White.copy(alpha = 0.16f)

private val SpeedIdleColor = Color.White.copy(alpha = 0.45f)
private val SpeedSlowColor = Color(0xFFFBBF24)
private val SpeedModerateColor = Color(0xFF38BDF8)
private val SpeedFastColor = Color(0xFF34D399)

private val SignalBarInactiveColor = Color.White.copy(alpha = 0.22f)
private val SignalWeakColor = Color(0xFFF87171)
private val SignalBarHeights = listOf(4.dp, 7.dp, 10.dp, 13.dp)

private val SpeedValueTextStyle = TextStyle(
    fontSize = 12.sp,
    fontWeight = FontWeight.SemiBold,
    color = Color.White,
    fontFeatureSettings = "tnum",
)

private val SpeedUnitTextStyle = TextStyle(
    fontSize = 10.5.sp,
    fontWeight = FontWeight.Medium,
    color = Color.White.copy(alpha = 0.72f),
)

internal fun formatNetworkSpeedParts(bytesPerSec: Long): Pair<String, String> {
    if (bytesPerSec <= 0L) return "0" to "KB/s"
    if (bytesPerSec < MB_BYTES) {
        return (bytesPerSec / KB_BYTES).coerceAtLeast(1L).toString() to "KB/s"
    }
    val tenths = (bytesPerSec * 10L + MB_BYTES / 2L) / MB_BYTES
    return "${tenths / 10L}.${tenths % 10L}" to "MB/s"
}

internal fun rssiToSignalBars(rssiDbm: Int): Int {
    if (rssiDbm == Int.MIN_VALUE || rssiDbm <= -100) return 0
    return when {
        rssiDbm >= -55 -> 4
        rssiDbm >= -67 -> 3
        rssiDbm >= -78 -> 2
        rssiDbm >= -88 -> 1
        else -> 0
    }
}

@Composable
internal fun PlayerNetworkSpeedBadge(modifier: Modifier = Modifier) {
    val speedSupported = remember { currentProcessRxBytes() != null }
    val readSignal = rememberPlayerNetworkSignalReader()
    var signal by remember { mutableStateOf(readSignal()) }
    if (!speedSupported && signal == null) return

    var bytesPerSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var previousBytes = currentProcessRxBytes()
        var previousMark = TimeSource.Monotonic.markNow()
        while (true) {
            delay(1_000L)
            signal = readSignal()
            val prev = previousBytes
            if (prev != null) {
                val nowBytes = currentProcessRxBytes()
                if (nowBytes != null) {
                    val elapsedMs = previousMark.elapsedNow().inWholeMilliseconds
                    previousMark = TimeSource.Monotonic.markNow()
                    val deltaBytes = (nowBytes - prev).coerceAtLeast(0L)
                    previousBytes = nowBytes
                    if (elapsedMs > 0L) {
                        bytesPerSec = (deltaBytes * 1_000L) / elapsedMs
                    }
                } else {
                    previousBytes = null
                }
            }
        }
    }

    val targetAccent = when {
        bytesPerSec <= 0L -> SpeedIdleColor
        bytesPerSec < SLOW_THRESHOLD_BPS -> SpeedSlowColor
        bytesPerSec < FAST_THRESHOLD_BPS -> SpeedModerateColor
        else -> SpeedFastColor
    }
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 350),
        label = "networkSpeedAccent",
    )
    val (valueText, unitText) = formatNetworkSpeedParts(bytesPerSec)
    val currentSignal = signal

    Row(
        modifier = modifier
            .clip(SpeedPillShape)
            .background(SpeedPillFill)
            .border(width = 0.75.dp, brush = SpeedPillBorderBrush, shape = SpeedPillShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (currentSignal != null) {
            SignalStrengthBars(bars = currentSignal.bars)
        }
        if (currentSignal != null && speedSupported) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(10.dp)
                    .background(SpeedPillDividerColor),
            )
        }
        if (speedSupported) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (currentSignal == null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = valueText,
                    style = SpeedValueTextStyle,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = unitText,
                    style = SpeedUnitTextStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun SignalStrengthBars(bars: Int) {
    val clamped = bars.coerceIn(0, 4)
    val targetColor = when (clamped) {
        4 -> SpeedFastColor
        3 -> SpeedModerateColor
        2 -> SpeedSlowColor
        1 -> SignalWeakColor
        else -> SignalBarInactiveColor
    }
    val activeColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 350),
        label = "networkSignalColor",
    )
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
    ) {
        SignalBarHeights.forEachIndexed { index, barHeight ->
            val filled = index < clamped
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(barHeight)
                    .clip(SignalBarShape)
                    .background(if (filled) activeColor else SignalBarInactiveColor),
            )
        }
    }
}
