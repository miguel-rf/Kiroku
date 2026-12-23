package com.kiroku.app.core.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        SeriesSummaryEntity::class,
        SeriesDetailEntity::class,
        AlternativeTitleEntity::class,
        CategoryEntity::class,
        ContributorEntity::class,
        PublisherEntity::class,
        SeriesRelationEntity::class,
        SeriesRecommendationEntity::class,
        SearchQueryEntity::class,
        SearchResultEntity::class,
        SearchRemoteKeyEntity::class,
        RecentSearchEntity::class,
        FollowedSeriesEntity::class,
        FollowedReleaseEntity::class,
        ReleaseCheckEntity::class,
    ],
    version = 2,
    // Every change so far only adds tables and empty columns, which Room can
    // migrate from the exported schemas without written SQL.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class KirokuDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao

    abstract fun searchDao(): SearchDao

    abstract fun followDao(): FollowDao

    companion object {
        private const val FILE_NAME = "kiroku.db"

        fun create(
            context: Context,
            name: String = FILE_NAME,
        ): KirokuDatabase = Room
            .databaseBuilder(
                context = context.applicationContext,
                klass = KirokuDatabase::class.java,
                name = name,
            ).build()
    }
}
