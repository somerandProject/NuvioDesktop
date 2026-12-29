package com.nuvio.app.features.player

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerQuickSheetTest {
    @Test
    fun `snaps playback speed to quarter steps clamped to 0_25 through 4_0`() {
        assertEquals(0.25f, snapQuickPlaybackSpeed(0.1f))
        assertEquals(0.25f, snapQuickPlaybackSpeed(0.25f))
        assertEquals(1.0f, snapQuickPlaybackSpeed(1.06f))
        assertEquals(1.25f, snapQuickPlaybackSpeed(1.24f))
        assertEquals(2.5f, snapQuickPlaybackSpeed(2.49f))
        assertEquals(4.0f, snapQuickPlaybackSpeed(5.0f))
    }

    @Test
    fun `progress round trips cleanly with speed`() {
        for (preset in QuickSpeedPresets) {
            val progress = quickSpeedProgress(preset)
            assertTrue(progress in 0f..1f)
            assertTrue(abs(quickSpeedFromProgress(progress) - preset) < 0.001f)
        }
        assertEquals(0f, quickSpeedProgress(0.25f))
        assertEquals(1f, quickSpeedProgress(4.0f))
    }
}
