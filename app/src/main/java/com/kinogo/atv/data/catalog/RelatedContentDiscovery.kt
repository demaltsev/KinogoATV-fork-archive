package com.kinogo.atv.data.catalog

import com.kinogo.atv.domain.CatalogItem
import com.kinogo.atv.domain.CatalogQuery
import com.kinogo.atv.domain.RelatedContentCandidate
import com.kinogo.atv.domain.RelatedContentDocument
import com.kinogo.atv.domain.RelatedContentResolver
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Completes a franchise from paged search and corroborated reciprocal recommendations. */
class RelatedContentDiscovery(
    private val repository: CatalogRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val cacheMutex = Mutex()
    private val detailsCache = mutableMapOf<CacheKey, Cached<ParsedContentPage>>()
    private val searchCache = mutableMapOf<SearchKey, Cached<List<CatalogItem>>>()

    suspend fun discover(origin: String, seed: ParsedContentPage): List<CatalogItem> {
        val seedDocument = seed.relatedContent ?: return seed.relatedItems
        cacheDetails(origin, seed)
        val initial = discoverStrongCluster(origin, seed)
        val universe = initial.members.toMutableMap()
        val pending = ArrayDeque<StrongCluster>().apply { add(initial) }
        val expanded = mutableSetOf<Set<String>>()

        while (pending.isNotEmpty()) {
            val source = pending.removeFirst()
            if (!expanded.add(source.members.keys)) continue
            val bridgeCandidates = source.bridgeDocuments().values
                .asSequence()
                .flatMap(RelatedContentDocument::recommendations)
                .filter { it.item.id !in universe }
                .distinctBy { it.item.id }
                .toList()
            bridgeCandidates.forEach { target ->
                val targetPage = loadDetailsOrNull(origin, target.item) ?: return@forEach
                val targetDocument = targetPage.relatedContent ?: return@forEach
                if (targetDocument.recommendations.none { it.item.id in source.members }) {
                    return@forEach
                }
                val targetCluster = discoverStrongCluster(origin, targetPage)
                if (targetCluster.members.keys.all(universe::containsKey)) return@forEach
                if (!corroboratesBridge(source, targetCluster)) return@forEach
                targetCluster.members.forEach { (id, candidate) ->
                    universe.putIfAbsent(id, candidate)
                }
                pending += targetCluster
            }
        }

        val current = universe.getValue(seedDocument.current.item.id)
        return RelatedContentResolver.groupConfirmed(
            current = current,
            confirmed = universe.keys.asSequence()
                .filter { it != current.item.id }
                .mapNotNull(universe::get)
                .toList(),
        )
    }

    private suspend fun discoverStrongCluster(
        origin: String,
        seedPage: ParsedContentPage,
    ): StrongCluster {
        val seed = requireNotNull(seedPage.relatedContent)
        val candidates = linkedMapOf(seed.current.item.id to seed.current)
        val documents = linkedMapOf(seed.current.item.id to seed)
        val pages = linkedMapOf(seed.current.item.id to seedPage)
        val admitted = linkedSetOf(seed.current.item.id)
        val searchedTerms = linkedSetOf<String>()
        val root = seed.current
        while (true) {
            var changed = false
            documents.filterKeys(admitted::contains).values.forEach { document ->
                document.recommendations.forEach { candidate ->
                    candidates.putIfAbsent(candidate.item.id, candidate)
                }
            }

            candidates.values.toList().forEach { candidate ->
                if (candidate.item.id in admitted) return@forEach
                if (!RelatedContentResolver.matches(root, candidate)) return@forEach
                admitted += candidate.item.id
                changed = true
            }

            val missingDocuments = admitted.filterNot(documents::containsKey)
            missingDocuments.forEach { contentId ->
                val item = candidates[contentId]?.item ?: return@forEach
                val page = loadDetailsOrNull(origin, item) ?: return@forEach
                val document = page.relatedContent ?: return@forEach
                candidates[contentId] = document.current
                documents[contentId] = document
                pages[contentId] = page
                changed = true
            }

            val discoveredTerms = buildSet {
                admitted.mapNotNull(candidates::get).forEach { member ->
                    if (member.item.id != root.item.id) {
                        addAll(RelatedContentResolver.searchTerms(root, member))
                    }
                }
            }
                .map { it.normalizedSearchTerm() }
                .filter { it !in searchedTerms }
                .sortedWith(compareBy<String> { it.count(Char::isWhitespace) }.thenBy(String::length))
            val newTerms = buildList {
                discoveredTerms.forEach { term ->
                    if ((searchedTerms + this).none { term == it || term.startsWith("$it ") }) {
                        add(term)
                    }
                }
            }

            newTerms.forEach { term ->
                searchedTerms += term
                loadCompleteSearch(origin, term).forEach { item ->
                    candidates.putIfAbsent(item.id, RelatedContentCandidate(item))
                }
                changed = true
            }

            if (!changed) {
                return StrongCluster(
                    members = admitted.associateWithTo(linkedMapOf()) { candidates.getValue(it) },
                    documents = documents.filterKeys(admitted::contains),
                    pages = pages.filterKeys(admitted::contains),
                    rootId = root.item.id,
                    primaryTerms = searchedTerms,
                )
            }
        }
    }

    private fun corroboratesBridge(source: StrongCluster, target: StrongCluster): Boolean {
        val sourceOnly = source.members.keys - target.members.keys
        val targetOnly = target.members.keys - source.members.keys
        if (sourceOnly.isEmpty() || targetOnly.isEmpty()) return false
        val forward = source.bridgeDocuments().filterKeys(sourceOnly::contains).flatMap { (sourceId, document) ->
            document.recommendations
                .filter { it.item.id in targetOnly }
                .map { sourceId to it.item.id }
        }.toSet()
        val reverse = target.bridgeDocuments().filterKeys(targetOnly::contains).flatMap { (targetId, document) ->
            document.recommendations
                .filter { it.item.id in sourceOnly }
                .map { targetId to it.item.id }
        }.toSet()
        val reciprocal = forward.any { (sourceId, targetId) ->
            targetId to sourceId in reverse
        }
        if (!reciprocal) return false
        val graphSupport = sourceOnly.size > 1 && targetOnly.size > 1 ||
            forward.map { it.second }.distinct().size > 1 ||
            reverse.map { it.second }.distinct().size > 1
        val singletonBridge = sourceOnly.size == 1 || targetOnly.size == 1
        return graphSupport && source.pages.filterKeys(sourceOnly::contains).values.any { sourcePage ->
            target.pages.filterKeys(targetOnly::contains).values.any { targetPage ->
                sourcePage.sharesCreditsWith(targetPage, allowCast = singletonBridge)
            }
        }
    }

    private fun ParsedContentPage.sharesCreditsWith(
        other: ParsedContentPage,
        allowCast: Boolean,
    ): Boolean {
        val sharedDirector = directors.normalizedCredits().intersect(
            other.directors.normalizedCredits(),
        ).isNotEmpty()
        val sharedCast = cast.normalizedCredits().intersect(other.cast.normalizedCredits()).size
        return sharedDirector || allowCast && sharedCast >= MIN_SHARED_CAST_MEMBERS
    }

    private fun List<String>.normalizedCredits(): Set<String> =
        mapTo(linkedSetOf()) { it.trim().lowercase(Locale.ROOT) }.filterTo(linkedSetOf()) {
            it.isNotEmpty()
        }

    private fun StrongCluster.bridgeDocuments(): Map<String, RelatedContentDocument> =
        documents.filterKeys { contentId ->
            contentId == rootId || members[contentId]?.let { candidate ->
                RelatedContentResolver.hasPrimarySeriesTerm(candidate, primaryTerms)
            } == true
        }

    private suspend fun loadCompleteSearch(origin: String, term: String): List<CatalogItem> {
        val key = SearchKey(origin, term)
        cached(searchCache, key)?.let { return it }

        val result = linkedMapOf<String, CatalogItem>()
        val seenPages = linkedSetOf<Int>()
        var page = 1
        while (seenPages.add(page)) {
            val response = repository.loadPage(origin, CatalogQuery.search(term, page))
            response.items.forEach { result.putIfAbsent(it.id, it) }
            val nextPage = response.nextPage ?: break
            check(nextPage !in seenPages) {
                "Related-content search pagination contains a cycle"
            }
            page = nextPage
        }
        return result.values.toList().also { cache(searchCache, key, it) }
    }

    private suspend fun loadDetailsOrNull(
        origin: String,
        item: CatalogItem,
    ): ParsedContentPage? = try {
        val key = CacheKey(origin, item.id)
        cached(detailsCache, key) ?: repository.loadDetails(origin, item).also {
            cache(detailsCache, key, it)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private suspend fun cacheDetails(origin: String, page: ParsedContentPage) {
        cache(detailsCache, CacheKey(origin, page.catalogItem.id), page)
    }

    private suspend fun <K, V> cached(cache: MutableMap<K, Cached<V>>, key: K): V? =
        cacheMutex.withLock {
            cache[key]
                ?.takeIf { nowMillis() - it.storedAtMs < CACHE_TTL_MS }
                ?.value
                .also { if (it == null) cache.remove(key) }
        }

    private suspend fun <K, V> cache(cache: MutableMap<K, Cached<V>>, key: K, value: V) {
        cacheMutex.withLock { cache[key] = Cached(value, nowMillis()) }
    }

    private fun String.normalizedSearchTerm(): String =
        trim().lowercase(Locale.ROOT).replace(WHITESPACE, " ")

    private data class CacheKey(val origin: String, val contentId: String)
    private data class SearchKey(val origin: String, val term: String)
    private data class Cached<T>(val value: T, val storedAtMs: Long)
    private data class StrongCluster(
        val members: Map<String, RelatedContentCandidate>,
        val documents: Map<String, RelatedContentDocument>,
        val pages: Map<String, ParsedContentPage>,
        val rootId: String,
        val primaryTerms: Set<String>,
    )

    private companion object {
        const val CACHE_TTL_MS = 10 * 60 * 1_000L
        const val MIN_SHARED_CAST_MEMBERS = 2
        val WHITESPACE = Regex("\\s+")
    }
}
