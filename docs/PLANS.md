# Kiroku living ExecPlans

This file defines how the numbered execution plans under `docs/plans/` are
used. It follows OpenAI's current guidance for long-running Codex work: an
ExecPlan is a self-contained, outcome-focused living document that a new agent
can execute with only the repository and that plan. The upstream convention is
the [OpenAI ExecPlan guide](https://developers.openai.com/cookbook/articles/codex_exec_plans).

## How to use these plans

Before implementation, read `AGENTS.md`, this file, the selected numbered plan,
and every repository file named by that plan. Start with the earliest plan whose
prerequisites are satisfied. Do not rely on a previous conversation or on facts
that are absent from the plan and working tree.

Keep the selected plan current while working. At every stopping point, update
its timestamped `Progress` checklist, record unexpected evidence under
`Unexpected discoveries`, record choices and rationale under `Decision log`,
and add an `Outcomes & Retrospective` entry at each major milestone. When the
plan changes, add a revision note at the bottom explaining what changed and why.
The plan must remain self-contained after every revision.

Every milestone must end in observable behavior and proportional verification.
Report only commands that actually ran. A compiled instrumented test is not a
passed instrumented test. Do not make production network calls from automated
tests. Use realistic fixtures, MockWebServer, fake clocks, controlled
dispatchers, temporary databases, and WorkManager's test facilities. The release
check is the one exception; plan 006 says why.

The checked-in `openapi.json` and official MangaUpdates documentation are the
only sources for endpoint and payload contracts. Do not scrape the website,
guess token fields, invent idempotency headers, or transfer assumptions from one
endpoint to another. Use the project-configured Context7 server before adding a
dependency or writing version-sensitive Room, Paging, Navigation, WorkManager,
DataStore, benchmark, or security code. When Context7 is incomplete, consult the
library author's primary documentation and record the fallback.

## Verified baseline

As of 2026-07-14, discovery, foundation work, and the public
search-to-series-details slice are complete on the host and provisioned Android
emulators. Twenty-eight JVM tests pass, lint has no findings, Room schema
version 1 is exported, and debug, Android-test, and minified unsigned release
APKs build. Four instrumented classes contain nine tests; the complete suite
passes on separate API 36 Pixel 2 and Pixel Tablet profiles and again on the
compact profile at 200% font scale. Manual evidence covers offline recovery,
process death, rotation/resize, Back, TalkBack, and large text. Plan 001
milestone 1 restored the owner-confirmed Git worktree at commit
`6d33474b79db5592bf4b6458e7e9ab54b50ddb23`. Milestone 2 documented persistent
SDK setup and added the pinned host workflow; Milestone 3 completed device and
accessibility validation; Milestone 4 completed the clean-checkout and hosted
baseline. Corrected commit `99f68c9cf73f3422bc3b138928899ea50701cb55`
passed all three jobs in
[run 29335569517](https://github.com/miguel-rf/Kiroku/actions/runs/29335569517).
The host job completed in 13m35s: Gradle reported `BUILD SUCCESSFUL in 13m 5s`
for 148 actionable tasks (138 executed, ten restored from cache), and the exact
lint plus three-APK verifier passed. The compact job measured 1080 px at 420 dpi
(411 dp),
finished all nine tests, and reported `BUILD SUCCESSFUL in 12m 23s`; the large
job measured 2560 px at 320 dpi (1280 dp), finished all nine tests, and reported
`BUILD SUCCESSFUL in 15m 28s`. Earlier hosted attempts exposed the runner SDK
command path, the emulator action's per-line script behavior, and lint output
drift from preinstalled newer platforms. Their narrow corrections are retained
in the workflow, checked-in device script, and lint policy. Plan 001 is complete;
its detailed evidence is embedded in that plan and `docs/PROJECT_STATE.md`.

The existing app is one Gradle application module, uses a manual `AppContainer`,
keeps Room as the source of truth, separates DTO/entity/domain/UI models, and
uses stable Navigation 3 plus an explicit adaptive two-pane layout. These
decisions remain in force unless a numbered plan records new evidence.

Update of 2026-12-23: the public features of plan 004, the navigation shell of
plan 005, and signing in and online lists of plans 002 and 003 are implemented.
`docs/PROJECT_STATE.md` section 0b has the evidence. Each plan lists what is left.
Later the same day every screen was redesigned with Material 3 Expressive, with
Android 7 as the new minimum. Section 0a of the same file has the evidence.

Update of 2026-12-24: the owner asked for a licence and a first release, so the part
of plan 006 that signs, tries out, and publishes a version was done ahead of the
rest. `docs/RELEASING.md` describes it.

Update of 2026-12-30: a page with all recent releases (plan 004), tools for lists and
marks for series on a list (plan 003), and comments, which no plan had foreseen. Section 0
of `docs/PROJECT_STATE.md` has the evidence.

## Plan order and dependencies

1. `docs/plans/001-reproducible-validation-baseline.md` restored a trustworthy
   source-control/build/device validation baseline and added CI. Completed on
   2026-07-14; retain it as the validation baseline for later plans.
2. `docs/plans/002-authentication-secure-session.md` implements login, secure
   session restoration, expiry, and logout. Implemented on 2026-12-23. The owner
   signed in with a real account on 2026-12-24. Changing a list with it is what
   remains to be tried.
3. `docs/plans/003-library-offline-sync.md` implements lists, progress, the Room
   outbox, and durable WorkManager synchronization. The online part was
   implemented on 2026-12-23. The outbox remains and needs database version 3.
4. `docs/plans/004-releases-background-refresh.md` implements cached releases
   and durable refresh. Following series and alerts were implemented on
   2026-12-23.
5. `docs/plans/005-settings-adaptive-accessibility.md` adds the complete app
   shell, preferences, cache controls, licences, and accessibility/adaptive
   polish. It assumes plans 002 through 004 have established their routes and
   repositories.
6. `docs/plans/006-production-hardening-release.md` performs migration,
   security, performance, baseline-profile, macrobenchmark, release, and
   clean-checkout hardening. Execute it last.

The next step is the offline part of plan 003. It waited until somebody had signed in
with a real account.

Plans 003 and 004 must not both change the Room version from the same baseline.
If releases are implemented before library work because authentication remains
blocked, the executing agent must update both plans' database-version numbers
and migration chain before editing Room. The invariant is one sequential schema
history with an exported JSON file and migration test for every transition.

## Completion rule

The project is complete only when all six plans have no remaining implementation
items, their acceptance behavior has been demonstrated, all available quality
gates pass from a clean checkout, device tests have actually run on compact and
large layouts, and any unavoidable limitation is explicitly documented rather
than reported as a pass.

Revision note (2026-07-14): Created the living-plan convention and ordered index
from the verified Phase 2 repository state. Later the same day, recorded Plan
001 milestone 1's verified Git restoration, then Milestone 2's persistent SDK
instructions, pinned host workflow, and successful clean-candidate gate without
claiming an unpublished GitHub-hosted result. Later recorded Milestone 3's
green compact/large automated suites and complete manual accessibility/resilience
matrix while keeping hosted CI as an explicit closing requirement. No
production application implementation was changed. Later recorded the complete
candidate's green fresh-checkout host/compact/large gates, its publication, and
the first hosted run's pre-test SDK command-path failure. The narrow correction
is based on the exact runner-image manifest. Later recorded the second run's
successful SDK/emulator setup, per-line action-script failure, and checked-in
single-command correction. Later recorded both green device jobs and the host
lint-report mismatch in the next run, the narrow runner-image-dependent lint
correction, and the final all-green host/compact/large matrix at immutable
commit `99f68c9cf73f3422bc3b138928899ea50701cb55` in run `29335569517`.
Plan 001 is complete with no remaining work.

Revision note (2026-12-23): Updated the order and the next step after signing in,
online lists, following, and alerts were implemented. Later recorded the redesign.

Revision note (2026-12-24): Recorded the licence and the first release, and the one
exception to the rule about network calls. Later the same day, recorded that signing in
works with a real account.
