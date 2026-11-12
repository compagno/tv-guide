# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

### 1. Home screen widget for new and upcoming episodes
A home screen widget that shows only **favourited** titles with a **new episode** or an **upcoming episode**. Nothing else.

### 2. Cast member page with their filmography
Tapping a cast member on the title detail screen opens a new page listing everything that person was in.
- The page has a TV Shows / Movies toggle and shows only the titles of the selected section.
- Today cast members are not tappable and the data sources only give names (and TVmaze photos), so a filmography source must be checked first (free, no API key). Ask the owner when it starts.
- Open points: layout (same carousel/grid look as See all?), what a tap on a title does (open its detail screen, presumably), Back behaviour, and whether the English-only and filter rules apply.
- When built, update the project memory in `CLAUDE.md` (Cast is currently "not tappable").
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 3. See all lists ignore filters
A "See all" list page must never show "no filters applied" and must never apply filters. It shows the complete contents of whichever list the See all arrow was pressed on.

### 4. Debounce the search field
The search field appears to search immediately on every keystroke. Add a debounce so the search only runs once the owner pauses typing.

### 5. Mark a new episode as watched
On the title detail screen, the "Last aired - NEW" element gets an option to mark that new episode as watched.
- Marking it affects the Liked list sorting: shows with a new episode that is watched move to the end of the group of shows with new episodes (unwatched new episodes stay first).
- A watched new episode shows a dimmer yellow than an unwatched one, so it is clear it has been watched.
