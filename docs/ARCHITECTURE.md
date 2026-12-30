# Architecture

## Goals and boundaries

Kiroku is an offline-first Android catalogue, list tracking, and release
management app. It never fetches, downloads, or renders manga chapter content.
The only remote data source is the documented MangaUpdates API.

Library-level architecture decisions were re-verified through Context7 before
implementation continued. Resolved library IDs, queried behavior, stable
release checks, and deliberate experimental-API exceptions are maintained in
DEPENDENCIES.md. MangaUpdates request and response facts remain sourced only
from the official contract described in API_NOTES.md.

The first production version uses one Gradle application module. Package
boundaries provide clarity without paying the coordination and build cost of
premature modules:

    app/src/main/java/com/kiroku/app/
      alerts/            background check and notification for new chapters
      core/common/
      core/database/
      core/designsystem/
      core/model/
      core/network/
      core/session/      encrypted session token
      core/settings/
      data/mapper/
      data/repository/
      feature/account/   signing in
      feature/browse/    a list opened from a ranking, genre, tag, year, or magazine
      feature/comments/  what members say about a series in a few lines
      feature/credits/   authors and publishers
      feature/discover/
      feature/following/
      feature/history/   release history of a series
      feature/licences/
      feature/lists/     reading lists and import
      feature/releases/  everything that came out lately
      feature/reviews/
      feature/search/
      feature/series/
      feature/settings/

DTOs stay in core/network, Room types stay in core/database, domain models stay
in core/model, and screen-specific presentation stays in each feature. No DTO
or entity crosses into Compose.

## Implementation checkpoint

Everything described here is implemented, except where a section says that it is
planned. PROJECT_STATE.md is the authoritative handoff and command record.

## Data and state flow

    Compose UI
        | explicit action
        v
    Screen ViewModel -- StateFlow<UiState> --> Compose UI
        |
        v
    Repository
        |                      ^
        v                      |
    MangaUpdates API -----> Room transactions
                               |
                               +---- Flow / PagingSource ----> Repository

Room is the source of truth for the catalogue and for followed series. A
successful network response is validated, mapped, and committed before the UI
observes it. A failed refresh leaves cached data intact and exposes a
refresh/offline message separately from the content.

Some parts are only useful online and are never saved: official publishers, votes
per score, new releases, release history, reviews, comments, author and publisher
pages, and reading lists. `OnlineCatalogue` and `ReadingListRepository` provide them.
What is not read page by page is remembered for an hour in memory (`RecentResults`).
Sections of a page that need a request of their own ask for it when they come into
view and report `SectionState` (loading, loaded, or failed), so one missing section
never hides the page.

MangaUpdates sends reading lists and new releases without covers and genres.
`SummaryLookup` finds both: first what the device knows already, without a request, and
the rest for the rows on the screen, three at a time and the latest rows first. At most
twenty wait for their turn, so rows that only flew past cost nothing.

Reviews and comments can hold spoilers. The mapper takes such a text apart into parts
(`TextPart`), and `withCoveredSpoilers` puts a link in place of each covered one.

## Dependency injection

Application-lifetime objects are built in a manual AppContainer owned by the
Application class. The interface lists what screens need. `DefaultAppContainer`
adds what only the activity and the worker use. Constructor injection remains
explicit, and tests replace the container.

There is one worker, which reads its dependencies from the container. Hilt is
still deferred: reconsider it when several workers need different dependencies or
when test replacement becomes demonstrably repetitive.

## Requests

All requests go through one `RequestRunner`. It waits for its turn at the shared
`RequestPacer`, which keeps searches 500 ms apart and stops everything for as long
as the server asks after a 429 or 503, and it turns every failure into an
`AppFailure`. Being shared matters, because MangaUpdates counts requests per app.

## Search cache and paging

The API exposes page/perpage and reports total_hits; a confirmed query returned
10,000 hits. Search therefore qualifies as a genuinely large result set.

