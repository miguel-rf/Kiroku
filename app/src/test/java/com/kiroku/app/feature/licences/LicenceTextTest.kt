package com.kiroku.app.feature.licences

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kiroku.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LicenceTextTest {
    @Test
    fun brokenLines_becomeParagraphs() {
        val text = "\n   1. Terms\n   of use.\n\n      (a) First;\n  \n\n      (b) second.\n"

        assertEquals(listOf("1. Terms of use.", "(a) First;", "(b) second."), text.toParagraphs())
    }

    @Test
    fun theWholeApacheLicence_isInTheApp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val text = context.resources.openRawResource(R.raw.apache_license_2_0).bufferedReader().use { it.readText() }
        val paragraphs = text.toParagraphs()

        assertTrue(paragraphs.first().startsWith("Apache License Version 2.0, January 2004"))
        assertTrue("END OF TERMS AND CONDITIONS" in paragraphs)
    }
}
