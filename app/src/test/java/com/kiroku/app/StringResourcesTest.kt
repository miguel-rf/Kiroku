package com.kiroku.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
}
