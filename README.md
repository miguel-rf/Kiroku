<p align="center">
  <img src="docs/images/icon.svg" width="96" height="96" alt="">
</p>

<h1 align="center">Kiroku</h1>

<p align="center">
  An unofficial <a href="https://www.mangaupdates.com/">MangaUpdates</a> app for Android.<br>
  Find series, hear about new chapters, and keep your reading lists.
</p>

<p align="center">
  <a href="https://github.com/miguel-rf/Kiroku/actions/workflows/ci.yml?query=branch%3Amain"><img src="https://img.shields.io/github/actions/workflow/status/miguel-rf/Kiroku/ci.yml?branch=main&label=build&labelColor=1B4965" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-7%20or%20newer-006493?labelColor=1B4965&logo=android&logoColor=white" alt="Android 7 or newer">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-006493?labelColor=1B4965&logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">
  <img src="https://img.shields.io/badge/Material%203-Expressive-006493?labelColor=1B4965&logo=materialdesign&logoColor=white" alt="Material 3 Expressive">
</p>

<p align="center">
  <a href="#what-it-does">What it does</a> ·
  <a href="#get-the-app">Get the app</a> ·
  <a href="#privacy">Privacy</a> ·
  <a href="#build-it-yourself">Build it yourself</a> ·
  <a href="#how-it-works">How it works</a>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/phone-dark.webp">
    <img src="docs/images/phone-light.webp" alt="Four screens on a phone: Discover, the page of a series, followed series with new chapters, and a reading list">
  </picture>
</p>

> [!NOTE]
> Kiroku is a catalogue and a tracker, not a manga reader. It does not download or
> show chapters. The data comes from MangaUpdates, which is not affiliated with Kiroku.

## What it does

**Without an account**

- **Discover** what is trending, most read, top rated, or new. Or browse by genre, tag,
  year, and magazine.
- **Search** by title, with filters and sorting. Results and the series pages you have
  opened also work offline.
- **Read up on a series:** description, votes, popularity, release history, and reviews,
  where to read it officially, where its anime starts and ends, and what to read next.
- **Follow** a series and get a notification when a new chapter is out.
- **See everything** an author or a publisher has made.

**With a MangaUpdates account**

- **Keep your reading lists**, with a +1 button for chapters and your own scores.
- **Move** series between lists, or paste up to 100 titles to add them all at once.

**On your device**

- Phones and tablets. Wide screens show a list and a series side by side.
- Light and dark, in the colours of your wallpaper on Android 12 and newer.
- Every control has a name for screen readers, and text can grow to 200%.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/tablet-dark.webp">
    <img src="docs/images/tablet-light.webp" alt="A tablet with the followed series on the left and the page of the selected series on the right">
  </picture>
</p>

Adult titles stay hidden until you turn them on in the settings. Series in genres that
sexualise minors never appear in searches and lists, and their pages do not open,
whatever the settings say.

## Get the app

There is no finished release yet, only test builds. You need Android 7 or newer, and a
GitHub account for the download.

1. Open the [successful builds](https://github.com/miguel-rf/Kiroku/actions/workflows/ci.yml?query=branch%3Amain+is%3Asuccess)
   and choose the one at the top.
2. Scroll down to **Artifacts** and download `app-debug.apk`. GitHub keeps it for 14 days.
3. Open the file on your phone. Android asks you to allow installs from the app that you
   open it with.

> [!IMPORTANT]
> Every test build is signed with a different key, so Android refuses to install one over
> another. Uninstall the old one first. This deletes the series you follow in it.

### Good to know

- Signing in was tested against a local server, not yet with a real MangaUpdates account.
- Reading lists need a connection. A change that cannot be sent is undone.
- Kiroku looks for new chapters about every six hours. Android can delay this to save
  battery.
- Signing out affects this device only, because MangaUpdates has one session per account.
- A hidden title can still appear by name in recommendations and on publisher pages.
  MangaUpdates does not say there which genres it has.

## Privacy

- Kiroku talks to MangaUpdates and to nobody else. There are no ads, no tracking, and no
  server of its own.
- Your password is sent once to sign in and is never saved. The session you get for it is
  encrypted with a key that stays inside your phone, and is left out of backups.
- The series you follow, your recent searches, and saved pages stay on your phone. If you
  use Android's backup, they are part of it.
- The only permission it asks for is to show notifications, when you follow a series.

[docs/SECURITY.md](docs/SECURITY.md) has the details.

## Build it yourself

You need JDK 17 and the Android SDK with Platform 37.1 and Build Tools 36.0.0. An API key
is not needed.

```sh
git clone https://github.com/miguel-rf/Kiroku.git
cd Kiroku
./gradlew assembleDebug
```

The app is then in `app/build/outputs/apk/debug/`. [docs/BUILDING.md](docs/BUILDING.md)
explains how to set up the SDK, and [docs/TESTING.md](docs/TESTING.md) how to run the
checks.

## How it works

```mermaid
flowchart LR
    screens["Screens<br>(Compose)"] -- actions --> models[ViewModels]
    models -- state --> screens
    models <--> repositories[Repositories]
    repositories <--> room[("Database<br>(Room)")]
    repositories <--> api["MangaUpdates<br>API"]
    worker["Check for new chapters<br>(WorkManager)"] --> repositories
    worker --> alerts[Notifications]
```

Search results and series pages are always read from the database on the phone and
refreshed from MangaUpdates, which is why they also work offline. Rankings, reviews, and
reading lists are loaded when you open them.

| Part | Built with |
| --- | --- |
| Screens | Jetpack Compose, Material 3 Expressive, Navigation 3 |
| Database and long lists | Room, Paging |
| Network | Retrofit, OkHttp, kotlinx.serialization |
| Covers | Coil |
| Background check | WorkManager |
| Tests | JUnit, Robolectric, MockWebServer, Turbine, Compose UI tests |

GitHub Actions checks every change: formatting, unit tests, lint, a release build, and
tests on a phone, a tablet, and a phone with Android 7. Each run also keeps pictures of
every screen. The ones on this page come from there, with made-up series and covers.

## Documentation

| Page | What it is about |
| --- | --- |
| [Architecture](docs/ARCHITECTURE.md) | How the code is organised, and the design system |
| [API notes](docs/API_NOTES.md) | What MangaUpdates offers, and where its contract is unclear |
| [Security](docs/SECURITY.md) | Passwords, sessions, and what is never logged |
| [Building](docs/BUILDING.md) | Setting up the SDK and building the app |
| [Testing](docs/TESTING.md) | The checks, the test devices, and the pictures |
| [Dependencies](docs/DEPENDENCIES.md) | Every library, its version, and why it is there |
| [Plans](docs/PLANS.md) | What comes next, such as reading lists that work offline |
| [Project state](docs/PROJECT_STATE.md) | What was checked, and what was not |

## Credits

Series data and covers come from [MangaUpdates](https://www.mangaupdates.com/). The icons
are [Material Symbols](https://fonts.google.com/icons) by Google, under the Apache License
2.0. *Kiroku* (記録) is Japanese for "record".
