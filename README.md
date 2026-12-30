<p align="center">
  <img src="docs/images/icon.svg" width="96" height="96" alt="">
</p>

<h1 align="center">Kiroku</h1>

<p align="center">
  An unofficial <a href="https://www.mangaupdates.com/">MangaUpdates</a> app for Android.<br>
  Find series, hear about new chapters, and keep your reading lists.
</p>

<p align="center">
  <a href="https://github.com/miguel-rf/Kiroku/releases/latest"><img src="https://img.shields.io/github/v/release/miguel-rf/Kiroku?label=release&labelColor=1B4965&color=006493" alt="Newest release"></a>
  <a href="https://github.com/miguel-rf/Kiroku/actions/workflows/ci.yml?query=branch%3Amain"><img src="https://img.shields.io/github/actions/workflow/status/miguel-rf/Kiroku/ci.yml?branch=main&label=build&labelColor=1B4965" alt="Build status"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licence-GPL--3.0-006493?labelColor=1B4965" alt="Licence: GPL-3.0"></a>
  <br>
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
    <img src="docs/images/phone-light.webp" alt="Four screens on a phone: Discover, new releases, the page of a series, and a reading list">
  </picture>
</p>

> [!NOTE]
> Kiroku is a catalogue and a tracker, not a manga reader. It does not download or
> show chapters. The data comes from MangaUpdates, which is not affiliated with Kiroku.

## What it does

**Without an account**

- **Discover** what is trending, most read, top rated, or new. Or browse by genre, tag,
  year, and magazine.
- **See what came out** today and on the days before.
- **Search** by title, with filters and sorting. Results and the series pages you have
  opened also work offline.
- **Read up on a series:** description, votes, popularity, release history, reviews, and
  comments, where to read it officially, where its anime starts and ends, and what to read
  next. Spoilers stay covered until you tap them.
- **Follow** a series and get a notification when a new chapter is out.
- **See everything** an author or a publisher has made.

**With a MangaUpdates account**

- **Keep your reading lists**, with a +1 button for chapters and your own scores. Sort
  them, for example by unread chapters, search in them, and make lists of your own.
- **Move** series between lists, or paste up to 100 titles to add them all at once.
- **Notice what you know:** searches, rankings, and new releases mark the series that are
  on your lists.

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

You need a phone or tablet with Android 7 or newer.

1. Open the [newest release](https://github.com/miguel-rf/Kiroku/releases/latest) on it and
   download the file that ends in `.apk`.
2. Open the file. Android asks you to allow installs from the app that you open it with.

A newer version installs over the one you have. If Android refuses that, the release notes
say why, and you have to uninstall the old version first. This deletes the series you follow
in it.

### Good to know

- Reading lists need a connection. A change that cannot be sent is undone.
- MangaUpdates keeps the order of a list, so sorting it changes the website as well.
- Kiroku looks for new chapters about every six hours. Android can delay this to save
  battery.
- Signing out affects this device only, because MangaUpdates has one session per account.
- A hidden title can still appear by name in recommendations and on publisher pages, and
  for a moment among the new releases. MangaUpdates does not say there which genres it has.

## Privacy

- Kiroku talks to MangaUpdates and to nobody else. There are no ads, no tracking, and no
  server of its own.
- Your password is sent once to sign in and is never saved. The session you get for it is
  encrypted with a key that stays inside your phone, and is left out of backups.
- While you are signed in, your searches and the page with new releases carry that session.
  Only then does MangaUpdates say which of the series are on your lists.
- The series you follow, your recent searches, and saved pages stay on your phone, and until
  you sign out also which series are on your lists. If you use Android's backup, they are
  part of it.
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
refreshed from MangaUpdates, which is why they also work offline. Rankings, new releases,
reviews, comments, and reading lists are loaded when you open them.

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
every screen, and [a test build](docs/TESTING.md#test-builds) that you can install.

The pictures on this page were taken there as well, with real series and covers from
MangaUpdates. The rankings, the choice of new releases, the followed series, and the reading
list in them are examples.

## Documentation

| Page | What it is about |
| --- | --- |
| [Architecture](docs/ARCHITECTURE.md) | How the code is organised, and the design system |
| [API notes](docs/API_NOTES.md) | What MangaUpdates offers, and where its contract is unclear |
| [Security](docs/SECURITY.md) | Passwords, sessions, and what is never logged |
| [Building](docs/BUILDING.md) | Setting up the SDK and building the app |
| [Testing](docs/TESTING.md) | The checks, the test devices, the pictures, and test builds |
| [Releasing](docs/RELEASING.md) | How a new version is published, and the key that signs it |
| [Dependencies](docs/DEPENDENCIES.md) | Every library, its version, and why it is there |
| [Plans](docs/PLANS.md) | What comes next, such as reading lists that work offline |
| [Project state](docs/PROJECT_STATE.md) | What was checked, and what was not |
| [Changelog](CHANGELOG.md) | What is new in each version |

## Credits

Series data and covers come from [MangaUpdates](https://www.mangaupdates.com/). The covers
belong to their publishers, also those in the pictures on this page. The icons are
[Material Symbols](https://fonts.google.com/icons) by Google, under the Apache License 2.0.
*Kiroku* (記録) is Japanese for "record".

## Licence

© 2026 miguel-rf. Kiroku is free software under the
[GNU General Public License 3.0](LICENSE): you may use, change, and share it. Whoever gets
it from you has the same rights, also to the source code. It comes without any warranty.

The app lists the licences of the software in it under Settings, Licences. The file
`openapi.json` describes the API of MangaUpdates and belongs to them.
