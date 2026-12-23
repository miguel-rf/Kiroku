package com.kiroku.app.core.model

/** Genre names exactly as MangaUpdates spells them. */
object Genres {
    /** Explicit genres. Their titles stay hidden until the user turns adult titles on. */
    val ADULT: Set<String> = setOf("Adult", "Hentai", "Smut")

    /**
     * Genres whose readers are more likely to recommend something explicit.
     * The API does not say which genres a recommended series has, so its cover
     * is left out on such pages until that series was opened once.
     */
    val SENSITIVE: Set<String> = ADULT + setOf("Ecchi", "Mature")

    /** Genres that sexualise minors. They are never requested and never shown. */
    val BLOCKED: Set<String> = setOf("Lolicon", "Shotacon")

    private val GENERAL =
        listOf(
            "Action",
            "Adventure",
            "Comedy",
            "Doujinshi",
            "Drama",
            "Ecchi",
            "Fantasy",
            "Gender Bender",
            "Harem",
            "Historical",
            "Horror",
            "Josei",
            "Martial Arts",
            "Mature",
            "Mecha",
            "Mystery",
            "Psychological",
            "Romance",
            "School Life",
            "Sci-fi",
            "Seinen",
            "Shoujo",
            "Shoujo Ai",
            "Shounen",
            "Shounen Ai",
            "Slice of Life",
            "Sports",
            "Supernatural",
            "Tragedy",
            "Yaoi",
            "Yuri",
        )

    /** The genres offered for browsing. */
    fun browsable(includeAdult: Boolean): List<String> = if (includeAdult) (GENERAL + ADULT).sorted() else GENERAL

    /** The genres every search asks the server to leave out. */
    fun excluded(includeAdult: Boolean): List<String> = (if (includeAdult) BLOCKED else BLOCKED + ADULT).sorted()
}

/** Why a title is kept off the screen. */
enum class ContentRestriction {
    /** Explicit, and the user has not turned adult titles on. */
    ADULT_HIDDEN,

    /** Never shown, whatever the settings say. */
    BLOCKED,
}

fun contentRestriction(
    genres: Collection<String>,
    showAdultTitles: Boolean,
): ContentRestriction? = when {
    genres.any { it in Genres.BLOCKED } -> ContentRestriction.BLOCKED
    !showAdultTitles && genres.any { it in Genres.ADULT } -> ContentRestriction.ADULT_HIDDEN
    else -> null
}
