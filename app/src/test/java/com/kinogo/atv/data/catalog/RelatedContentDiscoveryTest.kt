package com.kinogo.atv.data.catalog

import com.kinogo.atv.domain.CatalogItem
import com.kinogo.atv.domain.CatalogQuery
import com.kinogo.atv.domain.ContentType
import com.kinogo.atv.domain.RelatedContentCandidate
import com.kinogo.atv.domain.RelatedContentDocument
import com.kinogo.atv.domain.RelatedContentResolver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelatedContentDiscoveryTest {
    @Test
    fun `mandatory lexical franchises discover every result across all pages`() = runTest {
        val scenarios = listOf(
            Scenario(
                "Гарри Поттер и Принц-полукровка",
                listOf(
                    "Гарри Поттер и философский камень",
                    "Гарри Поттер и Тайная комната",
                    "Гарри Поттер и узник Азкабана",
                    "Гарри Поттер и Кубок огня",
                    "Гарри Поттер и Орден Феникса",
                    "Гарри Поттер и Принц-полукровка",
                    "Гарри Поттер и Дары смерти: Часть I",
                    "Гарри Поттер и Дары смерти: Часть II",
                ),
                "гарри поттер",
            ),
            Scenario(
                "Наруто: Ураганные хроники",
                listOf(
                    "Наруто",
                    "Наруто: Ураганные хроники",
                    "Наруто: Ниндзя в стране снега",
                    "Наруто: Последний фильм",
                    "Боруто: Наруто. Фильм",
                    "Боруто: Новое поколение Наруто",
                ),
                "наруто",
            ),
            Scenario(
                "Звёздные войны: Эпизод 2 — Атака клонов",
                listOf(
                    "Звёздные войны: Эпизод 1 — Скрытая угроза",
                    "Звёздные войны: Эпизод 2 — Атака клонов",
                    "Звёздные войны: Эпизод 4 — Новая надежда",
                    "Звёздные войны: Пробуждение силы",
                    "Изгой-один: Звёздные войны. Истории",
                    "Хан Соло: Звёздные войны. Истории",
                ),
                "звездные войны",
            ),
            Scenario(
                "Форсаж 10",
                listOf(
                    "Форсаж",
                    "Двойной форсаж",
                    "Тройной форсаж: Токийский дрифт",
                    "Форсаж 10",
                    "Форсаж: Хоббс и Шоу",
                ),
                "форсаж",
            ),
            Scenario(
                "Драконий жемчуг: Супер",
                listOf(
                    "Драконий жемчуг",
                    "Драконий жемчуг Зет",
                    "Драконий жемчуг: Супер",
                    "Драконий жемчуг супер: Броли",
                ),
                "драконий жемчуг",
            ),
            Scenario(
                "Ван-Пис",
                listOf(
                    "Ван-Пис",
                    "Ван-Пис: Красный",
                    "Ван-Пис: Золото",
                    "Ван-Пис 14: Паническое бегство",
                ),
                "ван пис",
            ),
        )

        scenarios.forEach { scenario ->
            val items = scenario.titles.mapIndexed { index, title ->
                item("${scenario.term}-$index", title, 2000 + index)
            }
            val current = items.first { it.title == scenario.currentTitle }
            val direct = items.first { it.id != current.id }
            val repository = FakeCatalogRepository().apply {
                searchPages[scenario.term to 1] = catalogPage(items.take(3), 1, 2)
                searchPages[scenario.term to 2] = catalogPage(items.drop(3), 2, null)
            }
            val bridge = items.firstOrNull { candidate ->
                candidate.id != current.id &&
                    !RelatedContentResolver.matches(
                        RelatedContentCandidate(current),
                        RelatedContentCandidate(candidate),
                    )
            }
            if (bridge != null) {
                val companion = items.firstOrNull { candidate ->
                    candidate.id != bridge.id &&
                        RelatedContentResolver.matches(
                            RelatedContentCandidate(bridge),
                            RelatedContentCandidate(candidate),
                        )
                }
                repository.detailPages[bridge.id] = details(
                    bridge,
                    listOfNotNull(current, companion).distinctBy(CatalogItem::id),
                    directors = listOf("shared-${scenario.term}"),
                )
            }

            val result = RelatedContentDiscovery(repository).discover(
                ORIGIN,
                details(
                    current,
                    listOfNotNull(direct, bridge).distinctBy(CatalogItem::id),
                    directors = listOf("shared-${scenario.term}"),
                ),
            )

            assertEquals(scenario.currentTitle, items.size, result.size)
            assertEquals(items.map(CatalogItem::id).toSet(), result.map(CatalogItem::id).toSet())
            assertTrue(repository.loadedSearchPages.containsAll(listOf(1, 2)))
        }
    }

    @Test
    fun `reciprocal bridge combines Lord of the Rings and Hobbit from either side`() = runTest {
        val lotr = listOf(
            item("lotr-1", "Властелин колец: Братство кольца", 2001),
            item("lotr-2", "Властелин колец: Две крепости", 2002),
            item("lotr-3", "Властелин колец: Возвращение короля", 2003),
        )
        val hobbit = listOf(
            item("hobbit-1", "Хоббит: Нежданное путешествие", 2012),
            item("hobbit-2", "Хоббит: Пустошь Смауга", 2013),
            item("hobbit-3", "Хоббит: Битва пяти воинств", 2014),
        )
        val repository = FakeCatalogRepository().apply {
            searchPages["властелин колец" to 1] = catalogPage(lotr, 1, null)
            searchPages["хоббит" to 1] = catalogPage(hobbit, 1, null)
            detailPages[lotr.first().id] = details(
                lotr.first(),
                lotr.drop(1) + hobbit.first(),
                directors = listOf("Питер Джексон"),
            )
            detailPages[hobbit.first().id] = details(
                hobbit.first(),
                hobbit.drop(1) + lotr.first(),
                directors = listOf("Питер Джексон"),
            )
        }
        val expected = (lotr + hobbit).map(CatalogItem::id).toSet()

        val fromLotr = RelatedContentDiscovery(repository).discover(
            ORIGIN,
            requireNotNull(repository.detailPages[lotr.first().id]),
        )
        val fromHobbit = RelatedContentDiscovery(repository).discover(
            ORIGIN,
            requireNotNull(repository.detailPages[hobbit.first().id]),
        )

        assertEquals(expected, fromLotr.map(CatalogItem::id).toSet())
        assertEquals(expected, fromHobbit.map(CatalogItem::id).toSet())
        assertEquals(listOf("hobbit-3", "hobbit-2", "hobbit-1", "lotr-3", "lotr-2", "lotr-1"),
            fromLotr.map(CatalogItem::id))
    }

    @Test
    fun `single reciprocal recommendation cannot merge unrelated franchises`() = runTest {
        val current = item("hp", "Гарри Поттер и философский камень", 2001)
        val related = item("hp-2", "Гарри Поттер и Тайная комната", 2002)
        val unrelated = item("xmas", "Рождество в замке Харт", 2021)
        val repository = FakeCatalogRepository().apply {
            searchPages["гарри поттер" to 1] = catalogPage(listOf(current, related), 1, null)
            detailPages[unrelated.id] = details(
                unrelated,
                listOf(current),
                directors = listOf("Same Director"),
            )
        }

        val result = RelatedContentDiscovery(repository).discover(
            ORIGIN,
            details(current, listOf(related, unrelated), directors = listOf("Same Director")),
        )

        assertEquals(setOf("hp", "hp-2"), result.map(CatalogItem::id).toSet())
        assertFalse(result.any { it.id == unrelated.id })
    }

    @Test
    fun `overlapping clusters cannot corroborate a bridge with the same page`() = runTest {
        val first = item("fast-10", "Форсаж 10", 2023)
        val second = item("fast-1", "Форсаж", 2001)
        val unrelated = item("diablo", "Форсаж. Диабло", 2019)
        val repository = FakeCatalogRepository().apply {
            searchPages["форсаж" to 1] = catalogPage(listOf(first, second, unrelated), 1, null)
            detailPages[unrelated.id] = details(
                unrelated,
                listOf(first),
                directors = listOf("Unrelated Director"),
            )
        }

        val result = RelatedContentDiscovery(repository).discover(
            ORIGIN,
            details(
                first,
                listOf(second, unrelated),
                directors = listOf("Franchise Director"),
            ),
        )

        assertEquals(setOf("fast-10", "fast-1"), result.map(CatalogItem::id).toSet())
    }

    @Test
    fun `crossover title cannot rename a strong cluster transitively`() = runTest {
        val starWars = item("sw", "Звёздные войны: Эпизод 2", 2002)
        val crossover = item("rc-sw", "Робоцып: Звёздные войны", 2007)
        val unrelated = item("rc-dc", "Робоцып: Специально для DC Comics", 2012)
        val repository = FakeCatalogRepository().apply {
            searchPages["звездные войны" to 1] = catalogPage(
                listOf(starWars, crossover, unrelated),
                1,
                null,
            )
            detailPages[crossover.id] = details(crossover, listOf(unrelated))
        }

        val result = RelatedContentDiscovery(repository).discover(
            ORIGIN,
            details(starWars, listOf(crossover)),
        )

        assertEquals(setOf("sw", "rc-sw"), result.map(CatalogItem::id).toSet())
    }

    @Test
    fun `official singleton spin off needs reciprocal links and two shared cast members`() = runTest {
        val first = item("sw-1", "Звёздные войны: Эпизод 1", 1999)
        val second = item("sw-2", "Звёздные войны: Эпизод 2", 2002)
        val spinOff = item("obi", "Оби-Ван Кеноби", 2022, ContentType.SERIES)
        val repository = FakeCatalogRepository().apply {
            searchPages["звездные войны" to 1] = catalogPage(listOf(first, second), 1, null)
            detailPages[spinOff.id] = details(
                spinOff,
                listOf(first, second),
                cast = listOf("Actor A", "Actor B"),
            )
        }

        val result = RelatedContentDiscovery(repository).discover(
            ORIGIN,
            details(
                first,
                listOf(second, spinOff),
                cast = listOf("Actor A", "Actor B"),
            ),
        )

        assertEquals(setOf("sw-1", "sw-2", "obi"), result.map(CatalogItem::id).toSet())
    }

    @Test
    fun `failed paginated search is not cached as a complete franchise`() = runTest {
        val current = item("n-1", "Наруто", 2002, ContentType.ANIME)
        val movie = item("n-2", "Наруто: Последний фильм", 2014, ContentType.ANIME)
        val shippuden = item("n-3", "Наруто: Ураганные хроники", 2007, ContentType.ANIME)
        val repository = FakeCatalogRepository().apply {
            searchPages["наруто" to 1] = catalogPage(listOf(current, movie), 1, 2)
            searchPages["наруто" to 2] = catalogPage(listOf(shippuden), 2, null)
            failingSearchPage = "наруто" to 2
        }
        val discovery = RelatedContentDiscovery(repository)
        val seed = details(current, listOf(movie))

        val failure = runCatching { discovery.discover(ORIGIN, seed) }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        repository.failingSearchPage = null

        val result = discovery.discover(ORIGIN, seed)

        assertEquals(setOf("n-1", "n-2", "n-3"), result.map(CatalogItem::id).toSet())
        assertEquals(2, repository.loadedSearchPages.count { it == 1 })
    }

    @Test
    fun `expired complete search cache is refreshed`() = runTest {
        var now = 0L
        val current = item("hp-1", "Гарри Поттер и философский камень", 2001)
        val second = item("hp-2", "Гарри Поттер и Тайная комната", 2002)
        val third = item("hp-3", "Гарри Поттер и узник Азкабана", 2004)
        val repository = FakeCatalogRepository().apply {
            searchPages["гарри поттер" to 1] = catalogPage(listOf(current, second), 1, null)
        }
        val discovery = RelatedContentDiscovery(repository) { now }
        val seed = details(current, listOf(second))

        assertEquals(2, discovery.discover(ORIGIN, seed).size)
        repository.searchPages["гарри поттер" to 1] = catalogPage(
            listOf(current, second, third),
            1,
            null,
        )
        now = 10 * 60 * 1_000L + 1L

        assertEquals(setOf("hp-1", "hp-2", "hp-3"),
            discovery.discover(ORIGIN, seed).map(CatalogItem::id).toSet())
        assertEquals(2, repository.loadedSearchPages.count { it == 1 })
    }

    @Test
    fun `duplicate pages collapse and current item keeps chronological position`() = runTest {
        val current = item("sw-2", "Звёздные войны: Эпизод 2 — Атака клонов", 2002)
        val older = item("sw-1", "Звёздные войны: Эпизод 1 — Скрытая угроза", 1999)
        val newer = item("sw-3", "Звёздные войны: Эпизод 3 — Месть ситхов", 2005)
        val repository = FakeCatalogRepository().apply {
            searchPages["звездные войны" to 1] = catalogPage(listOf(current, newer), 1, 2)
            searchPages["звездные войны" to 2] = catalogPage(listOf(newer, older), 2, null)
        }

        val result = RelatedContentDiscovery(repository).discover(
            ORIGIN,
            details(current, listOf(older)),
        )

        assertEquals(listOf("sw-3", "sw-2", "sw-1"), result.map(CatalogItem::id))
    }

    private data class Scenario(
        val currentTitle: String,
        val titles: List<String>,
        val term: String,
    )

    private class FakeCatalogRepository : CatalogRepository {
        val searchPages = mutableMapOf<Pair<String, Int>, ParsedCatalogPage>()
        val detailPages = mutableMapOf<String, ParsedContentPage>()
        val loadedSearchPages = mutableListOf<Int>()
        var failingSearchPage: Pair<String, Int>? = null

        override suspend fun loadPage(origin: String, query: CatalogQuery): ParsedCatalogPage {
            val key = requireNotNull(query.normalizedSearchTerm) to query.page
            loadedSearchPages += query.page
            if (key == failingSearchPage) throw IllegalStateException("temporary failure")
            return searchPages[key] ?: catalogPage(emptyList(), query.page, null)
        }

        override suspend fun loadDetails(origin: String, item: CatalogItem): ParsedContentPage =
            requireNotNull(detailPages[item.id]) { "Missing details fixture ${item.id}" }
    }

    private companion object {
        const val ORIGIN = "https://kinogo.example"

        fun item(
            id: String,
            title: String,
            year: Int,
            type: ContentType = ContentType.MOVIE,
        ) = CatalogItem(
            id = id,
            relativePath = "/filmy/$id.html",
            title = title,
            year = year,
            type = type,
        )

        fun catalogPage(items: List<CatalogItem>, page: Int, next: Int?) =
            ParsedCatalogPage(items, page, next)

        fun details(
            item: CatalogItem,
            recommendations: List<CatalogItem>,
            directors: List<String> = emptyList(),
            cast: List<String> = emptyList(),
        ): ParsedContentPage {
            val document = RelatedContentDocument(
                current = RelatedContentCandidate(item),
                recommendations = recommendations.map(::RelatedContentCandidate),
            )
            return ParsedContentPage(
                catalogItem = item,
                description = "",
                countries = emptyList(),
                genres = emptyList(),
                directors = directors,
                cast = cast,
                durationMinutes = null,
                metadata = emptyMap(),
                playerEmbeds = emptyList(),
                relatedItems = RelatedContentResolver.resolve(
                    document.current,
                    document.recommendations,
                ),
                relatedContent = document,
            )
        }
    }
}
