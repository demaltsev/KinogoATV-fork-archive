package com.kinogo.atv.ui.components

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvPosterRowTest {
    @Test
    fun `row navigation never wraps`() {
        assertNull(posterRowTargetIndex(0, 4, Key.DirectionLeft))
        assertEquals(1, posterRowTargetIndex(0, 4, Key.DirectionRight))
        assertNull(posterRowTargetIndex(3, 4, Key.DirectionRight))
    }
}
