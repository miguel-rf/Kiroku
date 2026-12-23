package com.kiroku.app.data.mapper

import com.kiroku.app.core.common.markdownToPlainText
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.Magazine
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.network.CreditedSeriesDto
import com.kiroku.app.core.network.PublisherProfileDto
import com.kiroku.app.core.network.PublisherSeriesDto
import com.kiroku.app.core.network.SeriesGroupsDto
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

fun SeriesGroupsDto.toOfficialSources(): List<OfficialSource> = groups
    .orEmpty()
    .filter { it.isOfficialPublisher == true && it.active != false }
    .mapNotNull { group ->
        val name = group.name.cleanText()
        val url = group.social?.site.webUrlOrNull()
        if (name == null || url == null) null else OfficialSource(name = name, url = url)
    }.distinctBy { it.url }
    .sortedBy { it.name.lowercase() }

/** The server sorts the list. Entries without an identifier or title are left out. */
fun List<CreditedSeriesDto>?.toCreditedSeries(): List<CreditedSeries> = orEmpty()
    .mapNotNull { entry ->
        val id = entry.seriesId.positiveLongOrNull()
        val title = entry.title.cleanText()
        if (id == null || title == null) {
            null
        } else {
            CreditedSeries(
                id = id,
                title = title,
                year = (entry.year as? JsonPrimitive)?.contentOrNull?.take(YEAR_LENGTH)?.toIntOrNull(),
                genres = entry.genres?.mapNotNull { it.cleanText() },
            )
        }
    }.distinctBy { it.id }

fun PublisherProfileDto.toProfile(): PublisherProfile = PublisherProfile(
    name = name.requiredText("Publisher name"),
    type = type.cleanText(),
    notes = info.cleanText()?.let(::markdownToPlainText)?.takeIf(String::isNotBlank),
    siteUrl = site.webUrlOrNull(),
    seriesCount = stats?.totalSeries.nonNegativeOrNull(),
)

fun PublisherSeriesDto.toCatalogue(): PublisherCatalogue = PublisherCatalogue(
    magazines =
    publications
        .orEmpty()
        .mapNotNull { publication ->
            publication.publicationName.cleanText()?.let { name ->
                Magazine(name = name, seriesCount = publication.count.nonNegativeOrNull())
            }
        }.distinctBy { it.name }
        .sortedByDescending { it.seriesCount ?: 0 },
    series = series.toCreditedSeries(),
)

private const val YEAR_LENGTH = 4
