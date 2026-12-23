package com.kiroku.app.core.model

import java.security.MessageDigest
import java.util.Locale

enum class SeriesTypeFilter(
    val apiValue: String,
) {
    MANGA("Manga"),
    MANHWA("Manhwa"),
    MANHUA("Manhua"),
    NOVEL("Novel"),
}

enum class SearchFilter(
    val apiValue: String,
) {
    COMPLETED("completed"),
    SOME_RELEASES("some_releases"),
    SCANLATED("scanlated"),
}

/** Result orders listed by the API contract. A null value leaves the order to the server. */
enum class SearchSort(
    val apiValue: String?,
) {
    DEFAULT(null),
    RATING("rating"),
    TITLE("title"),
    YEAR("year"),
    DATE_ADDED("date_added"),
}

/**
 * Rankings that can be opened without searching for anything. The monthly
 * popularity is used because the weekly one is noisy: a title with three readers
 * can reach its top five.
 */
enum class SeriesChart(
    val apiValue: String,
) {
    TRENDING("month1_pos"),
    MOST_READ("list_reading"),
    TOP_RATED("rating"),
    NEWEST("date_added"),
}

/**
 * Everything that decides which series a list shows and in which order. A search
 * needs a title. Browsing works without one, from a ranking, genre, tag, year,
 * or magazine.
 */
data class SearchSpec(
    val query: String = "",
    val types: Set<SeriesTypeFilter> = emptySet(),
    val filters: Set<SearchFilter> = emptySet(),
    val sort: SearchSort = SearchSort.DEFAULT,
    val includesAdult: Boolean = false,
    val chart: SeriesChart? = null,
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val year: Int? = null,
    val magazine: String? = null,
) {
    val normalizedQuery: String = query.trim()

    /** The order to ask for. Without a title there is no best match, so popular series come first. */
    val orderBy: String?
        get() =
            sort.apiValue
                ?: chart?.apiValue
                ?: SeriesChart.TRENDING.apiValue.takeIf { normalizedQuery.isEmpty() }

    val cacheKey: String by lazy(LazyThreadSafetyMode.NONE) {
        val canonical =
            listOf(
                normalizedQuery.lowercase(Locale.ROOT),
                types.map(SeriesTypeFilter::apiValue).joinSorted(),
                filters.map(SearchFilter::apiValue).joinSorted(),
                orderBy.orEmpty(),
                // Always part of the key, so results saved before adult titles
                // could be hidden are never used again.
                if (includesAdult) "adult" else "general",
                genres.joinSorted(),
                tags.joinSorted(),
                year?.toString().orEmpty(),
                magazine.orEmpty(),
            ).joinToString("\u001f")
        MessageDigest
            .getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(Locale.ROOT, byte) }
    }

    /** Whether the title is long enough to search for. */
    val hasQuery: Boolean
        get() = normalizedQuery.length >= MIN_QUERY_LENGTH

    /** Whether there is anything to ask the server for. */
    val isSearchable: Boolean
        get() = hasQuery || (normalizedQuery.isEmpty() && isBrowsing)

    private val isBrowsing: Boolean
        get() = chart != null || genres.isNotEmpty() || tags.isNotEmpty() || year != null || magazine != null

    /** The same search without the outer spaces that appear while a title is being typed. */
    fun normalized(): SearchSpec = copy(query = normalizedQuery)

    private fun Collection<String>.joinSorted(): String = sorted().joinToString("\u001e")

    companion object {
        const val MIN_QUERY_LENGTH = 2
    }
}
