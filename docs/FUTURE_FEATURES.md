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

### 3. Settings menu item (inside "More") with a mobile-data option
A new **Settings** item in the "More" menu with a few basic settings (suggest some when it starts).
- Key setting: **Always use mobile data when Wi-Fi is unavailable**. Default **off**.
- When it is on and there is no Wi-Fi, show a small notice on every page (in the menu or as a bar at the top) with a way to switch the setting off right from the notice.
- When it is on and Wi-Fi is off (mobile data already in use), the "use mobile data once" option must not show (may need no change).
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 4. Fix texts that get cut off
Some texts are truncated (ellipsis "…" or clipped). **Ask the owner where when it starts**, suggesting these likely places (code uses ellipsis/maxLines there):
- Poster card titles in carousels and grids (`Poster.kt`).
- Hero banner title and description (`Hero.kt`).
- Title detail screen: title, episode text, cast names, service tile (`TitleDetailContent.kt`).
- Collections: collection names, card titles, "Add to collection" sheet (`ui/collections/`).
- Export / Import screens and sheets (`ui/exchange/`).
- List pages and search results (`ListScreens.kt`) and the nav bar / More menu labels (`AppShell.kt`).
- Also check large font size / small phones / landscape, where text is most likely to clip.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.
