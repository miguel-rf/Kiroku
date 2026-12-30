package com.kiroku.app

import android.Manifest
import android.app.UiAutomation
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.LayoutDirection
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation3.runtime.NavKey
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import coil3.EventListener
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.data.repository.AccountState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Opens every screen with made-up content and takes a picture of it. The
 * pipeline keeps the pictures, so a design can be judged without a device at
 * hand. A screen that cannot be shown, or that has a control without a name for
 * screen readers, fails its test.
 */
class ScreenPicturesTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val covers = SampleCovers(instrumentation.targetContext)
    private val loadingImages = AtomicInteger()

    // Without the folder, which only Gradle names, the screens are opened all the same.
    private val folder: File? =
        InstrumentationRegistry
            .getArguments()
            .getString("additionalTestOutputDir")
            ?.let { File(it).apply { mkdirs() } }

    private var isDark by mutableStateOf(false)

    // Otherwise a notice about blocked alerts would cover part of most pictures.
    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
    }

    @OptIn(DelicateCoilApi::class)
    @Before
    fun countLoadingImages() {
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(instrumentation.targetContext)
                .eventListenerFactory { LoadingCounter(loadingImages) }
                .build(),
        )
    }

    @OptIn(DelicateCoilApi::class)
    @After
    fun useTheAppsImageLoaderAgain() {
        SingletonImageLoader.reset()
    }

    @Test
    fun discover() {
        show()
        takeInBothThemes("discover")
        scrollThrough("discover", pages = 3)
    }

    @Test
    fun newReleases() {
        show()
        tap("New releases")
        takeInBothThemes("new-releases")
        scrollThrough("new-releases", pages = 1)
    }

    @Test
    fun search() {
        show()
        tap("Search")
        take("search-start")
        composeRule.onNode(hasSetTextAction()).performTextInput("lighthouse")
        // The keyboard needs a moment to open, if the device shows one at all.
        settle()
        composeRule.onNode(hasSetTextAction()).performImeAction()
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodes(hasText("Clockwork Harvest")).fetchSemanticsNodes().isNotEmpty()
        }
        settle()
        composeRule.waitUntil("the keyboard no longer covers the results", timeoutMillis = 10_000L) { !isKeyboardOpen() }
        takeInBothThemes("search-results")
        tap("Sort")
        take("search-sort")
        tap("Rating")
        tap("Genre")
        take("search-genres")
    }

    @Test
    fun following() {
        show()
        tap("Following")
        takeInBothThemes("following")
    }

    @Test
    fun followingNothing() {
        show(SampleContainer(covers, followsSeries = false))
        tap("Following")
        take("following-empty")
    }

    @Test
    fun lists() {
        show()
        tap("My lists")
        takeInBothThemes("lists")
    }

    @Test
    fun listTools() {
        show()
        tap("My lists")
        tap("Sort: Last change")
        take("lists-sort")
        tap("Unread chapters")
        composeRule.onNode(hasContentDescription("More options") and hasClickAction()).performClick()
        take("lists-menu")
        tap("New list")
        take("lists-new")
        composeRule.onNode(hasSetTextAction()).performTextInput("Weekend reads")
        take("lists-new-typing")
        tap("Cancel")
        tap("Find in this list")
        composeRule.onNode(hasSetTextAction()).performTextInput("tea")
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodes(hasText("Tea for the Ninth Dragon")).fetchSemanticsNodes().size == 1 &&
                composeRule.onAllNodes(hasText("Ember and Tide")).fetchSemanticsNodes().isEmpty()
        }
        take("lists-find")
    }

    @Test
    fun listsWhileSignedOut() {
        show(SampleContainer(covers, account = AccountState.SignedOut()))
        tap("My lists")
        take("lists-signed-out")
    }

    @Test
    fun series() {
        show(route = SeriesRoute(SampleContainer.FULL_SERIES))
        takeInBothThemes("series")
        scrollThrough("series", pages = 7, within = "Series details")
    }

    @Test
    fun seriesListMenu() {
        show(route = SeriesRoute(SampleContainer.FULL_SERIES))
        composeRule
            .onAllNodes(isScrollableIn("Series details"))
            .onFirst()
            .performScrollToNode(hasText("Tap to move or remove"))
        tap("Tap to move or remove")
        take("series-list-menu")
    }

    @Test
    fun seriesWithoutCover() {
        show(SampleContainer(covers, isOnline = false), route = SeriesRoute(SampleContainer.SPARSE_SERIES))
        take("series-sparse-offline")
    }

    @Test
    fun seriesThatCannotBeLoaded() {
        show(SampleContainer(covers, isOnline = false), route = SeriesRoute(SampleContainer.UNKNOWN_SERIES))
        take("series-error")
    }

    @Test
    fun browse() {
        show(route = BrowseRoute(genre = "Slice of Life"))
        take("browse")
    }

    @Test
    fun author() {
        show(route = AuthorRoute(authorId = 1L, name = "KURODA Mio", webUrl = WEB_URL))
        take("author")
    }

    @Test
    fun publisher() {
        show(route = PublisherRoute(publisherId = 1L, name = "Northwind Press", webUrl = WEB_URL))
        take("publisher")
    }

    @Test
    fun releaseHistory() {
        show(route = ReleaseHistoryRoute(SampleContainer.FULL_SERIES, WEB_URL))
        take("release-history")
    }

    @Test
    fun reviews() {
        show(route = ReviewsRoute(SampleContainer.FULL_SERIES, WEB_URL))
        take("reviews")
    }

    @Test
    fun comments() {
        show(route = CommentsRoute(SampleContainer.FULL_SERIES, WEB_URL))
        takeInBothThemes("comments")
        composeRule.onNode(hasText("Show spoiler", substring = true)).performFirstLinkClick()
        take("comments-spoiler")
    }

    @Test
    fun signIn() {
        show(SampleContainer(covers, account = AccountState.SignedOut()), route = SignInRoute)
        take("sign-in")
    }

    @Test
    fun importTitles() {
        show(route = ImportRoute)
        take("import")
    }

    @Test
    fun settings() {
        show(route = SettingsRoute)
        takeInBothThemes("settings")
    }

    @Test
    fun licences() {
        show(route = SettingsRoute)
        composeRule.onNode(hasText("Licences") and hasClickAction()).performScrollTo()
        tap("Licences")
        take("licences")
        composeRule
            .onNode(hasScrollToNodeAction() and hasAnyDescendant(hasText("Software in this app")))
            .performScrollToNode(hasText("TERMS AND CONDITIONS FOR USE", substring = true))
        take("licences-2")
    }

    @Test
    fun largeText() {
        val override = DeviceConfigurationOverride.FontScale(2f)
        show(route = SeriesRoute(SampleContainer.FULL_SERIES), override = override)
        take("large-text-series")
        scrollThrough("large-text-series", pages = 4, within = "Series details")
        tap("My lists")
        take("large-text-lists")
        tap("Discover")
        take("large-text-discover")
        tap("New releases")
        take("large-text-new-releases")
    }

    @Test
    fun rightToLeft() {
        val override = DeviceConfigurationOverride.LayoutDirection(LayoutDirection.Rtl)
        show(route = SeriesRoute(SampleContainer.FULL_SERIES), override = override)
        take("right-to-left-series")
        tap("My lists")
        take("right-to-left-lists")
        tap("Discover")
        tap("New releases")
        take("right-to-left-new-releases")
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
    fun wallpaperColours() {
        show(route = SeriesRoute(SampleContainer.FULL_SERIES), usesWallpaperColors = true)
        takeInBothThemes("wallpaper-series")
        tap("Discover")
        takeInBothThemes("wallpaper-discover")
    }

    @Test
    fun rotatedDevice() {
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90)
        try {
            // Android starts the activity again for this.
            SystemClock.sleep(ROTATION_MILLIS)
            show(route = SeriesRoute(SampleContainer.FULL_SERIES))
            take("rotated-series")
            tap("My lists")
            take("rotated-lists")
            tap("Discover")
            take("rotated-discover")
        } finally {
            instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        }
    }

    private fun show(
        container: AppContainer = SampleContainer(covers),
        route: NavKey? = null,
        usesWallpaperColors: Boolean = false,
        override: DeviceConfigurationOverride = DeviceConfigurationOverride.FontScale(1f),
    ) {
        useTheme(dark = false)
        composeRule.setContent {
            DeviceConfigurationOverride(override) {
                // The devices of the pipeline run without animations. People see the app with them.
                KirokuTheme(darkTheme = isDark, dynamicColor = usesWallpaperColors, isMotionReduced = false) {
                    KirokuApp(container = container, onExit = {}, requestedRoute = route)
                }
            }
        }
    }

    private fun isKeyboardOpen(): Boolean = composeRule.runOnUiThread {
        val insets = ViewCompat.getRootWindowInsets(composeRule.activity.window.decorView)
        insets?.isVisible(WindowInsetsCompat.Type.ime()) == true
    }

    private fun tap(text: String) {
        composeRule.onNode(hasText(text) and hasClickAction()).performClick()
    }

    private fun useTheme(dark: Boolean) {
        isDark = dark
        val activity = composeRule.activity
        composeRule.runOnUiThread {
            activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            )
        }
    }

    private fun takeInBothThemes(name: String) {
        take(name)
        useTheme(dark = true)
        take("$name-dark")
        useTheme(dark = false)
    }

    /** Takes a picture of each further page of a list. [within] names the pane it is in. */
    private fun scrollThrough(
        name: String,
        pages: Int,
        within: String? = null,
    ) {
        repeat(pages) { index ->
            val list = composeRule.onAllNodes(isScrollableIn(within)).onFirst()
            val pageHeight = list.fetchSemanticsNode().size.height * 0.85f
            list.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
                assertTrue("$name does not scroll", scrollBy(0f, pageHeight))
            }
            take("$name-${index + 2}")
        }
    }

    private fun isScrollableIn(pane: String?): SemanticsMatcher = if (pane == null) {
        hasScrollAction()
    } else {
        hasScrollAction() and hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, pane))
    }

    private fun take(name: String) {
        // Twice, because some rows only ask for their cover once they are on the screen.
        repeat(2) {
            settle()
            composeRule.waitUntil(timeoutMillis = 10_000L) { loadingImages.get() == 0 }
        }
        settle()
        assertEveryControlHasAName(name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Returns once the display shows everything up to here.
            composeRule.onAllNodes(isRoot()).onFirst().captureToImage(timeoutMillis = 10_000L)
        } else {
            SystemClock.sleep(SETTLE_MILLIS)
        }
        val picture = checkNotNull(instrumentation.uiAutomation.takeScreenshot()) { "No picture of $name" }
        if (folder != null) {
            File(folder, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun assertEveryControlHasAName(picture: String) {
        // Links are part of a text, and screen readers find them in there.
        val isLink = SemanticsMatcher.keyIsDefined(SemanticsProperties.LinkTestMarker)
        val nameless =
            composeRule.onAllNodes(hasClickAction() and !isLink).fetchSemanticsNodes().filterNot { node ->
                val names =
                    node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() } +
                        node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }
                names.any(String::isNotBlank)
            }
        assertEquals("Controls without a name in $picture", emptyList<Rect>(), nameless.map { it.boundsInWindow })
    }

    /** Content arrives and covers fade in at their own pace, which the test clock knows nothing about. */
    private fun settle() {
        // Rows wait for a moment before they ask for a cover, and that is measured with the test clock.
        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_MILLIS)
        composeRule.waitForIdle()
    }

    /**
     * Counts one cover while it loads. Compose prepares the next covers before they
     * come into view. Those have started as well, but they wait for their size, which
     * may never come. So a cover only counts once its size is known.
     */
    private class LoadingCounter(
        private val loadingImages: AtomicInteger,
    ) : EventListener() {
        private val isLoading = AtomicBoolean()

        override fun resolveSizeEnd(
            request: ImageRequest,
            size: Size,
        ) {
            if (isLoading.compareAndSet(false, true)) loadingImages.incrementAndGet()
        }

        override fun onCancel(request: ImageRequest) = finish()

        override fun onError(
            request: ImageRequest,
            result: ErrorResult,
        ) = finish()

        override fun onSuccess(
            request: ImageRequest,
            result: SuccessResult,
        ) = finish()

        private fun finish() {
            if (isLoading.compareAndSet(true, false)) loadingImages.decrementAndGet()
        }
    }

    private companion object {
        const val WEB_URL = "https://www.mangaupdates.com"
        const val SETTLE_MILLIS = 400L
        const val ROTATION_MILLIS = 3_000L
    }
}
