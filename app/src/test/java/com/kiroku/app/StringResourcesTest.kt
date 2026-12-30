package com.kiroku.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kiroku.app.core.common.label
import com.kiroku.app.test.seriesRelease
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StringResourcesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun separators_keepTheirOuterSpaces() {
        assertEquals(", ", context.getString(R.string.list_separator))
        assertEquals(" · ", context.getString(R.string.metadata_separator))
    }

    @Test
    fun voteCounts_areGroupedAndPluralised() {
        val resources = context.resources

        assertEquals("1 vote", resources.getQuantityString(R.plurals.rating_votes, 1, 1))
        assertEquals("12,345 votes", resources.getQuantityString(R.plurals.rating_votes, 12_345, 12_345))
    }

    @Test
    fun votesForComments_alwaysSayWhichWayTheyWent() {
        assertEquals("Useful: +1,234", context.getString(R.string.comment_votes, 1_234))
        assertEquals("Useful: -3", context.getString(R.string.comment_votes, -3))
    }

    @Test
    fun releases_areNamedByWhatIsKnownAboutThem() {
        assertEquals("Volume 3, chapter 19c", seriesRelease(id = 1L, volume = "3", chapter = "19c").label.resolve(context))
        assertEquals("Chapter 11 (end)", seriesRelease(id = 1L, chapter = "11 (end)").label.resolve(context))
        assertEquals("Volume 3", seriesRelease(id = 1L, volume = "3", chapter = null).label.resolve(context))
        assertEquals("Oneshot", seriesRelease(id = 1L, chapter = "Oneshot").label.resolve(context))
        assertEquals("New release", seriesRelease(id = 1L, chapter = null).label.resolve(context))
    }
}
