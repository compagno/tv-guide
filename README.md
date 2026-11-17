# Nudge

Personal Android app to track TV shows and movies across streaming services (Netflix, HBO, Apple TV+, Prime Video, Disney+, Hulu), see what is new, and get suggestions. Dark, poster-driven, Netflix-style layout. Single user, no accounts, **no API keys**.

## What it does (Home feature)
- **Scan on open**: fetches the top shows or movies of the current section from Cinemeta's "top" catalogs (3 pages of 50, one list per selected genre). Scans use the saved filters, run on Wi-Fi only (unless Settings > "Always use mobile data" is on), and a request is not repeated within 24h. Without Wi-Fi the saved data is shown with an "Offline" line.
- **TV Shows / Movies** are separate sections with the same layout. Movies have no service filter (genre only).
- **Top order**: both sections keep Cinemeta's popularity order. Ended shows, shows that have not premiered yet and shows without a premiere date are hidden from Top, the hero banner and the Because you liked rows, but are still found by search.
- **Hero banner, Your picks (the Home row of your liked titles), "Because you liked ..." rows (up to 3, one per most recent like), Top** carousels (max 12 items, "See all" shows everything and, for Top, loads more titles by itself as you scroll, up to about 500 per section). A **For you** row (suggestions from all your liked titles together, needs 2+ likes) sits just before Top, and Top, the Because rows and For you have a small refresh icon that shows a different set of titles (Top starts with 10 random picks from the best 30; See all keeps ranked order). Every See all screen has the back-to-top arrow and lists at most 500 titles. Collapsible filters (saved on the device). "Your picks" is hidden until you like something; a one-time hint bubble on the hero Like button ("Like a title to get suggestions", stored in DataStore as `like_hint_done`, gone for good after a dismiss or the first like) points the way, and the first like makes "Your picks" and the first Because row grow in (`ui/components/RevealRow.kt`, `ui/home/RowReveal.kt`; no animation at app start, instant with reduced motion).
- **Find almost any show or movie**: the search field first looks at the titles already on the device, then (on Wi-Fi, after a short pause while typing) searches Cinemeta and TVmaze online, merged by IMDb id. Search covers the selected section and obeys the filters (titles with unknown genres are hidden while a genre filter is on). Off Wi-Fi you can choose to search with mobile data for that one search only; nothing is remembered. A search that takes longer than 10 seconds shows an error with Retry. Tapping a result opens its detail screen.
- **English only**: TV shows must be English (TVmaze language, or an English-speaking Cinemeta country when the language is missing); movies must have English among their Wikidata original languages (or an English-speaking country when Wikidata has no answer). English-speaking countries: US, UK, Canada, Australia, Ireland, New Zealand. A co-production counts if ANY listed country is English-speaking (assumption, easy to change in `domain/language/EnglishOnlyRule.kt`).
- **Service filter (TV)**: Cinemeta has no streaming-service data, so while a service filter is active the service of each show is looked up once on TVmaze (about 5 per second) and saved in the database. Older broadcasters that are not one of the six services will not match a chip. Limitation: the first scan with a service filter can take 30 seconds or more (the lookups are rate limited and the list is shown only when they are done); afterwards the lookups come from the database.
- **Lazy loading limitation (See all, Top)**: it continues at the saved page, so after a scan with changed filters or after the app was restarted, titles from pages 3 to 5 that were not fetched under the current filters can be missing from the list (accepted).
- **See all pages and filters**: See all lists obey the filters like their Home rows; the "Filtered by: ..." line shows only when a filter is really applied (nothing is shown otherwise). Search waits until you stop typing for 400 ms.
- **Watched new episode**: on the detail screen a NEW "Last aired" tile has a small Mark watched button (toggle). A watched new episode shows dimmer amber (`AppColors.NewEpisodeWatched`) on the detail tile and on the Liked page and Your picks cards (badge and episode line; Liked cards append " - watched" to the New episode line; Watch later ignores marks) and moves its show to the end of the new-episode group of the Liked page and Your picks. Stored per episode in DataStore (`WatchedEpisodes`, `DataStoreWatchedEpisodes`).
- **Liked** (thumbs up, with Undo; it replaces the old Favourites, and stored favourites became Liked by the 4 -> 5 database migration). The **Liked** page (bottom bar / rail: Home, Liked, Watch later; Watch later has its own page with the same layout) shows episode info: NEW (aired within 7 days), RECENT (8-30 days), coming soon. It has just the title and the TV Shows / Movies toggle at the top and cards without thumbs up or bookmark icons (titles are removed from Home cards or the detail screen). It is sorted most current first (`domain/favourites/MyListSorter.kt`): new episode or movie released in the last 30 days, then upcoming episode, then the rest by release date. Movies saved before this feature have no stored release date and sort by year only.
- **Watch later** (bookmark, with Undo): a second list next to Liked. They are independent (a title can be on both; the card then shows "Also in Watch later" / "Also Liked"). Watch later never sends new-episode alerts. Watch later has its own page with the same layout and sort as Liked (each with its TV Shows / Movies toggle).
- **Auto-hide strip**: with "Auto-hide bottom bar" on, the hidden bar leaves a solid 16dp strip (`BottomBarStrip`, `ui/BottomBarHandle.kt`) so pages end above it; only a tap or an upward slide ON the strip reveals the bar (the rail has the same 16dp-wide strip on the left), and touches just above it go to the page.
- **Disliked** (thumbs down on the hero and the detail screen only; cards have just the Like thumb; order is Like left, Dislike right). Liked and Disliked are exclusive: liking a disliked title clears the dislike and the other way round (Watch later stays independent). A disliked title is hidden from Top, the Because rows and the hero. A title that merely shares 3 or more genres with a disliked one stays in Top but is left out of the Because rows (unless it is on Watch later). The filter option **Show disliked** (off by default, saved with the other filters; it does not trigger a new scan) lifts all of this; disliked cards are then dimmed and marked "Disliked" and their Like thumb likes them (clearing the dislike); tapping "Disliked" on the hero or detail removes the dislike. Labels are only Like / Liked / Dislike / Disliked. The filter panel shows it under its own "Disliked titles" heading. Search always shows disliked titles, marked. The **Disliked page** (More menu, first entry with a "6 titles" count, hidden while nothing is disliked) lists every disliked title regardless of Show disliked: same layout as the Liked page (TV Shows / Movies toggle, `MyListSorter`, no card buttons), with a back arrow. When the last dislike is removed the page is dropped from the back stack (a detail opened on it stays open; Back then goes to where the page was opened from). Only Liked shows get new-episode alerts (`domain/taste/Taste.kt`: `TasteRepository`, `DislikeRules`).
- **Title detail screen**: tap any poster, hero slide, Liked or Watch later card or search result. Shows poster, title, one aligned meta line (year, star + rating, runtime, service pill), overview ("More"), genres, a NEW / RECENT badge, **Last aired / Coming soon** tiles (TV) or a release tile (movies), a **Trailer** button (YouTube, opens outside the app, needs Wi-Fi unless "Always use mobile data" is on), the **Cast** row (up to 12; TV photos from TVmaze, movies names only), the Like, Dislike and Watch later buttons and a **Similar shows / Similar movies** row (up to 10, same section, ranked by shared genres). Missing fields are simply left out. The screen shows a saved copy first and refreshes on Wi-Fi only (unless "Always use mobile data" is on); off Wi-Fi it shows the saved copy with an offline note, or offers a one-time mobile data load. Cinemeta supplies overview, runtime, cast names and trailer; TVmaze supplies the service, episodes and cast photos (`TitleDetailsRepository`, `RemoteTitleDetails`).
- **Collections** (More menu, second entry; subtitle "N collections" or "None yet"): your own named groups of titles. The page lists collections as cards (2x2 poster mosaic, name, "3 TV shows - 4 movies" or "Empty", up to 3 genre chips plus "+N"), with Share and an overflow menu (Rename, Delete) on each card, a count and a **sort chip** (Last added = newest created first, the default; Name A to Z; Most titles; the choice is remembered in DataStore) and a **New collection** button. Names are trimmed, 1 to 40 characters and unique ignoring upper/lower case. Deleting asks first and offers **Undo**; if the name was taken meanwhile the collection returns as "Name (2)" (then (3) ...). A collection's page has the TV Shows | Movies toggle (in the top bar on wide windows, under the counts otherwise), a close button on each title (remove with Undo), **Add titles** (a picker over Liked and Watch later titles with search and All saved / Liked / Watch later chips) and quick **Share**. The title detail screen has one **Add to collection** button (turns into "In <name>" / "In N collections"); its sheet has "New collection" and one tick row per collection and applies each tap at once. A title can be in several collections; each collection keeps its own copy of the title. Code: `domain/collections` (`CollectionRepository`, name rules, sorter, summary), `ui/collections`, Room tables `collections` and `collection_titles` (database version 6).
- **More menu and Export / import**: the bottom bar / rail has a fourth item, **More**. It opens a menu (bottom sheet on phones, popup beside the rail on tablets) with **Disliked** (when there are disliked titles), **Collections** and **Export and import** ("Lists and collections"). The page has two cards. *Export*: section **Lists** (Liked, Watch later, Disliked) and section **Collections** (one tri-state parent row with the collections nested below it; empty collections are greyed and cannot be ticked). Everything with titles starts ticked. One button opens the Android share sheet with `tv-guide-export-YYYY-MM-DD.json` (written to the cache folder and shared through a FileProvider; "Last export" with date and count is remembered). The Collections page and a collection's page also have a **quick share** (`tv-guide-collection-<name>-<date>.json`, `tv-guide-collections-<date>.json`); it needs no Wi-Fi and never changes "Last export". *Import*: choose a file; one sheet lets you switch each list on or off, and shows the collections as one parent card (switch with a middle position) with one card per collection inside. Choose **Merge** (only new titles are added; every new title is ticked, with Select all / none) or **Replace** (the list or collection becomes the file; the numbers of removed, kept and added titles are shown). Collections are matched by name ignoring case: "On this phone" ones offer Merge | Replace, "New" ones are created with the ticked titles; Replace never touches collections that are not in the file. Liked and Disliked stay exclusive (an amber note shows how many titles move). One confirm button says what it will do. The result sheet and a snackbar offer **Undo**, which restores the touched lists and all collections. The file is JSON with `version` 1 (a newer version is refused; unknown keys and fields are ignored, bad entries skipped), keys `liked`, `watch_later`, `disliked`, `collections`. Code: `domain/exchange` (`ListsFileCodec`, `ExportSelection`, `ImportSession`, `ListsTransfer`, `ListsExporter`), `ui/exchange`, `ui/MoreMenu.kt`.
- **Hero banner rules** (`HeroSelector.selectSlides`): up to 6 slides: new liked titles first, then new Watch later titles (looking like normal slides), then Top titles that match your liked titles' genres (never disliked ones). With no liked titles yet, up to 3 Top titles show. One slide has no dots and does not auto-advance; a swipe pauses auto-advance for 10 seconds.
- **New-episode notifications** (always on; a daily background check on Wi-Fi, unless "Always use mobile data" is on, HOLDS new episodes and ONE grouped notification is posted at the time chosen in Settings > Notification time, default 18:00 phone time). Turn them off in Android settings if you do not want them (Settings > New-episode notifications opens that page).
- **Settings** (More menu, last row): "Always use mobile data when Wi-Fi is unavailable" (off by default; then scans, search, details and the background check also run on mobile data and the "use mobile data once" questions do not appear; a notice strip on every page says so and offers Turn off with Undo or an X that hides it until Wi-Fi availability changes), "Auto-hide bottom bar when not on Home" (off by default; the bar is otherwise on every page, so Home is one tap away; with it on, drag up from the bottom edge to bring it back), a link to Android's notification settings, "Notification time" (Material 3 time picker, phone clock format), "Theme and accent colour" (Appearance page: six accents plus a Custom colour with hue/saturation/brightness sliders and a hex field, six backgrounds Dark/AMOLED/Midnight/Forest/Plum/Light, titled live preview, "Reset accent and background", saved on the device, 220 ms cross-fade; the accent is adjusted automatically so text stays readable; a separate Colours page lets you change Like, NEW (and its label), the rating star and the alert colours, with a non-blocking low-contrast hint, per-colour and "Reset all colours"; landscape and tablets show the preview in its own pane; the default Violet + Dark looks exactly as before themes) and the app version. Home shows the saved titles at once while the scan runs (skeletons only when nothing is saved). Texts that identify something (poster names, collection names, list titles, hero title) wrap to 2-3 lines before they are cut.
- **Home screen widget** ("New and upcoming", resizable, placed as 4x2 or 4x4): one column listing ONLY Liked TV shows with a NEW episode (aired within 7 days) or an UPCOMING episode with a known date. Each row is poster, title and one chip: amber "NEW" or the short English date ("Fri 21 Nov"). NEW first (most recent first), then UPCOMING (soonest first), at most 10. The header stays fixed and the rows sit in a bordered box that scrolls when there is more than one title (no "+N more"; rows are never dropped and text never shrinks). Tapping a row opens that title's detail (Back goes Home); the header and the empty state ("Nothing new to watch") open the app. The header is "<app name> - New and upcoming" built from the `app_name` string. The widget reads saved data only (no network): the scan and the new-episode check save the episodes of Liked shows, and it is redrawn after them, after a like or a watched mark, and at midnight (also when the date or clock changes). Built with Jetpack Glance. Details: `docs/notes/widget.md`.
- **Release calendar** (More menu): a month view (Monday first, up to 6 months back) of episode and movie release days for the chosen section. Violet dots are Liked titles, blue dots other titles ("More to watch"), dimmed dots are already out; the day panel lists the selected day. The Home filters narrow "More to watch" only, Liked titles always show. It reads saved data only (no scan of its own). "Add to calendar" writes an .ics file (all-day events, no reminders, Liked only by default, this month or the next 3 months) and each row has a button that opens the calendar app's new-event screen. Details: `docs/notes/release-calendar.md`.
- Back-to-top arrow appears when scrolled far down. Layouts adapt to phones, tablets, portrait and landscape.

