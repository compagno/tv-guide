# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

### 1. Home screen widget for new and upcoming episodes
A home screen widget that shows only **favourited** titles with a **new episode** or an **upcoming episode**. Nothing else.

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

### 5. Quick way to go Home (bottom bar always visible)
Going show → cast member → another show etc. means pressing back many times to reach Home. Keep the **bottom bar always showing** so Home is one tap away.
- Add a setting (in the Settings page, see #3, not yet developed) to **auto-hide the bottom bar when not on Home**; drag up from the bottom edge to reveal it.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 6. Give the app a better name
The app needs a better name than the current one. Suggest some options when it starts.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 7. Demo video explaining how to use the app
A short demo video that explains how to use the app, focused on exactly these four features (owner decision):
1. "Because you liked" suggestions based on the owner's own ticks.
2. Export and import of lists and collections (Liked, Watch later, Disliked, collections) as a file, to back up or move to another phone, with Undo.
3. Collections: named groups of titles, with poster mosaic, sorting and sharing a single collection as a file.
4. New-episode notifications for Liked shows (one tap on Like).
- Not in the demo: scan on open and the other features (owner decision).
- Likely build: `adb shell screenrecord` on an emulator or phone, scripted `adb` taps and swipes to drive the app, `ffmpeg` to trim, join and caption the clips.
- Needs `adb`, `ffmpeg`, and an emulator or phone on Wi-Fi (scans are Wi-Fi only).
- Use the designer? Not yet answered (ask when it starts). Not approved for building.
