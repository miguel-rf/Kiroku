package com.kiroku.app

import android.content.Context
import com.kiroku.app.alerts.AndroidReleaseNotifier
import com.kiroku.app.alerts.ReleaseAlerts
import com.kiroku.app.alerts.WorkManagerReleaseCheckScheduler
import com.kiroku.app.core.common.SystemClock
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.network.AndroidNetworkMonitor
import com.kiroku.app.core.network.MangaUpdatesAccountApi
import com.kiroku.app.core.network.MangaUpdatesApi
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.network.RequestRunner
import com.kiroku.app.core.network.createMangaUpdatesRetrofit
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.core.session.KeystoreSessionStore
import com.kiroku.app.core.settings.PreferencesSettingsStore
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.AccountRepository
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.FollowRepository
import com.kiroku.app.data.repository.LocalFollowRepository
import com.kiroku.app.data.repository.OfflineFirstCatalogueRepository
import com.kiroku.app.data.repository.OnlineCatalogue
import com.kiroku.app.data.repository.ReadingListRepository
import com.kiroku.app.data.repository.ReadingProgress
import com.kiroku.app.data.repository.ReleaseChecker
import com.kiroku.app.data.repository.RemoteOnlineCatalogue
import com.kiroku.app.data.repository.RemoteReadingListRepository
import com.kiroku.app.data.repository.SessionAccountRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the screens need. */
interface AppContainer {
    val catalogueRepository: CatalogueRepository
    val followRepository: FollowRepository
    val onlineCatalogue: OnlineCatalogue
    val accountRepository: AccountRepository
    val readingLists: ReadingListRepository
    val readingProgress: ReadingProgress
    val networkMonitor: NetworkMonitor
    val settings: SettingsStore
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {
    private val applicationContext = context.applicationContext
    private val database: KirokuDatabase by lazy { KirokuDatabase.create(applicationContext) }
    private val json by lazy(::createNetworkJson)
    private val retrofit by lazy { createMangaUpdatesRetrofit(createOkHttpClient(), json) }

    // Shared, because the limits of MangaUpdates count all requests of the app.
    private val requestRunner by lazy { RequestRunner(json) }
    private val remoteDataSource: MangaUpdatesRemoteDataSource by lazy {
        MangaUpdatesRemoteDataSource(
            api = retrofit.create(MangaUpdatesApi::class.java),
            runner = requestRunner,
            authorization = { sessionAccount.authorization() },
        )
    }
    private val accountApi by lazy { retrofit.create(MangaUpdatesAccountApi::class.java) }
    private val sessionAccount: SessionAccountRepository by lazy {
        SessionAccountRepository(
            api = accountApi,
            runner = requestRunner,
            store = KeystoreSessionStore(applicationContext),
            onAccountChanged = {
                database.listMarkDao().clear()
                database.searchDao().makeQueriesADayOlder()
            },
        )
    }

    // Lives as long as the process, for work that must outlast a screen.
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val catalogueRepository: CatalogueRepository by lazy {
        OfflineFirstCatalogueRepository(
            database = database,
            remoteDataSource = remoteDataSource,
            clock = SystemClock,
            memberChanges = sessionAccount.state.distinctUntilChanged(),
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
        RemoteOnlineCatalogue(remoteDataSource, database.listMarkDao(), SystemClock)
    }

    override val accountRepository: AccountRepository
        get() = sessionAccount

    override val readingLists: ReadingListRepository by lazy {
        RemoteReadingListRepository(accountApi, sessionAccount, database.listMarkDao())
    }

    override val readingProgress: ReadingProgress by lazy {
        ReadingProgress(applicationScope, accountRepository, readingLists)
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
