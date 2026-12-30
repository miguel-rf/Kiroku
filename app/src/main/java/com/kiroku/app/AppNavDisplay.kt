package com.kiroku.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.paging.compose.collectAsLazyPagingItems
import com.kiroku.app.alerts.rememberNotificationRequest
import com.kiroku.app.feature.account.SignInScreen
import com.kiroku.app.feature.account.SignInViewModel
import com.kiroku.app.feature.browse.BrowseScreen
import com.kiroku.app.feature.browse.BrowseViewModel
import com.kiroku.app.feature.comments.CommentsScreen
import com.kiroku.app.feature.comments.CommentsViewModel
import com.kiroku.app.feature.credits.AuthorScreen
import com.kiroku.app.feature.credits.AuthorViewModel
import com.kiroku.app.feature.credits.PublisherActions
import com.kiroku.app.feature.credits.PublisherScreen
import com.kiroku.app.feature.credits.PublisherViewModel
import com.kiroku.app.feature.discover.titleRes
import com.kiroku.app.feature.history.ReleaseHistoryScreen
import com.kiroku.app.feature.history.ReleaseHistoryViewModel
import com.kiroku.app.feature.licences.LicencesScreen
import com.kiroku.app.feature.lists.ImportActions
import com.kiroku.app.feature.lists.ImportScreen
import com.kiroku.app.feature.lists.ImportViewModel
import com.kiroku.app.feature.releases.NewReleasesScreen
import com.kiroku.app.feature.releases.NewReleasesViewModel
import com.kiroku.app.feature.reviews.ReviewsScreen
import com.kiroku.app.feature.reviews.ReviewsViewModel
import com.kiroku.app.feature.search.SeriesFilterActions
import com.kiroku.app.feature.series.MyListActions
import com.kiroku.app.feature.series.MyListViewModel
import com.kiroku.app.feature.series.SeriesActions
import com.kiroku.app.feature.series.SeriesExtrasViewModel
import com.kiroku.app.feature.series.SeriesScreen
import com.kiroku.app.feature.series.SeriesSelectionPrompt
import com.kiroku.app.feature.series.SeriesViewModel
import com.kiroku.app.feature.settings.SettingsScreen
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Shows the top of the back stack. With one pane this includes the main
 * screens. With two panes those are next to it, and it starts with a prompt.
 */
