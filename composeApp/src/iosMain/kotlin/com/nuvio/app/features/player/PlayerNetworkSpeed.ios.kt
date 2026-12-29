package com.nuvio.app.features.player

import androidx.compose.runtime.Composable

internal actual fun currentProcessRxBytes(): Long? = null

@Composable
internal actual fun rememberPlayerNetworkSignalReader(): () -> PlayerNetworkSignal? = { null }
