package com.kiroku.app

import android.content.Context
import android.util.Log
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.MangaUpdatesApi
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.ReleaseSearchRequestDto
import com.kiroku.app.core.network.createMangaUpdatesRetrofit
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.data.mapper.toSeriesRelease
import com.kiroku.app.data.repository.CatalogueRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Real series with their newest chapters. They are asked for once, and one after the other. */
internal class RealSeries private constructor(
    private val details: Map<String, SeriesDetails>,
    private val releases: Map<Long, List<SeriesRelease>>,
) {
    val series: List<SeriesSummary> = details.values.map { it.summary }

    fun named(title: String): SeriesSummary = details.getValue(title).summary

    fun details(seriesId: Long): SeriesDetails? = details.values.firstOrNull { it.summary.id == seriesId }

    fun releases(seriesId: Long): List<SeriesRelease> = releases[seriesId].orEmpty()

    companion object {
        private const val TAG = "ReadmePictures"
        private const val PAUSE_MILLIS = 700L

        // In the order of the Discover page. Zero stands for a series that has to be looked up by its title.
        private val ids =
            linkedMapOf(
                "Sousou no Frieren" to 66296374554L,
                "One Piece" to 55099564912L,
                "Tongari Boushi no Atelier" to 26643241978L,
                "SPY x FAMILY" to 67814124606L,
                "Yotsuba to!" to 23606352927L,
                "Dungeon Meshi" to 19088665446L,
                "Akane-banashi" to 65857628482L,
                "Vinland Saga" to 27728982867L,
                "Ao no Hako" to 0L,
                "Dandadan" to 0L,
                "Skip to Loafer" to 4563152379L,
                "Kagurabachi" to 0L,
            )

        private var loaded: RealSeries? = null

        fun of(context: Context): RealSeries = loaded ?: runBlocking { load(context) }.also { loaded = it }

        private suspend fun load(context: Context): RealSeries {
            val catalogue = (context.applicationContext as KirokuApplication).appContainer.catalogueRepository
            val details =
                ids.mapValues { (title, knownId) ->
                    val id = if (knownId > 0L) knownId else find(title, catalogue)
                    catalogue.refreshSeries(id)
                    delay(PAUSE_MILLIS)
                    checkNotNull(catalogue.observeSeries(id).first()).also {
                        Log.i(TAG, "$title: ${it.summary.id} ${it.summary.title}, chapter ${it.summary.latestChapter}, ${it.summary.genres}")
                    }
                }
            val json = createNetworkJson()
            val api = createMangaUpdatesRetrofit(createOkHttpClient(), json).create(MangaUpdatesApi::class.java)
            val remote = MangaUpdatesRemoteDataSource(api, json)
            val releases =
                details.entries.associate { (title, detail) ->
                    val id = detail.summary.id
                    val request = ReleaseSearchRequestDto(search = id.toString(), page = 1, perpage = 10)
                    val newest = remote.searchReleases(request).results.orEmpty().mapNotNull { it.toSeriesRelease(id) }
                    Log.i(TAG, "$title: ${newest.take(3)}")
                    delay(PAUSE_MILLIS)
                    id to newest
                }
            return RealSeries(details, releases)
        }

        private suspend fun find(
            title: String,
            catalogue: CatalogueRepository,
        ): Long {
            val spec = SearchSpec(query = title)
            catalogue.refreshTopResults(spec, force = true)
            delay(PAUSE_MILLIS)
            val found = catalogue.observeTopResults(spec, limit = 10).first()
            Log.i(TAG, "$title: found ${found.map { it.title }}")
            return found.first { it.title.equals(title, ignoreCase = true) }.id
        }
    }
}
