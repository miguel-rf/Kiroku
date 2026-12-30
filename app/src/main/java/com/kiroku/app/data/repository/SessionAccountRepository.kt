package com.kiroku.app.data.repository

import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.LoginRequestDto
import com.kiroku.app.core.network.LoginResponseDto
import com.kiroku.app.core.network.MangaUpdatesAccountApi
import com.kiroku.app.core.network.RequestRunner
import com.kiroku.app.core.session.Session
import com.kiroku.app.core.session.SessionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.Response

class SessionAccountRepository(
    private val api: MangaUpdatesAccountApi,
    private val runner: RequestRunner,
    private val store: SessionStore,
    // Runs before anybody hears of the change, so what is saved about one member never shows for the next.
    private val onAccountChanged: suspend () -> Unit = {},
) : AccountRepository {
    private class Current(
        val session: Session?,
        val hasExpired: Boolean = false,
    )

    private val lock = Mutex()

    // Null until the saved session was read.
    private val current = MutableStateFlow<Current?>(null)

    override val state: Flow<AccountState> =
        flow {
            readSession()
            emitAll(current.map { it.toState() })
        }

    override suspend fun signIn(
        username: String,
        password: String,
    ) {
        val name = username.trim()
        val response = runner.execute { api.signIn(LoginRequestDto(username = name, password = password)) }
        val token = response.sessionToken() ?: throw response.withoutToken()
        val session = Session(username = name, token = token)
        lock.withLock {
            store.save(session)
            onAccountChanged()
            current.value = Current(session)
        }
    }

    override suspend fun signOut() {
        lock.withLock {
            store.clear()
            onAccountChanged()
            current.value = Current(session = null)
        }
    }

    /**
     * What a request carries to say who is asking, or null while nobody is signed in. This is for
     * public data that MangaUpdates adds something to for a member. It answers a session that has
     * ended as if nobody had asked, so these requests never fail because of it.
     */
    suspend fun authorization(): String? = readSession()?.authorization()

    /**
     * Sends [request] for the signed-in member. A session that MangaUpdates no
     * longer accepts is forgotten. Set [canLackPermission] for requests that
     * answer the same way when the account may not do something.
     */
    suspend fun <T> authorized(
        canLackPermission: Boolean = false,
        request: suspend (authorization: String) -> Response<T>,
    ): T {
        val session = readSession() ?: throw AppFailure(FailureKind.AUTHENTICATION, diagnosticReason = "Nobody is signed in")
        return try {
            runner.execute { request(session.authorization()) }
        } catch (failure: AppFailure) {
            if (failure.kind != FailureKind.AUTHENTICATION) throw failure
            if (canLackPermission) throw AppFailure(FailureKind.PERMISSION, failure.diagnosticReason, cause = failure)
            expire(session)
            throw failure
        }
    }

    private suspend fun readSession(): Session? = lock.withLock {
        val known = current.value ?: Current(store.load()).also { current.value = it }
        known.session
    }

    private suspend fun expire(rejected: Session) {
        lock.withLock {
            // The user can have signed in again while the old request was on its way.
            if (current.value?.session !== rejected) return
            store.clear()
            onAccountChanged()
            current.value = Current(session = null, hasExpired = true)
        }
    }

    private fun Session.authorization(): String = "Bearer $token"

    private fun Current?.toState(): AccountState {
        val session = this?.session ?: return AccountState.SignedOut(hasExpired = this?.hasExpired == true)
        return AccountState.SignedIn(session.username)
    }

    // The contract does not name this field. The name comes from another open
    // source client, Mihon, and has not been tried with a real account here.
    private fun LoginResponseDto.sessionToken(): String? {
        val value = (context as? JsonObject)?.get("session_token") as? JsonPrimitive
        return value?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
    }

    // "Success" without a token means that the answer changed. Calling that a
    // wrong password would send the user looking for a mistake of their own.
    private fun LoginResponseDto.withoutToken(): AppFailure = AppFailure(
        kind = if (status.equals("success", ignoreCase = true)) FailureKind.SERIALIZATION else FailureKind.AUTHENTICATION,
        diagnosticReason = reason,
    )
}
