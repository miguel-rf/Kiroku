# Releasing

The pipeline publishes a new version by itself. Nobody has to build or upload anything.

## Publish a version

1. In `app/build.gradle.kts`, set the new `versionName` and raise `versionCode` by one.
2. In `CHANGELOG.md`, add a heading with exactly that version, such as `## 0.2.0`, and write
   below it what is new. This becomes the text of the release.
3. Open a pull request. The version has no release yet, so the pipeline also signs the
   finished app and tries it out.
4. Merge it. The run on `main` repeats every check and then publishes the release. This takes
   about 20 minutes. When a check fails, nothing is published.

A merge that leaves the version as it is publishes nothing. If a run fails for a reason
outside the code, such as a download that broke off, open it and choose **Re-run failed
jobs**.

## What happens to a new version

| Job | What it does |
| --- | --- |
| Host quality gate | Builds the app the way people get it, made small and fast by R8, and takes its notes from `CHANGELOG.md` |
| Sign the release build | Signs it, on a machine that has built nothing |
| Release check | Installs and uses the signed app with the newest Android and with Android 7. [TESTING.md](TESTING.md#release-check) says what it does there |
| Publish the release | Creates the release and its tag, only on `main`, and only after all the other jobs have passed |

## The signing key

Android installs a new version over an old one only when both are signed with the same key.
The key belongs to the owner of this repository and has to be created once, on a computer
that the owner trusts. `keytool` is a part of Java. It asks for a password:

    keytool -genkeypair -storetype PKCS12 -keystore kiroku.p12 -alias kiroku \
        -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Kiroku"

GitHub needs a copy, as two secrets under Settings, Secrets and variables, Actions:

| Secret | Value |
| --- | --- |
| `SIGNING_KEY` | The file `kiroku.p12`, turned into Base64 text |
| `SIGNING_PASSWORD` | Its password |

This turns the file into text and copies it, in PowerShell and on Linux:

    [Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\kiroku.p12")) | Set-Clipboard
    base64 -w0 kiroku.p12 | xclip -selection clipboard

Two rules:

- Keep the file and its password in a safe place outside GitHub as well. GitHub never shows
  a secret again, and without the key nobody can publish a version that installs over the
  ones before it.
- Never commit them, and never send them to anybody. Whoever has them can publish an app
  that Android takes for Kiroku.

Without the two secrets, every version gets a key of its own. It installs, but the next
version does not install over it, and its notes say so. The key can be added at any time.
People who have a version from before that have to uninstall it once, so the notes of the
first version with the key should say this too.

With only one of the two secrets, a pull request shows a warning, and `main` publishes
nothing until the other one is there.
