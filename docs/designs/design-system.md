# TV Guide Design System

Dark, cinematic, poster-driven. Material 3 on Android (Compose). Source of truth for `ui/theme`. Established by the Home mockups (`docs/designs/home/`), revision 2.

## Colour tokens
| Token | Hex | Use |
|---|---|---|
| background | #0B0D12 | App background |
| surface | #141822 | Nav, panels |
| surfaceVariant | #1E2330 | Search field, segmented control, icon buttons |
| surfaceHighest | #2A3040 | Skeleton highlight, snackbar, switch off |
| outline | #2F3647 | Borders |
| onBackground | #F2F4F8 | Primary text |
| onMuted | #9AA3B5 | Secondary text |
| accent (primary) | #8B7BFF | Selected state, toggle, primary highlights |
| accentSecondary | #5EC8FF | Kickers, "Because you like..." reasons |
| onAccent | #0B0D12 | Text on accent |
| favourite | #FF4D79 | Favourite (heart) state |
| newEpisode | #FFB020 | "NEW" badge (episode aired 7 days ago or less) |
| recent | surfaceHighest bg, onMuted text | "RECENT" badge (aired 8-30 days ago), no pulse |

Posters come from the data sources (TVmaze `image.medium`, Cinemeta `poster`). Fallback when an image fails: deterministic gradient (from title) with the title text on the poster. Overlay a bottom scrim (black ~65% to transparent). Hero backdrop = blurred poster (22dp blur, slow zoom) plus scrim, with the sharp poster beside the text.

