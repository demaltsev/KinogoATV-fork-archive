package com.kinogo.atv.domain

import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

data class RelatedContentCandidate(
    val item: CatalogItem,
    val collectionId: String? = null,
    val releaseDate: LocalDate? = null,
    val alternativeTitles: List<String> = emptyList(),
)

data class RelatedContentDocument(
    val current: RelatedContentCandidate,
    val recommendations: List<RelatedContentCandidate>,
)

/** Accuracy-first franchise matching for untrusted server recommendations. */
object RelatedContentResolver {
    fun resolve(
        current: RelatedContentCandidate,
        candidates: List<RelatedContentCandidate>,
    ): List<CatalogItem> = groupConfirmed(
        current = current,
        confirmed = candidates.filter { matches(current, it) },
    )

    internal fun matches(
        current: RelatedContentCandidate,
        candidate: RelatedContentCandidate,
    ): Boolean {
        if (candidate.item.id == current.item.id) return false
        return related(current, candidate)
    }

    internal fun searchTerms(
        first: RelatedContentCandidate,
        second: RelatedContentCandidate,
    ): Set<String> = buildSet {
        first.titles().forEach { firstTitle ->
            second.titles().forEach { secondTitle ->
                seriesKey(firstTitle, secondTitle)?.let(::add)
            }
        }
    }

    internal fun hasPrimarySeriesTerm(
        candidate: RelatedContentCandidate,
        terms: Set<String>,
    ): Boolean = candidate.titles().any { title ->
        val normalized = normalizeTitle(title)
        terms.any { term -> normalized == term || normalized.startsWith("$term ") }
    }

    internal fun groupConfirmed(
        current: RelatedContentCandidate,
        confirmed: List<RelatedContentCandidate>,
    ): List<CatalogItem> {
        val matches = sequenceOf(current)
            .plus(
                confirmed
                    .asSequence()
                    .filter { it.item.id != current.item.id }
            )
            .toList()
            .let(::deduplicate)
            .sortedWith(RELATED_ORDER)
        return matches.takeIf { it.size > 1 }?.map(RelatedContentCandidate::item).orEmpty()
    }

    private fun related(
        current: RelatedContentCandidate,
        candidate: RelatedContentCandidate,
    ): Boolean {
        val currentCollection = current.collectionId.normalizedIdentifier()
        val candidateCollection = candidate.collectionId.normalizedIdentifier()
        if (currentCollection != null && currentCollection == candidateCollection) return true

        return current.titles().any { currentTitle ->
            candidate.titles().any { candidateTitle ->
                seriesKey(currentTitle, candidateTitle) != null
            }
        } || current.item.type == ContentType.ANIME && candidate.item.type == ContentType.ANIME &&
            current.titles().any { first ->
                candidate.titles().any { second -> sameStructuredAnimeRoot(first, second) }
            }
    }

    private fun seriesKey(first: String, second: String): String? {
        val left = ParsedTitle(first)
        val right = ParsedTitle(second)
        if (left.tokens.isEmpty() || right.tokens.isEmpty()) return null
        if (left.tokens == right.tokens) return null

        val sharedExplicitStem = left.explicitStems.intersect(right.explicitStems)
            .firstOrNull { strongStem(it, allowSingleWord = left.structured && right.structured) }
        if (sharedExplicitStem != null) return sharedExplicitStem.toSearchTerm()

        val sharedSubtitleSegment = left.subtitleSegments.intersect(right.subtitleSegments)
            .firstOrNull { strongStem(it, allowSingleWord = false) }
        if (sharedSubtitleSegment != null) return sharedSubtitleSegment.toSearchTerm()

        sharedAnchoredPhrase(left.tokens, right.tokens)?.let { return it.toSearchTerm() }

        if (left.sequenceMarked || right.sequenceMarked) {
            val leftCore = left.tokens.filterNot { it in SEQUENCE_NOISE || it in CONNECTORS }
            val rightCore = right.tokens.filterNot { it in SEQUENCE_NOISE || it in CONNECTORS }
            if (leftCore == rightCore && strongStem(leftCore, allowSingleWord = true)) {
                return leftCore.toSearchTerm()
            }
        }

        val rawCommonPrefix = left.tokens.zip(right.tokens)
            .takeWhile { (a, b) -> a == b }
            .map { it.first }
        val commonPrefix = rawCommonPrefix.dropLastWhile(CONNECTORS::contains)
        val hasSeriesBoundary = rawCommonPrefix.lastOrNull() in CONNECTORS ||
            left.structured || right.structured
        val exactRootWithStructuredSequel =
            (left.tokens == commonPrefix || right.tokens == commonPrefix) &&
                (left.structured || right.structured)
        return commonPrefix
            .takeIf {
                hasSeriesBoundary && strongStem(
                    it,
                    allowSingleWord = exactRootWithStructuredSequel &&
                        it.joinToString("").length >= MIN_SINGLE_WORD_STEM_CHARACTERS,
                )
            }
            ?.toSearchTerm()
    }

