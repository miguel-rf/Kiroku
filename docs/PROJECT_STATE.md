# Kiroku project state

Last updated: 2026-12-30 (sections 0 to 0c; sections 1-12 were last verified
on 2026-07-14 and describe the state of that day)

This is the authoritative, self-contained handoff. Section 0 describes the newest
work. Where an older section disagrees with a newer one, the newer one is right.

## 0. Four features of 2026-12-30 (version 0.2.0)

The owner asked what the API offers that Kiroku does not use yet, and chose the first four
proposals. As before, nothing may be built or tested on the owner's computer. Everything
ran on GitHub-hosted runners, through pull request 8 (branch `readers-corner`).

### 0.1 What was added

- **New releases** (`feature/releases`): everything that came out lately, day by day, opened
  from the top of Discover. Covers and genres are looked up for the rows on the screen. An
  icon marks followed series.
- **Comments** (`feature/comments`): what members say about a series in a few lines, the
  most useful or the newest first, opened from the end of a series page. Spoilers are
  covered until somebody taps them, in reviews as well.
- **Marks**: searches, rankings, and new releases say which series are on a list of the
  signed-in member, and how far they were read. The session goes along with these requests
  for that. ARCHITECTURE.md, "Which series are on a list", says how it works.
- **Tools for lists**: another order, a search in the open list, and making, renaming, and
  deleting lists. The menu at the top of My lists holds them, and importing titles too.
- **Database version 3** with one more table, `list_marks`.

### 0.2 Hosted results

