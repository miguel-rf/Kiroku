package com.kiroku.app.data.mapper

import com.kiroku.app.core.common.markdownToPlainText
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.Magazine
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ReviewScores
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.network.CreditedSeriesDto
import com.kiroku.app.core.network.ListEntryDto
import com.kiroku.app.core.network.ListResultDto
import com.kiroku.app.core.network.PublisherProfileDto
import com.kiroku.app.core.network.PublisherSeriesDto
import com.kiroku.app.core.network.ReadingListDto
import com.kiroku.app.core.network.ReleaseResultDto
import com.kiroku.app.core.network.ReviewDto
import com.kiroku.app.core.network.ReviewRecordDto
import com.kiroku.app.core.network.ScoreVotesListDto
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

/** Null for a release that cannot be shown or that belongs to another series. */
fun ReleaseResultDto.toSeriesRelease(expectedSeriesId: Long): SeriesRelease? {
    val release = record ?: return null
    val seriesId = metadata?.series?.seriesId
    if (seriesId != null && seriesId != expectedSeriesId) return null
    return SeriesRelease(
        id = release.id.positiveLongOrNull() ?: return null,
        volume = release.volume.cleanText(),
        chapter = release.chapter.cleanText(),
        groups = release.groupNames(),
        day = release.releaseDate.cleanText() ?: return null,
    )
}

fun ReviewRecordDto.toReview(): Review? {
    val reviewId = id.positiveLongOrNull() ?: return null
    return Review(
        id = reviewId,
        excerpt = bodyExcerpt.orEmpty().let(::markdownToPlainText),
        scores =
        ReviewScores(
            overall = review?.overall.validRatingOrNull(),
            plot = review?.plot.validRatingOrNull(),
            drawing = review?.drawing.validRatingOrNull(),
            characters = review?.characters.validRatingOrNull(),
            enjoyment = review?.enjoy.validRatingOrNull(),
        ),
        writtenAtEpochSeconds = timeAdded?.timestamp.positiveLongOrNull(),
    )
}

fun ReviewDto.toPlainText(): String = markdownToPlainText(body.requiredText("Review text"))

fun ScoreVotesListDto.toScoreVotes(): List<ScoreVotes> = rainbow
    .orEmpty()
    .mapNotNull { entry ->
        val score = entry.rating.positiveOrNull()
        val votes = entry.count.nonNegativeOrNull()
        if (score == null || votes == null) null else ScoreVotes(score = score, votes = votes)
    }.sortedByDescending { it.score }

// The standard lists are numbered from zero, so only a missing number is unusable.
fun List<ReadingListDto>.toReadingLists(): List<ReadingList> = mapNotNull { list ->
    val title = list.title.cleanText()
    if (list.listId == null || title == null) null else ReadingList(id = list.listId, title = title)
}.distinctBy { it.id }

fun ListResultDto.toListEntry(): ListEntry? {
    val entry = record?.toListEntry() ?: return null
    val series = metadata?.series
    val genres = series?.genreNames().orEmpty()
    val coverUrl = series?.image?.url?.thumb.httpsUrlOrNull() ?: series?.image?.url?.original.httpsUrlOrNull()
    return entry.copy(
        rating = metadata?.userRating?.takeIf { it > 0.0 },
        // Without the genres nobody knows whether this cover may be shown.
        coverUrl = coverUrl.takeIf { genres.isNotEmpty() },
        latestChapter = series?.latestChapter.positiveOrNull(),
        genres = genres,
    )
}

fun ListEntryDto.toListEntry(): ListEntry? {
    val seriesId = series?.id.positiveLongOrNull()
    if (seriesId == null || listId == null) return null
    return ListEntry(
        seriesId = seriesId,
        title = series?.title.orEmpty().trim(),
        listId = listId,
        chapter = status?.chapter.nonNegativeOrNull(),
        volume = status?.volume.nonNegativeOrNull(),
    )
}

private const val YEAR_LENGTH = 4
