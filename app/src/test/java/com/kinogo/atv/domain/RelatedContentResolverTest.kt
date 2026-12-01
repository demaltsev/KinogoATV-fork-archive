package com.kinogo.atv.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RelatedContentResolverTest {
    @Test
    fun `Harry Potter excludes unrelated recommendations and includes current newest first`() {
        val current = candidate("2", "Гарри Поттер и Тайная комната", 2002)
        val result = RelatedContentResolver.resolve(
            current,
            listOf(
                candidate("1", "Гарри Поттер и философский камень", 2001),
                candidate("7", "Гарри Поттер и Дары смерти: Часть II", 2011),
                candidate("99", "Фантомас против Скотланд-Ярда", 1967),
            ),
        )

        assertEquals(listOf("7", "2", "1"), result.map(CatalogItem::id))
    }

    @Test
    fun `common sequel conventions identify requested movie franchises`() {
        val pairs = listOf(
            "Властелин колец: Братство кольца" to "Властелин колец: Две крепости",
            "Хоббит: Нежданное путешествие" to "Хоббит: Битва пяти воинств",
            "Форсаж" to "Двойной форсаж",
            "Fast & Furious" to "Fast & Furious 6",
            "Пираты Карибского моря: Проклятие Черной жемчужины" to
                "Пираты Карибского моря: На краю света",
            "Миссия: невыполнима" to "Миссия: невыполнима III",
            "Misión: Imposible" to "  Mision — Imposible  II ",
        )

        pairs.forEachIndexed { index, (first, second) ->
            val result = RelatedContentResolver.resolve(
                candidate("current-$index", first, 2000),
                listOf(candidate("related-$index", second, 2001)),
            )
            assertEquals("$first ↔ $second", 2, result.size)
        }
    }

    @Test
    fun `nearby Tolkien franchises remain separate collections`() {
        val result = RelatedContentResolver.resolve(
            candidate("lotr", "Властелин колец: Братство кольца", 2001),
            listOf(candidate("hobbit", "Хоббит: Нежданное путешествие", 2012)),
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `Arabic Roman and localized sequel numbering normalize consistently`() {
        val current = candidate("2", "Рокки II", 1979, originalTitle = "Rocky II")
        val result = RelatedContentResolver.resolve(
            current,
            listOf(
                candidate("3", "Рокки 3", 1982, originalTitle = "Rocky 3"),
                candidate("4", "Rocky IV", 1985, originalTitle = "Rocky IV"),
            ),
        )

        assertEquals(listOf("4", "3", "2"), result.map(CatalogItem::id))
    }

    @Test
    fun `localized and original titles can independently establish a relation`() {
        val current = candidate(
            id = "1",
            title = "Совершенно другое локализованное название",
            year = 1996,
            originalTitle = "Mission: Impossible",
        )
        val related = candidate(
            id = "2",
            title = "Невыполнимая миссия 2",
            year = 2000,
            originalTitle = "Mission: Impossible II",
        )

        assertEquals(2, RelatedContentResolver.resolve(current, listOf(related)).size)
    }

    @Test
    fun `explicit collection id admits official spin off and rejects a conflicting id`() {
        val current = candidate("1", "Во все тяжкие", 2008, collectionId = "universe-7")
        val spinOff = candidate("2", "Лучше звоните Солу", 2015, collectionId = "UNIVERSE-7")
        val conflict = candidate("3", "Основной сериал: Сезон 2", 2025, collectionId = "universe-8")

        assertEquals(
            listOf("2", "1"),
            RelatedContentResolver.resolve(current, listOf(spinOff, conflict)).map(CatalogItem::id),
        )
    }

    @Test
    fun `similar titles remakes standalone and incomplete metadata remain unrelated`() {
        val cases = listOf(
            "Оно" to "Оно приходит ночью",
            "Красная комната" to "Красная шапочка",
            "Дюна" to "Дюна",
            "" to "Фильм 2",
        )

        cases.forEachIndexed { index, (first, second) ->
            val currentTitle = first.ifBlank { "Без названия" }
            val result = RelatedContentResolver.resolve(
                candidate("current-$index", currentTitle, 2000),
                listOf(candidate("related-$index", second, 2020)),
            )
            assertTrue("$first must not match $second", result.isEmpty())
        }
    }

    @Test
    fun `duplicates collapse and full release date sorts before year fallback deterministically`() {
        val current = candidate("current", "Saga: Beginning", 2024, date = "2024-01-10")
        val result = RelatedContentResolver.groupConfirmed(
            current = current,
            confirmed = listOf(
                candidate("late", "Saga: Finale", 2024, date = "2024-12-10"),
                candidate("early", "Saga: Prologue", 2024, date = "2024-02-10"),
                candidate("duplicate-a", "Saga: Chapter II", 2023),
                candidate("duplicate-b", "Saga: Chapter II", 2023),
            ),
        )

        assertEquals(listOf("late", "early", "current", "duplicate-a"), result.map(CatalogItem::id))
    }

    @Test
    fun `same title and year remain distinct across movie and series types`() {
        val current = candidate("current", "Saga: Beginning", 2020)
        val movie = candidate("movie", "Saga: Clone Wars", 2008, type = ContentType.MOVIE)
        val series = candidate("series", "Saga: Clone Wars", 2008, type = ContentType.ANIMATION)

        val result = RelatedContentResolver.groupConfirmed(current, listOf(movie, series))

        assertEquals(setOf("current", "movie", "series"), result.map(CatalogItem::id).toSet())
    }

    @Test
    fun `matching validation is independently reusable`() {
        val current = candidate("1", "Mission: Impossible", 1996)

        assertTrue(
            RelatedContentResolver.matches(
                current,
                candidate("2", "Mission: Impossible II", 2000),
            ),
        )
        assertTrue(
            !RelatedContentResolver.matches(
                current,
                candidate("3", "Mission to Mars", 2000),
            ),
        )
    }

    @Test
    fun `branded token phrase and structured anime root are exact boundaries`() {
        assertTrue(
            RelatedContentResolver.matches(
                candidate("sw", "Звёздные войны: Эпизод 2", 2002),
                candidate("lego", "ЛЕГО Звёздные войны: Истории", 2016),
            ),
        )
        assertTrue(
            RelatedContentResolver.matches(
                candidate("naruto", "Наруто: Ураганные хроники", 2007, type = ContentType.ANIME),
                candidate("ova", "Наруто против Конохомару. Экзамен", 2011, type = ContentType.ANIME),
            ),
        )
    }

    private fun candidate(
        id: String,
        title: String,
        year: Int?,
        originalTitle: String? = null,
        collectionId: String? = null,
        date: String? = null,
        type: ContentType = ContentType.MOVIE,
    ) = RelatedContentCandidate(
        item = CatalogItem(
            id = id,
            relativePath = "/filmy/$id.html",
            title = title,
            originalTitle = originalTitle,
            year = year,
            type = type,
        ),
        collectionId = collectionId,
        releaseDate = date?.let(LocalDate::parse),
    )
}