| Step | Commit | Run | Result |
| --- | --- | --- | --- |
| Everything above | `9fd2331` | [52749110047](https://github.com/miguel-rf/Kiroku/actions/runs/52749110047) | all jobs passed at the first try: the host job, 58 device tests on the phone and the tablet, 57 on Android 7, and the release check on Android 16 and 7 |
| Fixes from the pictures, and the notes | `214f7cc` | [52751619991](https://github.com/miguel-rf/Kiroku/actions/runs/52751619991) | all jobs passed |

The pictures of the first run showed four small things, which the second commit fixed: the
sort menu cut off its last entry, the keyboard covered the buttons of the dialog for a new
list, the marks were cut off at 200% text, and one description was too long for its row.
Later runs are listed on the pull request.

The release check read real new releases with their covers, and real comments.

Because the database has a new version, the update was tried out once, on Android 16 and 7
([run 52753117859](https://github.com/miguel-rf/Kiroku/actions/runs/52753117859)). Version
0.1.1 from the release page followed a series, loaded rankings, and searched. Then the signed
build of `214f7cc` was installed over it. The rankings and the followed series were still
there, also without a connection, and the new page loaded. This ran on a temporary branch,
as did the pictures for the README.

### 0.3 What was not checked

- Nothing that needs an account was tried with a real one: the order of a list, searching in
  it, making, renaming, and deleting lists, and the marks. The tests use a local server that
  answers as the contract describes.
- What happens to the series on a list that is deleted is unknown. The app warns about it.
- What section 0a.3 lists is still open.

### 0.4 Next steps

1. With a real account in version 0.2.0:
   - put a list in another order, and look whether the website shows the same;
   - find a title in a list;
   - make a list, rename it, and delete it again, while nothing is on it;
   - search for a series that is on a list, and look for the mark.
2. Also with an account: add a series, tap +1, rate it.
3. Use the newest release on a phone, once with TalkBack, and watch the animations.
4. Then the offline part of plan 003, with database version 4.

## 0a. Redesign of 2026-12-23

The owner asked for a new design of every screen with the skill
[`kacigaya/material-3-skill`](https://github.com/kacigaya/material-3-skill), and for a
review of the code with [`chrisbanes/skills`](https://github.com/chrisbanes/skills).
As before, nothing may be built or tested on the owner's computer. Everything ran on
GitHub-hosted runners, through pull request 3 (branch `material-3-redesign`). It builds
on pull request 2, which was merged into `main` on the same day.

The owner made three choices: Android 7 is the oldest supported version, colours come
from the wallpaper with a setting to turn that off, and the style is the expressive
one.

### 0a.1 What changed

- **Libraries and build tools.** Material 3 1.5 and everything it needs. DEPENDENCIES.md
  has the table. This also settles the open question about the notices of newer
  versions: lint reports `No issues found.` again.
- **Design.** Every screen is new. ARCHITECTURE.md, "Design system", says how it is put
  together. The database, the requests, and what the app can do stayed the same, apart
  from the new colour setting.
- **What the review turned up**, all fixed:
  - Reading lists that were already shown disappeared when loading them again failed.
  - A failed refresh said nothing while older rows were still shown.
  - Pull to refresh had no button on three screens, so it needed the gesture.
  - Seven places turned a failed request into a message, each in its own way. One
    function does it now (`errorOf`), and it never swallows a cancellation.
  - The titles of a publisher, which can be hundreds, were converted on the main thread.
  - The number on the Following tab made the whole app redraw during every check for
    new chapters.
  - The predictive Back gesture of Android 13 was not turned on.
  - On Android 7 and 8 the keyboard opened again after every search and covered the
    results. The first run on Android 7 showed it.
- **Pictures.** `ScreenPicturesTest` keeps pictures of every screen. They showed what no
  other test can see, for example a tab label broken in the middle of a word at 200%
  text. TESTING.md says where to find them.
- **Pipeline.** The device tests also run on Android 7, the oldest supported version.

### 0a.2 Hosted results

| Step | Commit | Run | Result |
| --- | --- | --- | --- |
| Libraries and build tools | `ffe49bc` | [51341438516](https://github.com/miguel-rf/Kiroku/actions/runs/51341438516) | all three jobs passed |
| Redesign | `8582f18` | [51347839827](https://github.com/miguel-rf/Kiroku/actions/runs/51347839827) | all three jobs passed |
| Pictures of every screen | `46b6bf3` | [51349863411](https://github.com/miguel-rf/Kiroku/actions/runs/51349863411) | all three jobs passed |
| Fixes from the pictures and the review | `5b68f82` | [51355210097](https://github.com/miguel-rf/Kiroku/actions/runs/51355210097) | all three jobs passed, the tablet on its second try |
| Android 7 in the pipeline, and what it showed | `0687c96` | [51370026448](https://github.com/miguel-rf/Kiroku/actions/runs/51370026448) | all four jobs passed: 40 device tests on the phone and the tablet, 39 on Android 7 |

Runs in between that did not pass:

- `02421d2`: the device tests did not compile. `90cc26d` was replaced before it finished.
- `5b68f82`: the tablet job stopped because a build plugin could not be downloaded. It
  passed when it was started again.
- `be5ae82`: one formatting rule. The device jobs passed.
- `60ff0b4`: the tests on Android 7 did not come to an end, and the run was stopped by
  hand. Most likely a dialog lay over them: the pictures of a later run show that one of
  Google's apps on that system image had crashed. The job now uses the image without those
  apps. Should tests hang again, the log says which one it is.
- `586bf42` and `675d349`: Maven Central refused downloads of the host job. The device jobs
  of the second one passed. TESTING.md says what was done about it.

Later runs are listed on the pull request.

### 0a.3 What was not checked

- Of section 0b.3, changing a list with a real account and a notification are still open.
  Signing in and a first background check worked on 2026-12-24, see 0a.5.
- Everything was tried on emulators only: a phone and a tablet with Android 16, and a
  phone with Android 7. No real device was used, and no foldable.
- TalkBack, a keyboard, and a mouse were not tried. A test only checks that every
  control has a name for screen readers.
- Animations are turned off on the hosted devices, so nobody has seen them move.

### 0a.4 Next steps

Section 0.4 has the current ones.

### 0a.5 Later changes (2026-12-24)

- The redesign was merged into `main`, where all four jobs passed
  ([run 51540498544](https://github.com/miguel-rf/Kiroku/actions/runs/51540498544)).
- The README was rewritten for visitors, with pictures and install steps. The setup of the
  SDK moved to BUILDING.md. `docs/images` was put together from the pictures of the
  pipeline, without their status bar.
- The letter of the app icon was too large, so round launcher icons cut off its corners.
- A failed device test now prints its reason in the log. Before, the tablet job once
  failed without a word about why.
- That reason came the next time: `ScreenPicturesTest` waited for covers that Compose only
  prepares and that do not load yet. It now counts a cover once its size is known.
- Kiroku has a licence, the GNU General Public License 3.0, and the app shows the licences
  of the software in it (Settings, Licences).
- The pipeline signs, tries out, and publishes a version that has no release yet, with the
  owner's key. RELEASING.md says how. The first version is 0.1.0. Plan 006 has the reasons
  for each choice.
- The trial run used Kiroku with the real MangaUpdates for the first time. On Android 16
  everything worked in the build that people get: rankings, a series, following it, the
  first background check, and a search. On Android 7.0 no connection was possible, because
  that version does not know Let's Encrypt. `network_security_config.xml` solves this.
- Version 0.1.0 was published. The owner signed in with a real account, and the lists
  opened, but without covers: MangaUpdates does not send them with a list, although the
  contract says so. Version 0.1.1 looks them up. API_NOTES.md, "Reading lists", has the
  details. The made-up lists of the tests come without covers now, like the real ones.
- Version 0.1.1 was published
  ([run 51589153539](https://github.com/miguel-rf/Kiroku/actions/runs/51589153539)). The
  owner confirmed that signing in works as intended.
- The README shows real series and covers, as the owner asked. A temporary branch took the
  pictures on the devices of the pipeline. There, `SampleContainer` got twelve series from
  MangaUpdates in place of the made-up ones. `ScreenPicturesTest` keeps the made-up ones,
  because a test must not depend on what MangaUpdates answers.

## 0b. Features of 2026-12-23

The owner asked for four corrections and seven features, based on an analysis of
the API. They were written by editing only: the owner allowed no installation and
no local build or test. Everything was compiled and tested on GitHub-hosted
runners, through pull request 2 (branch `discover-alerts-and-lists`).

### 0b.1 What was added

Corrections:

- Requests and cover downloads name the app and a contact page, as the API policy
  asks.
- One shared pacer keeps searches 500 ms apart and waits after 429 and 503.
- Adult titles are hidden until a setting shows them. Lolicon and Shotacon are
  always left out.
- `openapi.json` and API_NOTES.md match the current contract and policy.

Features:

1. Discover is the start screen, with four rankings and browsing by genre, tag,
   and year. Search gained genre and year filters.
2. Series pages show popularity, anime coverage, related and recommended series,
   and magazines. Genres, tags, and magazines open the matching list.
3. Series can be followed without an account. New chapters appear in a tab and in
   a notification.
4. Official publishers are listed with a link to their site.
5. Authors and publishers have pages with everything they made.
6. Release history, reviews, and votes per score.
7. Signing in, reading lists, +1, ratings, and import by title.

A navigation bar, or a rail in wide windows, switches between Discover, Search,
Following, and My lists. ARCHITECTURE.md describes how the parts work, and
API_NOTES.md which requests they use.

### 0b.2 Hosted results

Each step was pushed on its own. In every run below the complete host command
ended with `BUILD SUCCESSFUL`, and the tests passed on the compact and the large
profile.

| Step | Commit | Run | Device tests |
| --- | --- | --- | --- |
| Corrections and Discover | `a6ce54f` | [51289966935](https://github.com/miguel-rf/Kiroku/actions/runs/51289966935) | passed on both |
| Details, following, alerts | `f469c3f` | [51293166560](https://github.com/miguel-rf/Kiroku/actions/runs/51293166560) | passed on both |
| Official sources, authors, publishers | `2ed1857` | [51295138529](https://github.com/miguel-rf/Kiroku/actions/runs/51295138529) | passed on both |
| History, reviews, votes | `d2ac0a6` | [51296864421](https://github.com/miguel-rf/Kiroku/actions/runs/51296864421) | passed on both |
| Signing in and lists | `db18d8a` | [51298865029](https://github.com/miguel-rf/Kiroku/actions/runs/51298865029) | 18/18 on both |
| Links back to MangaUpdates, notes | `3da5b7e` | [51301325343](https://github.com/miguel-rf/Kiroku/actions/runs/51301325343) | 18/18 on both |

Two earlier pushes (`9a01178`, `7e5e3c6`) did not compile. The next commit fixed
each. Later runs are listed on the pull request.

A run can also fail for a reason outside the project. In run
[51303447465](https://github.com/miguel-rf/Kiroku/actions/runs/51303447465)
(`23bdd01`) the seven JVM test classes that use Robolectric failed because it could
not download its Android files. The same can happen with the KSP plugin. Running the
job again helps.

The host job ended red at "Verify reports and APKs" for the reason given in
section 0c.0: the lint report held 16 notices that a newer library version
exists. The redesign settled that. Run `51298865029` also reported one
finding of these changes, a text that lint wants as a plural. It is fixed, and run
`51301325343` reports the 16 notices only.

### 0b.3 What was not checked

- Signing in, the lists, ratings, and import were never used with a real account. (Signing
  in and opening the lists worked on 2026-12-24.) API_NOTES.md names the login field that
  is not part of the contract.
- WorkManager running the check on a phone, and a notification appearing, were not
  observed. The logic behind both is tested.
- Nobody looked at the new screens on a device. The tests check that content is
  there, not how it looks. TalkBack and 200% text were not tried.

### 0b.4 Database

Version 2, migrated automatically from version 1 by Room. ARCHITECTURE.md lists the
additions. `DatabaseMigrationTest` opens a version 1 database with content, and the
device test checks fifteen tables, version 2, and the identity hash
`a70515c3a1722fc439a40654c38eb32b`.

### 0b.5 Next steps

Section 0.4 has the current ones. The version notices were settled by the redesign,
which raised the versions.

## 0c. Review changes of 2026-11-11 and 2026-12-22

Two code reviews changed production source, resources, and tests. Both were
written by editing only: the owner allowed no installation and no local testing.
They were built and tested for the first time on GitHub-hosted runners on
2026-12-23, through pull request 1 (branch `bug-fixes-and-ui-improvements`).
Sections 1-12 below describe the state before these edits.

### 0c.0 First hosted results (2026-12-23)

- Run
  [`51278320860`](https://github.com/miguel-rf/Kiroku/actions/runs/51278320860)
  at commit `c990ddb`: `assembleDebug` and then the complete host command
  (`spotlessCheck testDebugUnitTest lintDebug assembleDebug
  assembleDebugAndroidTest assembleRelease`) ended with `BUILD SUCCESSFUL`. The
  large profile finished 13/13 tests. The compact job stopped before building
  the app, because Gradle could not resolve the KSP plugin 2.3.9.
- Run
  [`51279734459`](https://github.com/miguel-rf/Kiroku/actions/runs/51279734459)
  at commit `8e883b1`: the host command succeeded again and the compact profile
  finished 13/13 tests. This time the large job stopped with the same KSP
  resolution failure, so it moves between jobs and does not come from the code.
- No test failed in either run, and each profile passed once. Later runs are
  listed on the pull request.
- The host job still ends red at "Verify reports and APKs", which requires the
  lint report to say exactly `No issues found.` The report holds 16 notices that
  a newer library version exists (`GradleDependency`, `NewerVersionAvailable`).
  They depend on the date, not on these edits: `main` pins the same versions.
- Two other lint findings were caused by these edits and are fixed in `8e883b1`:
  `SearchViewModel` used the test-only empty `SavedStateHandle` constructor as a
  default argument.
- The libraries were upgraded later the same day, see section 0a.1.

### 0c.1 Review of 2026-12-22

Context7 was not available. Version-sensitive behaviour was checked against the
Android Developers reference and guides and AOSP instead.

Bug fixes:

- A second quick tap on Back in the details screen closed the whole app. A
  popped Navigation 3 entry stays on screen and keeps reacting to taps while it
  animates out. The button now only closes its own screen (`closeIfOnTop`).
- `list_separator` and `metadata_separator` lost their outer spaces, because
  aapt2 strips them from unquoted strings; the UI showed "Manga·1997".
- One search record with a blank title, a missing identifier, or a repeated
  identifier failed the entire result page, and one blank genre, category,
  title, contributor, or publisher failed the entire series. Such rows are now
  left out. A page without any usable record is still an error.
- The search text field was fed through a combined `StateFlow`, which returns
  typed text late and can drop or reorder characters. It now reads
  `SearchViewModel.queryText` synchronously.
- Every pause in typing was saved as a recent search. Only submitted searches
  and searches whose result was opened are saved now.
- The query, filters, and sort order were lost when the system ended the
  process in the background. They are kept in `SavedStateHandle`.
- "Show less" disappeared from an expanded description after scrolling away or
  rotating, so it could not be collapsed again.
- After a failed read of the cached details, a successful refresh left the
  screen loading forever. The cache is read again after every such refresh.
- Loading a further result page made the whole cached search count as new.
  Freshness is now measured from the refresh.
- Error, empty, and loading panes were cut off in landscape or with large text,
  including the "Try again" button. They scroll now.
- The launch window was white in dark mode (`values-night/theme.xml`).
- With two panes, both kept clear of the camera cutout and system bars on both
  sides of the window instead of only on their own side.
- Release builds shortened the navigation key class names that Navigation 3
  writes into saved state, so an update could crash when restoring a screen
  saved by the previous version. The names are now kept.
- A device that starts or resumes offline is no longer reported as online for a
  moment (`onStart { emit(true) }` was removed from both ViewModels).

Behaviour and UI changes:

- Sort order (contract field `orderby`: rating, title, year, date added) and a
  "Fully scanlated" filter. Both add no table or column.
- Changing several filters within 350 ms (500 ms since 2026-12-23) sends one
  request. A partly loaded
  search is reused for one hour, and details for one hour; explicit refresh
  always asks the API.
- Failed loads are repeated once when the device comes back online while their
  screen is visible. Being offline shows one banner with a retry instead of two.
- Each search has its own paging stream (`SearchResultStream`). Results stay
  readable while the user types, a new search starts at the top, and stand-in
  cards replace the spinner. "No matching series" waits 200 ms, because paging
  briefly reports zero rows between storing and reading the first page.
- Recent searches are a list with a remove action per entry. The title bar
  slides away while results scroll. Scrolling hides the keyboard, and the search
  field no longer autocorrects.
- The details screen shows type, year, rating, and latest chapter under the
  title, places the cover beside them from 560 dp, limits text to 720 dp, shows
  the series title in the app bar once it has scrolled away, collapses long
  category and title lists, merges identical author and artist lists, and ends
  with a MangaUpdates credit, a link, and a share action.
- The list pane is half the window up to 839 dp and 400 dp wide from there.
- `androidx.lifecycle:lifecycle-viewmodel-savedstate` is now declared directly,
  at the version the other Lifecycle artifacts already use.
- The database is still version 1 with the same identity hash: two queries were
  added, but no entity changed.

Test changes (first executed on 2026-12-23):

- There are 52 JVM tests in twelve classes, counted in the source, and thirteen
  device tests in the same four classes, as reported by the hosted runs.
- `KirokuAppJourneyTest` retries while still offline and covers the automatic
  retry separately. `SearchViewModelTest` no longer expects a pause in typing to
  be recorded as a recent search.
- Formatting was written by hand; `spotlessCheck` accepted it.

Not done, and worth deciding on:

- `hit_title` (why a result matched) is in the contract and would help users, but
  needs a new column. Related series were added on 2026-12-23.

### 0c.2 Review of 2026-11-11

Bug fixes:

- Coroutine cancellation is no longer converted into `AppFailure(UNKNOWN)` by
  `MangaUpdatesRemoteDataSource`, `SeriesSearchRemoteMediator`,
  `SearchViewModel`, or `SeriesViewModel`; `CancellationException` is rethrown.
- An unreadable HTTP error body can no longer replace the status-code failure
  classification with a raw `IOException`.
- `AndroidNetworkMonitor` tracks networks reported by its callback instead of
  synchronously querying `ConnectivityManager` inside `onLost`/`onAvailable`,
  which the platform documents as racy.
- `markdownToPlainText` no longer swallows the blank line before a heading and
  now reduces legacy HTML line breaks, a fixed allow-list of inline tags, and
  character entities to plain text. Single-asterisk emphasis is removed.
- The same contributor credited twice in one role is listed once.

Behaviour and UI changes:

- A successful search refresh prunes query mappings (and, by cascade, their
  result rows and remote keys) not refreshed for 30 days, as ARCHITECTURE.md
  already described. Series summaries are never deleted. No schema change:
  the database is still version 1 with the same identity hash.
- The details screen has an "Open on MangaUpdates" action using the already
  cached, HTTPS-validated series URL, a collapsible long description, genre and
  contributor tags, and a refresh indicator pinned under the app bar.
- The search screen uses a pill search field, edge-to-edge chip rows, keyboard
  dismissal on submit/selection, IME-aware padding (`adjustResize` in the
  manifest), and a pinned refresh indicator. The "Filters" heading and the
  field's supporting text were removed with their string resources.
- The fallback (non-dynamic) colour schemes now define every Material 3 role.
- Only stable APIs were added. Pull-to-refresh was deliberately not added
  because `PullToRefreshBox` could not be confirmed stable for the pinned BOM;
  the explicit refresh actions remain. No dependency changed.

CI change (first executed on 2026-12-23):

- The host job in `.github/workflows/ci.yml` now runs `assembleDebug` and
  uploads `app-debug.apk` as a run artifact before the unchanged host gate,
  using `actions/upload-artifact` 7.0.2 pinned to full SHA
  `cf430e030ddbb5b0abf93d22962f4752f3646cd9` (read from the GitHub API on
  2026-11-11). The workflow therefore has eight `uses:` entries. No permission
  was widened; `contents: read` is sufficient for artifact upload.

Test changes (first executed on 2026-12-23):

- Added `MarkdownPlainTextTest` (6 JVM tests) and one stale-query pruning test
  in `SeriesSearchRemoteMediatorTest`. The expected JVM total is therefore 35
  across eleven classes instead of 28 across ten.
- `SeriesScreenTest.compactDetailShowsMetadataAndBackAction` scrolls to the
  description by content (`performScrollToNode`) instead of by index because
  the description now precedes the information section.
- Formatting was written by hand to match the existing ktlint style;
  `spotlessCheck` accepted it.

## 1. Current project objective

Build Kiroku, a production-quality, unofficial Android catalogue, tracking,
and release-management client that uses only the documented MangaUpdates API.
Kiroku is not a manga reader and must not scrape MangaUpdates or fetch,
download, or display copyrighted manga chapters.

The completed product milestone is the first offline-first vertical slice:

    Search -> MangaUpdates API -> Room -> repository -> ViewModel -> Compose
           -> Navigation 3 -> series details

The milestone implementation and every local host/device quality gate are now
complete. Twenty-eight JVM tests pass; four instrumented classes contain nine
tests that pass on separate compact and large API 36 emulator profiles and on
the compact profile at 200% font scale. Authentication, library
synchronization, and releases have not been started.

Plan 001 is complete. Its four milestones restored provenance, established a
persistent SDK and pinned CI, completed compact/large resilience and
accessibility validation, and finished with an all-green hosted matrix at
commit `99f68c9cf73f3422bc3b138928899ea50701cb55` in run `29335569517`.
Plan 002 remains blocked on the official login token/expiry shape, and Plan 003
depends on it. The earliest currently executable numbered work is Plan 004's
explicitly permitted public-access portion; authenticated release behavior
must still wait for Plan 002.

## 2. Architecture and settled technical decisions

- The first version remains one `app` Gradle module with explicit `core`,
  `data`, and `feature` package boundaries. Additional modules require build,
  ownership, or dependency-boundary evidence.
- The app uses offline-first unidirectional data flow. Compose sends explicit
  actions to screen ViewModels; ViewModels expose immutable `StateFlow` state;
  repositories coordinate Room and Retrofit; Room is the UI source of truth.
- API DTOs, Room entities, domain models, and screen UI models are separate.
  DTOs and entities are not exposed to Compose.
- A manual application-owned `AppContainer` provides the small application
  graph. Hilt remains deferred until worker scopes or test-replacement
  complexity justify it.
- Search uses Paging 3 and a Room-backed `RemoteMediator` because the confirmed
  endpoint can report 10,000 results. Requests use the server-confirmed
  25-record page size; result rows and remote keys are committed atomically.
- Search and detail refreshes use foreground coroutines. WorkManager is not a
  dependency and remains reserved for later durable synchronization work.
- Navigation 3 owns a serializable `NavKey` back stack. The host installs both
  saveable-state and ViewModel-store entry decorators. Compact widths use
  single-pane navigation; widths at the stable 600 dp medium breakpoint use an
  explicit list/detail `Row` while retaining the same back stack.
- Stable Material 3 Adaptive window information is used without experimental
  adaptive scaffolds or the alpha adaptive Navigation 3 integration.
- The project uses AGP 8.13.2, Gradle 8.13, Kotlin 2.3.21, KSP 2.3.9,
  Compose BOM 2026.06.00, AndroidX Core 1.18.0, Lifecycle 2.10.0,
  Navigation 3 1.1.4, Material 3 Adaptive 1.2.0, Paging 3.5.0, Room 2.8.4,
  Retrofit 3.0.0, OkHttp 5.4.0, Coil 3.4.0, coroutines 1.11.0, and
  kotlinx.serialization 1.11.0. These pins were checked with Context7 and,
  where version compatibility required it, primary vendor documentation.
- Coil remains at 3.4.0 because 3.5.0 selected Kotlin stdlib 2.4.0, which is
  outside AGP 8.13's supported Kotlin bytecode range and produced R8 warnings.
- CI uses `ubuntu-24.04`, JDK 17, the checked-in wrapper, exact Android SDK
  packages, read-only permissions, full action commit SHAs, and Gradle's basic
  cache provider. Its device matrix uses separate API 36 Google APIs x86_64
  Pixel 2 and Pixel Tablet profiles with animations disabled.
- MangaUpdates identifiers are `Long`; live data contains values larger than
  `Int.MAX_VALUE`.
- JSON ignores unknown keys but does not coerce invalid required values into
  defaults. Only contract-optional or live-confirmed null fields are nullable.
- Cleartext is disabled in the manifest for the complete min-SDK range.
  Release builds contain no HTTP logger. Debug logging is BASIC metadata only
  and redacts Authorization, Cookie, and Set-Cookie.
- Authentication remains contract-blocked: the official login response does
  not define the token member or expiry metadata. No speculative auth, token
  storage, list, outbox, WorkManager, or release code exists.

## 3. Features already completed

- A runnable launcher activity, Material 3 theme, edge-to-edge root, Navigation
  3 routes, destination-scoped ViewModels, compact navigation, and a stable
  adaptive list/detail layout.
- Public `POST /series/search` and `GET /series/{id}` Retrofit integration with
  finite timeouts, defensive serialization, centralized failures, and safe
  debug logging.
- Room-backed search summaries, normalized query/result caching, remote paging
  keys, recent-search history, full series details, and ordered detail child
  records.
- Debounced search input (350 ms), stale-query cancellation, Paging 3 append
  behavior, documented filters, stable item keys, refresh/retry, and cached
  offline presentation.
- Cached-first series detail refresh with cover, title and alternatives,
  description, type, status, genres/categories, authors/artists, publishers,
  latest chapter when supplied, and graceful missing-field handling.
- Localized loading, empty, recoverable-error, retry, refresh, cached/offline,
  and missing-image states. User-visible strings are resources.
- Debug and minified release packaging, Room schema export, Spotless formatting,
  Android lint configuration, 28 passing JVM tests, and nine passing device
  tests across four instrumented classes.
- A read-only CI workflow with immutable action SHAs, JDK 17, exact Android SDK
  packages, wrapper validation/basic Gradle caching, the complete host gate,
  and independent compact/large emulator jobs.
- Android SDK Platform 36 revision 2, Build Tools 35.0.0, and platform-tools
  37.0.0 plus Emulator 36.6.11 and the API 36 Google Play x86_64 image are
  installed under the ignored persistent `.android-sdk`. The current ignored
  `local.properties` points this checkout there, while `README.md` documents a
  host-level persistent installation that clean checkouts can discover through
  `ANDROID_HOME` without any committed local path.

## 4. Current task and exact implementation status

Plan 001 and all four of its milestones are complete. `docs/PLANS.md` indexes
six numbered plans under `docs/plans/`, each with the confirmed contracts,
existing-code entry points, architecture, database impact, milestones, testing
requirements, progress, decisions, discoveries, remaining work, and revision
history needed by a new agent. Plan 002 is blocked on the official login
response shape, Plan 003 depends on it, and Plan 004 permits its public-access
work while authentication remains blocked.

Milestone 2 added `.github/workflows/ci.yml`, updated `README.md`, and refreshed
the living handoff. Milestone 3 made narrow test-only determinism corrections,
added saved-state/offline and on-device Room persistence coverage, provisioned
independent Pixel 2/Pixel Tablet AVDs, and completed the manual resilience and
accessibility matrix without changing production implementation, dependencies,
or the database schema. The workflow now includes both emulator profiles. The
clean local candidate passes host, compact, and large gates. Hosted runs
`29332138612`, `29332720434`, and `29333616527` successively exposed the Ubuntu
SDK command path, the emulator action's per-line shell behavior, and
runner-image-dependent `OldTargetApi` output. Those narrow defects were
corrected without changing production source, dependencies, or Room schema.
Corrected commit `99f68c9cf73f3422bc3b138928899ea50701cb55`
passed all three jobs in hosted run `29335569517`.

The status of the completed search-to-series-details milestone remains:

The private owner-confirmed remote is now
`https://github.com/miguel-rf/Kiroku`. The complete snapshot import commit is
`08d92a20e2a99b3c40857e5e174095d563ddd200`; current `main` descends from its
documentation-only child `6d33474b79db5592bf4b6458e7e9ab54b50ddb23`. A
fresh clone passed `git fsck --full`, matched this complete workspace through
its index and ignore rules, and supplied the adopted Git metadata. Milestone 2's
clean validation candidate was commit
`31d55c41c4947db327654ed9d32536ed4fcb9e7c`, with tree
`cc65ee5e41034ca5a19fda21377bda4d65f37c5d`; its checkout was clean before and
after the complete host gate. Plan 001's clean local validation candidate is
`5093d60d9092e24f785c82c98c44568e636979f3`, tree
`29a1c1363d236703bbf198577cb7410d9d3fbeea`; its separate clean clone passed
the host, compact, and large gates and remained Git-clean. The corrected hosted
validation implementation is `99f68c9cf73f3422bc3b138928899ea50701cb55`,
which passed the complete GitHub Actions matrix in run `29335569517`.

The search-to-series-details milestone is code-complete and verified by the
clean local host/device gates and the hosted host/compact/large matrix.

- `MainActivity` launches `KirokuApp`.
- `SearchRoute` and `SeriesRoute(Long)` use `rememberNavBackStack` and
  `NavDisplay` with saveable-state and ViewModel-store decorators.
- Compact and 600 dp+ presentations share navigation/selection state.
- Search and detail use the API-to-Room-to-UI path; network responses are not
  rendered directly.
- A refused TCP connection is explicitly classified as `OFFLINE`; a regression
  test covers that mapping.
- Debug, unsigned minified release, and debug Android-test APKs build.
- JVM tests pass and lint reports no findings.
- The nine-test instrumentation suite passes with zero skips/failures on API 36
  Pixel 2 (1080x1920 at 420 dpi), API 36 Pixel Tablet (2560x1600 at 320 dpi),
  and Pixel 2 at 200% font scale. The final normalized compact command was
  explicitly pinned to `emulator-5556` because an attached dozing Realme is
  also ADB-authorized.
- Manual tablet validation covers live launch/search/detail, cached offline
  content and recovery, actual process death, rotation/resize across the 600 dp
  breakpoint, Back, 200% text, and TalkBack focus/labels.

No implementation for authentication, list management, synchronization,
outbox processing, WorkManager, or releases was added in this milestone.

## 5. Files changed during the completed slice and baseline tasks

The 2026-07-14 planning and Plan 001 infrastructure tasks added or updated:

- `.codex/agents/luna_max_testing.toml`
- `.github/workflows/ci.yml`
- `AGENTS.md`
- `README.md`
- `app/build.gradle.kts`
- `docs/PLANS.md`
- `docs/PROJECT_PLAN.md`
- `docs/PROJECT_STATE.md`
- `docs/TESTING.md`
- `docs/plans/001-reproducible-validation-baseline.md`
- `docs/plans/002-authentication-secure-session.md`
- `docs/plans/003-library-offline-sync.md`
- `docs/plans/004-releases-background-refresh.md`
- `docs/plans/005-settings-adaptive-accessibility.md`
- `docs/plans/006-production-hardening-release.md`
- `scripts/ci-device-test.sh`

No Android production source, dependency, or schema file changed during Plan
001. Milestone 3 changed only instrumentation tests: it corrected two
determinism assumptions, expanded the app journey, and added the on-device Room
version-1 reopen check. Milestone 4 changed `app/build.gradle.kts` only to
suppress runner-image-dependent `OldTargetApi` while retaining the exact
zero-findings lint gate. The remainder of this section records the earlier
completed search-to-series-details slice.

Before Plan 001 milestone 1 restored Git metadata, this change inventory was
established by comparing the working tree with the preserved pre-milestone
snapshot at `/tmp/kiroku-milestone-before.CBmweB`.

Build and configuration:

- `.editorconfig`
- `build.gradle.kts`
- `settings.gradle.kts`
- `gradle/libs.versions.toml`
- `gradle/wrapper/gradle-wrapper.properties`
- `app/build.gradle.kts`
- `app/lint.xml`
- ignored local machine file `local.properties`

Application and resources:

- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/kiroku/app/MainActivity.kt`
- `app/src/main/java/com/kiroku/app/KirokuApp.kt`
- `app/src/main/java/com/kiroku/app/core/network/NetworkModule.kt`
- `app/src/main/java/com/kiroku/app/core/network/MangaUpdatesRemoteDataSource.kt`
- `app/src/main/java/com/kiroku/app/feature/search/SearchScreen.kt`
- `app/src/main/java/com/kiroku/app/feature/search/SearchViewModel.kt`
- `app/src/main/java/com/kiroku/app/feature/series/SeriesScreen.kt`
- `app/src/main/java/com/kiroku/app/feature/series/SeriesViewModel.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- deleted `app/src/main/res/xml/network_security_config.xml`; the manifest now
  disables cleartext directly for all supported API levels.

Spotless also normalized these existing Kotlin files without changing their
intended behavior:

- `core/common/Clock.kt`, `core/common/MarkdownPlainText.kt`
- `core/database/DatabaseConverters.kt`, `KirokuDatabase.kt`,
  `SearchEntities.kt`, `SeriesDao.kt`, `SeriesDetailRecord.kt`, and
  `SeriesEntities.kt`
- `core/designsystem/FeedbackComponents.kt`, `KirokuTheme.kt`
- `core/model/SearchSpec.kt`, `Series.kt`
- `core/network/AppFailure.kt`, `MangaUpdatesApi.kt`,
  `MangaUpdatesDtos.kt`, and `NetworkMonitor.kt`
- `data/mapper/SeriesMappers.kt`
- `data/repository/OfflineFirstCatalogueRepository.kt` and
  `SeriesSearchRemoteMediator.kt`
- `feature/series/SeriesUiModel.kt`

Generated schema and tests:

- `app/schemas/com.kiroku.app.core.database.KirokuDatabase/1.json`
- all files under `app/src/test/`, including the two JSON fixtures
- `app/src/androidTest/java/com/kiroku/app/KirokuAppJourneyTest.kt`
- `app/src/androidTest/java/com/kiroku/app/core/database/KirokuDatabaseDeviceTest.kt`
- `app/src/androidTest/java/com/kiroku/app/feature/search/SearchScreenTest.kt`
- `app/src/androidTest/java/com/kiroku/app/feature/series/SeriesScreenTest.kt`

Documentation updated to match the verified state:

- `README.md`
- `docs/PROJECT_STATE.md`
- `docs/PROJECT_PLAN.md` (the phase roadmap)
- `docs/ARCHITECTURE.md`
- `docs/API_NOTES.md`
- `docs/SECURITY.md`
- `docs/TESTING.md`
- `docs/DEPENDENCIES.md`

## 6. Important API findings and assumptions

- Confirmed base URL: `https://api.mangaupdates.com/v1/`.
- This milestone implements only documented `POST /series/search` and
  `GET /series/{id}` operations.
- Search sends `search`, `stype = title`, optional documented `type` and
  `filters`, `page`, and `perpage = 25`. The response supplies `total_hits`,
  `page`, `per_page`, and result records.
- A read-only live request for `perpage = 2` returned 25 records and
  `per_page = 25`, with `total_hits = 10,000`. The allowed bounds and whether
  10,000 is a cap remain undocumented.
- A live result included series ID `55,099,564,912`, so IDs remain `Long`.
- Live search/detail responses confirmed nullable or absent descriptions,
  ratings, image URLs/dimensions, update strings, year, and latest chapter even
  where the simple OpenAPI schema is less explicit.
- Detail responses can contain Markdown and very large category collections.
  Kiroku stores the source text and renders a safe plain-text presentation.
- Errors use `status`, `reason`, and optional arbitrary/validation `context`.
  HTTP status mapping distinguishes offline, timeout, authentication,
  permission, validation, not found, rate limit, server, serialization, and
  unknown failures. Standard numeric `Retry-After` is preserved when present.
- No numeric rate limit is documented. Kiroku debounces, caches in Room, avoids
  duplicate/speculative requests, and does not invent a quota.
- Login declares bearer JWT auth but returns an unrestricted `context` object;
  the token and expiry field names are unknown. Cookie refresh is not assumed
  to refresh an Android bearer token.
- No authenticated, mutating, list, or release request has been issued.

## 7. Database schema and migration status

`KirokuDatabase` is version 1 with `exportSchema = true`. The generated schema
is checked in at
`app/schemas/com.kiroku.app.core.database.KirokuDatabase/1.json`.
Its identity hash is `0c7bbedd114167b238c5c1d2aad91db8`.

Version 1 has ten tables:

1. `series_summaries`
2. `series_details`
3. `series_alternative_titles`
4. `series_categories`
5. `series_contributors`
6. `series_publishers`
7. `search_queries`
8. `search_results`
9. `search_remote_keys`
10. `recent_searches`

Foreign keys, indexes, ordered child rows, and result replacement behavior are
covered by Room/repository tests. Version 1 is the initial schema, so no
migration exists or is required yet. No destructive migration fallback is
configured. A migration fixture and test must be added with version 2 before
that version ships. Library, progress, outbox, account, and release tables do
not exist.

## 8. Tests that exist

The JVM suite has 28 tests across ten classes, all passing:

- `KirokuAppTest` (2)
- `SearchSpecTest` (2)
- `MangaUpdatesDtoTest` (3)
- `MangaUpdatesRemoteDataSourceTest` (5)
- `KirokuDatabaseTest` (3)
- `SeriesMappersTest` (3)
- `OfflineFirstCatalogueRepositoryTest` (2)
- `SeriesSearchRemoteMediatorTest` (3)
- `SearchViewModelTest` (3)
- `SeriesViewModelTest` (2)

Coverage includes realistic JSON and large IDs, mapping, ordered Room data,
cache replacement, mediator refresh/append, repository cache behavior,
debounce/state transitions, HTTP request shape, rate limits, malformed JSON,
timeout, refused connection, compact navigation, and adaptive root decisions.

Four instrumentation classes contain nine tests:

- `KirokuAppJourneyTest`
- `KirokuDatabaseDeviceTest`
- `SearchScreenTest`
- `SeriesScreenTest`

All nine pass on the independent compact and large API 36 emulator profiles and
again on compact at 200% font scale. Coverage includes screen states/actions,
compact Back, large list/detail selection, saved-state restoration, cached
offline detail with retry recovery, and real Room version-1 creation/reopen with
ten tables and the expected identity hash. Automated device tests use fakes and
do not call the production service.

## 9. Commands actually run and results

Living-plan authoring and validation on 2026-07-14:

- The configured Context7 server resolved `/androidx/androidx` and
  `/tink-crypto/tink`; Room, WorkManager, DataStore, and Tink documentation
  queries returned successfully. Mixed-era results are recorded as an
  implementation-time version-specific verification requirement rather than
  copied as current APIs.
- The official OpenAI ExecPlan guide was inspected before creating
  `docs/PLANS.md` and the six numbered plans.
- At that discovery checkpoint, `rtk git status --short --branch` exited 128 and
  `rtk git diff --stat` exited 129 because the directory was not yet a usable
  Git worktree.
- A `jq -e` contract-presence check confirmed OpenAPI 3.0.0/API 1.0.0 and the
  account-login, list-update, and recent-release operations; it exited 0 with
  `true`.
- `rg` structural checks found all twelve user-requested sections in each of
  the six plans, plus `Outcomes & Retrospective` and a revision note in every
  plan.
- Snapshot-based `diff -qr` reported only the intended planning files.
  `git diff --no-index --check` returned the expected difference status with no
  whitespace-error output for docs, `AGENTS.md`, or README.
- The first `./gradlew spotlessCheck --no-daemon --console=plain` attempt exited
  1 because the sandbox could not write the existing Gradle wrapper lock under
  `~/.gradle`. The approved host-cache rerun succeeded in 13 seconds; all four
  Spotless tasks were up-to-date.

Plan 001 milestone 1 provenance restoration on 2026-07-14:

- Pre-adoption inspection found no recoverable local metadata: `.git` was empty
  and `rtk git status --short --branch` exited 128.
- The non-generated working tree was preserved at
  `/tmp/kiroku-pre-provenance-20260714T082846Z.tar.gz`; its SHA-256 is
  `76e26d989feeaee18aeb24e15589de42b7092c433c489b2c8cd0cb718a2a8dc5`.
- `gh repo clone miguel-rf/Kiroku /tmp/kiroku-trusted-20260714 -- --branch main
  --single-branch` completed. The clone checked out
  `6d33474b79db5592bf4b6458e7e9ab54b50ddb23`, and `git fsck --full` exited 0.
- Evaluating the clone's Git directory and index against
  `/home/miguel/Kiroku` returned clean `main...origin/main` status with all
  untracked files included, proving the tracked tree matched and local extras
  were ignored as intended.
- After adopting the verified clone metadata, normal
  `rtk git status --short --branch` succeeded from the repository root at
  `main...origin/main`; `git rev-parse --show-toplevel`, `git rev-parse HEAD`,
  and `git fsck --full` all exited 0.

Plan 001 milestone 2 reproducible toolchain and host CI on 2026-07-14:

- Official primary documentation was re-audited before editing. The current
  releases selected and pinned by full commit SHA were checkout 7.0.0,
  setup-java 5.5.0, and Gradle actions 6.2.0. GitHub's secure-use guidance
  identifies a full SHA as the immutable action reference. Android's
  `sdkmanager` documentation confirms the package-install and licence commands.
  Gradle's version 6 documentation led to explicitly selecting the open-source
  `basic` cache provider instead of the default enhanced component with separate
  terms.
- `yq '.' .github/workflows/ci.yml` exited 0 and preserved the expected event,
  permission, concurrency, runner, and job structure. Focused `rg` scans found
  exactly three `uses:` entries and confirmed that each uses a 40-character SHA.
- The implementation diff plus the new workflow and pre-result documentation
  was committed only inside `/tmp/kiroku-m2-stage.LQRcps`, producing temporary
  validation commit
  `31d55c41c4947db327654ed9d32536ed4fcb9e7c` and tree
  `cc65ee5e41034ca5a19fda21377bda4d65f37c5d`. Cloning that candidate to
  `/tmp/kiroku-m2-clean.QUMVB8` produced an empty-build checkout with clean Git
  status and no `local.properties`, `.gradle`, root `build`, or `app/build`.
- The first required Gradle invocation stopped before project tasks because the
  filesystem sandbox could not write the existing wrapper lock under
  `~/.gradle`. The approved rerun used the host cache and ran the exact command:

      ./gradlew spotlessCheck testDebugUnitTest lintDebug assembleDebug \
          assembleDebugAndroidTest assembleRelease --no-daemon --console=plain

  It completed with `BUILD SUCCESSFUL in 25s`; 148 tasks were actionable, with
  68 executed, 78 restored from cache, and two up-to-date. The only packaging
  notice was the already-known unstripped prebuilt
  `libandroidx.graphics.path.so`.
- Because the canonical gate restored `testDebugUnitTest` from Gradle's build
  cache, `./gradlew testDebugUnitTest --rerun-tasks --no-build-cache --no-daemon
  --console=plain` was also run. It completed with `BUILD SUCCESSFUL in 1m 3s`
  and all 33 scheduled tasks executed. The regenerated ten JUnit suites contain
  28 tests, zero skipped, zero failures, and zero errors.
- Lint reports `No issues found.` The debug APK is 20,957,237 bytes, the debug
  Android-test APK is 1,126,143 bytes, and the unsigned minified release APK is
  1,986,704 bytes. The checkout remained Git-clean after both builds. Room is
  still version 1 with ten entities and identity hash
  `0c7bbedd114167b238c5c1d2aad91db8`.
- `sdkmanager --list_installed` in the clean checkout's configured environment
  confirmed Build Tools 35.0.0, Platform 36 revision 2, and platform-tools
  37.0.0. At that Milestone 2 stopping point the workflow had not yet run; the
  later Milestone 4 section records the eventual hosted evidence.

Plan 001 milestone 3 device and accessibility validation on 2026-07-14:

- Installed Emulator 36.6.11 and the API 36 Google Play x86_64 system image in
  ignored `.android-sdk`, then created Pixel 2 and Pixel Tablet AVDs. Their
  observable configurations are 1080x1920 at 420 dpi (about 411 dp wide) and
  2560x1600 at 320 dpi (1280 dp wide).
- The original six tests first exposed three test-harness defects on the compact
  AVD: ambiguous title nodes and a below-viewport LazyColumn assertion. Narrow
  matcher/scroll corrections made the original suite pass 6/6.
- Expanded coverage passed 9/9 with zero skips/failures on both AVDs and passed
  9/9 again on compact with `font_scale=2.0`. The added tests prove saved-state
  restoration, cached offline detail plus retry recovery, and real Room
  version-1 creation/reopen with ten tables and identity hash
  `0c7bbedd114167b238c5c1d2aad91db8`.
- Manual tablet validation used one small read-only One Piece query. Cached
  search/detail remained visible offline, retry recovered after connectivity,
  selected detail survived actual process death, and rotation/resize crossed
  between 1280 dp two-pane and 590 dp compact layouts. Back, 200% text, and
  TalkBack focus/labels were also observed. No credentials were used.

Plan 001 milestone 4 candidate validation on 2026-07-14:

- Added the two-entry API 36 Google APIs x86_64 emulator matrix to
  `.github/workflows/ci.yml`, using Pixel 2/Pixel Tablet profiles, disabled
  animations, Ubuntu KVM, and android-emulator-runner 2.37.0 pinned to full SHA
  `e89f39f1abbbd05b1113a29cf4db69e7540cae5a`. `yq` parsed the workflow and all
  seven `uses:` entries are 40-character SHAs.
- The exact host gate completed with `BUILD SUCCESSFUL in 31s`; retained JUnit
  XML contains 28 tests with zero failures/errors/skips, lint reports `No
  issues found.`, and the debug, debug Android-test, and unsigned minified
  release APKs exist.
- An unfiltered device command selected both the interactive AVD and an attached
  dozing Realme. The AVD completed 9/9 while seven Realme cases failed before
  assertions with no Compose hierarchy, so that aggregate command failed. The
  corrected `ANDROID_SERIAL=emulator-5556` rerun completed with `BUILD
  SUCCESSFUL in 31s`; its XML records 9 tests, zero failures/errors/skips.
- Candidate `5093d60d9092e24f785c82c98c44568e636979f3`, tree
  `29a1c1363d236703bbf198577cb7410d9d3fbeea`, was cloned into
  `/tmp/kiroku-plan001-clean.kYba8o` without local project state. The exact host
  gate completed in 19 seconds; a forced uncached JVM run completed in 50
  seconds with all 28 tests green. Lint, APK integrity, unchanged Room schema,
  `git fsck --full`, and post-run Git cleanliness all passed.
- The same clean checkout completed all 9 instrumented tests with zero
  failures/errors/skips on separately booted API 36 Pixel 2 (1080x1920, 420
  dpi, about 411 dp) and Pixel Tablet (2560x1600, 320 dpi, 1280 dp) AVDs in 42
  and 35 seconds. The generated XML timestamps are 12:11:28Z and 12:14:38Z.
- Published hosted run `29332138612` failed all three jobs before Gradle or
  device execution with `sdkmanager: command not found`. Its exact Ubuntu 24.04
  image manifest records SDK root `/usr/local/lib/android/sdk` and Android
  Command Line Tools 12.0; the corresponding image-build source places it under
  `cmdline-tools/latest/bin`. The workflow now declares that root, invokes the
  binary directly, and exports its path for the emulator action.
- Hosted run `29332720434` passed exact SDK installation and booted the compact
  AVD at 1080x1920/420 dpi and the large AVD at 2560x1600/320 dpi. Both device
  jobs then failed before Gradle because android-emulator-runner invoked every
  line of the multi-line `script:` input in a separate shell; the isolated
  `if` line ended before `fi`. The width guard and Gradle command now live in
  `scripts/ci-device-test.sh`, invoked by one action command. `sh -n` and a
  controlled compact/large/rejection harness pass. Its host job was cancelled
  when the corrected push superseded this run, so it is not host-gate evidence.
- Hosted run `29333616527` proved that checked-in command: compact measured 411
  dp and large 1280 dp, and both device jobs completed 9/9. Its host Gradle gate
  completed `BUILD SUCCESSFUL in 11m 17s` over 148 actionable tasks, but the
  exact post-gate lint assertion failed. The hosted image's preinstalled Platforms
  37/37.1 caused nonfatal `OldTargetApi` for intentionally pinned target 36;
  adding Platform 37.1 to the local SDK reproduced the mismatch exactly.
- Commit `99f68c9cf73f3422bc3b138928899ea50701cb55` suppresses only that
  runner-image-dependent issue and makes every report/APK assertion identify
  its failing path. Hosted run
  [`29335569517`](https://github.com/miguel-rf/Kiroku/actions/runs/29335569517)
  concluded `success`: the host built in 13m 5s with 148 actionable tasks (138
  executed, 10 from cache) and passed the exact lint plus three-APK verifier;
  compact measured 1080 px/420 dpi (411 dp) and finished 9/9 in a 12m 23s
  Gradle build; large measured 2560 px/320 dpi (1280 dp) and finished 9/9 in a
  15m 28s Gradle build. All three job conclusions are green.

GitHub publication on 2026-07-14:

- The GitHub plugin authenticated as `miguel-rf`, confirmed admin/push access
  to the newly created private `miguel-rf/Kiroku` repository, and found it
  empty with default branch `main`.
- `rg --files --hidden -g '!.git/**'` identified 94 non-ignored files totaling
  approximately 1.2 MiB. `local.properties`, SDK/cache/build directories, and
  other `.gitignore` entries were absent. No file exceeded 50 MiB, and a focused
  credential-pattern scan returned no matches.
- The plugin created initial README commit
  `f5d45e8d002d557fd05aa1b7b03a742d2df90038`, then created blobs for all 94
  files, a complete tree, and full snapshot commit
  `08d92a20e2a99b3c40857e5e174095d563ddd200`. It fast-forwarded `main` without
  force.
- Local `git hash-object` results matched all 94 plugin-returned blob SHAs with
  zero mismatches. GitHub reported 93 added files in the full snapshot commit
  because README was already present. Remote SHA checks passed for README,
  `openapi.json`, the Gradle wrapper JAR, `KirokuApp.kt`, the Room schema, and
  the production-hardening plan.

Repository/diff inspection:

- `rtk git status --short --branch` exited 128: not a Git repository.
- `rtk git diff --stat` exited 129 for the same reason.
- A pre-milestone snapshot was created at
  `/tmp/kiroku-milestone-before.CBmweB`.
- `diff -qr` and full `diff -ruN`/whitespace-insensitive sections against that
  snapshot were inspected. The final inventory excludes generated build
  directories and ignored `local.properties`.

Initial SDK provisioning before the persistent emulator setup:

- `/tmp/android-sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=/tmp/android-sdk --licenses`
  accepted all seven displayed agreements with explicit user authorization.
- `sdkmanager --sdk_root=/tmp/android-sdk "platforms;android-36" "build-tools;35.0.0" "platform-tools"`
  completed successfully.
- `sdkmanager --list_installed` confirmed Platform 36 revision 2, Build Tools
  35.0.0, and platform-tools 37.0.0.
- `adb version` reported 37.0.0-14910828; `aapt2 version` reported
  2.19-11948202.
- At that earlier checkpoint, `adb devices -l` found `6c604f95 unauthorized`;
  connected tests had not yet run. The later Milestone 3 evidence above
  supersedes that availability state.

Build and correction history:

- `./gradlew tasks` succeeded after the Gradle 8.13 wrapper downloaded.
- The first `compileDebugKotlin` failed because no SDK location was configured.
- The next compile failed AAR metadata checks because AndroidX Core 1.19.0 and
  Lifecycle 2.11.0 require the API 37/AGP 9.1 toolchain. Context7 and primary
  Android documentation were checked; stable compatible pins 1.18.0 and 2.10.0
  were applied.
- Subsequent compile attempts exposed and then resolved source-level adaptive,
  Coil extension, and JVM signature issues.
- `spotlessApply testDebugUnitTest` succeeded after the first test increment.
- The first `assembleDebug assembleDebugAndroidTest` failed on Compose test API
  imports and exposed a Kotlin 2.4 R8 warning selected by Coil 3.5.0.
  Compose tests were corrected and Coil was pinned to compatible 3.4.0.
- `spotlessApply assembleDebug assembleDebugAndroidTest` then succeeded.
- Initial `lintDebug` succeeded with 24 warnings; each actionable warning was
  fixed or narrowly documented. The current report is `No issues found.`
- A combined command that scheduled `clean` together with Spotless failed when
  `clean` deleted an Android resource intermediate while Spotless snapshotted
  it. This was a task-scheduling race, not a source/test failure.
- Standalone `./gradlew clean` succeeded. A subsequent clean-workspace gate
  `spotlessCheck testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest`
  succeeded in 41 seconds.
- The final network-error audit added explicit `ConnectException` mapping and
  its 28th test.
- The first final `spotlessApply` attempt inside the filesystem sandbox failed
  because the Gradle wrapper lock under `~/.gradle` was read-only. The same
  command was rerun with approved host-cache access and succeeded in 12 seconds.
- Final command:

      ./gradlew spotlessCheck testDebugUnitTest lintDebug assembleDebug \
          assembleDebugAndroidTest assembleRelease --no-daemon --console=plain

  Result: `BUILD SUCCESSFUL in 1m 52s`; 148 actionable tasks, 11 executed and
  137 up-to-date. The generated artifacts are a 20.0 MiB debug APK, a 1.1 MiB
  debug Android-test APK, and a 1.9 MiB unsigned minified release APK. The only
  packaging notice was that the prebuilt `libandroidx.graphics.path.so` could
  not be stripped and was packaged unchanged.

Verification:

- The ten JUnit XML suites report 28 tests, 0 skipped, 0 failures, 0 errors.
- `app/build/reports/lint-results-debug.txt` reports `No issues found.`
- `aapt2` manifest inspection confirmed compile/target SDK 36, min SDK 23,
  launcher activity export, and `usesCleartextTraffic=false`.
- XML and generated schema JSON validation succeeded.
- Source scans found no unfinished-work comment markers and no implemented
  authentication/list/release endpoint beyond generic error terminology.

## 10. Known failures, blockers, and technical debt

Plan 001 environment limitation:

- Local, clean-candidate, and hosted host/compact/large checks are green, as are
  large-font, manual resilience, and accessibility checks. Plan 001 has no
  remaining validation blocker.
- The attached Realme can remain dozing behind its lock/notification surface.
  Unpinned connected-test commands therefore discover a non-interactive target;
  local acceptance runs must set `ANDROID_SERIAL` to the intended emulator.

Later-phase blockers:

- Authentication and therefore authenticated library work remain blocked on
  the undocumented login success token/expiry shape. This did not block the
  public search/detail milestone.

Technical debt outside Plan 001:

- The slice has explicit refresh/retry actions but no pull-to-refresh gesture.
- No database migration test exists because there is only schema version 1;
  version 2 must introduce the first migration fixture.
- The release APK is unsigned, as expected for a local release build. Signing,
  distribution automation, baseline profiles, macrobenchmarks, and production
  release setup belong to Phase 5.

## 11. Next three concrete implementation steps

1. Obtain official login success token/expiry evidence before starting Plan 002
   implementation.
2. If authentication remains blocked, execute only Plan 004's explicitly
   permitted public-access work.
3. Preserve the coordinated Room migration sequence when Plans 003 or 004 begin;
   neither may independently claim the same next schema version.

## 12. Decisions that must not be revisited without new evidence

- Use only documented MangaUpdates endpoints and fields. Do not scrape, guess
  token fields, invent refresh behavior, or add unsupported idempotency headers.
- Kiroku remains a catalogue/tracking app, never a chapter reader.
- Keep Room as the source of truth and retain distinct DTO, entity, domain, and
  UI models.
- Keep MangaUpdates identifiers as `Long`.
- Keep Paging 3 for search, a 25-record request page, and the narrow
  `RemoteMediator` experimental opt-in.
- Keep the first version in one app module with a manual `AppContainer`; add
  modules or Hilt only with concrete complexity or build evidence.
- Keep stable Navigation 3 and stable adaptive window information with the
  explicit two-pane host. Do not adopt alpha adaptive navigation or
  experimental pane scaffolds for convenience.
- Keep Core 1.18.0, Lifecycle 2.10.0, Coil 3.4.0, Kotlin 2.3.21, and AGP 8.13.2
  together unless a documented compatible toolchain migration is planned and
  verified through Context7 and primary release notes.
- Keep CI actions immutable by full commit SHA and re-audit the official release
  and security documentation before changing those pins. Retain the basic
  Gradle cache provider unless a deliberate, documented licensing decision
  changes it.
- Reserve WorkManager for durable operations; use ordinary coroutines for
  foreground search and detail refresh.
- Superseded on 2026-12-23: signing in was implemented at the owner's request
  with a token field name from another client, and without Tink. Plan 002 has the
  reasons.
- Never store the MangaUpdates password or log credentials, tokens,
  authorization headers, cookies, request/response bodies, or account data.
- Do not add destructive Room migration fallback. Export and test every future
  schema transition.
- Never claim a build or test passed unless the exact command actually ran and
  succeeded; compiled instrumented tests are not passed instrumented tests.