## How it is built
Kotlin, Jetpack Compose (Material 3), single activity, MVVM + repositories.
Hilt (DI), Room (saved titles, scan log, Liked / Disliked, Watch later, collections, saved detail copies), DataStore (filters and section), Retrofit + OkHttp (network, JSON read by hand with kotlinx.serialization), Coil (images), WorkManager (new-episode check).
Tests: JUnit 4, coroutines-test, Turbine, Robolectric (Room and Compose UI tests on the JVM), MockWebServer (HTTP layer).

## Project structure
```
app/src/main/java/com/tvguide/app/
  MainActivity.kt, TvGuideApplication.kt   entry points (window size, permissions, WorkManager setup)
  domain/                                  plain Kotlin rules, no Android - the core of the app
    model/                                 Title, Filters, EpisodeInfo ...
    scan/                                  ScanPlanner (what to fetch), ScanPolicy (24h + Wi-Fi rules), ScanTitles (runs a scan), TopPager (lazy loading of See all, Top), English-only browse filter
    search/                                OnlineSearch (merge, details, English-only, filters), TitleSearch (saved first, timeout, mobile-data rule; the 400 ms typing pause is in SearchViewModel)
    language/                              EnglishOnlyRule
    service/                               ServiceResolver (TVmaze service lookups, rate limited, saved)
    exchange/                              export / import of the lists and collections (file format, selection, import session, undo, quick share)
    collections/                           collections: CollectionRepository (names, own title copies, undo), sorter, card summary, Add titles picker rules
    taste/  watchlater/  tracking/        Liked / Disliked (`TasteRepository`, `DislikeRules`) + Watch later (separate lists, undo)
    favourites/                            MyListSorter (sort of the Liked and Watch later pages)
    suggest/  hero/  similar/              SuggestionEngine (hero), BecauseYouLiked (Home rows), ForYou, TopRanking and RowRefresh (For you row, random Top, refresh), hero selection (HeroSelector, HeroPlayback), Similar row ranking
    cast/                                  Cast page: CastCreditsRepository (saved first, Wi-Fi only, English only), FilmographySource (TV + movie credits), CreditsLists (order, captions, count line)
    detail/                                title detail data: TitleDetailsRepository (saved copy first, Wi-Fi only), EpisodeTiles, MovieRelease
    episodes/                              new/recent/upcoming logic and the texts shown
    network/                               MobileDataAwareNetwork (Wi-Fi or "use mobile data" setting: the one "may I load?" rule), MobileDataNotice (when the notice strip shows)
    notify/                                NewEpisodeChecker, NewEpisodeJob (collect then deliver), AlertSchedule, pending alerts
    calendar/                              MonthGrid, ReleaseCalendar (releases, day groups, markers, filters), CalendarExport (what goes in the file), IcsWriter (.ics text), SavedCalendarSources (saved data only)
    widget/                                WidgetItemsProvider (which titles, order, labels), LikedEpisodesSaver (saves episodes for the widget), WidgetRefreshWatcher + WidgetRefreshingScanner (when to redraw)
  data/
    remote/                                Cinemeta + TVmaze parsing (incl. cast credits and people search), Retrofit APIs, wikidata/ (movie languages, movie credits), User-Agent + 429 retry
    local/                                 DataStore (section, filters), db/ Room (cache, scan log, Liked / Disliked in `taste_titles`, Watch later, saved details)
    system/                                Wi-Fi check (also live, for the trailer button), export file writer + picked file reader
  work/                                    background worker + notifications
  widget/                                  home screen widget (Glance): TvGuideWidget (the drawing), receiver, poster bitmaps, midnight refresh worker
  di/AppModule.kt                          Hilt wiring (read this to see how everything connects)
  ui/
    theme/                                 colours, typography, spacing, layout sizes (one place)
    components/                            reusable pieces: PosterCard, HeroBanner, filters, skeletons ...
    home/                                  HomeViewModel, HomeUiState, HomeScreen, See all screens, SeeAllTopViewModel + SeeAllTopContent (lazy loading, skeleton row)
    cast/                                  CastViewModel, CastContent (cast member page: photo, count line, TV Shows | Movies toggle, poster grid; two panes in landscape)
    detail/                                TitleDetailViewModel, TitleDetailContent (the screen), TrailerLauncher
    exchange/                              ExportImportViewModel, ExportImportScreen (the page), ImportSheets + CollectionsImportCard (Import sheet and result)
    collections/                           Collections page, collection page + Add titles picker, Add to collection button and sheet, their ViewModels
    settings/                              Settings page, time picker dialog, Appearance page and their ViewModels
    theme/                                 colours (AppColors reads the shown ThemePalette), ThemePalette, spacing, motion
    notice/                                MobileDataNoticeStrip ("Using mobile data" strip above the screen) and its ViewModel
    calendar/                              ReleaseCalendarViewModel, ReleaseCalendarContent (page), MonthGridView, DayPanel, ExportSheet, calendar app intents
    mylist/                                MyListViewModel(list), MyListContent (the Liked, Watch later and Disliked pages)
    search/                                SearchViewModel, SearchContent (loading, results, no results, mobile-data question, error)
    Navigation.kt                          NavigationStack: back stack as plain data (Home, Liked page, Watch later, Disliked, Collections, Collection page, Export and import, See all, Detail, Cast), saved as text
    AppShell.kt                            bottom bar / rail with Home, Liked, Watch later, More (on every page; optional auto-hide in BottomBarVisibility.kt + BottomBarHandle.kt), notice strip, Back, keeps scroll positions
    TvGuideApp.kt                          connects the stack, ViewModels and screens, shared snackbar
app/src/test/                              unit tests (see below)
docs/designs/                              approved mockups and design-system.md (source of truth for the look)
```
Key places: scan rules in `domain/scan`, screen state in `ui/home/HomeViewModel.kt`, look in `ui/theme/Theme.kt`.

