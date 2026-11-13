# TV Guide – Project Brief & Working Rules

## Product
Personal Android app (single user, never sold – ignore legal/payment concerns).
The owner watches on many services (Netflix, HBO/Max, Apple TV+, Prime, Disney+, etc.) and loses track of what to watch next or when new episodes drop.

### Features
- **Scan on app open**: fetch top shows/movies across major networks/streaming services.
- **Tracking lists**: one-tap **Like** or **Dislike** of a title (thumbs up / down) plus **Watch later**; get told when new episodes of Liked shows are out.
- **Suggested list ("Because you liked" rows)**: based on already-ticked titles, suggest similar titles not yet ticked that the owner would likely enjoy.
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
- In the same question also ask "Use test review / code review / QA?" with a suggested answer based on size and risk (e.g. tiny copy or colour fix: no; logic, data or navigation change: yes). Anything answered no is skipped; the build and full test suite must still pass before commit.
- Token savings (owner 2026-11-08): continue an existing agent with SendMessage instead of starting a new one for the same feature; give reviewers and QA the diff (`git diff main...HEAD`) and file list, not "explore the repo"; agents read only the `docs/notes/` files relevant to the task.

## Feature workflow (strict order)
1. **Design**: designer produces mockups (`docs/designs/<feature>/`). Owner must approve. No dev before approval. Record approval in `docs/designs/APPROVED.md`.
2. **Branch**: developer creates `feature/<name>` from `main`. NEVER commit to `main` directly.
3. **Tests first (TDD)**: developer writes failing tests. code-reviewer reviews the tests BEFORE any feature code (see test checklist below).
4. **Implement** until tests pass. Follow the approved design.
5. **Designer review** of the implementation (screen sizes, portrait/landscape, look). Done ONCE: the designer gives feedback, the developer actions it, no second designer pass (owner rule 2026-11-06). QA makes sure it is right.
6. **Code review** (runs IN PARALLEL with step 5; the developer then fixes both lists in ONE pass): done ONCE: the reviewer gives feedback, the developer actions it, no further review rounds (owner rule 2026-11-06). QA makes sure it is right. (The review of the tests before implementation, step 3, keeps its max 3 rounds.)
7. **Commit** on the feature branch.
8. **QA** tests the committed branch. Any flagged issue is double-checked by the manager with the relevant agent (design issue → designer, code issue → code-reviewer); unconfirmed issues are dismissed. Confirmed issues go back to developer (then designer sign-off again). Max 1 confirmed rejection; then manager asks owner.
9. **Push & merge**: after QA passes, developer pushes the feature branch to GitHub. Then the developer merges it into `main` and pushes `main`; no pull requests. Never delete feature branches: keep them on GitHub so the owner can see them. The owner tests the APK and gives feedback afterwards. Owner creates and owns the GitHub remote.

## Scripts (cheap, deterministic steps; agents just run them)
- `scripts/verify.sh`: build + full unit tests, short summary, non-zero exit on failure. Developer runs it before commit and after fixes; QA runs it first. (For the red-first check in step 3 run the specific gradle test task instead, since it is meant to fail.)
- `scripts/ship.sh`: step 9 (push the feature branch, merge into `main`, push `main`, keep the branch). Developer runs it only after the manager says QA passed.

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
Core rules stay below. Area details live in `docs/notes/` - read the files relevant to your task before working (not all of them). New decisions go into the matching notes file (or a new one), not into this file unless they are core rules.

- `docs/notes/lists-and-taste.md`: Liked / Disliked / Watch later / list pages.
- `docs/notes/home-and-hero.md`: Home screen, hero, rows, filter panel, performance.
- `docs/notes/detail-and-navigation.md`: Detail screen, cast, similar, navigation back stack.
- `docs/notes/data-and-scanning.md`: Data sources, scans, search, English-only, Wi-Fi, episode status, lazy loading.
- `docs/notes/export-import-collections.md`: Export / import files and Collections.

- Settings page (More menu, added 2026-11-13): only "Always use mobile data when Wi-Fi is unavailable" (default off), "Auto-hide bottom bar when not on Home" (default off), a notifications link and About. Details in the notes files. Permanent behaviours (no switch for these): new-episode notifications always on (owner uses Android settings to disable); scan on open always on, scoped to the current section (TV or Movies); switching section triggers a scan for that section; skip if that section was scanned within the last 24h; scans are Wi-Fi only (otherwise use cached data).
- Owner rule: commit design/setup work on main first, then create a new feature branch before any development starts (after owner go-ahead).
- Design mockups: HTML files in `docs/designs/<feature>/`, include portrait + landscape + small/large phone + tablet views.
- Dark, cinematic theme by default; accent colour to be set by first approved design.
- APK file name rule (owner, changed 2026-11-13): `Tv-guide.apk`, no version and never a "-debug"/build type suffix. The version still lives only in `appVersionName` in `app/build.gradle.kts`.
- User-visible text names no data provider (service tile says "Streaming service" / "Unknown service"). Detail dates include the year via `EpisodeDateText` (Last aired `d MMM yyyy`, Coming soon `EEE d MMM yyyy`, always English).
