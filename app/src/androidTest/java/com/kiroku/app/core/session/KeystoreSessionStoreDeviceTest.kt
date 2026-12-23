package com.kiroku.app.core.session

import android.content.Context
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Needs a real Android Keystore, which host tests do not have. */
@RunWith(AndroidJUnit4::class)
class KeystoreSessionStoreDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("secure_session", Context.MODE_PRIVATE)

    @After
    fun tearDown() {
        preferences.edit { clear() }
    }

    @Test
    fun session_isReadBackByANewStoreButNeverWrittenInPlainText() = runBlocking {
        KeystoreSessionStore(context).save(Session(username = "reader", token = "token-value"))

        val loaded = KeystoreSessionStore(context).load()

        assertEquals("reader", loaded?.username)
        assertEquals("token-value", loaded?.token)
        assertFalse(preferences.all.values.any { "token-value" in it.toString() })
    }

    @Test
    fun damagedOrClearedSession_meansSignedOut() = runBlocking {
        val store = KeystoreSessionStore(context)
        store.save(Session(username = "reader", token = "token-value"))
        preferences.edit { putString("token", "bm90IGEgcmVhbCB0b2tlbiBhdCBhbGw=") }
        assertNull(KeystoreSessionStore(context).load())

        store.save(Session(username = "reader", token = "token-value"))
        store.clear()
        assertNull(store.load())
    }
}
