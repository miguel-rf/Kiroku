package com.kiroku.app.core.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the session encrypted with a key that never leaves the Android
 * Keystore. The file is also left out of backups, because a copy could not be
 * decrypted on another device.
 */
class KeystoreSessionStore(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SessionStore {
    private val applicationContext = context.applicationContext

    // Opening the file reads it from storage, so this waits for the first use.
    private val preferences by lazy {
        applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    }

    override suspend fun load(): Session? = withContext(dispatcher) {
        val username = preferences.getString(USERNAME, null)
        val token = preferences.getString(TOKEN, null)
        if (username == null || token == null) return@withContext null
        val decrypted = runCatching { decrypt(token) }.getOrNull()
        if (decrypted == null) {
            // The key is gone or the file is damaged. Signing in again fixes both.
            deleteSaved()
            null
        } else {
            Session(username = username, token = decrypted)
        }
    }

    override suspend fun save(session: Session) {
        withContext(dispatcher) {
            val encrypted = encrypt(session.token)
            preferences.edit {
                putString(USERNAME, session.username)
                putString(TOKEN, encrypted)
            }
        }
    }

    override suspend fun clear() {
        withContext(dispatcher) { deleteSaved() }
    }

    private fun deleteSaved() {
        preferences.edit { clear() }
    }

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun decrypt(text: String): String {
        val data = Base64.decode(text, Base64.NO_WRAP)
        require(data.size > IV_LENGTH) { "The saved session is too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_LENGTH_BITS, data, 0, IV_LENGTH))
        return String(cipher.doFinal(data, IV_LENGTH, data.size - IV_LENGTH), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec
                .Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        // Named in the backup rules, which exclude this file.
        const val FILE_NAME = "secure_session"
        const val USERNAME = "username"
        const val TOKEN = "token"
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "kiroku-session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
        const val TAG_LENGTH_BITS = 128
    }
}
