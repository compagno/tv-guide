# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

### 1. Export and import lists
Share lists with someone else who has the same app. It covers **Favourites** and **Watch later** (idea 6), and must also cover **Not interested** if that extra idea is ever built. The file format must be easy to extend with new lists.
- **Export**: one button creates an export file and opens the phone's share sheet (for example to send it over Telegram). The file holds every list.
- **Import**: the user picks what to import, without having to untick titles one by one.
  - First, choose which lists to import (for example Favourites yes, Watch later no). A list can be switched off as a whole with one tap.
  - For each chosen list, choose **replace** (the list becomes the imported list) or **merge** (only titles not yet in that list are added).
  - For a merge, the new titles are shown as a list. Everything is ticked by default, with "Select all / none" per list so a whole list can be dropped in one tap, and single titles can still be unticked. Then confirm.

### 2. Title detail screen
Tapping a show or movie opens a screen with more detail about that individual title.

### 3. "My List" sorted by what is most current
Most current at the top:
1. Titles with a new episode (or otherwise newly released).
2. Titles with an episode coming soon.
3. All other titles, sorted by most recent release date.

Example: first item has a new episode, second has one coming soon, third has neither but is the most recently released of the rest.

### 4. Lazy loading in See all (top shows and top movies) - BUILT
Built as lazy loading, not a button: More titles load automatically near the bottom of See all (Top), with a skeleton row. See `CLAUDE.md` project memory.

### 5. "Similar shows" / "Similar movies" row on the detail screen
At the bottom of the detail view of a single title, show a row of similar titles: "Similar shows" for a TV show, "Similar movies" for a movie. Part of idea 2 (needs the detail screen first).

### 6. "Watch later" list
- The detail screen gets a "Watch later" action next to the Favourite action.
- My List gets a toggle to switch between **Favourites** and **Watch later**. The toggle looks and behaves like the existing TV shows / Movies toggle.
- Needs idea 2 (the detail screen). Note: this changes the earlier rule "only one tracking state: Favourites", so the project memory in `CLAUDE.md` must be updated when it is built.

### 7. Home screen widget for new and upcoming episodes
A home screen widget that shows only **favourited** titles with a **new episode** or an **upcoming episode**. Nothing else. (Replaces extra idea 6 below.)

### 8. Watch later on its own page
Move the Watch later list out of My List and give it its own menu item and page. My List then shows Favourites only, so the Favourites | Watch later toggle goes away.
- Navigation grows from Home and My List to Home, My List and Watch later.
- The designer is to be used (owner answer, 2026-11-06). Not started.
- When built, update the project memory in `CLAUDE.md` (navigation, My List toggle and the `my_list_mode` DataStore value).

### 9. Liked and Disliked (replaces Favourites) - BUILT (branch `feature/liked-disliked`)
Built as described below, with one owner decision added: "related to a disliked title" means sharing 3 or more genres.
Favourites becomes **Liked**, and a new **Disliked** is added.
- Icons: the heart becomes a thumbs up, and a thumbs down is added next to it. "My List" becomes "Liked".
- A disliked title never appears in **Suggested** or in **Top** rows (and so not in the hero).
- Titles *related to* a disliked title may still appear in **Top**, but not in **Suggested**.
- Exception: a title that is on Watch later or Liked ignores the "related to a disliked title" rule and may appear in Suggested.
- No designer (owner answer, 2026-11-06).
- **Disliked view (owner answer):** not in the main menu. The main page filters get a new option **"Show disliked"**, off by default. When switched on, the hiding rules for disliked titles (Suggested, Top, hero) are ignored, so disliked titles show again.
- **One or the other:** Liked and Disliked are exclusive. Liking a disliked title clears the dislike, and disliking a liked title clears the like. (Watch later stays independent.)
- **Existing favourites** simply become Liked. This is mostly a UI rename, so a plain rename/migration of the stored list is enough.
- When built, update `CLAUDE.md` project memory (Favourites naming, new-episode alerts for Liked, hero, Suggested, `MyListSorter`, the new filter and its DataStore value) and the README.
- **Undoing a dislike (owner answer):** the "Show disliked" filter is enough. Disliked titles then appear in the normal rows, marked as disliked, and the user can either remove the dislike only or move the title to Liked.
- **Search (owner answer):** search always ignores the dislike marking. Disliked titles always show in search results, whatever the "Show disliked" filter says (they are still marked as disliked).
- No open points left. Still not approved for building.

### 10. Fix the cut-off "Because you liked ..." text
The "Because you liked ..." text is cut off on small screens because there is not enough space.
- Make the text shorter, or show it differently.
- Owner's suggestion: give each liked title its own row, titled for example "Because you liked South Park", and fill that row with the titles related to it.
- Open points: how many liked titles get a row, what happens to titles related to several liked titles, and the Suggested list rules (disliked titles stay hidden). Ask the owner when it starts.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 11. Genre chips in the detail header and star rating alignment
Two small fixes on the title detail screen:
- **Genre chips:** move the genre chips to the top section of the detail screen, near the title name and the rating/reviews.
- **Star rating alignment:** the review star rating is not vertically aligned with the elements on its sides. Align it.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

