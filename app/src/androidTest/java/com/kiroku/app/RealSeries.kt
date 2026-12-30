package com.kiroku.app

import android.content.Context
import android.util.Log
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.MangaUpdatesApi
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.ReleaseSearchRequestDto
import com.kiroku.app.core.network.SeriesSearchRequestDto
import com.kiroku.app.core.network.createMangaUpdatesRetrofit
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.data.mapper.toDomain
import com.kiroku.app.data.mapper.toNewRelease
import com.kiroku.app.data.mapper.toSearchSummaryEntity
import com.kiroku.app.data.mapper.toSeriesRelease
import com.kiroku.app.data.repository.CatalogueRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Real series with their newest chapters. They are asked for once, and one after the other. */
internal class RealSeries private constructor(
    private val details: Map<String, SeriesDetails>,
    private val releases: Map<Long, List<SeriesRelease>>,
    val popular: List<SeriesSummary>,
    val newReleases: List<NewRelease>,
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

        private val official =
            setOf("LINE Webtoon", "Viz", "MANGA Plus", "Tapas", "Tappytoon", "Lezhin", "Kodansha", "K MANGA", "Yen Press", "Manta", "INKR", "Manga UP!")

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
            // What really came out in the last days, but only of series that many members read.
            val hidden = (Genres.SENSITIVE + Genres.BLOCKED).toList()
            val popular =
                (1..8).flatMap { page ->
                    val request = SeriesSearchRequestDto(excludeGenre = hidden, orderby = "list_reading", page = page, perpage = 50)
                    val records = remote.searchSeries(request).results.orEmpty().mapNotNull { it.record }
                    delay(PAUSE_MILLIS)
                    records.map { it.toSearchSummaryEntity(0L, null).toDomain() }
                }.distinctBy { it.id }
            val popularIds = popular.map { it.id }.toSet()
            val newReleases =
                (1..2).flatMap { page ->
                    val records = remote.getReleaseDays(page).results.orEmpty().mapNotNull { it.toNewRelease() }
                    delay(PAUSE_MILLIS)
                    records
                }.filter { it.seriesId in popularIds && it.release.groups.any(official::contains) }.distinctBy { it.seriesId }
            newReleases.forEach { Log.i(TAG, "New: ${it.release.day} ${it.seriesTitle} ${it.release.chapter} ${it.release.groups}") }
            return RealSeries(details, releases, popular, newReleases)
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
