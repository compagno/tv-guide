# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

### 1. Home screen widget for new and upcoming episodes
A home screen widget that shows only **favourited** titles with a **new episode** or an **upcoming episode**. Nothing else.

### 2. Back-to-top arrow on See all
The See all (Top) screen also shows the back-to-top arrow (top right) when scrolled far down, the same as the Home page.
- Reuse the Home arrow component and its "scrolled far" rule.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 3. Cast member page with their filmography
Tapping a cast member on the title detail screen opens a new page listing everything that person was in.
- The page has a TV Shows / Movies toggle and shows only the titles of the selected section.
- Today cast members are not tappable and the data sources only give names (and TVmaze photos), so a filmography source must be checked first (free, no API key). Ask the owner when it starts.
- Open points: layout (same carousel/grid look as See all?), what a tap on a title does (open its detail screen, presumably), Back behaviour, and whether the English-only and filter rules apply.
- When built, update the project memory in `CLAUDE.md` (Cast is currently "not tappable").
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 4. Named collections (albums)
The owner can group titles into named collections (albums).
- **Menu:** the existing "More" menu gets a "Collections" entry that opens a dedicated Collections page.
- **CRUD:** on that page the owner can create, view, rename and delete collections, and add or remove titles.
- **Rows:** each collection is a row showing its name, how many TV shows and movies it holds, and the genres it contains.
- **Sorting:** default is last added at the top. The owner can change the order easily, and the choice is remembered on the device.
- **Details page:** tapping a row opens a details page for that collection showing all the titles in it.
- **Export / import:** collections must be handled by the existing export/import functionality too.
  - **Quick share:** the Collections page and each collection's details page have a quick share option that exports just that collection (or collections) through the share sheet.
  - **Main export/import (More menu):** the owner can pick which collections to include, in addition to the lists (Liked, Watch later). Import follows the same pick, replace or merge approach.
- Use the designer? Yes (owner 2026-11-07). Not approved for building.

### 5. Randomized Top shows and refreshable suggestions
- **Top shows:** some randomization so the first 10 Top titles are not always the same.
- **Suggestions ("Because you liked"):** the list keeps working as it does today, but the owner can refresh it; pressing refresh gives a different list.
- Use the designer? Yes (owner 2026-11-07). Idea approved by the owner; not yet approved for building (design first).
