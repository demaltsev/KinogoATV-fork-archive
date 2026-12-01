package com.kinogo.atv.data.catalog

import com.kinogo.atv.domain.CatalogItem
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in contract check against the replaceable live catalog; excluded from normal CI. */
class RelatedContentLiveCatalogTest {
    @Test
    fun mandatoryFranchisesMatchCurrentCatalog() {
        assumeTrue(System.getenv("KINOGO_LIVE_TESTS") == "1")
        runBlocking {
            withTimeout(10 * 60 * 1_000L) {
                val repository = HtmlCatalogRepository(KinogoSessionHttpClient(), KinogoHtmlParser())
                val discovery = RelatedContentDiscovery(repository)
                val requested = System.getenv("KINOGO_LIVE_SCENARIO")
                SCENARIOS.filter { requested == null || it.name == requested }.forEach { scenario ->
                    val seed = CatalogItem(
                        id = scenario.seedId,
                        relativePath = scenario.seedPath,
                        title = scenario.name,
                    )
                    val page = repository.loadDetails(ORIGIN, seed)
                    val result = discovery.discover(ORIGIN, page)
                    println(
                        "LIVE_RELATED|${scenario.name}|${result.size}|" +
                            result.joinToString(";") { "${it.id}:${it.title}" },
                    )
                    val actualIds = result.map(CatalogItem::id).toSet()
                    assertTrue(
                        "${scenario.name}: missing ${scenario.requiredIds - actualIds}",
                        actualIds.containsAll(scenario.requiredIds),
                    )
                    val secondSeed = requireNotNull(result.firstOrNull { item ->
                        item.id != scenario.seedId && item.id in scenario.requiredIds
                    }) { "${scenario.name}: no second catalog seed" }
                    val secondResult = discovery.discover(
                        ORIGIN,
                        repository.loadDetails(ORIGIN, secondSeed),
                    )
                    assertTrue(
                        "${scenario.name}: different cluster from ${secondSeed.title}",
                        secondResult.map(CatalogItem::id).toSet() == actualIds,
                    )
                }
            }
        }
    }

    private data class Scenario(
        val name: String,
        val seedId: String,
        val seedPath: String,
        val requiredIds: Set<String>,
    )

    private companion object {
        const val ORIGIN = "https://kinogo.family"
        val SCENARIOS = listOf(
            Scenario(
                "Harry Potter",
                "3268",
                "/filmy/3268-garri-potter-i-princ-polukrovka.html",
                setOf("8855", "14475", "29052", "23471", "17727", "3268", "18948", "28555"),
            ),
            Scenario(
                "Naruto",
                "32212",
                "/anime-serialy/32212-naruto-uragannye-hroniki.html",
                setOf(
                    "32246", "32212", "32074", "32048", "57683", "32004", "37243", "58032",
                ),
            ),
            Scenario(
                "Star Wars",
                "14387",
                "/filmy/14387-zvezdnye-vojny-jepizod-2-ataka-klonov.html",
                setOf(
                    "29853", "14387", "21576", "28040", "28451", "26546",
                    "560", "9911", "16008", "10421", "13555", "32642", "50865", "48383",
                ),
            ),
            Scenario(
                "Middle-earth",
                "15450",
                "/filmy/15450-vlastelin-kolec-bratstvo-kolca.html",
                setOf("15450", "26933", "16530", "6991", "13320", "83"),
            ),
            Scenario(
                "Fast & Furious",
                "50172",
                "/filmy/50172-forsazh-10.html",
                setOf(
                    "22039", "1085", "29737", "9939", "19465", "17249",
                    "23613", "4346", "44204", "50172", "29317",
                ),
            ),
            Scenario(
                "Dragon Ball",
                "56476",
                "/anime-serialy/56476-drakonij-zhemchug-super.html",
                setOf("82222", "56476", "53105", "31959", "58355"),
            ),
            Scenario(
                "One Piece",
                "32132",
                "/anime-serialy/32132-van-pis.html",
                setOf("32132", "63577", "56660", "59118"),
            ),
        )
    }
}
