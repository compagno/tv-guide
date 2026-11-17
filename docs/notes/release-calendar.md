# Release calendar

Owner-approved design: `docs/designs/release-calendar/`, section "Release calendar" in `docs/designs/design-system.md`.

- Entry: More menu row "Release calendar" only (pushed page, More stays highlighted, Back goes Home). Saved as `release_calendar`.
- Reads SAVED data only, never scans or uses the network (`SavedCalendarSources`: Liked titles + saved scan titles + saved episodes from `TitleDetailsStore`; movies use `Title.premiered`). Limitation: a show that is not Liked only has episodes when its detail screen was opened (or a scan saved them), so "More to watch" for TV can be sparse; Liked shows are kept up to date by `LikedEpisodesSaver`. Accepted by design (no scan of its own).
- Rules live in `domain/calendar/ReleaseCalendar.kt`: S1E1 is a "New series"; Liked titles ignore filters, filters narrow "More to watch" only (movies have no service filter); an "empty month" means nothing known at all (filters do not make a month empty); back range is 6 months before the current month, no limit forwards.
- Month grid is Monday first (`MonthGrid.DEFAULT_FIRST_DAY`), blank cells before and after the month.
- Section and filters are the Home preferences (shared DataStore). Month and selected day are in `SavedStateHandle` (`calendar_month`, `calendar_selected`).
- Layout: phones portrait = one scrolling column; window wider than tall = two panes (grid | day panel); expanded width (840dp+) shows two title chips per cell instead of dots; short windows use low cells. The day panel container has the test tag `dayPanel`.
- Add to calendar: sheet (bottom sheet on phones, dialog on wide/short windows) with scope (Liked only default / Everything shown with filters) and period (shown month / from today up to, not including, today + 3 months). `IcsWriter`: all-day events (exclusive `DTEND`), no `VALARM`, UID = `<title id>-s<season>e<number>@nudge` (stable even if the date moves, so re-import updates), 75-byte line folding. The file is written by `ReleaseCalendarViewModel.onCreateFile` (so a rotation does not cancel it) to the cache via the existing `ExportFileWriter` / FileProvider (`Nudge-releases.ics`); the screen reacts to `fileEvent` and opens it with `ACTION_VIEW text/calendar` in a chooser. No permission, no sign-in.
- Per-row button: `CalendarInsertIntent` (ACTION_INSERT into `CalendarContract.Events`, all-day times as UTC midnight, no reminder).
- User-visible text names no data provider; a missing service reads "Streaming service". Dates are always English (`CalendarDateText`).
- Small deviation: the offline line uses a plain hyphen ("Offline - showing saved data") as in the mockup and the pinned tests; other pages use an en dash.
- Performance: the releases are worked out once per change of saved data or preferences (`Data`: all, shown, grouped by date, months with releases) on a background dispatcher (injected, `Dispatchers.Default` in the app); taps only rebuild the cheap cell list. The export count is only computed while the sheet is open.
- The app `Clock` is `util/SystemZoneClock` (reads the phone's zone each time), so "today" follows a time zone change.
