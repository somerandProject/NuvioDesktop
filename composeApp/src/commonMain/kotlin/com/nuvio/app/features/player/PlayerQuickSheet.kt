/*
 * Adapted from Streamlah (https://github.com/Latrixz/streamlah) by Latrixz.
 * Original files: shared/src/commonMain/kotlin/PlayerQuick.kt & PlayerPanel.kt
 * License: GNU General Public License v3.0 (GPL-3.0)
 */
package com.nuvio.app.features.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class PlayerQuickSheet { Speed, Resize }

internal enum class PlayerQuickPanelTab(val label: String) {
    Sources("Sources"),
    Subtitles("Subs"),
    Audio("Audio"),
    Episodes("Episodes"),
}

internal const val QUICK_SPEED_MIN = 0.25f
internal const val QUICK_SPEED_MAX = 4.0f
private const val QUICK_SPEED_RANGE = QUICK_SPEED_MAX - QUICK_SPEED_MIN
private const val QUICK_SPEED_NORMAL_MARK = (1.0f - QUICK_SPEED_MIN) / QUICK_SPEED_RANGE

internal val QuickSpeedPresets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

private val QuickSheetScrim = Color.Black.copy(alpha = 0.34f)
private val QuickSheetShape = RoundedCornerShape(24.dp)
private val QuickSheetFill = Color(0xEB0E1015)
private val QuickSheetBorderBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.24f),
        Color.White.copy(alpha = 0.06f),
    ),
)
private val QuickChipTrackFill = Color(0x17FFFFFF)
private val QuickChipShape = RoundedCornerShape(12.dp)
private val QuickResizeCardShape = RoundedCornerShape(14.dp)
private val QuickPanelPillShape = RoundedCornerShape(50)
private val QuickPanelPillFill = Color(0xE80E1015)
private val QuickTrackInactive = Color(0x26FFFFFF)
private val QuickTrackMark = Color(0x730E1015)

private val QuickSpeedValueStyle = TextStyle(
    fontSize = 13.5.sp,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
)

internal fun snapQuickPlaybackSpeed(raw: Float): Float =
    ((raw.coerceIn(QUICK_SPEED_MIN, QUICK_SPEED_MAX) * 4f).roundToInt() / 4f)

internal fun quickSpeedProgress(speed: Float): Float =
    ((speed.coerceIn(QUICK_SPEED_MIN, QUICK_SPEED_MAX) - QUICK_SPEED_MIN) / QUICK_SPEED_RANGE)

internal fun quickSpeedFromProgress(fraction: Float): Float =
    snapQuickPlaybackSpeed(QUICK_SPEED_MIN + fraction.coerceIn(0f, 1f) * QUICK_SPEED_RANGE)

