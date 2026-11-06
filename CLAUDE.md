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
- Liked / Disliked (replaces Favourites, idea 9): thumbs up / down (core Material ThumbUp; Dislike is the same icon flipped vertically because the app only ships `material-icons-core`). The Liked list was Favourites: Room 4 -> 5 copies every stored favourite into `taste_titles` (one table, `taste` = LIKED or DISLIKED, primary key = title id, so a title cannot be both). `TasteRepository.toggleLike/toggleDislike`: liking clears a dislike and the other way round; Undo restores the previous opinion. Watch later is independent of both. Only Liked shows get new-episode alerts (not Disliked, not Watch later). Liked ignores filters; hero, the Because rows and Top obey the main filters. Both Liked and Watch later use `MyListSorter`, per section. The navigation item and page title say "Liked"; the enum name `TrackingList.FAVOURITES` is kept internally (only the label changed; the old `my_list_mode` DataStore value no longer exists and is ignored). Cards show "Also in Watch later" / "Also Liked".
- Disliked rules (`DislikeRules`, `BecauseYouLiked` for the Home rows, `SuggestionEngine` and `HeroSelector` for the hero): a disliked title never appears in the Because rows, Top rows or the hero. "Related" to a disliked title = shares 3 or more genres (case-insensitive; a disliked title with fewer than 3 genres relates to nothing). Related titles may be in Top (and in the hero when there are no likes) but not in the Because rows, except titles on Watch later. Filter option **Show disliked** (`Filters.showDisliked`, DataStore key `filter_show_disliked`, default off, button in the filter panel above "Clear all filters") lifts ALL these hiding rules; it is a display rule only, so it is excluded from the scan trigger (`Filters.forScan`) and never causes a rescan. Disliked cards (visible only with Show disliked, and in search) are dimmed and marked "Disliked"; cards have ONLY the Like thumb (no Dislike button; Like on a disliked card likes it and clears the dislike). Dislike exists on hero and detail only, Like left and Dislike right. Wording is only Like / Liked / Dislike / Disliked (no "Move to Liked", no "Remove dislike"); tapping "Disliked" removes the dislike. The Show disliked button sits under its own heading "Disliked titles" (same style as Genre). Search always shows disliked titles (marked), whatever Show disliked says.
- Hero (`HeroSelector.selectSlides`, up to 6 slides, never padded): (1) favourites that are new (TV: new episode; movie: released within 30 days, full date only), (2) Watch later titles that are new, each group newest aired/released first then by name, a title on both lists appears once as a favourite; (3) Top titles that `SuggestionEngine` would suggest for the favourites (only favourites shape taste), while under 6. With no favourites at all, up to 3 Top titles follow the new Watch later slides. Watch later slides look like normal slides (no chip). One slide: no dots, no auto-advance; a swipe pauses auto-advance for 10 s; tapping opens the detail screen. All obey the main filters.
- Title detail screen (`ui/detail`): opened from carousels, hero, the Liked and Watch later pages, See all, search results and Similar cards. Data = Cinemeta `/meta` (overview, runtime, cast names, trailers) + for TV: TVmaze lookup (service), episodes (Last aired / Coming soon tiles, no episode list) and `/shows/{id}/cast` (photos). A saved copy (Room `title_details`, includes cast and trailer link) is shown first, then refreshed on Wi-Fi only; off Wi-Fi: saved copy plus offline note, or (not saved) a one-time "Load with mobile data" offer that is never remembered. Detail hides the bottom bar/rail. Missing fields are omitted.
- Cast: at most 12 people, not tappable; TV photos from TVmaze (Cinemeta names if TVmaze has none); movies names only. Trailer: first Cinemeta "Trailer" entry as a YouTube link opened outside the app (`TrailerLauncher`), hidden when there is none (no search fallback), visible but disabled whenever the device is not on Wi-Fi (live `WifiMonitor`).
- Similar row (`SimilarTitles`): up to 10 titles of the same section from the saved scan list, ranked by genre overlap, hidden when there is no basis. TV candidates must have premiered and not ended (candidates only, never the viewed title); movies are not checked. A narrow filter may make the row short or hidden (accepted, no extra fetch).
- Navigation: Home, Liked and Watch later (bottom bar / rail). Liked and Watch later are separate pages (`MyListContent`, one `MyListViewModel(list)` created per page via Hilt assisted injection), each with the TV/Movies toggle and its own empty states; the old Liked | Watch later toggle and the `my_list_mode` DataStore value are gone (an old stored value is ignored). Home shows a back-to-top arrow (top right) when scrolled far down.
- Owner rule: commit design/setup work on main first, then create a new feature branch before any development starts (after owner go-ahead).
- Design mockups: HTML files in `docs/designs/<feature>/`, include portrait + landscape + small/large phone + tablet views.
- Dark, cinematic theme by default; accent colour to be set by first approved design.
- Episode status: aired ≤7 days ago = NEW; 8–30 days = RECENT; older = none. Hero uses NEW only. Upcoming = earliest future episode with known date.
- Movies section has no service filter (Cinemeta has no service data); genre filter only. Service filter applies to TV only.
- 24h scan skip is tracked per request (e.g. per service); a filter change to something not yet fetched fetches only the missing part.
- TVmaze has no "top shows per network" call: TV scans read the newest TVmaze `/shows` pages (up to 8 pages of 250), keep shows of the requested service and sort by rating. Cinemeta redirects to cinemeta-catalogs.strem.io (OkHttp follows it).
- Package `com.tvguide.app`. Navigation is a plain-data back stack, `NavigationStack` in `ui/Navigation.kt` (Home, Liked, Watch later, See all, Detail(title)), saved as text for rotation and process death; `AppShell` shows the bottom bar/rail and keeps each screen's scroll position. Section and filters live in DataStore, search text and panel state in SavedStateHandle.
- Windows note: DataStore tests use Okio storage because the default file storage cannot overwrite files on Windows.
- Wi-Fi only is strict: only TRANSPORT_WIFI counts (mobile data and Ethernet do not). The saved title cache is not pruned (single user, acceptable).
- New-episode alerts are marked as notified only after the notification was actually shown.
- Top/Hero/Because rows (TV) only include shows that have premiered (premiere date today or earlier) and have not ended; unaired or undated shows are hidden.
- Find-any-show (supersedes older notes on the TVmaze `/shows` scan and on in-memory search): browse rows come from Cinemeta "top" catalogs (3 pages of 50 per section, `genre=` per selected genre); TV/movie ids are IMDb ids; TVmaze `/lookup/shows?imdb=` gives the streaming service, only while a service filter is active, saved in Room (about 5 per second).
- English-only rule (owner): series by TVmaze language, else English-speaking Cinemeta country (US, UK, CA, AU, IE, NZ; a co-production counts if ANY country matches); movies by Wikidata original languages, else country. If Wikidata fails, the country rule decides.
- Search is Wi-Fi only (first the saved titles, then online with a 400 ms debounce and a 10 s timeout). Off Wi-Fi: with saved matches an inline "Search online with mobile data" action, without matches a question; consent is for that one search only and never remembered. Search covers the selected section and obeys filters. Hits beyond the first 10 are kept only if TVmaze confirms English. One source failing while the other finds nothing is an error with Retry. Tapping a result opens its detail screen. Search state lives in `SearchViewModel` (text in SavedStateHandle).
- Old TV favourites (TVmaze `tv<id>` ids) were reset by the 2 -> 3 database migration (owner decision, no id migration).
- Cinemeta returns 403 to unusual User-Agents; every request sends a browser-like one (`UserAgentInterceptor`). TVmaze data is CC BY-SA: keep the attribution in the README.
- Liked and Watch later page sort (fixed, per section, `MyListSorter`): group 1 = NEW episode (`EpisodeInfo.newEpisode`) or movie released within 30 days (full date only); group 2 = upcoming episode of a show that has not ended; group 3 = rest by latest aired episode, else premiere, else year as 1 Jan. Unknown date last, then name. Cinemeta movies now keep `premiered`; TV-only rules (aired, not ended) still ignore movies.
- APK file name rule (owner): `Tv-guide-V<version>.apk` (e.g. `Tv-guide-V1.0.apk`), never a "-debug"/build type suffix; version comes only from `appVersionName` in `app/build.gradle.kts`.
- Detail navigation: a tap in "Similar" REPLACES the open detail (`NavigationStack.open`), so Back goes straight to where the first detail was opened (Home, Liked, Watch later, search, See all); tapping the already-open title is ignored. Lazy-list keys must be unique: cast names repeat (one actor, several roles), so cast keys include the index and Similar uses `distinctBy`. This duplicate key was the "tap Similar" crash.
- Lazy loading in See all (Top) (no "Load more" button): `SeeAllTopViewModel.onNearBottom` -> `TopPager.loadMore` fetches Cinemeta pages after the 3 the scan loaded (`CinemetaTopSource.fetchPage`, English-only via `EnglishOnlyPageSource`). One call fetches pages until 20 new visible titles, the catalog ends (only an EMPTY raw page ends it: Cinemeta sends short pages of 45-49 entries mid-catalog, and the scan fetch follows the same rule) or the cap of 10 pages (~500 titles per section) is hit. Several genres are merged per page by interleaving by catalog rank, deduped by id. TV rules as in Top (premiered, not ended, service filter via lookups). Wi-Fi only (off Wi-Fi: no load, note "Connect to Wi-Fi to load more"). A failed page keeps the list and shows an inline error with Retry; no automatic retry. A filter or section change starts over. Next page is in SavedStateHandle (`top_next_page`). Loaded titles are also saved in the title cache, so after process death they appear with the saved scan titles. The Home Top row stays at the scan's titles. Disliked titles follow the Top row rule (`DislikeRules.hideDisliked` at display time, so lazily loaded and saved titles are covered): hidden unless "Show disliked" is on, then dimmed and marked; toggling it does not restart paging (`Filters.forScan`). Accepted limitation: gaps in pages 3-5 after a scan with changed filters or after process death are tolerated.
- Performance rules (ui polish): animated values (badge pulse, hero zoom) are read only in the draw/layer phase (`drawBehind`, `graphicsLayer {}`), never in composition, or every frame recomposes the item while scrolling. Lazy items get a `contentType`. The See all footer item key includes the list size (`footer-<n>`): a lazy grid keeps the first visible key in place, so a fixed footer key made an empty list jump to the bottom when titles arrived and trigger loading everything. `SeeAllTopUiState.savedTitlesLoaded` stops lazy loading until the saved titles are read.
- Section switch on Home: `TitleScanner.savedTitles(kind)` gives the saved list of the new section at once while the scan runs; if nothing is saved and a scan runs, `HomeUiState.showSkeletons` shows hero and carousel placeholders (also for the Because rows) (`HeroSkeleton`, `CarouselSkeleton`). Liked / disliked / Watch later are filtered by the current section in `HomeViewModel.build`, because their flows switch a moment after the preferences (this showed the old section's likes).
- Filter panel stays responsive (owner rule): nothing in the panel is ever disabled or delayed by a load. `HomeViewModel.uiState` lays the section, the selected filters and the panel state over the (slow) rows straight from the preferences, because the rows are rebuilt with network episode lookups and used to hold back the new selection until they finished. A filter change cancels the running scan (`collectLatest`) and waits 300 ms (`FILTER_DEBOUNCE_MS`) so quick taps become ONE scan with the last selection; the first scan and section switches start at once. A cancelled scan saves nothing and is not logged as scanned (`ScanTitles` records only after the fetch loop finishes). Show disliked stays out of the trigger (`Filters.forScan`).
- Home scrolling: the hero backdrop is decoded tiny (48x72) and stretched instead of using a RenderEffect blur (recomputed by the GPU every frame while scrolling), and the hero does not auto-advance while the list scrolls (`isListScrolling`).
- "Because you liked <Title>" (replaces the single Suggested row on Home): `BecauseYouLiked.rows` gives one row per liked title, up to the 3 most recent likes (`MAX_ROWS`); a candidate appears only in the row it shares most genres with (tie: more recent like); rows without titles are hidden and never backfilled from older likes; disliked titles follow `DislikeRules`. Header = fixed prefix "Because you liked " (never truncated) + title (ellipsis); cards show the shared genres; "See all" opens `AppDestination.SeeAllBecause(likedId)` (saved as `see_all_because:<id>`). The hero still uses `SuggestionEngine`. Old saved `my_list` navigation entries restore as Liked.
- User-visible text names no data provider (service tile says "Streaming service" / "Unknown service"). Detail dates include the year via `EpisodeDateText` (Last aired `d MMM yyyy`, Coming soon `EEE d MMM yyyy`, always English).
- List pages (owner 2026-11-06): the Home row of liked titles is called "Your picks" (the page, nav item and everything else stay "Liked"; its See all opens the Liked page). The Liked and Watch later pages show no thumbs up / bookmark on cards and no subtitle line (header = title + TV Shows | Movies toggle); so there is no remove or Undo on those pages, titles are removed from Home cards or the detail screen. Home, Top See all, Because See all, search and detail cards are unchanged.
