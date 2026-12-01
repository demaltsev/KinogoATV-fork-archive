package com.kinogo.atv.ui.screens

import com.kinogo.atv.domain.CatalogItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsRelatedContentTest {
    @Test
    fun `current related item is selected disabled state and keeps its year label`() {
        val presentation = relatedContentPresentation(
            currentContentId = "42",
            item = CatalogItem("42", "/filmy/42.html", "Текущий фильм", year = 2024),
        )

        assertEquals("Текущий фильм (2024)", presentation.text)
        assertTrue(presentation.current)
        assertFalse(presentation.enabled)
        assertFalse(presentation.focusable)
    }

    @Test
    fun `another related item remains an actionable state`() {
        val presentation = relatedContentPresentation(
            currentContentId = "42",
            item = CatalogItem("43", "/filmy/43.html", "Следующая часть", year = 2025),
        )

        assertEquals("Следующая часть (2025)", presentation.text)
        assertFalse(presentation.current)
        assertTrue(presentation.enabled)
        assertTrue(presentation.focusable)
    }

    @Test
    fun `highlight follows the newly opened related content id`() {
        val first = CatalogItem("42", "/filmy/42.html", "Первая часть", year = 2024)
        val second = CatalogItem("43", "/filmy/43.html", "Вторая часть", year = 2025)

        assertTrue(relatedContentPresentation("42", first).current)
        assertFalse(relatedContentPresentation("42", second).current)
        assertFalse(relatedContentPresentation("43", first).current)
        assertTrue(relatedContentPresentation("43", second).current)
    }
}
