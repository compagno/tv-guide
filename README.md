# TV Guide

Personal Android app to track TV shows and movies across streaming services (Netflix, HBO, Apple TV+, Prime Video, Disney+, Hulu), see what is new, and get suggestions. Dark, poster-driven, Netflix-style layout. Single user, no accounts, **no API keys**.

## What it does (Home feature)
- **Scan on open**: fetches top shows (TVmaze) or movies (Cinemeta) for the current section. Scans use the saved filters, run on Wi-Fi only, and a request is not repeated within 24h. On mobile data the saved data is shown with an "Offline" line.
- **TV Shows / Movies** are separate sections with the same layout. Movies have no service filter (genre only).
- **Top order**: TV shows are ranked by TVmaze popularity, then rating, then newest premiere. Ended shows, shows that have not premiered yet and shows without a premiere date are hidden from Top, the hero banner and Suggested, but are still found by search. Movies keep Cinemeta's order.
- **Hero banner, Favourites, Suggested for you, Top** carousels (max 12 items, "See all" shows everything). Search field and collapsible filters (saved on the device).
- **Favourites** (heart, with Undo). My List shows episode info: NEW (aired within 7 days), RECENT (8-30 days), coming soon.
- **New-episode notifications** (always on, daily background check on Wi-Fi). Turn them off in Android settings if you do not want them.
- Back-to-top arrow appears when scrolled far down. Layouts adapt to phones, tablets, portrait and landscape.

## How it is built
Kotlin, Jetpack Compose (Material 3), single activity, MVVM + repositories.
Hilt (DI), Room (saved titles, scan log, favourites), DataStore (filters and section), Retrofit + OkHttp (network, JSON read by hand with kotlinx.serialization), Coil (images), WorkManager (new-episode check).
Tests: JUnit 4, coroutines-test, Turbine, Robolectric (Room).

## Project structure
```
app/src/main/java/com/tvguide/app/
  MainActivity.kt, TvGuideApplication.kt   entry points (window size, permissions, WorkManager setup)
  domain/                                  plain Kotlin rules, no Android - the core of the app
    model/                                 Title, Filters, EpisodeInfo ...
    scan/                                  ScanPlanner (what to fetch), ScanPolicy (24h + Wi-Fi rules), ScanTitles (runs a scan)
    favourites/  suggest/  hero/           favourites + undo, suggestions, hero selection
    episodes/                              new/recent/upcoming logic and the texts shown
    notify/                                NewEpisodeChecker (which alerts to send)
  data/
    remote/                                TVmaze + Cinemeta parsing, Retrofit APIs
    local/                                 DataStore (filters), db/ Room (cache, scan log, favourites)
    system/                                Wi-Fi check
  work/                                    background worker + notifications
  di/AppModule.kt                          Hilt wiring (read this to see how everything connects)
  ui/
    theme/                                 colours, typography, spacing, layout sizes (one place)
    components/                            reusable pieces: PosterCard, HeroBanner, filters, skeletons ...
    home/                                  HomeViewModel, HomeUiState, HomeScreen, See all / My List screens
    TvGuideApp.kt                          navigation (Home, My List), snackbar, bottom bar / rail
app/src/test/                              unit tests (see below)
docs/designs/                              approved mockups and design-system.md (source of truth for the look)
```
Key places: scan rules in `domain/scan`, screen state in `ui/home/HomeViewModel.kt`, look in `ui/theme/Theme.kt`.

## Set up, run, test (no keys needed)
Requirements: JDK 17 and the Android SDK (`local.properties` with `sdk.dir=...`, or `ANDROID_HOME`). Android Studio is optional.
```
./gradlew testDebugUnitTest      # run all tests
./gradlew assembleDebug          # build the APK
```
`assembleDebug` creates `tvguide-1.0-debug.apk` (the number is the single `appVersionName` in `app/build.gradle.kts`, used for both the version and the file name) in `app/build/outputs/apk/debug/` and also copies it to `release/tvguide-1.0-debug.apk` (folder is git-ignored).
Install on a phone with USB debugging: `adb install -r release/tvguide-1.0-debug.apk`
(or copy the file to the phone and open it; allow "install unknown apps" once).
Notes: on first start the app asks for notification permission (Android 13+). Scans only run on Wi-Fi.

