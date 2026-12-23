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

data class SearchSpec(
    val query: String,
    val types: Set<SeriesTypeFilter> = emptySet(),
    val filters: Set<SearchFilter> = emptySet(),
    val sort: SearchSort = SearchSort.DEFAULT,
) {
    val normalizedQuery: String = query.trim()

    val cacheKey: String by lazy(LazyThreadSafetyMode.NONE) {
        val canonical =
            buildString {
                append(normalizedQuery.lowercase(Locale.ROOT))
                append('\u001f')
                append(types.map(SeriesTypeFilter::apiValue).sorted().joinToString("\u001e"))
                append('\u001f')
                append(filters.map(SearchFilter::apiValue).sorted().joinToString("\u001e"))
                // Appended only when chosen, so results cached before sorting
                // existed keep their key.
                sort.apiValue?.let { value ->
                    append('\u001f')
                    append(value)
                }
            }
        MessageDigest
            .getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(Locale.ROOT, byte) }
    }

    val isSearchable: Boolean
        get() = normalizedQuery.length >= MIN_QUERY_LENGTH

    /** The same search without the outer spaces that appear while a title is being typed. */
    fun normalized(): SearchSpec = copy(query = normalizedQuery)

    companion object {
        const val MIN_QUERY_LENGTH = 2
    }
}
