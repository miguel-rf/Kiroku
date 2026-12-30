package com.kiroku.app

import android.Manifest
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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.test.platform.app.InstrumentationRegistry
import coil3.EventListener
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import com.kiroku.app.core.designsystem.KirokuTheme
import org.junit.After
import org.junit.Assert.assertEquals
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
class ReadmePicturesTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val real by lazy { RealSeries.of(instrumentation.targetContext) }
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
            (instrumentation.targetContext.applicationContext as KirokuApplication)
                .newImageLoader(instrumentation.targetContext)
                .newBuilder()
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
    }

    @Test
    fun newReleases() {
        show()
        tap("New releases")
        takeInBothThemes("new-releases")
    }

    @Test
    fun following() {
        show()
        tap("Following")
        takeInBothThemes("following")
    }

    @Test
    fun lists() {
        show()
        tap("My lists")
        takeInBothThemes("lists")
    }

    @Test
    fun series() {
        show(route = SeriesRoute(real.named("Sousou no Frieren").id))
        takeInBothThemes("series")
    }

    @Test
    fun anotherSeries() {
        show(route = SeriesRoute(real.named("One Piece").id))
        takeInBothThemes("series-one-piece")
    }

    @Test
    fun aThirdSeries() {
        show(route = SeriesRoute(real.named("Akane-banashi").id))
        takeInBothThemes("series-akane")
    }

    private fun show(
        container: AppContainer = SampleContainer(real),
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

    private fun take(name: String) {
        // Twice, because some rows only ask for their cover once they are on the screen.
        repeat(2) {
            settle()
            composeRule.waitUntil(timeoutMillis = 60_000L) { loadingImages.get() == 0 }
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
        val nameless =
            composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filterNot { node ->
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
        const val SETTLE_MILLIS = 400L
    }
}
