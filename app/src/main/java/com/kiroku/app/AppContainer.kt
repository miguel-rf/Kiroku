package com.kiroku.app

import android.content.Context
import com.kiroku.app.alerts.AndroidReleaseNotifier
import com.kiroku.app.alerts.ReleaseAlerts
import com.kiroku.app.alerts.WorkManagerReleaseCheckScheduler
import com.kiroku.app.core.common.SystemClock
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.network.AndroidNetworkMonitor
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.network.createMangaUpdatesApi
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.core.settings.PreferencesSettingsStore
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.FollowRepository
import com.kiroku.app.data.repository.LocalFollowRepository
import com.kiroku.app.data.repository.OfflineFirstCatalogueRepository
import com.kiroku.app.data.repository.OnlineCatalogue
import com.kiroku.app.data.repository.ReleaseChecker
import com.kiroku.app.data.repository.RemoteOnlineCatalogue

/** What the screens need. */
interface AppContainer {
    val catalogueRepository: CatalogueRepository
    val followRepository: FollowRepository
    val onlineCatalogue: OnlineCatalogue
    val networkMonitor: NetworkMonitor
    val settings: SettingsStore
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {
    private val applicationContext = context.applicationContext
    private val database: KirokuDatabase by lazy { KirokuDatabase.create(applicationContext) }
    private val json by lazy(::createNetworkJson)
    private val okHttpClient by lazy { createOkHttpClient() }
    private val remoteDataSource: MangaUpdatesRemoteDataSource by lazy {
        MangaUpdatesRemoteDataSource(
            api = createMangaUpdatesApi(okHttpClient, json),
            json = json,
        )
    }

    override val catalogueRepository: CatalogueRepository by lazy {
        OfflineFirstCatalogueRepository(
            database = database,
            remoteDataSource = remoteDataSource,
            clock = SystemClock,
        )
    }

    override val followRepository: FollowRepository by lazy {
        LocalFollowRepository(
            database = database,
            releaseChecker = ReleaseChecker(database, remoteDataSource, SystemClock),
            clock = SystemClock,
        )
    }

    override val onlineCatalogue: OnlineCatalogue by lazy {
        RemoteOnlineCatalogue(remoteDataSource, SystemClock)
    }

    val releaseAlerts: ReleaseAlerts by lazy {
        ReleaseAlerts(
            followRepository = followRepository,
            settings = settings,
            scheduler = WorkManagerReleaseCheckScheduler(applicationContext),
            notifier = AndroidReleaseNotifier(applicationContext),
        )
    }

    override val networkMonitor: NetworkMonitor by lazy {
        AndroidNetworkMonitor(applicationContext)
    }

    override val settings: SettingsStore by lazy {
        PreferencesSettingsStore(applicationContext)
    }
}
