# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

### 1. Export and import lists
Share lists with someone else who has the same app. It covers **Liked** and **Watch later**, and one file covers both TV and movies. The file format must be easy to extend with new lists.
- **Export**: one button creates an export file and opens the phone's share sheet (for example to send it over Telegram). The file holds every list.
- **Import**: the user picks what to import, without having to untick titles one by one.
  - First, choose which lists to import (for example Liked yes, Watch later no). A list can be switched off as a whole with one tap.
  - For each chosen list, choose **replace** (the list becomes the imported list) or **merge** (only titles not yet in that list are added).
  - For a merge, the new titles are shown as a list. Everything is ticked by default, with "Select all / none" per list so a whole list can be dropped in one tap, and single titles can still be unticked. Then confirm.

### 2. Home screen widget for new and upcoming episodes
A home screen widget that shows only **favourited** titles with a **new episode** or an **upcoming episode**. Nothing else.

### 3. Watch later on its own page
Move the Watch later list out of My List and give it its own menu item and page. My List then shows Liked only, so the Liked | Watch later toggle goes away.
- Navigation grows from Home and My List to Home, My List and Watch later.
- The designer is to be used (owner answer, 2026-11-06). Not started.
- When built, update the project memory in `CLAUDE.md` (navigation, My List toggle and the `my_list_mode` DataStore value).

### 4. Fix the cut-off "Because you liked ..." text
The "Because you liked ..." text is cut off on small screens because there is not enough space.
- Make the text shorter, or show it differently.
- Owner's suggestion: give each liked title its own row, titled for example "Because you liked South Park", and fill that row with the titles related to it.
- Open points: how many liked titles get a row, what happens to titles related to several liked titles, and the Suggested list rules (disliked titles stay hidden). Ask the owner when it starts.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 5. Genre chips in the detail header and star rating alignment
Two small fixes on the title detail screen:
- **Genre chips:** move the genre chips to the top section of the detail screen, near the title name and the rating/reviews.
- **Star rating alignment:** the review star rating is not vertically aligned with the elements on its sides. Align it.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 6. Back-to-top arrow on See all
The See all (Top) screen also shows the back-to-top arrow (top right) when scrolled far down, the same as the Home page.
- Reuse the Home arrow component and its "scrolled far" rule.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 7. Disliked on its own page
Disliked gets its own menu item and page. This reverses the earlier decision to have no Disliked page; the owner wants it now (2026-11-06).
- Navigation grows to include a Disliked item next to Home and My List.
- The Disliked item and page are only available when there is at least 1 disliked title; with none, the item is hidden. Open point: what happens if the last dislike is removed while on the page.
- Open points: layout (same as the Liked page, with TV Shows / Movies toggle and `MyListSorter`?), the card actions ("Remove dislike", "Move to Liked"), and how it relates to the "Show disliked" filter. Ask the owner when it starts.
- When built, update the project memory in `CLAUDE.md` (navigation and Disliked rules).
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 8. Remove mentions of TVmaze and other third-party tools from the UI
Clean up every place where the app names TVmaze or another third-party data source in text the user sees.
- Example: when the streaming service is unknown, the subtext mentions TVmaze. Use neutral wording (or omit it).
- Check all screens, notes and error messages. The TVmaze attribution stays in the README (CC BY-SA).
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 9. Year in "Last aired" date on the detail screen
The "Last aired" tile on the title detail screen shows the date with the year included (for example "12 Mar 2026").
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 10. Cast member page with their filmography
Tapping a cast member on the title detail screen opens a new page listing everything that person was in.
- The page has a TV Shows / Movies toggle and shows only the titles of the selected section.
- Today cast members are not tappable and the data sources only give names (and TVmaze photos), so a filmography source must be checked first (free, no API key). Ask the owner when it starts.
- Open points: layout (same carousel/grid look as See all?), what a tap on a title does (open its detail screen, presumably), Back behaviour, and whether the English-only and filter rules apply.
- When built, update the project memory in `CLAUDE.md` (Cast is currently "not tappable").
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 11. Hide the Liked and Suggested rows when nothing is liked
With no liked titles, both the Liked row and the Suggested row would be empty (Suggested is built from likes), so do not show either row.
- Home shows only the rows that have content, such as Top, until the first title is liked.
- The designer agrees (2026-11-06). Owner decisions on the designer's points:
  - Permanent hint row: **no**.
  - One-time dismissible hint "Like a title to get suggestions" (under the hero or above Top; never returns once dismissed or after a like): **yes**.
  - After the first like, Liked slides and fades in (about 300 ms), Suggested about 80 ms later, rows below shift down smoothly, no animation at app start: **yes**.
  - Likes exist but Suggested has no results: **keep the Suggested row and show it empty** (not hidden). Only the no-likes case hides both rows.
- Use the designer? Yes, for the mockup of the hint and the animation. Not approved for building.
