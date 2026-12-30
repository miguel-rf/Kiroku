package com.kiroku.app

import androidx.navigation3.runtime.NavKey
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesChart
import kotlinx.serialization.Serializable

/** A main screen, reached from the navigation bar. */
sealed interface TopLevelRoute : NavKey

@Serializable
data object DiscoverRoute : TopLevelRoute

@Serializable
data object SearchRoute : TopLevelRoute

@Serializable
data object FollowingRoute : TopLevelRoute

/** The reading lists of a MangaUpdates account. */
@Serializable
data object ListsRoute : TopLevelRoute

@Serializable
data class SeriesRoute(
    val seriesId: Long,
) : NavKey {
    init {
        require(seriesId > 0L) { "A positive series ID is required" }
    }
}

/** A list of series that starts from one ranking, genre, tag, year, or magazine. */
@Serializable
data class BrowseRoute(
    val chart: SeriesChart? = null,
    val genre: String? = null,
    val tag: String? = null,
    val year: Int? = null,
    val magazine: String? = null,
) : NavKey {
    fun toSearchSpec(): SearchSpec = SearchSpec(
        chart = chart,
        genres = setOfNotNull(genre),
        tags = setOfNotNull(tag),
        year = year,
        magazine = magazine,
    )
}

/** Everything that came out lately. */
@Serializable
data object NewReleasesRoute : NavKey

/** Everything one person wrote or drew. The name is shown while the list loads. */
@Serializable
data class AuthorRoute(
    val authorId: Long,
    val name: String,
    val webUrl: String? = null,
) : NavKey

/** A company and everything it published. */
@Serializable
data class PublisherRoute(
    val publisherId: Long,
    val name: String,
    val webUrl: String? = null,
) : NavKey

/** Every release of one series. */
@Serializable
data class ReleaseHistoryRoute(
    val seriesId: Long,
    val webUrl: String? = null,
) : NavKey

/** What members wrote about one series. */
@Serializable
data class ReviewsRoute(
    val seriesId: Long,
    val webUrl: String? = null,
) : NavKey

/** What members say about one series in a few lines. */
@Serializable
data class CommentsRoute(
    val seriesId: Long,
    val webUrl: String? = null,
) : NavKey

@Serializable
data object SignInRoute : NavKey

/** Adding many series to a reading list from pasted titles. */
@Serializable
data object ImportRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

/** Under which terms Kiroku and the software in it may be used. */
@Serializable
data object LicencesRoute : NavKey

/** The main screen whose tab is selected. */
internal fun List<NavKey>.currentTab(): TopLevelRoute = filterIsInstance<TopLevelRoute>().lastOrNull() ?: DiscoverRoute

/**
 * Shows a main screen and closes everything above it. Discover stays below the
 * other tabs, so Back returns there before it leaves the app.
 */
internal fun MutableList<NavKey>.openTab(tab: TopLevelRoute) {
    val target = listOf(DiscoverRoute, tab).distinct()
    // Changed in place: the back stack must never be empty, not even briefly.
    for ((index, key) in target.withIndex()) {
        if (index >= size) {
            add(key)
        } else if (this[index] != key) {
            this[index] = key
        }
    }
    while (size > target.size) removeAt(lastIndex)
}

/** Opens [route] from a main screen. Next to a list it takes the place of what was open there. */
internal fun MutableList<NavKey>.openFromTab(route: NavKey) {
    val tabIndex = indexOfLast { it is TopLevelRoute }
    if (tabIndex >= 0 && getOrNull(tabIndex + 1) == route && size == tabIndex + 2) return
    while (tabIndex >= 0 && size > tabIndex + 1) removeAt(lastIndex)
    add(route)
}

/** Opens [route] on top of the current screen, so Back returns to it. */
internal fun MutableList<NavKey>.openOnTop(route: NavKey) {
    if (lastOrNull() != route) add(route)
}

/**
 * Closes [route] only while it is the top screen. A closed screen keeps reacting
 * to taps until its exit animation ends, so a quick second tap on its Back
 * button arrives here too. Without the check, that tap would close the screen
 * below as well.
 */
internal fun MutableList<NavKey>.closeIfOnTop(route: NavKey) {
    if (lastOrNull() == route) removeAt(lastIndex)
}

/** Whether [route] was opened from another screen in the same pane, so Back leads somewhere visible. */
internal fun List<NavKey>.hasScreenBelow(route: NavKey): Boolean {
    val index = lastIndexOf(route)
    return index > 0 && this[index - 1] !is TopLevelRoute
}
