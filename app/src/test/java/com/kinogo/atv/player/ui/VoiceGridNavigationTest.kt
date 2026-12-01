package com.kinogo.atv.player.ui

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceGridNavigationTest {
    @Test
    fun `three column grid handles an incomplete final row`() {
        assertEquals(4, voiceGridTargetIndex(1, 5, Key.DirectionDown))
        assertNull(voiceGridTargetIndex(2, 5, Key.DirectionDown))
        assertNull(voiceGridTargetIndex(4, 5, Key.DirectionRight))
        assertEquals(1, voiceGridTargetIndex(4, 5, Key.DirectionUp))
    }
}