@Composable
internal fun PlayerQuickSheetOverlay(
    sheet: PlayerQuickSheet,
    currentSpeed: Float,
    currentResizeMode: PlayerResizeMode,
    onSelectSpeed: (Float) -> Unit,
    onSelectResizeMode: (PlayerResizeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
            .background(QuickSheetScrim)
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(QuickSheetShape)
                .background(QuickSheetFill)
                .border(0.75.dp, QuickSheetBorderBrush, QuickSheetShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (sheet == PlayerQuickSheet.Speed) "Playback Speed" else "Aspect Ratio",
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (sheet == PlayerQuickSheet.Speed && abs(currentSpeed - 1.0f) > 0.01f) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { onSelectSpeed(1.0f) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Reset",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Text(
                    text = if (sheet == PlayerQuickSheet.Speed) {
                        formatPlaybackSpeedLabel(currentSpeed)
                    } else {
                        currentResizeMode.name
                    },
                    style = QuickSpeedValueStyle.copy(
                        color = if (sheet == PlayerQuickSheet.Speed && abs(currentSpeed - 1.0f) > 0.01f) {
                            accent
                        } else {
                            Color.White.copy(alpha = 0.85f)
                        },
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            when (sheet) {
                PlayerQuickSheet.Speed -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(QuickChipTrackFill)
                            .padding(3.dp),
                    ) {
                        QuickSpeedPresets.forEach { preset ->
                            val selected = abs(currentSpeed - preset) < 0.01f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(QuickChipShape)
                                    .background(if (selected) accent else Color.Transparent)
                                    .clickable { onSelectSpeed(preset) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = formatPlaybackSpeedLabel(preset),
                                    style = QuickSpeedValueStyle.copy(
                                        color = if (selected) onAccent else Color.White.copy(alpha = 0.9f),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        QuickRoundStepButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = "Slower",
                            onClick = { onSelectSpeed(snapQuickPlaybackSpeed(currentSpeed - 0.25f)) },
                        )
                        QuickSpeedTrackBar(
                            progress = quickSpeedProgress(currentSpeed),
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onProgressChanged = { onSelectSpeed(quickSpeedFromProgress(it)) },
                        )
                        QuickRoundStepButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Faster",
                            onClick = { onSelectSpeed(snapQuickPlaybackSpeed(currentSpeed + 0.25f)) },
                        )
                    }
                }

                PlayerQuickSheet.Resize -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlayerResizeMode.entries.forEach { mode ->
                            val selected = mode == currentResizeMode
                            val subtitle = when (mode) {
                                PlayerResizeMode.Fit -> "Original"
                                PlayerResizeMode.Fill -> "Crop"
                                PlayerResizeMode.Zoom -> "Zoom"
                                PlayerResizeMode.Stretch -> "Wide"
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(QuickResizeCardShape)
                                    .background(if (selected) accent.copy(alpha = 0.2f) else QuickChipTrackFill)
                                    .border(
                                        width = if (selected) 1.25.dp else 0.75.dp,
                                        color = if (selected) accent else Color.White.copy(alpha = 0.1f),
                                        shape = QuickResizeCardShape,
                                    )
                                    .clickable {
                                        onSelectResizeMode(mode)
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ResizeModePreviewIcon(
                                    mode = mode,
                                    color = if (selected) accent else Color.White.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = mode.name,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.92f),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = subtitle,
                                    color = if (selected) accent.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.55f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResizeModePreviewIcon(
    mode: PlayerResizeMode,
    color: Color,
) {
    Box(
        modifier = Modifier
            .size(width = 36.dp, height = 22.dp)
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                val corner = CornerRadius(3.dp.toPx())
                drawRoundRect(
                    color = color.copy(alpha = 0.45f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = corner,
                    style = Stroke(stroke),
                )
                val innerTopLeft: Offset
                val innerSize: Size
                when (mode) {
                    PlayerResizeMode.Fit -> {
                        val h = size.height * 0.58f
                        innerTopLeft = Offset(stroke + 2.dp.toPx(), (size.height - h) / 2f)
                        innerSize = Size(size.width - (stroke + 2.dp.toPx()) * 2f, h)
                    }
                    PlayerResizeMode.Fill -> {
                        val pad = stroke + 1.5.dp.toPx()
                        innerTopLeft = Offset(pad, pad)
                        innerSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    }
                    PlayerResizeMode.Zoom -> {
                        val w = size.width * 0.62f
                        val h = size.height * 0.62f
                        innerTopLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f)
                        innerSize = Size(w, h)
                    }
                    PlayerResizeMode.Stretch -> {
                        innerTopLeft = Offset(stroke * 0.8f, stroke * 0.8f)
                        innerSize = Size(size.width - stroke * 1.6f, size.height - stroke * 1.6f)
                    }
                }
                drawRoundRect(
                    color = color,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            },
    )
}

@Composable
private fun QuickRoundStepButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(QuickChipTrackFill)
            .border(0.5.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun QuickSpeedTrackBar(
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    onProgressChanged: (Float) -> Unit,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) onProgressChanged((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) onProgressChanged((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
            .drawBehind {
                val trackHeight = 10.dp.toPx()
                val y = (size.height - trackHeight) / 2f
                val corner = CornerRadius(trackHeight / 2f)
                val w = size.width
                val activeX = w * progress.coerceIn(0f, 1f)
                val normalX = w * QUICK_SPEED_NORMAL_MARK
                drawRoundRect(QuickTrackInactive, Offset(0f, y), Size(w, trackHeight), corner)
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, y),
                    size = Size(minOf(activeX, normalX).coerceAtLeast(trackHeight), trackHeight),
                    cornerRadius = corner,
                )
                if (activeX > normalX) {
                    val startX = (normalX - trackHeight / 2f).coerceAtLeast(0f)
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(startX, y),
                        size = Size((activeX - startX).coerceAtLeast(trackHeight), trackHeight),
                        cornerRadius = corner,
                    )
                }
                drawRect(QuickTrackMark, Offset(normalX - 1.dp.toPx(), y), Size(2.dp.toPx(), trackHeight))
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = Offset(
                        activeX.coerceIn(trackHeight / 2f, (w - trackHeight / 2f).coerceAtLeast(trackHeight / 2f)),
                        size.height / 2f,
                    ),
                )
            },
    )
}

@Composable
internal fun PlayerPanelQuickSwitchBar(
    activeTab: PlayerQuickPanelTab,
    showSources: Boolean,
    showEpisodes: Boolean,
    onSelectTab: (PlayerQuickPanelTab) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val tabs = buildList {
        if (showSources) add(PlayerQuickPanelTab.Sources)
        add(PlayerQuickPanelTab.Subtitles)
        add(PlayerQuickPanelTab.Audio)
        if (showEpisodes) add(PlayerQuickPanelTab.Episodes)
    }
    if (tabs.size < 2) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(25f)
            .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .clip(QuickPanelPillShape)
                .background(QuickPanelPillFill)
                .border(0.75.dp, QuickSheetBorderBrush, QuickPanelPillShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = tab == activeTab
                val icon = when (tab) {
                    PlayerQuickPanelTab.Sources -> Icons.Rounded.Cloud
                    PlayerQuickPanelTab.Subtitles -> Icons.Rounded.Subtitles
                    PlayerQuickPanelTab.Audio -> Icons.Rounded.Audiotrack
                    PlayerQuickPanelTab.Episodes -> Icons.Rounded.VideoLibrary
                }
                Row(
                    modifier = Modifier
                        .clip(QuickPanelPillShape)
                        .background(if (selected) accent else Color.Transparent)
                        .clickable { if (!selected) onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) onAccent else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = tab.label,
                        color = if (selected) onAccent else Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
