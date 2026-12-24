# Building

## What you need

- JDK 17. Gradle itself comes with the project (`gradlew`).
- Android SDK Command-Line Tools, Platform 37.1, Build Tools 36.0.0, and platform-tools.
- To run the app: a device or emulator with Android 7 (API 24) or newer, and a connection
  to api.mangaupdates.com. The automated tests answer their requests themselves and need
  neither.

No API key is required for the public part of MangaUpdates. Never add account credentials
to project files.

## Set up the Android SDK

Android Studio can install the packages, or the official command-line tools can. Choose a
folder that no cleanup or restart empties. On Linux, that is usually `$HOME/Android/Sdk`:

    export ANDROID_HOME="$HOME/Android/Sdk"
    export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
    sdkmanager --licenses
    sdkmanager --sdk_root="$ANDROID_HOME" \
        "platform-tools" \
        "platforms;android-37.1" \
        "build-tools;36.0.0"

Put `ANDROID_HOME` and the `PATH` additions into the profile of your shell. On macOS and
Windows, set `ANDROID_HOME` to the folder that the SDK is in there.

Gradle reads `ANDROID_HOME` directly. If only the IDE has to know the folder, create a file
named `local.properties` with an absolute path such as `sdk.dir=/home/you/Android/Sdk`. Git
ignores that file, and it must not be committed.

These commands show whether a new checkout finds everything:

    java -version
    sdkmanager --list_installed
    ./gradlew --version

## Build

From the root of the repository:

    ./gradlew assembleDebug
    ./gradlew assembleRelease

The first command builds the app for trying it out. It installs next to a release, because
its application ID ends in `.debug`. The second one builds the smaller, optimised app
without a signature, which Android does not install until somebody signs it.
[RELEASING.md](RELEASING.md) says how a new version is signed and published.

[TESTING.md](TESTING.md) has the commands for the checks and says how the pipeline runs
them.
