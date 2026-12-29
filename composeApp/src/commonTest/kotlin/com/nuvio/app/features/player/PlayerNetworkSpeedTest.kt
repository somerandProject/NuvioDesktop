package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerNetworkSpeedTest {
    @Test
    fun `formats zero and negative speeds as 0 KB per s`() {
        assertEquals("0" to "KB/s", formatNetworkSpeedParts(0L))
        assertEquals("0" to "KB/s", formatNetworkSpeedParts(-500L))
    }

    @Test
    fun `formats sub-megabyte speeds in KB per s with 1 KB floor`() {
        assertEquals("1" to "KB/s", formatNetworkSpeedParts(100L))
        assertEquals("512" to "KB/s", formatNetworkSpeedParts(512L * 1024L))
        assertEquals("1023" to "KB/s", formatNetworkSpeedParts(1023L * 1024L))
    }

    @Test
    fun `formats megabyte speeds with one decimal place`() {
        assertEquals("1.0" to "MB/s", formatNetworkSpeedParts(1024L * 1024L))
        assertEquals("2.5" to "MB/s", formatNetworkSpeedParts((5L * 1024L * 1024L) / 2L))
        assertEquals("14.3" to "MB/s", formatNetworkSpeedParts((143L * 1024L * 1024L) / 10L))
    }

    @Test
    fun `maps RSSI dBm thresholds to 0 through 4 signal bars`() {
        assertEquals(4, rssiToSignalBars(-45))
        assertEquals(4, rssiToSignalBars(-55))
        assertEquals(3, rssiToSignalBars(-60))
        assertEquals(3, rssiToSignalBars(-67))
        assertEquals(2, rssiToSignalBars(-75))
        assertEquals(2, rssiToSignalBars(-78))
        assertEquals(1, rssiToSignalBars(-85))
        assertEquals(1, rssiToSignalBars(-88))
        assertEquals(0, rssiToSignalBars(-95))
        assertEquals(0, rssiToSignalBars(-100))
        assertEquals(0, rssiToSignalBars(Int.MIN_VALUE))
    }
}
