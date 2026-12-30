package com.kiroku.app.core.model

/** A piece of a text that a member wrote. A spoiler stays covered until the reader asks for it. */
data class TextPart(
    val text: String,
    val isSpoiler: Boolean = false,
)

/** What a member thinks of a series. Scores go up to five. */
data class Review(
    val id: Long,
    // The first lines.
    val excerpt: List<TextPart>,
    val scores: ReviewScores,
    val writtenAtEpochSeconds: Long?,
)

data class ReviewScores(
    val overall: Double?,
    val plot: Double?,
    val drawing: Double?,
    val characters: Double?,
    val enjoyment: Double?,
)

/** What a member says about a series in a few lines. */
data class SeriesComment(
    val id: Long,
    val subject: String?,
    val text: List<TextPart>,
    // The score that whoever wrote it gave the series, up to ten.
    val rating: Double?,
    // How many more members found it useful than not. Negative when most did not.
    val usefulVotes: Int,
    val writtenAtEpochSeconds: Long?,
)

/** The orders MangaUpdates offers for comments. */
enum class CommentOrder(
    val apiValue: String,
) {
    MOST_USEFUL("useful"),
    NEWEST("time_added"),
}

/** How many members gave the series a [score] from 1 to 10. */
data class ScoreVotes(
    val score: Int,
    val votes: Int,
)
