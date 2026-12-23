package com.kiroku.app.core.common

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
