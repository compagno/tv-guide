# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

### 1. Export and import lists
Share lists with someone else who has the same app. It covers **Liked** and **Watch later**, and one file covers both TV and movies. The file format must be easy to extend with new lists.
- **Note (shared with idea 5):** the navigation gets a "More" (options) item, so the main menu stays uncluttered. Export/Import and the Disliked page live inside it. Whichever of idea 1 or idea 5 is built first creates the "More" item and its sub menu; the other one just adds its entry.
- **Export**: one button creates an export file and opens the phone's share sheet (for example to send it over Telegram). The file holds every list.
- **Import**: the user picks what to import, without having to untick titles one by one.
  - First, choose which lists to import (for example Liked yes, Watch later no). A list can be switched off as a whole with one tap.
  - For each chosen list, choose **replace** (the list becomes the imported list) or **merge** (only titles not yet in that list are added).
  - For a merge, the new titles are shown as a list. Everything is ticked by default, with "Select all / none" per list so a whole list can be dropped in one tap, and single titles can still be unticked. Then confirm.

### 2. Home screen widget for new and upcoming episodes
A home screen widget that shows only **favourited** titles with a **new episode** or an **upcoming episode**. Nothing else.

### 3. Genre chips in the detail header and star rating alignment
Two small fixes on the title detail screen:
- **Genre chips:** move the genre chips to the top section of the detail screen, near the title name and the rating/reviews.
- **Star rating alignment:** the review star rating is not vertically aligned with the elements on its sides. Align it.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 4. Back-to-top arrow on See all
The See all (Top) screen also shows the back-to-top arrow (top right) when scrolled far down, the same as the Home page.
- Reuse the Home arrow component and its "scrolled far" rule.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 5. Disliked on its own page
Disliked gets its own menu item and page. This reverses the earlier decision to have no Disliked page; the owner wants it now (2026-11-06).
- Disliked lives in the "More" menu (see the note under idea 1), not as its own bottom bar/rail item.
- The Disliked entry and page are only available when there is at least 1 disliked title; with none, the entry is hidden. Open point: what happens if the last dislike is removed while on the page.
- Open points: layout (same as the Liked page, with TV Shows / Movies toggle and `MyListSorter`?), the card actions, and how it relates to the "Show disliked" filter. Ask the owner when it starts.
- When built, update the project memory in `CLAUDE.md` (navigation and Disliked rules).
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 6. Cast member page with their filmography
Tapping a cast member on the title detail screen opens a new page listing everything that person was in.
- The page has a TV Shows / Movies toggle and shows only the titles of the selected section.
- Today cast members are not tappable and the data sources only give names (and TVmaze photos), so a filmography source must be checked first (free, no API key). Ask the owner when it starts.
- Open points: layout (same carousel/grid look as See all?), what a tap on a title does (open its detail screen, presumably), Back behaviour, and whether the English-only and filter rules apply.
- When built, update the project memory in `CLAUDE.md` (Cast is currently "not tappable").
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 7. Hide the Liked row when nothing is liked
With no liked titles the Liked row would be empty, so do not show it (the "Because you liked" rows already hide themselves when they have no titles).
- Home shows only the rows that have content, such as Top, until the first title is liked.
- The designer agrees (2026-11-06). Owner decisions on the designer's points:
  - Permanent hint row: **no**.
  - One-time dismissible hint "Like a title to get suggestions" (under the hero or above Top; never returns once dismissed or after a like): **yes**.
  - After the first like, the Liked row and the first "Because you liked" row slide and fade in (about 300 ms, the second about 80 ms later), rows below shift down smoothly, no animation at app start: **yes**.
- Use the designer? Yes, for the mockup of the hint and the animation. Not approved for building.
