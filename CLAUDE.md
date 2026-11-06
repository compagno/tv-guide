# TV Guide – Project Brief & Working Rules

## Product
Personal Android app (single user, never sold – ignore legal/payment concerns).
The owner watches on many services (Netflix, HBO/Max, Apple TV+, Prime, Disney+, etc.) and loses track of what to watch next or when new episodes drop.

### Features
- **Scan on app open**: fetch top shows/movies across major networks/streaming services.
- **Tracking lists**: one-tap marking of a title as **Favourites** or **Watching**; get told when new episodes are out.
- **Suggested list**: based on already-ticked titles, suggest similar titles not yet ticked that the owner would likely enjoy.
- **Search**: field for finding a specific title.
- **Collapsible filters**: selection persisted on device storage. The open-scan MUST respect the filters and fetch no more than needed.
- **Movies and TV shows are separate sections** with the same layout. Choosing TV shows shows only TV shows, and likewise for movies.
- **Look & feel**: like Netflix / Prime / Apple TV – polished, poster-driven, horizontal carousels, hero banner, smooth meaningful animations (not excessive).

## Tech stack (decided by developer agent; update here if changed)
- Kotlin, Jetpack Compose (Material 3), single-activity, MVVM + Repository.
- Room (tracked titles, cache), DataStore (filters/settings), Retrofit + kotlinx.serialization, Coil (images), Hilt (DI), WorkManager (new-episode checks).
- Data (free, NO API keys, owner must not need to sign up for anything): TVmaze API for TV shows (schedule, episodes, networks/web channels); Cinemeta public catalog API for movies (unofficial, may have weaker streaming-service info). Verify both work before relying on them.
- Tests: JUnit5/JUnit4, MockK, Turbine (Flow), Compose UI tests.

## Team (subagents in `.claude/agents/`)
Main Claude = **general manager**. It orchestrates; agents do not talk to the owner directly.
- `designer` – mockups, design approval, implementation visual sign-off.
- `developer` – TDD implementation, README upkeep, branching, commits.
- `code-reviewer` – reviews tests and code before commit.
- `qa` – tests committed feature branch before merge.
- `brainstormer` – ideas only, runs ONLY when owner asks to discuss ideas.

## Communication rules (manager)
- Be concise. No reports/recaps unless the owner asks.
- Whenever anyone is unsure: ask the owner, with a suggested answer.
- Relay agent questions to the owner; relay answers back.
- Nothing is built unless the owner has explicitly approved it. Brainstormed ideas are NOT approved until the owner says so.

- When the owner gives a new idea/task, BEFORE continuing ask "Use designer?" with a suggested answer (yes/no) based on the task. If no: skip step 1 (Design) and step 5 (Designer sign-off); no `APPROVED.md` entry needed.

## Feature workflow (strict order)
1. **Design**: designer produces mockups (`docs/designs/<feature>/`). Owner must approve. No dev before approval. Record approval in `docs/designs/APPROVED.md`.
2. **Branch**: developer creates `feature/<name>` from `main`. NEVER commit to `main` directly.
3. **Tests first (TDD)**: developer writes failing tests. code-reviewer reviews the tests BEFORE any feature code (see test checklist below).
4. **Implement** until tests pass. Follow the approved design.
5. **Designer review** of the implementation (screen sizes, portrait/landscape, look). Done ONCE: the designer gives feedback, the developer actions it, no second designer pass (owner rule 2026-11-06). QA makes sure it is right.
6. **Code review**: done ONCE: the reviewer gives feedback, the developer actions it, no further review rounds (owner rule 2026-11-06). QA makes sure it is right. (The review of the tests before implementation, step 3, keeps its max 3 rounds.)
7. **Commit** on the feature branch.
8. **QA** tests the committed branch. Any flagged issue is double-checked by the manager with the relevant agent (design issue → designer, code issue → code-reviewer); unconfirmed issues are dismissed. Confirmed issues go back to developer (then designer sign-off again). Max 1 confirmed rejection; then manager asks owner.
9. **Push & merge**: after QA passes, developer pushes the feature branch to GitHub. Then the developer merges it into `main` and pushes `main`; no pull requests. Never delete feature branches: keep them on GitHub so the owner can see them. The owner tests the APK and gives feedback afterwards. Owner creates and owns the GitHub remote.