    private fun List<String>.toSearchTerm(): String =
        filterNot(CONNECTORS::contains).joinToString(" ")

    private fun sharedAnchoredPhrase(first: List<String>, second: List<String>): List<String>? {
        val maxSize = minOf(first.size, second.size)
        for (size in maxSize downTo 2) {
            val firstPrefix = first.take(size)
            if (strongStem(firstPrefix, allowSingleWord = false) && second.containsSlice(firstPrefix)) {
                return firstPrefix
            }
            val secondPrefix = second.take(size)
            if (strongStem(secondPrefix, allowSingleWord = false) && first.containsSlice(secondPrefix)) {
                return secondPrefix
            }
        }
        return null
    }

    private fun List<String>.containsSlice(slice: List<String>): Boolean =
        windowed(slice.size).any { it == slice }

    private fun sameStructuredAnimeRoot(first: String, second: String): Boolean {
        val left = ParsedTitle(first)
        val right = ParsedTitle(second)
        val root = left.tokens.firstOrNull() ?: return false
        return root == right.tokens.firstOrNull() && left.tokens != right.tokens &&
            root.length >= MIN_SINGLE_WORD_STEM_CHARACTERS && (left.structured || right.structured)
    }

    private fun strongStem(tokens: List<String>, allowSingleWord: Boolean): Boolean {
        val significant = tokens.filterNot(CONNECTORS::contains)
        if (significant.isEmpty()) return false
        if (significant.joinToString("").length < MIN_STEM_CHARACTERS) return false
        return allowSingleWord || significant.size >= 2
    }

    private fun deduplicate(
        candidates: List<RelatedContentCandidate>,
    ): List<RelatedContentCandidate> = buildList {
        candidates.forEach { candidate ->
            if (none { duplicate(it, candidate) }) add(candidate)
        }
    }

    private fun duplicate(
        first: RelatedContentCandidate,
        second: RelatedContentCandidate,
    ): Boolean {
        if (first.item.id == second.item.id || first.item.relativePath == second.item.relativePath) {
            return true
        }
        if (first.item.year != second.item.year) return false
        if (first.item.type != second.item.type) return false
        return first.normalizedTitles().intersect(second.normalizedTitles()).isNotEmpty()
    }

    private fun RelatedContentCandidate.titles(): List<String> = buildList {
        add(item.title)
        item.originalTitle?.let(::add)
        addAll(alternativeTitles)
    }.filter(String::isNotBlank).distinctBy(::normalizeTitle)

    private fun RelatedContentCandidate.normalizedTitles(): Set<String> =
        titles().mapTo(linkedSetOf(), ::normalizeTitle)

