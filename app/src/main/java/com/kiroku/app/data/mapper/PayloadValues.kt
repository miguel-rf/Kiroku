package com.kiroku.app.data.mapper

import com.kiroku.app.core.network.invalidPayload
import java.net.URI

// The checks every value from the server passes before it is stored or shown.

internal fun requiredPositiveId(
    value: Long?,
    label: String,
): Long = value?.takeIf { it > 0L } ?: invalidPayload("$label must be a positive integer")

internal fun String?.requiredText(label: String): String = cleanText() ?: invalidPayload("$label must be a non-blank string")

internal fun String?.cleanText(): String? = this?.trim()?.takeIf(String::isNotEmpty)

internal fun String?.httpsUrlOrNull(): String? {
    val value = cleanText() ?: return null
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    return value.takeIf {
        uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }
}

/** Links outside MangaUpdates can still be written with http. They are opened with https instead. */
internal fun String?.webUrlOrNull(): String? {
    val value = cleanText() ?: return null
    val isPlain = value.startsWith(PLAIN_SCHEME, ignoreCase = true)
    return (if (isPlain) SECURE_SCHEME + value.drop(PLAIN_SCHEME.length) else value).httpsUrlOrNull()
}

internal fun Int?.positiveOrNull(): Int? = this?.takeIf { it > 0 }

internal fun Int?.nonNegativeOrNull(): Int? = this?.takeIf { it >= 0 }

internal fun Long?.positiveLongOrNull(): Long? = this?.takeIf { it > 0L }

internal fun Double?.validRatingOrNull(): Double? = this?.takeIf { it.isFinite() && it >= 0.0 }

private const val PLAIN_SCHEME = "http://"
private const val SECURE_SCHEME = "https://"