## Typography (Roboto / system)
Brand wordmark "Nudge" 20/800 in ONE solid colour = accent (primary) token, follows the theme (Violet default #8B7BFF), never two-tone; hero title 24-42/800 (scales with width); screen title 20/700; row title 17/700; body 15; card caption 12 (secondary 11, muted); chip/button 13; kicker 11 uppercase, tracking 1. M3 mapping: headlineLarge (hero), titleLarge (screen), titleMedium (row), labelLarge (buttons/chips), labelSmall (badges).

## Spacing (4dp grid)
4, 8, 12, 16 (gutter; 24 at >= 900dp), 24 (between rows), 32.

## Shape
Small 8dp (chips, badges), Medium 12dp (posters), Large 20dp (hero, panels), Pill (search, buttons, segmented control).

## Motion
Easing cubic-bezier(.2,0,0,1). Durations: 120 press, 220 state change, 280 expand/collapse, 450 content reveal, 600 hero cross-fade. Heart toggle: 300ms pop. Snackbar auto-dismiss 3s (Undo for favourite changes). Skeleton shimmer 1.3s loop. Honour reduced motion.

## Layout (window size classes)
| Width | Class | Navigation | Poster width | Gutter | See-all columns |
|---|---|---|---|---|---|
| < 600dp | Compact | Bottom nav (64dp) | 128dp | 16 | adaptive, min ~96dp (3 on phones) |
| 600-899dp | Medium | Nav rail (80dp) | 148dp | 16 | adaptive, min ~140dp |
| >= 900dp | Expanded | Nav rail | 168dp | 24 | adaptive, min ~160dp |
Posters 2:3. Hero 340-420dp tall on compact, 300-440dp on larger; phone landscape (height < 500dp) fixed 220dp. Use window size classes and adaptive grids (`GridCells.Adaptive`), no fixed device sizes.

## Shared components
- **SegmentedToggle** (TV Shows / Movies), sliding thumb.
- **SearchField** (pill, 44dp, clear button when text present).
- **FilterButton** with active-count badge; **FilterPanel**: animated expand, chip groups (network/service: Netflix, HBO, Apple TV+, Prime Video, Disney+, Hulu - TV Shows section only; genre - both sections). In Movies the whole Network / service group is hidden and service is not used for filtering, full-width "Clear all filters" button.
- **HeroBanner**: auto-advancing pager (5s), blurred backdrop, poster, kicker, title, meta, Favourite button, dots.
- **TitleCarousel**: title + subtitle + "See all" text button, horizontal scroll (max 12 items).
- **PosterCard**: poster image with gradient fallback, heart button (36dp visual, 48dp touch target), optional NEW badge, caption (service - genre, or reason).
- **SeeAllScreen**: top bar with back arrow, title, count, applied-filter summary, adaptive poster grid.
- **MyListScreen** (also opened by Favourites "See all"): top bar with back arrow, adaptive grid of list cards (poster, title, service - genre - year, full-text episode info, heart to remove); columns = `GridCells.Adaptive(~320dp)` so 1 column on portrait phones, 2-3 on landscape/tablets. Episode text: amber "New episode: Season 1, Episode 1"; blue "Coming soon: Fri 14 Nov - Season 3, Episode 7" (only when the date is known); otherwise muted "No new or upcoming episodes known".
- Episode states: NEW (amber, pulsing) for <= 7 days; RECENT (neutral badge, e.g. "RECENT S3 E2") for 8-30 days; on My List "New episode: Season 3, Episode 4" (amber) or "Recent episode: Season 3, Episode 2" (muted). Older than 30 days shows no badge.
- **BackToTopButton**: 40dp accent circle, top right below the top bar, appears after scrolling about 700dp, fades/scales in and out (220ms), jumps instantly to top.
- **OfflineIndicator**: small muted line with amber dot, "Offline - showing saved data", under the top bar; shown when on mobile data.
- **ScanStatusPill**, **Skeletons**, **Snackbar** (with Undo), **BottomNav / NavRail** (Home, My List). There is no Search tab (search field is on Home). Settings is a page in the More menu (see the Settings section below).

## Permanent behaviour (scan, notifications)
- New-episode alerts are always on.
- Scan on open is always on, per section (TV Shows / Movies). Switching section starts a new scan for that section, skipped if it was scanned in the last 24h. Scans respect the saved filters.
- Scans run on Wi-Fi only. On mobile data the previous saved data is shown with the OfflineIndicator.
- All carousels scroll horizontally (swipe).

## Filter retention rule
Service and genre selections are stored independently and persist on device. Switching TV Shows -> Movies -> TV Shows keeps the TV service selection: while in Movies the service selection is kept but hidden and ignored (badge counts genres only); on returning to TV the service chips and badge count (services + genres) are restored.

## Rules
- Movies and TV shows share every layout; only data differs.
- Only one tracking state exists: Favourite (pink heart). New-episode badge shows on favourites.
- Filters apply to hero, Suggested and Top (and search results); Favourites ignore filters.
- No dead controls: every visible button must do something; placeholders say which later feature owns them.
- Never rely on colour alone; add content descriptions.

## Search additions (docs/designs/find-any-show/)
Search itself is unchanged (Home results grid, filter panel, heart). New only: thin 3dp accent progress line while the online search runs; no-results text variants (English-only hint, filters hint); mobile-data prompt box ("Search using mobile data for this one search?" Search / Cancel, never remembered); error box with Retry (10s timeout).

## Title detail additions (proposed, docs/designs/title-detail/, not yet approved)
- TitleDetailScreen: pushed screen with back arrow (no bottom nav / rail). Hero = blurred poster backdrop + sharp poster (104-150dp on phones, up to 230dp on tablet) + kicker, title (24-40/800), meta line (year, star rating, runtime, service pill), NEW badge. Landscape = two panes (40% identity + actions, 60% scrolling details). Sections: Overview (4 lines + More, 280ms), genre tags (non-interactive), Trailer button, Where to watch card, Last aired / Coming soon tiles (movie: Release tile), Similar row, data attribution. Missing fields are omitted or get a muted placeholder.
- Detail actions: Favourite (pink fill when on) and Watch later (outline; accent tint and filled bookmark when on), 44dp pill buttons side by side, Undo snackbar.
- Similar row: TitleCarousel with PosterCards, "Similar shows" / "Similar movies", subtitle "Because of <genres>".
- My List list toggle: second SegmentedToggle (Favourites | Watch later, count per label) next to / above the TV Shows | Movies toggle. Watch later card button = accent bookmark (instead of pink heart). Empty state per list: icon circle, title, one sentence, primary button.
- States: loading (known data plus skeleton and 3dp progress line), error (box with Retry), no Wi-Fi and not saved (box with one-time mobile-data action), saved copy with offline note (amber dot).
- Trailer button: 16:9 backdrop thumbnail with play disc, label "Watch trailer", "Opens YouTube outside the app"; hidden if no link; disabled (55% opacity, note) off Wi-Fi.
- Cast row: 72dp (84dp wide) circular photo or initials-on-gradient placeholder, name 12/700, character 11 muted; hidden when no data.
- HeroBanner update (proposed, docs/designs/title-detail/hero-watch-later.html): up to 6 slides, never padded. Order: Favourites with NEW episode / movie released within 30 days, then Watch later titles with the same condition (identical look, no label or chip), then Trending only if it would be suggested (shares a genre with a Favourite, not a Favourite, passes filters); never filler. With no Favourites: up to 3 top titles. Within a group: newest aired first, then name. Filters apply; ended/unaired TV rules unchanged. Kickers: "New episode S1E4 - service", "New release - date", "Trending on <service>". Indicator = existing dots (6dp, active 18dp); fits 6 on 360dp; 1 slide = no dots, no auto-advance. Swipe pauses auto-advance 10s; tap opens detail.

## Lists and polish additions (proposed, docs/designs/lists-and-polish/, not yet approved)
- Navigation: Home, Liked, Watch later (bottom bar / rail). Icons: house, thumb up, bookmark (outlined, filled when active). Liked (was My List) = liked titles only (TV Shows | Movies toggle only); Watch later = same layout, accent bookmark on cards, own empty state per section.
- "Because you liked <Title>" rows: up to 3 (most recent likes); header = fixed prefix + single-line title with ellipsis (prefix never truncates), subtitle "N similar shows", genres as card caption; each title only in its best-matching row; empty rows hidden.
- User-visible text never names data providers (TVmaze, Cinemeta, Wikidata).
- Unknown streaming service: heading "Unknown service", no subtext. Detail tiles: Last aired "d MMM yyyy"; Coming soon "EEE d MMM yyyy".

## Export and import additions (docs/designs/export-import/, approved)
Tokens (all in `AppColors`, `ui/theme/Theme.kt`):
- **Success** `#4CD6A0` on **SuccessContainer** `#143A2E` (the "added" chip, the big tick of a finished import).
- **Danger** `#FF6B6B` / **DangerText** `#FF9A9A` on **DangerContainer** `#3A2024` (the "removed" chip, the invalid-file icon).
- **Note boxes** (fill / border / text): Danger `#2A1D22` / `#5B2F3A` / `#FFD5D5`; Warning `#2C2313` / `#5B4513` / `#FFE3A8`; Info `#14283A` / `#264A66` / `#CFE8FF`. **WarningContainer** `#3A2D12` is the big-icon circle of a newer-version file.
- **AccentTile** `#2B2660` with **OnAccentTile** `#CFC8FF` (Export card and More menu icon tile); **InfoTile** `#12384A` with AccentSecondary (Import card tile).
- **OnWarning** `#1A1200` (text on the amber Replace / "Import and remove" button). **ControlOff** `#8A93A8` (switch knob off), **CheckboxBorder** `#7B8397`, **OnDisabled** `#7B8397` (text on a disabled button). **ListCardOnBorder** `#4B4290` (border of an import list card that is switched on).

Components (`ui/exchange/ExchangeWidgets.kt`, `ExportImportScreen.kt`, `ImportSheets.kt`, `ui/MoreMenu.kt`):
- **Page card**: Surface fill, 1dp Outline border, 20dp corners, 16dp padding, 12dp gaps; Import and Export cards sit side by side on expanded windows and on tall medium windows (tablet portrait), stacked otherwise.
- **Switch track** 52x32dp pill (Accent on, SurfaceHighest off, knob slides in `Motion.STATE_CHANGE`). **Tick box** 24dp, 6dp corners, 2dp border, Accent fill with a tick when on.
- **Note box**: 12dp corners, icon + text in the Danger / Warning / Info colours above. **Big state**: 72dp circle with a 36dp icon, title, 14sp muted text (invalid file, empty file, import complete).
- **Buttons**: pill, 48dp (compact 36dp visual with a 48dp touch target); Primary (Accent), Secondary (SurfaceVariant + border), Warning (amber), Disabled (SurfaceHighest).
- **Sheet kinds** for the Import sheet: bottom sheet (compact width, 92% tall), centred dialog (rail layouts, up to 660dp wide, 86-88% tall) and full screen (short windows, a phone in landscape). The More menu is a bottom sheet with the bottom bar and a 300dp popup beside the rail.

## Detail star, Disliked page, hidden Liked row (proposed, docs/designs/detail-disliked-liked-row/, not yet approved)
- Detail meta line: every item is a 24dp-high box centred on one common line (FlowRow `itemVerticalAlignment = Center`, text with `LineHeightStyle(Alignment.Center, Trim.Both)`); star = core Star icon 16dp amber + bold rating text instead of the text glyph.
- Disliked page: More menu entry (thumb-down tile, count subtitle, hidden at 0), page = Liked layout without card buttons, More stays highlighted, back arrow, auto back when the last dislike is removed.
- Home first-run hint: small callout bubble (info-note colours, 12dp corners, tail) anchored to the hero Like button, overlaying the hero with NO layout space; X dismisses (150 ms fade), no trace and no shift. One-time: never after dismiss or the first like; no entrance animation at app start. First like: "Your picks" then the first Because row expand + fade + rise 24dp, 300 ms, second 80 ms later; no animation at app start. Last like removed: row collapses out over 220 ms, hint does not return.

## Collections, Disliked export (proposed, docs/designs/collections/, not yet approved)
No new colour tokens. New components:
- **Collection row card**: Surface, 1dp Outline, 20dp corners, 12dp padding; 72dp 2x2 poster mosaic (12dp corners, 2dp gaps; folder-style icon tile when empty), name 16/700 (ellipsis), counts 13 muted ("3 TV shows - 4 movies", zero parts omitted, "Empty"), up to 3 genre chips (11sp, 8dp corners, SurfaceHighest) + "+N" outlined chip; Share and overflow icon buttons (40dp visual) in a column on the right. Grid = `GridCells.Adaptive(~340dp)`.
- **Sort chip** (36dp pill, SurfaceVariant + border, sort icon + label + arrow) opening an M3 dropdown with radio items (Last added, Name A to Z, Most titles); choice stored in DataStore.
- **Extended FAB** 56dp, 16dp corners, Accent: "New collection" (Collections page) and "Add titles" (details). Lists end with a 96dp spacer so the FAB never hides a row.
- **Collection detail card**: Liked-page list card plus a 40dp close icon (remove from collection, 220ms slide-out, Undo snackbar).
- **Name dialog** (create / rename): M3 dialog, 28dp corners, outlined field with label "Name", 40 character counter, inline error (duplicate name, case-insensitive), Create / Save disabled until valid. **Delete dialog**: danger icon circle, text explains titles stay elsewhere, Delete button in Danger colour, Undo snackbar after.
- **Add to collection button** (title detail actions): outline pill with collections icon; when the title is in a collection it uses AccentTile fill, Accent border and reads "In <name>" / "In N collections". Opens the **Add to collection sheet** (sheet kinds as Import: bottom sheet, dialog on rails, full screen on phone landscape): "New collection" dashed row, one tick row per collection, Done.
- **Add titles picker** (sheet): search field, filter chips All saved / Liked / Watch later, tick rows (titles already inside are ticked, dimmed, labelled "In this collection"), confirm button states the count.
- **Export page**: section "Lists" (Liked, Watch later, Disliked) and section "Collections": ONE parent tick row "Collections" (tri-state: empty, dash when only some children are ticked, tick; subtitle "All 4 collections" / "2 of 4 selected") with the individual collection rows nested below it (16dp indent, 2dp Outline guide line). Ticking the parent ticks or unticks all children; empty collections are greyed and not counted. Button "Export and share" with a "3 lists and 2 collections selected" line. File name `tv-guide-export-YYYY-MM-DD.json` (quick share keeps `tv-guide-collection-<name>-<date>.json` / `tv-guide-collections-<date>.json`).
- **Import sheet**: section "Lists" (Liked, Watch later, Disliked cards) and section "Collections": ONE parent card (switch with an indeterminate middle position when only some children are on, collapse chevron) containing one card per collection, each containing its Merge / Replace and title ticks (hierarchy Collections > collection > titles). Collection badges: "On this phone" (Merge / Replace as lists) or "New" (Success colours; no Merge / Replace, created with the ticked titles). A single-collection file still shows the parent with one child. The result sheet mirrors this: one "Collections" line (n imported, m created) with indented per-collection lines. Liked / Disliked exclusivity shown as an amber note on the affected card.
- More menu order: Disliked (hidden at 0), Collections (subtitle "N collections"), Export and import (subtitle "Lists and collections").

## Home refresh, For you, See all arrow (proposed, docs/designs/home-refresh-foryou/, not yet approved)
No new colour tokens and no change to existing components. New: **Refresh icon** in a row header (core Refresh icon, 16dp plain, OnMuted at 75%, no background, 48dp touch target, left of "See all"); tap = spin, accent while loading, cards fade out/left 120 ms then new cards fade in and rise 8dp with 40 ms stagger (280 ms), subtitle turns AccentSecondary "Updated - N new suggestions" for 2.5 s, snackbar "No other suggestions right now" when nothing differs. **For you** row between the Because rows and Top (2+ likes, 12 cards, same filter/dislike rules, refresh icon, See all = Top-style grid). The **Top** row has the same refresh icon (shuffles to a different set; first load = random from the best 30 weighted to higher ranks, session-stable). All See all grids: lazy loaded, max 500 titles (never shown on screen), existing BackToTopButton (>700dp).

## Settings, mobile-data notice, bottom bar, cut-off texts (approved 2026-11-13, docs/designs/settings-and-nav/)
No new colour tokens (notice uses the Warning note colours, switch is the existing 52x32dp switch).
- **Settings page** (More menu last row, gear tile in AccentTile colours): Liked-style top bar with back arrow, bar/rail stays and More highlighted; grouped rows (Data, Navigation, Alerts and about), max width 640dp centred; changes apply at once. Rows: Always use mobile data when Wi-Fi is unavailable (off), Auto-hide bottom bar when not on Home (off), New-episode notifications (opens Android settings), About (version, credits).
- **Mobile-data notice**: 40dp strip above the whole screen (above the rail), amber dot + text "Using mobile data because Wi-Fi is unavailable" (short "Using mobile data (no Wi-Fi)" on 360dp portrait), "Turn off" text button (switches setting off, snackbar with Undo) and an X (48dp target). Shown on every page only when the setting is on and there is no Wi-Fi; pushes content, slides 220ms; replaces the "Offline - showing saved data" line while shown. X dismissal is stored on the device and lasts until Wi-Fi availability changes (snackbar "Notice hidden until Wi-Fi changes."). With the setting on, the "use mobile data once" prompts (detail, search, Cast page) do not appear and the trailer button is enabled.
- **Bottom bar**: visible on every page including detail and Cast page by default; Home from a deeper page pops to Home; tapping the tab already open does nothing new. Auto-hide on: bar only on Home; elsewhere hidden with a 36x4dp handle; drag up ~24dp (or tap the handle zone) from the bottom edge, above the system gesture area, slides it in over 220ms (rail from the left); hides after 4s untouched or on tap outside; hint pill for 3.5s the first time.
- **Cut-off texts**: names that identify something wrap to 2 lines (poster card name, collection names, Export/Import collection names, list and See all top bar titles); hero title 3 lines (2 on short landscape), hero kicker 2; detail hero title, cast name and character no limit; nav and rail labels cap font scale at 130%. Kept: detail top bar title, service tile, overview 4 lines, Home "Because you liked" header, counts, chips, buttons, badges.

## Themes: accent colour, background and colours (docs/designs/notification-time-and-themes/, appearance-v2/ and appearance-v3/, approved)
- **Owner rule: the default theme (Violet + Dark) never changes.** Every default token keeps its original value (`DefaultThemePinTest` pins them). Nothing except the accent adapts any more (appearance-v3): the old per-background variants of Like, NEW, star and alerts, the 25 degree clash shift, the NEW outline on Light and the "keep their own colours" note are gone (superseded captions in the v1 and v2 mockups).
- The colours that follow the owner's choice are read through `AppColors` from `ThemeState.palette` (built by `ThemePalette.of(Appearance)` in `ui/theme`); a change cross-fades over 220 ms (`Motion.STATE_CHANGE`).
- **Backgrounds** (six): Dark (default) #0B0D12 / surface #141822 / variant #1E2330 / highest #2A3040 / outline #2F3647; AMOLED #000000 / #0A0B0F / #14161C / #22252E / #22252C; Midnight #0A1024, Forest #0A1510, Plum #150C1A (surfaces = page + 5%, 10%, 17% white, outline 20% white); Light #F6F7FB / #FFFFFF / #EBEEF5 / #DADFEA / #C3C9D8. Text: #F2F4F8 with muted #9AA3B5 (AMOLED #A0A7B8) on dark, #12151C with muted #4A5163 on Light.
- **Accents**: six presets (primary / secondary): Violet #8B7BFF / #5EC8FF (default), Blue #4F8DFF / #7FE3D0, Teal #2CD3C0 / #8FB5FF, Green #5BD67A / #7FD0FF, Magenta #E26BFF / #8FD0FF, Silver #C9D0DE / #7FC8FF; plus **Custom** (any colour, default #3A7BFF, hue / saturation / brightness sliders or a hex field; secondary = hue + 160 degrees, 80% saturation, 65% lightness).
- **Accent contrast rule (kept)**: the accent used as text or icon keeps its hue and saturation and moves its HSL lightness in 0.01 steps (lighter on dark backgrounds, darker on Light) until it has 4.5:1 against surfaceVariant (then 3:1 on every other surface); the secondary accent is fitted the same way; text on an accent fill is #0B0D12 or white by contrast. The Appearance page shows "You chose / Shown as" and an "Adjusted ... Hue is kept, only the lightness moved" notice when the colour moved.
- **Configurable colours** (Appearance > Colours, `ColourChoices`): Like (#FF4D79), NEW (#FFB020, label Auto / Dark / Light), Rating star (#FFB020), Error (#FF9A9A), Warning (#FFE3A8) and, under "More status colours", Info (#CFE8FF) and Success (#4CD6A0). The defaults are the ORIGINAL app values on every background, and a chosen colour is used exactly (never fitted or shifted). Stored in DataStore as `colour_<name>` hex text; absent, unreadable or unknown means original; always opaque; a colour set back to its original is removed.
- **Labels**: Like label = original white while Like is the original pink, otherwise dark (#0B0D12) or white by contrast. NEW label Auto = the original #2A1B00 while NEW is the original amber, otherwise dark or white by contrast; Dark and Light force it. The label on the Replace (NEW fill) button follows the NEW fill (`onWarning`).
- **Alert tints**: a changed alert colour is the text and icon colour; its fill and container are that colour at 16% over the surface, its border at 40%. An unchanged alert keeps the original fixed fills, containers and borders (pixel identical to the original app), also on Light.
- **Low-contrast hint** (`ColourContrast`, never changes a colour by itself): Like, NEW, star under 3:1 against the page background; Error, Warning, Info, Success under 4.5:1 against the surface; the NEW label under 4.5:1 on its fill. Shown in the picker (dashed neutral box with an optional "Make it readable" link that moves lightness only), as a "!" on the row and as a line under the preview. The original colours are all fine on the dark backgrounds and mostly pale on Light (Like is 2.98:1 there).
- **Reset**: Appearance has "Reset accent and background" (accent, custom colour and background only); Colours has a Reset per colour (NEW also resets its label) and "Reset all colours" (colours and NEW label only).
- Derived tokens: AccentTile = accent 22% over the background, OnAccentTile = accent 60% over the page text colour, AccentMiddle = accent 65%, ListCardOnBorder = accent 45% (over the background). The default keeps its original hand-picked values (AccentTile #2B2660, OnAccentTile #CFC8FF, AccentMiddle #5B50B8, ListCardOnBorder #4B4290).
- **Light**: hero and detail scrims stay dark (#0B0D12 base) and text over posters and the hero uses `AppColors.OnScrim` (#F2F4F8); status and navigation bar icons turn dark; the detail hero has rounded bottom corners (20dp) above the light page; the Material scheme is a light one. The home widget keeps its own dark colours.
- **Settings page** is grouped Data, Navigation, Alerts (New-episode notifications link, Notification time), Appearance, About; the Theme row shows "Custom - Midnight" style summaries (never the hex, 2 lines then ellipsis), only a 24dp accent dot and the chevron at the end; the Notification time value box drops under the subtitle when the row is narrower than 22 text sizes (`RowLayoutRule`). Time picker: Material 3 dialog (28dp corners, 328dp wide), Default 18:00 / Cancel / OK, keyboard toggle, typed input on short screens, confirmation "Alerts will arrive at 18:00".
- **Appearance page**: titled PREVIEW card (2dp border in the muted text colour, dashed divider, "Sample only, nothing here is tappable"; Error, Warning, Info and Success samples), accent swatches (40dp, 48dp cell) with a rainbow Custom swatch, six background cards (min 112dp, 2 to 4 columns), a "Colours" row ("Original" or "N changed" plus four colour dots) and the reset. **Layout** (`AppearanceLayoutRule`): portrait phones use one column; from 700dp wide or in any landscape the preview stays in its own pane on the left (44% by default, 40% from 900dp wide, 42% on a short screen where short wins) and the options scroll independently on the right (max 680dp); screens under 500dp tall use a compact preview (44dp hero strip, no mini nav bar, no sub-title).
- **Colours page**: grouped cards Highlights (Like, NEW, Rating star), Alerts (Error, Warning) and a collapsed "More status colours" (Info, Success). Each colour is an accordion row (dot, name, use, hex, "Changed" tag, "!" when low contrast); open = "Original" + 12 presets, hue / saturation / brightness sliders (saved when the finger lifts, preview follows live), hex field, per-colour Reset and the contrast hint. On a portrait phone a sticky live strip (Like, NEW, star, four alerts) is tappable: a tap works like tapping that colour's section (`ColourStrip`, `AccordionState.reveal`): its row opens, the others close, "More status colours" expands for Info and Success, and the row scrolls into view.
- **Status colours** (import / export, collections, delete): `Success`, `Danger`, containers, note borders and `OnWarning` / `OnDanger` are palette tokens (original values at default). `AppColors.onFill(FillKind)` gives the label colour for Like and accent fills.

## Watch later tools (sort/genre REVERTED 2026-11-17; strip kept)
Sort/Genre chips, the genre panel and the runtime field were removed again at the owner's request. Kept: the **auto-hide strip**: while auto-hide has hidden the bar off Home, a solid 16dp strip (Surface, 1dp Outline, 36x4dp handle; 16dp wide on the left with a rail) is part of the layout; a revealed bar slides over it. The touch zone is NO LONGER 48dp (owner request 2026-11-17): only the visible strip reacts to the tap or slide-up reveal; taps just above it go to the page.

## Release calendar (docs/designs/release-calendar/, approved 2026-11-17)
- Reached from a "Release calendar" row in the More menu, styled like the other rows with no tag or highlight (pushed page, back arrow, More stays highlighted). Top bar: back, title, Filter button (same Home filters), "Add to calendar" button.
- Month grid: Monday-first (device setting), 7 columns, cell 12dp radius, surface fill. Today = filled accent day number; selected = accent 28% tint + accent border. Markers: violet dot (accent) = episode of a Liked show / Liked movie, blue dot (accentSecondary) = other upcoming title, dots 50% opacity = already out; max 3 dots then "+n". Tablet: 2 title chips per cell. Month nav arrows 44dp, "Today" chip 36dp.
- Day panel: full date + count, groups "Your Liked shows/movies" then "More to watch"; compact release row (56-64dp poster, name 2 lines, service - genre, blue episode text, "New series"/"Movie" badge, 44dp add-to-calendar button). Landscape = two panes (grid | day panel). Liked titles ignore filters, filters narrow "More to watch" only.
- Add to calendar sheet: radio groups (what, period), live event count, info note, primary "Create calendar file" (.ics via FileProvider, all-day events, stable UIDs; no permission, no sign-in). Per-row button uses the calendar app's insert intent.
