package com.kinogo.atv.player.ui

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackConnectionMonitorTest {
    @Test
    fun `brief buffering does not show a warning`() {
        val monitor = PlaybackConnectionMonitor()
        monitor.recordBandwidthEstimate(2_000_000)

        assertNull(monitor.observe(0, true, true, "1080p", 5_000_000, listOf("1080p", "720p")))
        assertNull(monitor.observe(4_999, true, true, "1080p", 5_000_000, listOf("1080p", "720p")))
    }

    @Test
    fun `sustained slow transfer recommends next actual lower quality`() {
        val monitor = PlaybackConnectionMonitor()
        listOf(2_000_000L, 2_400_000L, 2_200_000L).forEach(monitor::recordBandwidthEstimate)
        monitor.observe(0, true, true, "1080p", 5_000_000, listOf("1080p", "480p"))

        val warning = monitor.observe(5_000, true, true, "1080p", 5_000_000, listOf("1080p", "480p"))

        assertEquals(2_200_000L, warning?.throughputBitsPerSecond)
        assertEquals("480p", warning?.recommendedQuality)
    }

    @Test
    fun `lowest quality has no fabricated recommendation`() {
        assertNull(nextLowerAvailableQuality("480p", listOf("1080p", "480p", "Авто")))
    }

    @Test
    fun `network retry uses bounded exponential backoff`() {
        val error = PlaybackException(
            "offline",
            null,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        )

        assertEquals(1_000L, playbackRetryDelayMs(error, 0))
        assertEquals(2_000L, playbackRetryDelayMs(error, 1))
        assertEquals(4_000L, playbackRetryDelayMs(error, 2))
        assertNull(playbackRetryDelayMs(error, 3))
    }
}
