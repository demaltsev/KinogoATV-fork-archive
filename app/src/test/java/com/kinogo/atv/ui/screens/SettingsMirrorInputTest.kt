package com.kinogo.atv.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsMirrorInputTest {
    @Test
    fun `manual mirror accepts only public origin`() {
        assertEquals("https://kinogo.parts", normalizeManualMirrorUrl("kinogo.parts"))
        assertNull(normalizeManualMirrorUrl("localhost"))
        assertNull(normalizeManualMirrorUrl("https://127.0.0.1"))
        assertNull(normalizeManualMirrorUrl("https://kinogo.parts/path"))
    }
}