## Set up, run, test (no keys needed)
Requirements: JDK 17 and the Android SDK (`local.properties` with `sdk.dir=...`, or `ANDROID_HOME`). Android Studio is optional.
```
./gradlew testDebugUnitTest      # run all tests
scripts/verify.sh                # build + all tests, short summary (used by the agents)
./gradlew assembleDebug          # build the APK
```
`assembleDebug` creates `Nudge.apk` (no version and no build type suffix; the version number is the single `appVersionName` in `app/build.gradle.kts`) in `app/build/outputs/apk/debug/` and also copies it to `release/Nudge.apk` (folder is git-ignored).

`./gradlew assembleRelease` builds a faster, non-debuggable release APK (signed with the debug keystore so it installs; no store) and copies it to `release/release-build/Nudge.apk`. Use it to test scroll smoothness.
Install on a phone with USB debugging: `adb install -r release/Nudge.apk`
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
| Cinemeta API | Top lists, search and details for shows and movies | Free and needs no API key (unofficial, so streaming-service info is limited). |
| TVmaze API | Search, episode dates and the streaming service per show | Free, licensed CC BY-SA: data comes from [tvmaze.com](https://www.tvmaze.com). |
| Wikidata SPARQL | Original language of movies (English-only rule) | Free, no key. |
| Coil | Loads and caches poster images | Built for Compose and lightweight. |
| Hilt | Dependency injection (supplies classes with what they need) | Less boilerplate and makes swapping in fakes for tests easy. |
| WorkManager | Background checks for new episodes and notifications | Reliable scheduled work, even when the app is closed. |
| Jetpack Glance | The home screen widget | Writes the widget in Compose style instead of RemoteViews XML. |
| JUnit, MockK, Turbine, Compose UI tests | Unit, Flow and UI testing | Lets us write tests first (TDD) and catch regressions early. |

## How AI is used in this project
The project is built by a team of AI agents (Claude Code subagents defined in `.claude/agents/`), coordinated by a "general manager" session:
- **designer** - mockups; consulted by QA on unsure design choices
- **developer** - test-first implementation on feature branches, keeps this README current
- **code-reviewer** - reviews tests (before implementation) and code (before QA)
- **qa** - checks each feature against its designs and tests before it is committed and merged
- **brainstormer** - discusses new feature ideas with the owner

## How a feature gets built

![How we build: design, build and ship phases with the QA issues loop](docs/workflow.png)

The general manager (the main Claude session) coordinates every hand-off. Agents never talk to the owner directly: the owner is only asked when the agents cannot confidently decide for themselves, and always with a suggested answer.

**Before anything starts**, the manager asks the owner two questions: use the designer (yes/no), and should QA run the full app tests (yes/no). Each comes with a suggested answer.

1. **Design** (only if the owner said yes): the designer produces mockups (phones, tablets, portrait and landscape) in `docs/designs/<feature>/`.
   - **1b. Owner approves the designs.** The approval is recorded in `docs/designs/APPROVED.md`. Nothing is built before approval.
2. **Branch**: the developer creates `feature/<name>` from `main`. Never work on `main`.
3. **Tests first (TDD)**: the developer writes failing tests, guarding against common AI mistakes (see the test checklist in `CLAUDE.md`). The code reviewer checks the tests before any feature code is written (1 review round: the developer fixes the feedback, then implements).
4. **Implement**: the developer builds the feature until all tests pass. No endless loops: after 3 failed attempts on the same failure the developer stops, finds the root cause and fixes that, and reports to the manager if still stuck.
5. **Code review** (max 2 rounds): the code reviewer reviews the code and the developer fixes what is asked. In round 2 the reviewer only checks the feedback was handled properly, not a full re-review.
6. **QA**: checks the build against the approved designs (everything must be as designed) and runs the new tests, or all tests if the owner chose full app tests. If QA is unsure about a design choice it checks with the designer first; otherwise its result is trusted.
7. **If QA fails**: back to the developer, then code review and QA run again on just the changed areas. If it still fails, the owner decides.
8. **Commit and merge**: the developer commits on the feature branch with a simple message, pushes it, merges it into `main` and pushes `main` (no pull requests; branches are kept on GitHub).
9. **APK**: the owner receives the APK, tests it and gives feedback or the next idea.

Note: the saved title cache is never pruned (it only grows slowly; acceptable for one user).

Note: TVmaze calls Apple TV+ simply "Apple TV" (and HBO Max "HBO Max"); the app maps these names to the Apple TV+ and HBO filters.
