package com.kiroku.app.core.database

import androidx.room.Embedded
import androidx.room.Relation

data class SeriesDetailRecord(
    @Embedded
    val summary: SeriesSummaryEntity,
    @Relation(
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val detail: SeriesDetailEntity?,
    @Relation(
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val alternativeTitles: List<AlternativeTitleEntity>,
    @Relation(
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val categories: List<CategoryEntity>,
    @Relation(
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val contributors: List<ContributorEntity>,
    @Relation(
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val publishers: List<PublisherEntity>,
    @Relation(
        entity = SeriesRelationEntity::class,
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val relations: List<SeriesRelationRecord> = emptyList(),
    @Relation(
        entity = SeriesRecommendationEntity::class,
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val recommendations: List<SeriesRecommendationRecord> = emptyList(),
)

/** A related series with what is known about it, if it was loaded before. */
data class SeriesRelationRecord(
    @Embedded
    val relation: SeriesRelationEntity,
    @Relation(
        parentColumn = "relatedSeriesId",
        entityColumn = "seriesId",
    )
    val summary: SeriesSummaryEntity? = null,
)

/** A recommended series with what is known about it, if it was loaded before. */
data class SeriesRecommendationRecord(
    @Embedded
    val recommendation: SeriesRecommendationEntity,
    @Relation(
        parentColumn = "recommendedSeriesId",
        entityColumn = "seriesId",
    )
    val summary: SeriesSummaryEntity? = null,
)
