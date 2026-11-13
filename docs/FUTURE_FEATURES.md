# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

### 1. Home screen widget for new and upcoming episodes
A home screen widget that shows only **favourited** titles with a **new episode** or an **upcoming episode**. Nothing else.

### 2. Give the app a better name
The app needs a better name than the current one. Suggest some options when it starts.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.

### 3. Demo video explaining how to use the app
A short demo video that explains how to use the app, focused on exactly these five features (owner decision):
1. "Because you liked" suggestions based on the owner's own ticks.
2. Export and import of lists and collections (Liked, Watch later, Disliked, collections) as a file, to back up or move to another phone, with Undo.
3. Collections: named groups of titles, with poster mosaic, sorting and sharing a single collection as a file.
4. New-episode notifications for Liked shows (one tap on Like).
5. Home screen widget showing only Liked titles with a new or upcoming episode (built 2026-11-13).
- Not in the demo: scan on open and the other features (owner decision).
- Likely build: `adb shell screenrecord` on an emulator or phone, scripted `adb` taps and swipes to drive the app, `ffmpeg` to trim, join and caption the clips.
- Needs `adb`, `ffmpeg`, and an emulator or phone on Wi-Fi (scans are Wi-Fi only).
- Use the designer? Not yet answered (ask when it starts). Not approved for building.
