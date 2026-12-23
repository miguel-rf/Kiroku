package com.kiroku.app.core.common

import kotlinx.coroutines.CancellationException

/** A part of a page that is loaded on its own, once it is needed. */
sealed interface SectionState<out T> {
    data object Loading : SectionState<Nothing>

    data class Loaded<T>(
        val value: T,
    ) : SectionState<T>

    data class Failed(
        val error: UiError,
    ) : SectionState<Nothing>
}

/** Runs [request] and describes how it went. */
suspend fun <T> loadSection(request: suspend () -> T): SectionState<T> = try {
    SectionState.Loaded(request())
} catch (failure: CancellationException) {
    throw failure
} catch (failure: Throwable) {
    SectionState.Failed(failure.toUiError())
}