## Owner decisions on the brainstormer's questions
These shape the ideas above. The features are still **not approved for building**.
1. My List: recently released movies count as "new" (within 30 days) and go in the top group.
2. See all: no "Load more" button. More titles load automatically (lazy loading) as the user nears the bottom, with a row of skeleton cards showing that more is loading. This replaces the button in idea 4.
3. Detail screen: go big right away, not a small first version.
4. Export/import: one file covers both TV and movies.

## Brainstormer suggestions
All suggestions. Nothing is approved. Code-specific points (for example the Room schema) must be checked when a design starts.

**Suggested priority:** 3 (My List sort), then 4 (Load more), then 2 (detail screen), then 1 (export/import). The first two are small and the sort fixes the screen opened most. The detail screen is the biggest change. Export/import has the most edge cases.

### On idea 3: My List sort (effort S)
- Reuse the existing episode status rules (NEW, upcoming) so the sort, hero and badges cannot disagree.
- Show a small label on each card explaining its position ("New episode", "Next: Fri 8 Nov") and optionally thin section headers (New / Coming soon / Everything else).
- A show can be NEW and also have an upcoming episode: put it in group 1, upcoming date breaks ties.
- Order inside groups: 1 newest aired first, 2 soonest first, 3 most recent release first. No known date goes last, then alphabetical (stable final tie-break).
- Movies have no episodes: suggest a release within 30 days counts as NEW. A year-only date counts as 1 Jan and is never NEW.
- An ended show cannot be "upcoming". Sort per section (TV / Movies). Inject the clock so tests are not flaky around midnight.
- Questions: do recent movies join group 1? (suggested: yes, 30 days). Fixed sort or A-Z toggle? (suggested: fixed, no Settings screen).

### On idea 4: Load more (effort S to M)
- Optionally also load automatically near the bottom, with the button as fallback. Show progress on the button and "That's all" at the end.
- Continue from the next Cinemeta page (currently 3 pages of 50), do not refetch. De-duplicate by id.
- Filters and the English-only rule can make a page add 0 visible titles: keep fetching up to a cap, and only say "no more" when the catalog really ends.
- TV service filter needs a TVmaze lookup per title (about 5 per second), so loading can be slow: show progress.
- Wi-Fi only: off Wi-Fi the button says "Connect to Wi-Fi to load more". A failed page shows an inline error with Retry and keeps existing items.
- Reset pagination on filter or section change. Keep the page count in SavedStateHandle (rotation / process death). Cache each page separately.
- Questions: maximum? (suggested ~10 pages / 500 titles per section). Button only or infinite scroll too? (suggested: button only first).

### On idea 2: Title detail screen (effort M to L)
- Free data decides content: poster/hero, title, year, rating, genres, runtime, overview, streaming service (TV via TVmaze lookup; movies "unknown"), TV next/last episode and episode list, Favourite toggle. Later: cast, "More like this", trailer link if Cinemeta provides one.
- Every field except the title can be missing: the screen must still look fine.
- Show cached data first, then refresh; respect Wi-Fi only (offline shows cache with a small note).
- Search results (currently do nothing), carousels, My List and See all should all open the same screen, done together.
- The simple screen enum needs a title id argument and state restore. Back returns to the same scroll position. Adaptive layout (poster beside text on tablets / landscape). Long overviews collapse with "more".
- Questions: small first version (poster, info, favourite, next episode) and grow later? (suggested: yes). "More like this" in v1? (suggested: no).

### On idea 1: Export / import favourites (effort M)
- Small versioned JSON, e.g. `{"app":"tvguide","version":1,"exportedAt":...,"titles":[{"id":"tt123","type":"tv","name":"..."}]}`. Only id, section type and name (name makes the preview readable offline). Standard share sheet and file picker (no storage permission). File name like `tvguide-favourites-2026-11-05.json`.
- Merge preview: poster, name, checkbox, "Select all / none", count ("12 new, 5 already in your list"), result message after import.
- Replace: confirmation with numbers ("Replace your 34 favourites with 12?"). Block or strongly confirm replacing with an empty list. Show "Nothing to export" for an empty export.
- Undo snackbar after an import (keep previous list in memory).
- Validate: ids must be `tt` + digits (old `tv<id>` ids no longer exist), max file size (~1 MB) and item count (~5,000), strict parsing, unknown keys ignored, name length limited, "This is not a TV Guide file" for bad files, "Update the app" for a newer version.
- De-duplicate within the file and against existing favourites. Do it in one Room transaction.
- Imported titles not in the cache: add with name only and a placeholder card, fill details at the next scan (suggested). Favourites ignore filters, so imported titles are always added.
- Buttons: overflow menu or small icon in the My List top bar. Opening a file straight from Telegram (intent filter) can come later.
- Questions: one file for TV and Movies? (suggested: yes). Assume the other person has the same app version? (suggested: yes, keep the version field).

## Extra ideas (suggestions, not requested)
1. "Where to watch" badge on favourite cards (S), TV only, from saved data.
2. "Not interested" on suggestions so Suggested improves over time (S-M).
3. Episode-level "watched up to" with "3 new episodes to catch up" (M).
4. "This week" view of the next 7 days of favourite episodes (M).
5. Group several new-episode notifications into one, tapping opens the detail screen (S, needs idea 2).
6. (Moved to owner's idea 7: home screen widget.)
7. Android Auto Backup for favourites so a new phone restores them (S).
8. Share a single title (name + IMDb link) from the detail screen (S).