## Tech stack

| Technology | What it's used for | Why |
|---|---|---|
| Kotlin | All app code | Android's primary language; concise and null-safe. |
| Jetpack Compose (Material 3) | The whole UI: carousels, hero banner, animations | Declarative UI makes poster-driven, animated screens easy to build and adapt to any screen size. |
| MVVM + Repository | App architecture (screens → ViewModels → repositories → data) | Keeps UI, logic and data separate, so each part is easy to test. |
| Room | Local database for tracked titles and cached results | Works offline and survives restarts; avoids re-fetching data. |
| DataStore | Saves filter choices and settings | Simple, safe on-device storage for small preferences. |
| Retrofit + kotlinx.serialization | Calls web APIs and parses the JSON | Standard, light way to turn API responses into Kotlin objects. |
| TVmaze API | TV show data: schedules, episodes, networks | Free and needs no API key or sign-up. |
| Cinemeta API | Movie catalogue data | Free and needs no API key (unofficial, so streaming-service info is limited). |
| Coil | Loads and caches poster images | Built for Compose and lightweight. |
| Hilt | Dependency injection (supplies classes with what they need) | Less boilerplate and makes swapping in fakes for tests easy. |
| WorkManager | Background checks for new episodes and notifications | Reliable scheduled work, even when the app is closed. |
| JUnit, MockK, Turbine, Compose UI tests | Unit, Flow and UI testing | Lets us write tests first (TDD) and catch regressions early. |

## How AI is used in this project
The project is built by a team of AI agents (Claude Code subagents defined in `.claude/agents/`), coordinated by a "general manager" session:
- **designer** - mockups and visual sign-off
- **developer** - test-first implementation on feature branches, keeps this README current
- **code-reviewer** - reviews tests and code before commits
- **qa** - tests each feature branch before it is merged
- **brainstormer** - discusses new feature ideas with the owner

## How a feature gets built

![How we build: design, build and ship phases with the QA issues loop](docs/workflow.png)

The general manager (the main Claude session) coordinates every hand-off, relays every agent question to the owner and always offers a suggested answer. Agents never talk to the owner directly.

**Phase 1 - Design**
1. The brainstormer shares feature ideas, but only when the owner asks. Ideas are not approved until the owner says so.
2. The owner picks an idea or request and gives the go-ahead.
3. The designer produces mockups (phones, tablets, portrait and landscape) in `docs/designs/<feature>/`.
4. The owner approves or sends feedback back to the designer. Once approved, the design is recorded in `docs/designs/APPROVED.md`.

**Phase 2 - Build** (always on a feature branch, never on `main`)
1. The developer creates `feature/<name>` from `main`.
2. Tests first (TDD): the developer writes failing tests, guarding against common AI mistakes (see the test checklist in `CLAUDE.md`).
3. The code reviewer checks the tests before any feature code is written (max 3 reviews).
4. The developer builds the feature until all tests pass.
5. The designer signs off that the build matches the design on all screen sizes. If not, the developer fixes it and the designer checks again.

**Phase 3 - Ship**
1. The code reviewer reviews the code. The developer fixes what is asked and the reviewer rechecks (max 3 rounds).
2. When approved, the developer commits on the feature branch with a simple message.
3. QA tests the committed branch (build, tests, live data).
4. On a pass, the developer pushes the feature branch to GitHub.
5. The owner creates the pull request, does a final review, installs and tests the APK, and gives feedback or the next idea.

**Phase 3b - QA issues**
If QA flags a problem, the manager double-checks it first: design issues go to the designer and code issues to the code reviewer. Unconfirmed issues are dismissed. Confirmed issues go to the developer to fix (max 1 rejection), then the designer signs off again. If it is still unresolved, the owner decides, with a suggested answer. Full rules are in `CLAUDE.md`.

Note: the saved title cache is never pruned (it only grows slowly; acceptable for one user).

Note: TVmaze calls Apple TV+ simply "Apple TV" (and HBO Max "HBO Max"); the app maps these names to the Apple TV+ and HBO filters.
