package com.kiroku.app.core.model

/** An entry in the list of an author or publisher. [genres] is null where the server does not name them. */
data class CreditedSeries(
    val id: Long,
    val title: String,
    val year: Int?,
    val genres: List<String>?,
)

data class PublisherProfile(
    val name: String,
    // Where the company publishes, such as "Japanese" or "English".
    val type: String?,
    val notes: String?,
    val siteUrl: String?,
    val seriesCount: Int?,
)

data class Magazine(
    val name: String,
    val seriesCount: Int?,
)

data class PublisherCatalogue(
    val magazines: List<Magazine>,
    val series: List<CreditedSeries>,
)
