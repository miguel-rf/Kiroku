# Kiroku

Kiroku is an unofficial Android catalogue and tracking client for
[MangaUpdates](https://www.mangaupdates.com/). It is designed for finding
series, reviewing catalogue metadata, managing MangaUpdates lists, and tracking
release information. It is not a manga reader and does not download or display
manga chapters.

MangaUpdates is not affiliated with or responsible for Kiroku. Catalogue data
is provided by MangaUpdates and is cached in accordance with its API acceptable
use policy.

## What it does

Without an account:

- **Discover**: trending, most read, top rated, and recently added series, and
  browsing by genre, tag, year, or magazine.
- **Search** by title, with filters and sorting. Results and details stay
  available offline.
- **Series pages** with description, popularity, votes per score, where the anime
  starts and ends, related and recommended series, official publishers with a link
  to their site, release history, and reviews.
- **Author and publisher pages** that list everything they made.
- **Following**: new chapters of the series you follow, in a list and as a
  notification.

With a MangaUpdates account:

- **My lists**: your reading lists, a +1 button for chapters, ratings, moving
  series between lists, and importing up to 100 pasted titles at a time.

Kiroku takes its colours from your wallpaper on Android 12 and newer. A setting
switches to its own blue, which older versions always use.

Adult titles are hidden until you turn them on in the settings. Series in genres
that sexualise minors are left out of searches and lists, and their pages do not
open, whatever the settings say.

## Project status

All of the above is implemented. Signing in and reading lists were tested against
a local server only and still have to be tried with a real account.
[docs/PROJECT_STATE.md](docs/PROJECT_STATE.md) has the exact evidence, and
[docs/PLANS.md](docs/PLANS.md) lists what is left.

## Prerequisites

- JDK 17; Gradle runs with the checked-in wrapper.
- Android SDK Command-Line Tools, Platform 37.1, Build Tools 36.0.0, and
  platform-tools.
- An Android device or emulator running API 24 (Android 7) or newer, which is also
  the oldest version that Kiroku supports.
- Network access to api.mangaupdates.com for live app use. Automated tests use
  deterministic local responses and do not require the production API.

No API key is required for public MangaUpdates operations. Account credentials
must never be added to project files.

### Persistent Android SDK setup

Install the SDK outside temporary directories so cleanups and restarts do not
remove the toolchain. Android Studio can manage the required packages, or the
official command-line tools can install them. On Linux, a typical persistent
location is `$HOME/Android/Sdk`:

    export ANDROID_HOME="$HOME/Android/Sdk"
    export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
    sdkmanager --licenses
    sdkmanager --sdk_root="$ANDROID_HOME" \
        "platform-tools" \
        "platforms;android-37.1" \
        "build-tools;36.0.0"

Persist `ANDROID_HOME` and the `PATH` additions in the shell profile used for
development. The usual SDK locations on macOS and Windows are also supported;
set `ANDROID_HOME` to the actual installation directory on that host.

Gradle reads `ANDROID_HOME` directly. As an IDE-only alternative, create an
untracked `local.properties` containing an absolute path such as
`sdk.dir=/home/you/Android/Sdk`. `local.properties` is intentionally ignored and
must not be committed. Confirm a new checkout can see the toolchain with:

    java -version
    sdkmanager --list_installed
    ./gradlew --version

## Build and test

From the repository root:

    ./gradlew assembleDebug
    ./gradlew testDebugUnitTest
    ./gradlew lintDebug
    ./gradlew spotlessCheck
    ./gradlew assembleRelease

The complete host quality gate, also used by continuous integration, is:

    ./gradlew spotlessCheck testDebugUnitTest lintDebug assembleDebug \
        assembleDebugAndroidTest assembleRelease --no-daemon --console=plain

When an emulator or device is available:

    ./gradlew connectedDebugAndroidTest

If more than one device is attached, select the intended target explicitly:

    ANDROID_SERIAL=emulator-5556 \
        ./gradlew connectedDebugAndroidTest --no-daemon --console=plain

Continuous integration also publishes pictures of every screen, taken on a phone
and a tablet, as artifacts of each run. They are the quickest way to judge a change
to the design. The authoritative test matrix and environment limitations are
recorded in [docs/TESTING.md](docs/TESTING.md).

## Architecture

Kiroku uses a single application module for the first production version.
Packages are split into core infrastructure, data coordination, and features.
Compose screens send actions to ViewModels; ViewModels expose immutable state;
repositories coordinate the MangaUpdates API and Room; and Room is the UI's
source of truth for cached catalogue data.

Search uses Paging only because the confirmed API can report at least 10,000
matches. A Room-backed RemoteMediator keeps paging, cancellation, refresh, and
offline behavior consistent. Series details are read from Room and refreshed
with a foreground coroutine.

Followed series are stored in Room too. A WorkManager job checks for new chapters
about every six hours while something is followed. Reading lists, reviews, and
other parts that are only useful online are not saved.

The screens follow Material 3 Expressive. Colours, type, rows, bars, and the other
shared parts live in `core/designsystem`, and a screen uses those before it draws
anything of its own.

Dependency injection uses a manual AppContainer. The graph is small, has
application-lifetime dependencies only, and does not justify Hilt.
See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## API and security

The confirmed API base URL is:

    https://api.mangaupdates.com/v1/

Only operations present in the checked-in OpenAPI contract are eligible for
implementation. Contract findings and unresolved inconsistencies are in
[docs/API_NOTES.md](docs/API_NOTES.md).

Public requests carry no credentials. The password exists only in the sign-in form
and in the request that carries it. The session token is encrypted with a key in
the Android Keystore and is left out of backups. Security decisions and logging
rules are in [docs/SECURITY.md](docs/SECURITY.md).

## Known limitations

- The API contract does not name the field that holds the session token. Kiroku
  reads the one another open source client uses. If MangaUpdates answers
  differently, signing in fails with a message and everything else keeps working.
- Reading lists need a connection. Changes made offline are not queued yet.
- Signing out affects this device only, because MangaUpdates has one session per
  account.
- New chapters are found when they are listed within about two days of their
  release date. Android can delay the background check to save battery.
- The API does not say which genres a recommended series or a publisher's titles
  have, so a hidden title can appear there by name. Its page still does not open.
- The attached Realme is authorized but can remain behind a dozing/locked
  surface, so local connected-test acceptance commands pin a known-interactive
  emulator with `ANDROID_SERIAL`.
- Context7 MCP 3.2.3 is pinned in the project configuration and has been used
  for version-sensitive library decisions. If first added while a Codex CLI or
  IDE session is already running, that session may need a restart for tool
  discovery. Verification results are reported rather than inferred.