A `SearchSpec` describes every list of series. It needs a title, or something to
browse by: a ranking, genre, tag, year, or magazine. The rows on the Discover page
and the full lists behind them share the same saved pages (`SearchPageLoader`), so
opening a ranking starts with the results that were already on screen. A Discover
row is loaded when it comes into view and reused for six hours.

Room tables separate:

- series summary records keyed by Long series ID;
- normalized search specifications keyed by a deterministic cache key;
- ordered query-to-series result rows;
- next-page/end-state remote keys;
- recent user-entered searches.

A Paging 3 RemoteMediator loads page 1 on refresh and later pages on append. The
network response and its remote key are written in one Room transaction.
Changing the query, filters, or sort order creates a new Pager through
transformLatest, which cancels the replaced one together with its request. Each
search is exposed as its own SearchResultStream, so a new search never starts on
the rows or the outcome of the previous one. POST response data is never treated
as cacheable by OkHttp; Room owns search caching.

Typing and filter changes settle for 500 ms before they become a search
(`SearchSession`, shared by the search and browse screens). The typed text itself is Compose state in the ViewModel, not part of the combined
StateFlow, because a text field must get its value back synchronously. The
search is also written to SavedStateHandle so it survives process death.

Cache initialization may reuse a complete query result set younger than six
hours, or an incomplete one younger than one hour whose remaining pages still
come from the API. Age is measured from the refresh, not from the last page.
Explicit refresh always asks the API. Query mappings that have not been
refreshed for 30 days are deleted inside the transaction of the next successful
search refresh; their result rows and remote keys follow by foreign-key
cascade. The query being refreshed is always excluded, and shared series
summaries are never deleted there because details or library data may still
reference them.

## Series details

Series summaries and detail-only data are stored separately so a later search
summary cannot erase richer cached fields. Child tables keep alternative
titles, categories, contributors, publishers, related series, and recommended
series ordered and queryable. Refresh replaces detail children transactionally.

The API does not name the genres of related and recommended series. They are
joined with the summaries on the device: a title that is known to be hidden is
left out, and an unknown one is checked when it is opened.

The detail ViewModel observes Room immediately and starts a foreground refresh
unless full details were stored within the last hour. With cache present,
refresh errors produce a non-blocking offline/error banner. Without cache, the
same failure becomes a full recoverable error state. A visible screen whose load
failed tries once more when the device comes back online.

API descriptions contain Markdown, and older entries embed simple HTML. The
domain retains the source text; a screen mapper produces safe plain
presentation text outside Composables. The app does not interpret arbitrary
HTML: line breaks become newlines, a fixed allow-list of inline tags is
dropped, character entities are decoded once, and everything else is shown
verbatim.

## Design system

The screens follow Material 3 Expressive with Material 3 1.5. `core/designsystem`
holds what they share, so a screen decides what to say and not how it looks:

- `KirokuTheme` picks the colours: from the wallpaper on Android 12 and newer, or
  Kiroku's own scheme (`KirokuColors`) on older versions and when the setting is
  off. It also carries whether animations are turned off (`LocalIsMotionReduced`).
- Two surface colours do most of the work. `ColorScheme.page` lies behind
  everything, and rows, cards, and fields are `ColorScheme.raised`. No screen names
  a colour value, and text always uses the partner of the colour it stands on.
- `PageScaffold` with `TabTopBar` or `ScreenTopBar` frames a page. Titles are large
  and shrink while scrolling, except in low windows. Lists run on behind the system
  bar at the bottom and use `pagePadding` to end above it.
- `RowGroup` and the rows in `ListRows` build every list: rows of one group stand
  close together and are rounded as one block. `SeriesRow` is the one row with a
  cover.
- `CoverCarousel` is for the first ranking on Discover only, and `CoverBackdrop` for
  the top of a series page. Two such places are enough. More would compete with the
  content.
- Whole screens move calmly (`ScreenTransitions`), small things spring. Whatever
  moves only for show is left out when animations are turned off.
- Icons are vector drawables from Material Symbols (`ic_*`). The old icon library is
  no longer maintained.

`ScreenPicturesTest` opens every screen on a phone and a tablet and keeps a picture
of each. TESTING.md says where to find them.

## Navigation and adaptive layout

