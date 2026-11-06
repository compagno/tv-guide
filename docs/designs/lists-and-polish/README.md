# Lists and polish - mockups (proposed, not yet approved)

Open any file below in a browser; the top bar switches device, screen and state. Posters are hotlinked (gradient fallback). Tokens: `docs/designs/design-system.md`.

## Device views (each shows every screen/state via the top bar)
- `small-phone-portrait.html` 360x640
- `small-phone-landscape.html` 640x360
- `large-phone-portrait.html` 412x915
- `large-phone-landscape.html` 915x412
- `tablet-portrait.html` 800x1280
- `tablet-landscape.html` 1280x800

## Screens and states (top-bar groups)
| Part | Group | States |
|---|---|---|
| 3 | Liked | TV, Movies, Empty, Empty with other section filled |
| 3 | Watch later | TV, Movies, Empty (TV), Empty (movies) |
| 4 | Home rows | 3 "Because you liked" rows (TV, Movies), very long title, third row hidden because it has no titles |
| 8, 9 | Detail tiles | Last aired NEW / older (with year), unknown service (TV and movie, no subtext), movie release |

Detail tiles are an excerpt (Where to watch + tiles); the rest of the detail screen is unchanged.

## Part 3 - Watch later page
- Navigation: Home, Liked, Watch later (bottom bar < 600dp; 80dp rail otherwise). Icons: Home house, Liked thumb up (filled when active), Watch later bookmark (filled when active). Labels never wrap (3 items fit 360dp).
- Liked (replaces My List): title "Liked", subtitle "Titles you liked - TV Shows - 7". The Liked | Watch later toggle is gone; only the TV Shows | Movies toggle remains (top right, same position as before). Same list cards and `MyListSorter`. Card button = pink thumb up (tap removes, Undo snackbar).
- Watch later: identical layout, title "Watch later", accent bookmark button on cards. Per section.
- Empty states (per section, per page): icon circle (thumb up pink / bookmark accent), heading, one sentence, primary "Browse TV shows / movies" button to Home.
- Motion: nav selection pill 220ms; page content fades in 450ms; removing a card lets the grid reflow with a short animation. The 280ms slide-out-and-fade of a removed card is a deliberate scope cut (not built). Switching pages keeps each page's scroll position (existing AppShell behaviour).

## Part 4 - "Because you liked <Title>"
- Replaces the single "Suggested for you" row with up to 3 rows, one per most recent liked title. Header: fixed prefix "Because you liked " plus the title, single line. Only the TITLE truncates with an ellipsis; the prefix never does, and "See all" keeps its place at the right. Subtitle: "N similar shows". Card caption: the shared genres (accent-blue, as the old reason text).
- The cut-off cause: reason text was inside card captions. The reason now lives in the row header, so cards show genres only.
- Each candidate appears once, in the row of the liked title it shares most genres with (tie goes to the more recent like). Disliked titles never appear. A row with no titles is not shown (no placeholder).
- Small-phone example with a very long title: `small-phone-portrait.html?v=home&state=tv-long`.
- Row "See all" opens the existing See all grid for that row's titles with the same title as the page title (title truncates to 1 line in the top bar).

## Part 8 - neutral wording (user-visible strings found in `app/src/main`)
Only two user-visible strings name a data provider (both in `ui/detail/TitleDetailContent.kt`, `WhereToWatch`):
| Line | Now | Proposed |
|---|---|---|
| 559 | "Streaming service (from TVmaze)" | "Streaming service" |
| 561-565 (TV and movie) | heading "Streaming service unknown" plus subtext "TVmaze does not list a service for this show." / "Movie data has no streaming-service information." | heading "Unknown service", NO subtext (owner decision) |

Other notes were checked and are already neutral: "Offline - showing saved data", "Search failed or timed out.", "Couldn't load more titles", "Couldn't refresh. Showing the saved copy.", "Couldn't load this show/movie", the detail offline note, "Search online with mobile data". Provider names in code comments, KDoc, error messages thrown in code (`Cinemeta top source can only fetch...`) and the README attribution are not user-visible and stay (CC BY-SA attribution stays in the README).

## Part 9 - date with year
- Last aired tile: "Dead Man's Hand - 12 Mar 2026" (format `d MMM yyyy`, no weekday; the date is bold and never wraps mid-date).
- Coming soon tile (owner decision): "Ghost Town - Sat 14 Nov 2026" (`EEE d MMM yyyy`; weekday kept because it helps for upcoming dates). The movie Release tile already shows the full date.
- NEW state (amber border, pulsing tag) and RECENT tag unchanged.
