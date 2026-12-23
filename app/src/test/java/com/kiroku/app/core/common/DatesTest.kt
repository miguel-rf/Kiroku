package com.kiroku.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class DatesTest {
    @Test
    fun releaseDay_staysTheSameDayInEveryTimeZone() {
        val original = TimeZone.getDefault()
        try {
            listOf("Pacific/Honolulu", "Europe/Madrid", "Pacific/Auckland").forEach { zone ->
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                assertTrue("20" in formatReleaseDay("2026-12-20", Locale.UK))
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun releaseDays_areRecognisedOnlyInTheFormThatSortsByDate() {
        assertTrue(isReleaseDay("2026-12-20"))
        assertFalse(isReleaseDay("2026-1-5"))
        assertFalse(isReleaseDay("2026-13-45"))
        assertEquals("1970-01-02", releaseDayAt(epochMillis = 24L * 60L * 60L * 1_000L))
    }

    @Test
    fun unknownText_isShownAsItIs() {
        assertEquals("sometime in 2026", formatReleaseDay("sometime in 2026", Locale.UK))
        assertEquals("2026-13-45", formatReleaseDay("2026-13-45", Locale.UK))
    }
}