Four main screens (Discover, Search, Following, My lists) are reached from a
navigation bar, or from a rail at the side in wide windows and on phones in
landscape. Discover stays at the bottom of the back stack, so Back returns there
before it leaves the app. `Routes.kt` holds all navigation keys and the functions
that change the back stack; they work on plain lists and are tested without a
device.

Navigation 3 owns the back stack with serializable navigation keys. Material 3
Adaptive window information selects the presentation:

- compact: a main screen and what it opens are separate destinations;
- medium/expanded: the main screen stays in the list pane, and everything it
  opens appears next to it. Discover is no list, so it has the whole window until
  something is opened from it;
- a direct detail destination still works at every width.

Selection is derived from the saveable Navigation 3 back stack, so the same
route survives recomposition and presentation-width changes. The result list's
scroll state is remembered above the pane switch for the same reason. Lazy
content uses Long series IDs as stable keys.

A popped entry stays composed and clickable until its exit animation ends.
On-screen Back actions therefore close a specific route and only while it is on
top; they never fall through to leaving the app. The class names of navigation
keys are part of the saved state and must keep their names in release builds.

The Context7 audit confirmed the stable `NavKey` plus `rememberNavBackStack`
and `NavDisplay` pattern. It also showed that the high-level navigable adaptive
list-detail scaffold remains annotated as experimental in relevant API
surfaces. Kiroku therefore uses stable Navigation 3 and Material 3 Adaptive
releases with an explicit two-pane composition, avoiding the alpha adaptive
Navigation 3 integration and experimental adaptive scaffold APIs.

Destination-scoped ViewModels require the stable
androidx.lifecycle:lifecycle-viewmodel-navigation3 integration. The navigation
host installs rememberSaveableStateHolderNavEntryDecorator and
rememberViewModelStoreNavEntryDecorator so saveable state and ViewModel stores
follow each entry lifecycle. Both decorators and the integration dependency are
present in the verified application host.

Adaptive width selection uses the stable currentWindowAdaptiveInfoV2 and the
breakpoints of WindowSizeClass. It does not opt into experimental window-size or
pane-scaffold APIs.

## Error model

Infrastructure maps failures into a centralized sealed model:

- Offline
- Timeout
- Authentication
- Permission
- RateLimited, with retry metadata when the server supplies it, including the
  five-second delay between list changes
- Validation, with safe field messages when parseable
- NotFound
- Server
- Serialization
- Unknown

Network exceptions keep their cause for development diagnostics. UI models map
failure kinds to localized resources and never display exception strings.
Logging never includes request/response bodies, credentials, tokens, cookies,
authorization headers, or account data.

`UnknownHostException`, `ConnectException`, and other non-timeout I/O failures
map to Offline; socket/interrupted timeouts map to Timeout; serialization causes
are preserved as Serialization. HTTP failures retain only safe diagnostic
reason and retry metadata. Deterministic tests cover malformed success JSON,
timeout, refused connection, and rate limiting.

## Following and alerts

Following a series needs no account and is stored in Room. The row keeps its own
title, cover, and genres, because it is the user's data and must not depend on
the catalogue cache. It is updated whenever the series is loaded.

`ReleaseChecker` finds new chapters in the public list of all recent releases. That
takes one or two requests however many series are followed. It reads back to the
newest day of the previous check, at most ten days. A release counts as new when
it was added after the user followed the series and is not stored yet. A check
runs every six hours through WorkManager while something is followed and alerts
are on, and when the app is opened after more than an hour.

`ReleaseAlerts` keeps the planned work and the notification in step with what is
followed while the activity is visible. That also plans the work again after the
database was restored on a new device. There is one notification, which always
covers everything the user has not looked at yet.

## Account and reading lists

`SessionAccountRepository` holds the session and sends every request that needs
it. `RemoteReadingListRepository` reads and changes the lists. Both work online
only; the offline outbox below is still planned.

- Chapter numbers are sent as absolute values. A repeated request can therefore
  never count twice.
