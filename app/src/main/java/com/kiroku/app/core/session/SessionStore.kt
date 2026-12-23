package com.kiroku.app.core.session

/** What acting for a signed-in member takes. The password is never part of it. */
class Session(
    val username: String,
    val token: String,
)

/** Keeps at most one session on this device. */
interface SessionStore {
    suspend fun load(): Session?

    suspend fun save(session: Session)

    suspend fun clear()
}
