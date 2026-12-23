package com.kiroku.app

import androidx.navigation3.runtime.NavKey
import androidx.window.core.layout.WindowSizeClass
import com.kiroku.app.core.model.SeriesChart
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KirokuAppTest {
    @Test
    fun layoutSwitchesAtStableMediumWidthBreakpoint() {
        assertFalse(WindowSizeClass(599, 800).isListDetailLayout())
        assertTrue(WindowSizeClass(600, 800).isListDetailLayout())
        assertTrue(WindowSizeClass(840, 800).isListDetailLayout())
    }

    @Test
    fun seriesRoute_roundTripsItsLongIdentifier() {
        val route = SeriesRoute(seriesId = 55_099_564_912L)

        val encoded = Json.encodeToString(SeriesRoute.serializer(), route)
        val restored = Json.decodeFromString(SeriesRoute.serializer(), encoded)

        assertEquals(route, restored)
    }

    @Test
    fun navigationMovesToTheSide_whenHeightOrWidthAllowsIt() {
        val portraitPhone = WindowSizeClass(411, 891)
        val landscapePhone = WindowSizeClass(800, 360)
        val portraitTablet = WindowSizeClass(800, 1280)
        val landscapeTablet = WindowSizeClass(1280, 800)

        assertFalse(portraitPhone.usesNavigationRail())
        assertTrue(landscapePhone.usesNavigationRail())
        assertFalse(portraitTablet.usesNavigationRail())
        assertTrue(landscapeTablet.usesNavigationRail())
    }

    @Test
    fun browseRoute_roundTripsWhatItWasOpenedWith() {
        val route = BrowseRoute(chart = SeriesChart.TOP_RATED, genre = "Mystery", year = 2024)

        val restored = Json.decodeFromString(BrowseRoute.serializer(), Json.encodeToString(BrowseRoute.serializer(), route))

        assertEquals(route, restored)
        assertTrue(restored.toSearchSpec().isSearchable)
    }

    @Test
    fun openingATab_closesOpenScreensAndKeepsDiscoverBelow() {
        val backStack = mutableListOf<NavKey>(DiscoverRoute, SeriesRoute(42L))

        backStack.openTab(SearchRoute)
        assertEquals(listOf(DiscoverRoute, SearchRoute), backStack)
        assertEquals(SearchRoute, backStack.currentTab())

        backStack.openTab(DiscoverRoute)
        assertEquals(listOf<NavKey>(DiscoverRoute), backStack)
    }

    @Test
    fun openingATab_repairsAStackSavedBeforeDiscoverExisted() {
        val backStack = mutableListOf<NavKey>(SearchRoute, SeriesRoute(42L))
        assertEquals(SearchRoute, backStack.currentTab())

        backStack.openTab(SearchRoute)

        assertEquals(listOf(DiscoverRoute, SearchRoute), backStack)
    }

    @Test
    fun choosingFromAList_replacesTheOpenScreenButOpeningOnTopKeepsIt() {
        val backStack = mutableListOf<NavKey>(DiscoverRoute, SearchRoute, SeriesRoute(1L), SeriesRoute(2L))

        backStack.openFromTab(SeriesRoute(3L))
        assertEquals(listOf(DiscoverRoute, SearchRoute, SeriesRoute(3L)), backStack)
        assertFalse(backStack.hasScreenBelow(SeriesRoute(3L)))

        backStack.openOnTop(SeriesRoute(4L))
        assertEquals(listOf(DiscoverRoute, SearchRoute, SeriesRoute(3L), SeriesRoute(4L)), backStack)
        assertTrue(backStack.hasScreenBelow(SeriesRoute(4L)))
    }

    @Test
    fun closingTheSameScreenTwice_keepsTheScreenBelowIt() {
        val route = SeriesRoute(seriesId = 42L)
        val backStack = mutableListOf<NavKey>(SearchRoute, route)

        backStack.closeIfOnTop(route)
        backStack.closeIfOnTop(route)

        assertEquals(listOf<NavKey>(SearchRoute), backStack)
    }
}