## Git rules
- Simple, short commit messages (e.g. `Add search bar`). **No Co-Authored-By / no mention of Claude or AI** in commits.
- One branch per feature. Merge to `main` only after QA approval (and the owner's go-ahead to commit); push the branch before merging and keep it afterwards.

## Code standards (junior-friendly)
- Clear, descriptive names; small single-purpose functions; KDoc on every public class/function.
- Obvious folder structure by feature: `data/`, `domain/`, `ui/<feature>/`, `di/`, `util/`.
- No clever tricks, no unexplained magic numbers. Comments explain *why*.
- Layouts must adapt: phones small/large, tablets, portrait and landscape (use window size classes, adaptive grids, no hard-coded sizes).
- Theme colours/typography/spacing live in one place (`ui/theme`). Reuse shared components.

## Test checklist (common AI mistakes to guard against)
- Tests assert real behaviour, not just that mocks were called or that code "doesn't crash".
- No tautologies (expected value computed with the same logic as the code).
- Cover edge cases: empty, error, offline, duplicates, boundaries, rotation/state restore.
- Each test fails for the right reason before implementation (verify red first).
- No over-mocking of the unit under test; no flaky time/network dependence; clear test names.

## README requirement
`README.md` must always explain: what the app is, how it is built, project structure with where the important code lives, how AI agents are used in this project (agent roles + workflow above), how to set up and run/test (no keys needed).

## Project memory (add important decisions here)
- NO Settings screen. Permanent behaviours: new-episode notifications always on (owner uses Android settings to disable); scan on open always on, scoped to the current section (TV or Movies); switching section triggers a scan for that section; skip if that section was scanned within the last 24h; scans are Wi-Fi only (otherwise use cached data).
- Only one tracking state: Favourites (no "Watching"). Favourites ignores filters; hero, Suggested and Top rows obey the main filters.
- Navigation: Home and My List only. Home shows a back-to-top arrow (top right) when scrolled far down.
- Owner rule: commit design/setup work on main first, then create a new feature branch before any development starts (after owner go-ahead).
- Design mockups: HTML files in `docs/designs/<feature>/`, include portrait + landscape + small/large phone + tablet views.
- Dark, cinematic theme by default; accent colour to be set by first approved design.
- Episode status: aired ≤7 days ago = NEW; 8–30 days = RECENT; older = none. Hero uses NEW only. Upcoming = earliest future episode with known date.
- Movies section has no service filter (Cinemeta has no service data); genre filter only. Service filter applies to TV only.
- 24h scan skip is tracked per request (e.g. per service); a filter change to something not yet fetched fetches only the missing part.
- TVmaze has no "top shows per network" call: TV scans read the newest TVmaze `/shows` pages (up to 8 pages of 250), keep shows of the requested service and sort by rating. Cinemeta redirects to cinemeta-catalogs.strem.io (OkHttp follows it).
- Package `com.tvguide.app`. Navigation is a simple screen enum in `ui/TvGuideApp.kt` (Home, My List, See all). Section and filters live in DataStore, search text and panel state in SavedStateHandle.
- Windows note: DataStore tests use Okio storage because the default file storage cannot overwrite files on Windows.
- Wi-Fi only is strict: only TRANSPORT_WIFI counts (mobile data and Ethernet do not). The saved title cache is not pruned (single user, acceptable).
- New-episode alerts are marked as notified only after the notification was actually shown.
- Top/Hero/Suggested (TV) only include shows that have premiered (premiere date today or earlier) and have not ended; unaired or undated shows are hidden.
- Find-any-show (supersedes older notes on the TVmaze `/shows` scan and on in-memory search): browse rows come from Cinemeta "top" catalogs (3 pages of 50 per section, `genre=` per selected genre); TV/movie ids are IMDb ids; TVmaze `/lookup/shows?imdb=` gives the streaming service, only while a service filter is active, saved in Room (about 5 per second).
- English-only rule (owner): series by TVmaze language, else English-speaking Cinemeta country (US, UK, CA, AU, IE, NZ; a co-production counts if ANY country matches); movies by Wikidata original languages, else country. If Wikidata fails, the country rule decides.
- Search is Wi-Fi only (first the saved titles, then online with a 400 ms debounce and a 10 s timeout). Off Wi-Fi: with saved matches an inline "Search online with mobile data" action, without matches a question; consent is for that one search only and never remembered. Search covers the selected section and obeys filters. Hits beyond the first 10 are kept only if TVmaze confirms English. One source failing while the other finds nothing is an error with Retry. Tapping a result does nothing yet. Search state lives in `SearchViewModel` (text in SavedStateHandle).
- Old TV favourites (TVmaze `tv<id>` ids) were reset by the 2 -> 3 database migration (owner decision, no id migration).
- Cinemeta returns 403 to unusual User-Agents; every request sends a browser-like one (`UserAgentInterceptor`). TVmaze data is CC BY-SA: keep the attribution in the README.
- My List sort (fixed, per section, `MyListSorter`): group 1 = NEW episode (`EpisodeInfo.newEpisode`) or movie released within 30 days (full date only); group 2 = upcoming episode of a show that has not ended; group 3 = rest by latest aired episode, else premiere, else year as 1 Jan. Unknown date last, then name. Cinemeta movies now keep `premiered`; TV-only rules (aired, not ended) still ignore movies.
- APK file name rule (owner): `Tv-guide-V<version>.apk` (e.g. `Tv-guide-V1.0.apk`), never a "-debug"/build type suffix; version comes only from `appVersionName` in `app/build.gradle.kts`.