@Composable
internal fun AppNavDisplay(
    backStack: NavBackStack<NavKey>,
    container: AppContainer,
    isListDetail: Boolean,
    tabScreens: Map<TopLevelRoute, TabScreen>,
    onBack: () -> Unit,
) {
    // Next to a list, Back is only useful when it leads to another screen in
    // this pane. Discover is no list: it takes the whole window back.
    fun showsBack(route: NavKey): Boolean = !isListDetail || backStack.hasScreenBelow(route) || backStack.currentTab() == DiscoverRoute

    fun backAction(route: NavKey): (() -> Unit)? = if (showsBack(route)) {
        { backStack.closeIfOnTop(route) }
    } else {
        null
    }

    val tabEntry: @Composable (TopLevelRoute) -> Unit = { tab ->
        if (isListDetail) {
            SeriesSelectionPrompt(modifier = Modifier.fillMaxSize())
        } else {
            tabScreens.getValue(tab).content()
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = onBack,
        entryDecorators =
        listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        transitionSpec = ScreenTransitions.forward,
        popTransitionSpec = ScreenTransitions.backward,
        predictivePopTransitionSpec = { ScreenTransitions.backward(this) },
        entryProvider =
        entryProvider {
            entry<DiscoverRoute>(metadata = ScreenTransitions.betweenTabs) { route -> tabEntry(route) }
            entry<SearchRoute>(metadata = ScreenTransitions.betweenTabs) { route -> tabEntry(route) }
            entry<FollowingRoute>(metadata = ScreenTransitions.betweenTabs) { route -> tabEntry(route) }
            entry<ListsRoute>(metadata = ScreenTransitions.betweenTabs) { route -> tabEntry(route) }
            entry<SeriesRoute> { route ->
                SeriesEntry(
                    route = route,
                    container = container,
                    showBackButton = showsBack(route),
                    onBack = { backStack.closeIfOnTop(route) },
                    onOpen = { next -> backStack.openOnTop(next) },
                )
            }
            entry<BrowseRoute> { route ->
                BrowseEntry(
                    route = route,
                    container = container,
                    onBack = backAction(route),
                    onOpen = { next -> backStack.openOnTop(next) },
                )
            }
            entry<NewReleasesRoute> { route ->
                NewReleasesEntry(
                    container = container,
                    onBack = backAction(route),
                    onOpen = { next -> backStack.openOnTop(next) },
                )
            }
            entry<AuthorRoute> { route ->
                AuthorEntry(
                    route = route,
                    container = container,
                    onBack = backAction(route),
                    onOpen = { next -> backStack.openOnTop(next) },
                )
            }
            entry<PublisherRoute> { route ->
                PublisherEntry(
                    route = route,
                    container = container,
                    onBack = backAction(route),
                    onOpen = { next -> backStack.openOnTop(next) },
                )
            }
            entry<ReleaseHistoryRoute> { route ->
                val factory =
                    remember(route, container) {
                        viewModelFactory {
                            initializer { ReleaseHistoryViewModel(route.seriesId, container.onlineCatalogue) }
                        }
                    }
                val historyViewModel: ReleaseHistoryViewModel = viewModel(factory = factory)
                ReleaseHistoryScreen(
                    releases = historyViewModel.releases.collectAsLazyPagingItems(),
                    webUrl = route.webUrl,
                    isOffline = rememberIsOffline(container),
                    onBack = backAction(route),
                )
            }
            entry<ReviewsRoute> { route ->
                val factory =
                    remember(route, container) {
                        viewModelFactory { initializer { ReviewsViewModel(route.seriesId, container.onlineCatalogue) } }
                    }
                val reviewsViewModel: ReviewsViewModel = viewModel(factory = factory)
                val texts by reviewsViewModel.texts.collectAsStateWithLifecycle()
                ReviewsScreen(
                    reviews = reviewsViewModel.reviews.collectAsLazyPagingItems(),
                    texts = texts,
                    webUrl = route.webUrl,
                    isOffline = rememberIsOffline(container),
                    onReadAll = reviewsViewModel::loadText,
                    onBack = backAction(route),
                )
            }
            entry<CommentsRoute> { route ->
                val factory =
                    remember(route, container) {
                        viewModelFactory { initializer { CommentsViewModel(route.seriesId, container.onlineCatalogue) } }
                    }
                val commentsViewModel: CommentsViewModel = viewModel(factory = factory)
                val stream by commentsViewModel.shown.collectAsStateWithLifecycle()
                CommentsScreen(
                    comments = stream.pages.collectAsLazyPagingItems(),
                    order = stream.order,
                    webUrl = route.webUrl,
                    isOffline = rememberIsOffline(container),
                    onOrderSelected = commentsViewModel::selectOrder,
                    onBack = backAction(route),
                )
            }
            entry<SignInRoute> { route ->
                SignInEntry(
                    container = container,
                    onBack = { backStack.closeIfOnTop(route) },
                )
            }
            entry<ImportRoute> { route ->
                val factory =
                    remember(container) {
                        viewModelFactory { initializer { ImportViewModel(container.readingLists) } }
                    }
                val importViewModel: ImportViewModel = viewModel(factory = factory)
                val state by importViewModel.uiState.collectAsStateWithLifecycle()
                ImportScreen(
                    state = state,
                    actions =
                    ImportActions(
                        onListSelected = importViewModel::selectList,
                        onImport = importViewModel::importTitles,
                        onRetryLists = importViewModel::loadLists,
                    ),
                    onBack = { backStack.closeIfOnTop(route) },
                )
            }
            entry<SettingsRoute> { route ->
                val scope = rememberCoroutineScope()
                val settings by container.settings.current.collectAsStateWithLifecycle()
                val account by container.accountRepository.state.collectAsStateWithLifecycle(initialValue = null)
                SettingsScreen(
                    settings = settings,
                    account = account,
                    onSignIn = { backStack.openOnTop(SignInRoute) },
                    onSignOut = { scope.launch { container.accountRepository.signOut() } },
                    onShowAdultTitlesChanged = container.settings::setShowAdultTitles,
                    onChapterAlertsChanged = container.settings::setChapterAlerts,
                    onWallpaperColorsChanged = container.settings::setWallpaperColors,
                    onOpenLicences = { backStack.openOnTop(LicencesRoute) },
                    onBack = { backStack.closeIfOnTop(route) },
                )
            }
            entry<LicencesRoute> { route -> LicencesScreen(onBack = { backStack.closeIfOnTop(route) }) }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun SignInEntry(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val factory =
        remember(container) { viewModelFactory { initializer { SignInViewModel(container.accountRepository) } } }
    val signInViewModel: SignInViewModel = viewModel(factory = factory)
    val state by signInViewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    // Whatever asked for signing in is still below this screen.
    LaunchedEffect(state.isSignedIn) {
        if (state.isSignedIn) currentOnBack()
    }
    SignInScreen(
        state = state,
        onSignIn = signInViewModel::signIn,
        onBack = onBack,
    )
}

@Composable
private fun rememberIsOffline(container: AppContainer): Boolean {
    val isOnline by remember(container) {
        container.networkMonitor.isOnline.catch { emit(true) }
    }.collectAsStateWithLifecycle(initialValue = true)
    return !isOnline
}

@Composable
private fun SeriesEntry(
    route: SeriesRoute,
    container: AppContainer,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpen: (NavKey) -> Unit,
) {
    val factory =
        remember(route.seriesId, container) {
            SeriesViewModel.Factory(
                seriesId = route.seriesId,
                repository = container.catalogueRepository,
                followRepository = container.followRepository,
                networkMonitor = container.networkMonitor,
                settings = container.settings,
            )
        }
    val requestNotifications = rememberNotificationRequest()
    val seriesViewModel: SeriesViewModel = viewModel(factory = factory)
    val state by seriesViewModel.uiState.collectAsStateWithLifecycle()
    val extrasViewModel: SeriesExtrasViewModel =
        viewModel(factory = remember(route, container) { seriesExtrasFactory(route, container) })
    val extras by extrasViewModel.sections.collectAsStateWithLifecycle()
    val myListViewModel: MyListViewModel =
        viewModel(factory = remember(route, container) { myListFactory(route, container) })
    val myList by myListViewModel.uiState.collectAsStateWithLifecycle()
    // Remembered, so a part of the page that has finished loading does not make
    // all the others compose again.
    val actions =
        remember(route, container, seriesViewModel, extrasViewModel, myListViewModel, requestNotifications, onBack, onOpen) {
            // Asked for on the tap, because the address only comes with the details.
            fun webUrl(): String? = seriesViewModel.uiState.value.content?.webUrl

            SeriesActions(
                onBack = onBack,
                onRefresh = seriesViewModel::refresh,
                onOpenSettings = { onOpen(SettingsRoute) },
                onGenreSelected = { genre -> onOpen(BrowseRoute(genre = genre)) },
                onTagSelected = { tag -> onOpen(BrowseRoute(tag = tag)) },
                onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
                onAuthorSelected = { person ->
                    person.id?.let { id -> onOpen(AuthorRoute(id, person.name, person.webUrl)) }
                },
                onPublisherSelected = { publisher ->
                    publisher.id?.let { id -> onOpen(PublisherRoute(id, publisher.name, publisher.webUrl)) }
                },
                onMagazineSelected = { magazine -> onOpen(BrowseRoute(magazine = magazine)) },
                onFollowChanged = { isFollowed ->
                    seriesViewModel.setFollowed(isFollowed)
                    if (isFollowed && container.settings.current.value.chapterAlerts) requestNotifications()
                },
                onOfficialSourcesNeeded = extrasViewModel::loadOfficialSources,
                onScoreVotesNeeded = extrasViewModel::loadScoreVotes,
                onHistoryOpened = { onOpen(ReleaseHistoryRoute(route.seriesId, webUrl())) },
                onReviewsOpened = { onOpen(ReviewsRoute(route.seriesId, webUrl())) },
                onCommentsOpened = { onOpen(CommentsRoute(route.seriesId, webUrl())) },
                onReconnected = {
                    extrasViewModel.retryFailed()
                    myListViewModel.retryFailed()
                },
                myList =
                MyListActions(
                    onLoad = myListViewModel::load,
                    onListSelected = myListViewModel::moveTo,
                    onRemove = myListViewModel::removeFromList,
                    onChapterChanged = myListViewModel::setChapter,
                    onRatingChanged = myListViewModel::setRating,
                    onDismissError = myListViewModel::dismissError,
                ),
            )
        }
    SeriesScreen(
        state = state,
        actions = actions,
        showBackButton = showBackButton,
        extras = extras,
        myList = myList,
    )
}

@Composable
private fun NewReleasesEntry(
    container: AppContainer,
    onBack: (() -> Unit)?,
    onOpen: (NavKey) -> Unit,
) {
    val factory =
        remember(container) {
            viewModelFactory {
                initializer {
                    NewReleasesViewModel(
                        onlineCatalogue = container.onlineCatalogue,
                        catalogueRepository = container.catalogueRepository,
                        followRepository = container.followRepository,
                        listRepository = container.readingLists,
                        networkMonitor = container.networkMonitor,
                        settings = container.settings,
                    )
                }
            }
        }
    val releasesViewModel: NewReleasesViewModel = viewModel(factory = factory)
    val state by releasesViewModel.uiState.collectAsStateWithLifecycle()
    NewReleasesScreen(
        releases = releasesViewModel.releases.collectAsLazyPagingItems(),
        state = state,
        onCoverMissing = releasesViewModel::loadSummary,
        onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
        onBack = onBack,
    )
}

@Composable
private fun AuthorEntry(
    route: AuthorRoute,
    container: AppContainer,
    onBack: (() -> Unit)?,
    onOpen: (NavKey) -> Unit,
) {
    val factory =
        remember(route, container) {
            viewModelFactory {
                initializer {
                    AuthorViewModel(
                        authorId = route.authorId,
                        catalogue = container.onlineCatalogue,
                        networkMonitor = container.networkMonitor,
                        settings = container.settings,
                    )
                }
            }
        }
    val authorViewModel: AuthorViewModel = viewModel(factory = factory)
    val state by authorViewModel.uiState.collectAsStateWithLifecycle()
    AuthorScreen(
        name = route.name,
        webUrl = route.webUrl,
        state = state,
        onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
        onRetry = authorViewModel::retry,
        onBack = onBack,
    )
}

@Composable
private fun PublisherEntry(
    route: PublisherRoute,
    container: AppContainer,
    onBack: (() -> Unit)?,
    onOpen: (NavKey) -> Unit,
) {
    val factory =
        remember(route, container) {
            viewModelFactory {
                initializer {
                    PublisherViewModel(
                        publisherId = route.publisherId,
                        onlineCatalogue = container.onlineCatalogue,
                        networkMonitor = container.networkMonitor,
                        settings = container.settings,
                    )
                }
            }
        }
    val publisherViewModel: PublisherViewModel = viewModel(factory = factory)
    val state by publisherViewModel.uiState.collectAsStateWithLifecycle()
    PublisherScreen(
        name = route.name,
        webUrl = route.webUrl,
        state = state,
        actions =
        PublisherActions(
            onLoadCatalogue = publisherViewModel::loadCatalogue,
            onRetry = publisherViewModel::retry,
            onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
            onMagazineSelected = { magazine -> onOpen(BrowseRoute(magazine = magazine)) },
        ),
        onBack = onBack,
    )
}

@Composable
private fun BrowseEntry(
    route: BrowseRoute,
    container: AppContainer,
    onBack: (() -> Unit)?,
    onOpen: (NavKey) -> Unit,
) {
    val browseViewModel: BrowseViewModel =
        viewModel(factory = remember(route, container) { browseFactory(route, container) })
    val state by browseViewModel.uiState.collectAsStateWithLifecycle()
    val resultStream by browseViewModel.results.collectAsStateWithLifecycle()
    val marks by container.readingLists.marks.collectAsStateWithLifecycle(initialValue = emptyMap())
    BrowseScreen(
        title = route.title(),
        state = state,
        results = resultStream.pages.collectAsLazyPagingItems(),
        marks = marks,
        filterActions =
        SeriesFilterActions(
            onTypeToggled = browseViewModel::toggleType,
            onFilterToggled = browseViewModel::toggleFilter,
            onSortSelected = browseViewModel::selectSort,
            onGenreToggled = browseViewModel::toggleGenre,
            onYearSelected = browseViewModel::selectYear,
        ),
        onClearFilters = browseViewModel::clearFilters,
        onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
        onBack = onBack,
        // Keyed by the search, so a new one starts at the top.
        listState = key(resultStream.spec.cacheKey) { rememberLazyListState() },
    )
}

@Composable
private fun BrowseRoute.title(): String = when {
    chart != null -> stringResource(chart.titleRes)
    genre != null -> genre
    tag != null -> tag
    year != null -> year.toString()
    magazine != null -> magazine
    else -> stringResource(R.string.discover_title)
}

private fun myListFactory(
    route: SeriesRoute,
    container: AppContainer,
) = viewModelFactory {
    initializer {
        MyListViewModel(
            seriesId = route.seriesId,
            accountRepository = container.accountRepository,
            listRepository = container.readingLists,
            progress = container.readingProgress,
        )
    }
}

private fun seriesExtrasFactory(
    route: SeriesRoute,
    container: AppContainer,
) = viewModelFactory {
    initializer { SeriesExtrasViewModel(seriesId = route.seriesId, catalogue = container.onlineCatalogue) }
}

private fun browseFactory(
    route: BrowseRoute,
    container: AppContainer,
) = viewModelFactory {
    initializer {
        BrowseViewModel(
            start = route.toSearchSpec(),
            repository = container.catalogueRepository,
            networkMonitor = container.networkMonitor,
            settings = container.settings,
        )
    }
}
