package com.kinogo.atv.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeScreenTest {
    @Test
    fun `focus key keeps row identity for duplicate content`() {
        val top = homeFocusKey("top", "42")
        val newest = homeFocusKey("new", "42")

        assertEquals("42", homeFocusedItemId(top, "top"))
        assertNull(homeFocusedItemId(top, "new"))
        assertEquals("42", homeFocusedItemId(newest, "new"))
    }
}