- `ReadingProgress` shows a tapped chapter at once and sends it a second later, so
  five taps send one request. It belongs to the process and not to a screen,
  because leaving the screen must not lose the last tap. The lists and the page of
  a series both read their number from it. Whatever either of them loads from the
  server is passed on to it, so both show the newest one. Signing out clears it.
- Moving a series to another list carries its chapter along and cancels a chapter
  change that was not sent yet. That change would name the old list and move the
  series back.
- Changes wait their turn in one queue, five seconds apart, as the API requires.
- The names of the lists are kept in memory. After a list was made, renamed, sorted, or
  deleted they count as outdated and are read again when somebody needs them.
- Each list, order, and search has its own stream of rows (`ListEntryStream`), so none
  of them starts with the rows of another.

### Which series are on a list

Searches, rankings, and new releases show whether a series is on one of the member's
lists. Kiroku does not read all lists for that. While somebody is signed in, it sends the
session with searches and new releases, and the answers then say so for every series in
them. These marks (`list_marks`: series, list, and chapter) are saved together with the
answer. Loading a list, opening a series, and every change made in the app keep them up to
date as well. So a mark is as new as the last answer that held the series, and a series
that has never been in one shows none.

Marks belong to one member. Signing in, signing out, and a session that ends delete them
before anybody hears of the change. Saved searches then count as a day old: they still show
when the device is offline, but are loaded again as soon as it is not.

## Planned: local-first mutation and conflict policy

List mutations will execute in one Room transaction:

1. update the local library row;
2. append an outbox record with a UUID, monotonic creation sequence, operation
   type, target IDs, payload, attempt count, and state;
3. return so the UI reflects the change immediately.

The synchronizer sends operations deterministically by creation sequence and
coalesces safe superseded progress changes before transmission. It deletes only
server-confirmed operations. Temporary failures retain the operation and use
exponential backoff; authentication and validation failures become visible
permanent failures until the user resolves or retries them.

Server state is authoritative after confirmation. During reconciliation,
confirmed server values replace local confirmed fields, while fields affected
by unsent outbox operations are overlaid locally. This prevents refresh from
discarding offline work. Because the API does not document idempotency keys,
operations will use stable local IDs for bookkeeping and idempotent
read-before/write or final-state updates where the documented API permits; no
unsupported header will be invented.

## Threading and performance

- Retrofit suspend calls and Room suspend/Flow APIs keep I/O off the main
  thread.
- Immutable state is built in ViewModels and mappers.
- Search lists use stable keys and appropriately sized Coil requests.
- Rounded covers use Compose clipping, not bitmap transformations.
- Expensive text/category transformation is outside composition. The whole list of a
  publisher, up to 13,000 titles, is mapped on `Dispatchers.Default`.
- Callbacks reach a screen in one remembered object (`SeriesActions` and others). A
  new object each time would compose everything on screen again.
- What changes with every frame, such as the scroll position behind the series
  backdrop, is read while drawing and not while composing.
- Optimization beyond these defaults requires profile evidence.

Room schema output is configured through the stable Room Gradle plugin, which
the official Room documentation recommends for reproducible and cacheable
schema generation. KSP2 is used because Context7 and KSP's primary
documentation both mark KSP1 unsupported for Kotlin 2.3+.

The database is version 3 with sixteen tables.

- Version 2 added nullable columns to `series_details` (ranking, reader counts, anime
  coverage, magazines) and the tables `series_relations`, `series_recommendations`,
  `followed_series`, `followed_releases`, and `release_checks`.
- Version 3 added `list_marks`. Its migration (`MarksMigration`) also makes saved searches
  count as a day old, because they do not say which series are on a list.

All of that is additive, so Room migrates it automatically from the exported schemas in
`app/schemas/com.kiroku.app.core.database.KirokuDatabase/`. Their identity hashes are
`0c7bbedd114167b238c5c1d2aad91db8` (1), `a70515c3a1722fc439a40654c38eb32b` (2), and
`e224d614f0142eb13fbb60c13e934c9d` (3). `DatabaseMigrationTest` creates databases of the
older versions with content and opens them with the current code. No destructive migration
fallback is allowed.
