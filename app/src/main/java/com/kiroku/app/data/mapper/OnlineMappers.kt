package com.kiroku.app.data.mapper

import com.kiroku.app.core.common.markdownToPlainText
import com.kiroku.app.core.common.markdownToTextParts
import com.kiroku.app.core.database.ListMarkEntity
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.Magazine
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ReviewScores
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SeriesComment
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.model.TextPart
import com.kiroku.app.core.network.CommentResultDto
import com.kiroku.app.core.network.CreditedSeriesDto
import com.kiroku.app.core.network.ListEntryDto
import com.kiroku.app.core.network.ListResultDto
import com.kiroku.app.core.network.PublisherProfileDto
import com.kiroku.app.core.network.PublisherSeriesDto
import com.kiroku.app.core.network.ReadingListDto
import com.kiroku.app.core.network.ReleaseRecordDto
import com.kiroku.app.core.network.ReleaseResultDto
import com.kiroku.app.core.network.ReviewDto
import com.kiroku.app.core.network.ReviewRecordDto
import com.kiroku.app.core.network.ScoreVotesListDto
import com.kiroku.app.core.network.SeriesGroupsDto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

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
    val seriesId = metadata?.series?.seriesId
    if (seriesId != null && seriesId != expectedSeriesId) return null
    return record?.toSeriesRelease()
}

/** Null for a release that belongs to no series on MangaUpdates. It has no page to open, and nothing says what kind it is. */
fun ReleaseResultDto.toNewRelease(): NewRelease? {
    val series = metadata?.series
    return NewRelease(
        seriesId = series?.seriesId.positiveLongOrNull() ?: return null,
        // The release itself can name the series in another way.
        seriesTitle = series?.title.cleanText() ?: record?.title.cleanText() ?: return null,
        release = record?.toSeriesRelease() ?: return null,
    )
}

private fun ReleaseRecordDto.toSeriesRelease(): SeriesRelease? {
    val releaseId = id.positiveLongOrNull()
    val day = releaseDate.cleanText()
    if (releaseId == null || day == null) return null
    return SeriesRelease(
        id = releaseId,
        volume = volume.cleanText(),
        chapter = chapter.cleanText(),
        groups = groupNames(),
        day = day,
    )
}

fun ReviewRecordDto.toReview(): Review? {
    val reviewId = id.positiveLongOrNull() ?: return null
    return Review(
        id = reviewId,
        excerpt = markdownToTextParts(bodyExcerpt.orEmpty()),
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

fun ReviewDto.toTextParts(): List<TextPart> = markdownToTextParts(body.requiredText("Review text"))

/** Null for a comment without a text. */
fun CommentResultDto.toSeriesComment(): SeriesComment? {
    val comment = record ?: return null
    return SeriesComment(
        id = comment.id.positiveLongOrNull() ?: return null,
        subject = comment.subject.cleanText(),
        text = markdownToTextParts(comment.content.orEmpty()).ifEmpty { return null },
        rating = metadata?.authorRating.validRatingOrNull()?.takeIf { it > 0.0 },
        usefulVotes = comment.useful ?: 0,
        writtenAtEpochSeconds = comment.timeAdded?.timestamp.positiveLongOrNull(),
    )
}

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
    if (list.listId == null || title == null) {
        null
    } else {
        ReadingList(id = list.listId, title = title, sort = list.sort(), isOwn = list.custom == true)
    }
}.distinctBy { it.id }

private fun ReadingListDto.sort(): ListSort? {
    val name = ((options as? JsonObject)?.get("sort") as? JsonPrimitive)?.contentOrNull
    return ListSort.entries.firstOrNull { it.apiValue == name }
}

/**
 * Reads what an answer says about [seriesId] and the lists of the member who asked. Null for a series
 * on no list, and for everything when the request carried no session.
 */
fun JsonElement?.toListMark(seriesId: Long): ListMarkEntity? {
    val userList = this as? JsonObject ?: return null
    val listId = (userList["list_id"] as? JsonPrimitive)?.longOrNull ?: return null
    val status = userList["status"] as? JsonObject
    return ListMarkEntity(
        seriesId = seriesId,
        listId = listId,
        chapter = (status?.get("chapter") as? JsonPrimitive)?.intOrNull.nonNegativeOrNull(),
    )
}

fun ListEntry.toListMark(): ListMarkEntity = ListMarkEntity(seriesId = seriesId, listId = listId, chapter = chapter)

fun ListResultDto.toListEntry(): ListEntry? = record?.toListEntry()?.copy(
    rating = metadata?.userRating?.takeIf { it > 0.0 },
    latestChapter = metadata?.series?.latestChapter.positiveOrNull(),
)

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
