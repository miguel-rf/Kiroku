# Security

## Threat model

Kiroku handles a MangaUpdates username, password during login, bearer session
token, account metadata, and private reading-list state. The primary risks are
credential retention, token disclosure through storage or logs, request
interception on compromised networks, accidental backup, and sensitive data
appearing in diagnostics.

The app does not handle manga files, payments, or its own server credentials.

## Implementation checkpoint

`network_security_config.xml` disables cleartext on every supported version of
Android. OkHttp uses finite timeouts, release builds omit HTTP logging, and
debug builds use BASIC metadata logging with Authorization, Cookie, and
Set-Cookie redaction. Request and response bodies are never logged.

Signing in exists since 2026-12-23. It was tested against a local server and, for
the encrypted store, on emulators. On 2026-12-24 the owner signed in with a real
account. API_NOTES.md names the one login field that comes from another client and
not from the contract.

## Network

- All production API and image URLs must use HTTPS.
- Cleartext traffic is disabled in `network_security_config.xml`, which every
  supported version of Android reads.
- The same file lets the app trust one more root certificate, and only for
  mangaupdates.com: ISRG Root X1 of Let's Encrypt, which vouches for MangaUpdates.
  Android has contained it since 7.1.1. Without it, Android 7.0 refused every
  connection. It is valid until June 2035. Its SHA-256 fingerprint is
  `96bcec06264976f37460779acf28c5a7cfe8a3c0aae11a8ffcee05c0bddf08c6`.
- OkHttp uses finite connect, read, write, and call timeouts.
- Release builds have no HTTP logging interceptor.
- Debug logging is BASIC metadata only. Authorization, Cookie, and Set-Cookie
  headers are explicitly redacted; request and response bodies are never logged.
- Interceptors never log or stringify token-store values.
- The token is passed to each request that needs it as an argument. There is no
  interceptor that could add it to any other request or to an image download.
- Two public requests carry it as well while somebody is signed in: searches, which
  rankings and browsing are too, and the list of new releases. MangaUpdates then says
  which of the series are on the member's lists. It can tell from this who searches for
  what, as it can when a member uses the website.
- A 401 ends the session on this device and is never retried. Rating requests
  are the exception, because they also answer 401 for a missing role.
- Links open in the browser and only with https. Links to official publishers
  that are written with http are changed to https.

Certificate pinning is not planned initially. Pinning without an operational
backup/rotation channel can create an avoidable outage and is not required by
the API documentation.

## Credentials and token lifecycle

The password lives in the text field of the sign-in form and in the one request
that carries it. It is not part of the ViewModel state, and it is deliberately
not saveable, so rotating the device clears it. The request and session classes
are not data classes, so printing them shows neither password nor token.

`KeystoreSessionStore` keeps the user name and the token in the shared
preferences file `secure_session.xml`:

- the token is encrypted with AES-GCM and a key that the Android Keystore
  generates and never releases;
- each save uses a new initialisation vector, which is stored with the text;
- anything that cannot be decrypted is deleted and means "signed out";
- both backup rule files exclude the preferences file.

The platform API is used directly instead of Tink. One value with one key needs
no keyset or rotation, and the Jetpack security library that wrapped this is
deprecated. Google's Keystore documentation describes the same calls.

Signing out deletes the stored session and sends nothing. MangaUpdates has one
session per account, so ending it on the server would also sign the user out of
the website. The server's copy stays valid until it expires or the user signs
out there.

## Local data

Reading lists, reviews, comments, and votes are kept in memory only. The database holds
the catalogue cache, recent searches, and the series followed on this device. For series
that a signed-in member has seen, it also holds the number of the list they are on and the
last chapter read. Signing in or out deletes that. The database is part of Android backups,
so what a user follows survives a new phone. On the new phone nobody is signed in, so what
the backup says about lists is not shown there, and the next sign-in deletes it. The
database is sandboxed but not encrypted; the session token is, because it grants remote
access.

## Permissions and background work

- `POST_NOTIFICATIONS` is asked for when the user follows a first series, not at
  launch. Following works without it.
- WorkManager adds `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, and
  `FOREGROUND_SERVICE` to the packaged manifest.
- The background check reads the public release list. It carries no token and
  does not tell the server which series are followed.
- A tapped notification opens the app through an immutable intent with a series
  identifier. The identifier is checked before use, because any app can start
  the exported launcher activity.

## Releases

The key that signs releases belongs to the owner of the repository. RELEASING.md says how
to create and keep it. GitHub has a copy in two secrets:

- Only the job that signs gets them. It runs on a new machine that has not run any plugin,
  library, or test, and deletes the key when it is done.
- GitHub gives no secrets to pull requests from other people's copies of the repository.
  Their builds are signed with a key made for the moment.
- Only the job that publishes may change something on GitHub, and it runs only on `main`.

Signing keys are listed in `.gitignore`, so that nobody commits one by mistake.

## Diagnostics

Development errors retain exception causes in memory. User-visible messages are
localized categories, never raw server bodies or exception messages. Tests use
obviously fake credentials and assert that loggable request representations do
not contain them.

Security issues should be reported privately to the maintainers. Real
credentials, tokens, production response dumps containing account data, and
local keystore files must never be committed.

## Development documentation tooling

The repository pins Context7 MCP 3.2.3 in .codex/config.toml rather than
executing an unbounded latest package. The server exposes documentation lookup
tools only and defaults to automatic read-only tool approval. An optional
CONTEXT7_API_KEY is accepted only from the host environment and is never stored
in project files. Context7 is not part of the Android application or its
runtime dependency graph.

The complete Context7 security and dependency audit is recorded in
DEPENDENCIES.md. Its section on Tink describes the plan of 2026-07-13; the
decision above replaced it.
