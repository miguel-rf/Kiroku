package com.kiroku.app.core.model

/** What a member thinks of a series. Scores go up to five. */
data class Review(
    val id: Long,
    // The first lines as plain text.
    val excerpt: String,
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

/** How many members gave the series a [score] from 1 to 10. */
data class ScoreVotes(
    val score: Int,
    val votes: Int,
)
