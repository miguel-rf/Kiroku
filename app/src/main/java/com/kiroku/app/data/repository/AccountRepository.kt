package com.kiroku.app.data.repository

import kotlinx.coroutines.flow.Flow

sealed interface AccountState {
    /** [hasExpired] is true when MangaUpdates ended the session, not the user. */
    data class SignedOut(
        val hasExpired: Boolean = false,
    ) : AccountState

    data class SignedIn(
        val username: String,
    ) : AccountState
}

interface AccountRepository {
    /** Reads the saved session when it is first collected. */
    val state: Flow<AccountState>

    /** Exchanges the password for a session token. The password itself is not kept. */
    suspend fun signIn(
        username: String,
        password: String,
    )

    /**
     * Forgets the session on this device only. MangaUpdates has one session per
     * account, so ending it there would also sign the user out of the website.
     */
    suspend fun signOut()
}