    private class ParsedTitle(raw: String) {
        private val normalized = normalizeTitle(raw)
        val tokens: List<String> = normalized
            .split(' ')
            .filter(String::isNotBlank)
            .filterNot(YEAR_TOKEN::matches)
            .map(::normalizeSequenceToken)
        val sequenceMarked: Boolean = tokens.any(SEQUENCE_MARKERS::contains) ||
            tokens.any(NUMBER_TOKEN::matches)
        val structured: Boolean = sequenceMarked || TITLE_SEGMENT_SEPARATOR.containsMatchIn(raw)
        val explicitStems: Set<List<String>> = buildSet {
            raw.substringBeforeAny(SUBTITLE_SEPARATORS)
                ?.let(::normalizeTitle)
                ?.split(' ')
                ?.filter(String::isNotBlank)
                ?.filterNot(YEAR_TOKEN::matches)
                ?.map(::normalizeSequenceToken)
                ?.filterNot { it in SEQUENCE_NOISE || it in CONNECTORS }
                ?.takeIf(List<String>::isNotEmpty)
                ?.let(::add)
            if (sequenceMarked) {
                tokens.filterNot(SEQUENCE_NOISE::contains)
                    .takeIf(List<String>::isNotEmpty)
                    ?.let(::add)
            }
        }
        val subtitleSegments: Set<List<String>> = raw
            .split(TITLE_SEGMENT_SEPARATOR)
            .map { segment ->
                normalizeTitle(segment)
                    .split(' ')
                    .filter(String::isNotBlank)
                    .filterNot(YEAR_TOKEN::matches)
                    .map(::normalizeSequenceToken)
                    .filterNot { it in SEQUENCE_NOISE || it in CONNECTORS }
            }
            .filterTo(linkedSetOf()) { it.isNotEmpty() }
    }

    private val RELATED_ORDER = compareByDescending<RelatedContentCandidate> {
        it.releaseDate ?: it.item.year?.let { year -> LocalDate.of(year, 1, 1) } ?: LocalDate.MIN
    }
        .thenBy { normalizeTitle(it.item.title) }
        .thenBy { it.item.id }

    private fun normalizeTitle(value: String): String = Normalizer
        .normalize(
            value.lowercase(Locale.ROOT).replace('ё', 'е').replace('й', CYRILLIC_SHORT_I_MARKER),
            Normalizer.Form.NFKD,
        )
        .replace(COMBINING_MARKS, "")
        .replace(CYRILLIC_SHORT_I_MARKER, 'й')
        .replace(NON_ALPHANUMERIC, " ")
        .replace(WHITESPACE, " ")
        .trim()

    private fun normalizeSequenceToken(token: String): String =
        ROMAN_NUMERALS[token] ?: ORDINAL_MARKERS[token] ?: token

    private fun String?.normalizedIdentifier(): String? = this
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.takeIf { it.isNotEmpty() && it.length <= MAX_COLLECTION_ID_LENGTH }

    private fun String.substringBeforeAny(separators: Set<Char>): String? {
        val index = indexOfFirst(separators::contains)
        if (index <= 0) return null
        return take(index).takeIf(String::isNotBlank)
    }

    private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")
    private val COMBINING_MARKS = Regex("\\p{M}+")
    private val WHITESPACE = Regex("\\s+")
    private val YEAR_TOKEN = Regex("(?:18|19|20|21)\\d{2}")
    private val NUMBER_TOKEN = Regex("\\d{1,2}")
    private val TITLE_SEGMENT_SEPARATOR = Regex("[:.—–]+")
    private val SUBTITLE_SEPARATORS = setOf(':', '—', '–')
    private val CONNECTORS = setOf("and", "the", "и", "of", "a", "an")
    private val SEQUENCE_MARKERS = setOf(
        "part", "chapter", "season", "volume", "episode",
        "часть", "глава", "сезон", "том", "серия",
    )
    private val ORDINAL_MARKERS = mapOf(
        "double" to "2", "triple" to "3",
        "двойной" to "2", "тройной" to "3",
    )
    private val ROMAN_NUMERALS = mapOf(
        "i" to "1", "ii" to "2", "iii" to "3", "iv" to "4", "v" to "5",
        "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "x" to "10",
    )
    private val SEQUENCE_NOISE = SEQUENCE_MARKERS + ORDINAL_MARKERS.keys +
        ROMAN_NUMERALS.keys + (1..20).map(Int::toString)
    private const val MIN_STEM_CHARACTERS = 3
    private const val MIN_SINGLE_WORD_STEM_CHARACTERS = 5
    private const val MAX_COLLECTION_ID_LENGTH = 128
    // Preserve Russian й while NFKD removes Latin diacritics from alternative titles.
    private const val CYRILLIC_SHORT_I_MARKER = '\uE000'
}
