package com.kiroku.app.data.repository

import com.kiroku.app.core.common.Clock

/**
 * Remembers the last few results for an hour, so going back and forth between
 * the same pages does not ask the server again. Failures are not remembered.
 */
internal class RecentResults<K : Any, V : Any>(
    private val clock: Clock,
    private val maxEntries: Int = 20,
) {
    private class Entry<V>(
        val value: V,
        val loadedAtEpochMillis: Long,
    )

    // Access order keeps the entries that were used last.
    private val entries = LinkedHashMap<K, Entry<V>>(maxEntries, LOAD_FACTOR, true)

    suspend fun get(
        key: K,
        load: suspend () -> V,
    ): V {
        val saved = synchronized(entries) { entries[key] }
        if (saved != null && clock.nowEpochMillis() - saved.loadedAtEpochMillis in 0..MAX_AGE_MILLIS) return saved.value
        val loaded = load()
        synchronized(entries) {
            entries[key] = Entry(loaded, clock.nowEpochMillis())
            if (entries.size > maxEntries) entries.remove(entries.keys.first())
        }
        return loaded
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
        const val MAX_AGE_MILLIS = 60L * 60L * 1_000L
    }
}
