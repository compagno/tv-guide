# Future Features

Ideas the owner may want later. **Nothing here is approved.** A feature is only built after the owner explicitly approves it and a design is approved (see the workflow in `CLAUDE.md`).

## Owner's ideas

1. **Show previously loaded data while scanning on open.** Today the scan on open leaves the user facing a bunch of skeleton loaders until data is fetched. Instead, show the previously loaded (cached) data right away while the app scans for updates in the background.
2. **Release calendar.** A month view of what's coming up, with an option to export it to the user's Google Calendar (if possible).
3. **Notification customisation.** Let the user set the time of day for push notifications, according to the phone's time.
4. **Theme and accent colour customisation.** A way for users to make the app feel more personalised to them.
5. **Look into paywalling (research, legal).** Double-check the licensing agreements of the data sources and whether charging is allowed for: Collections (3 or more), export/import, customised notification timing and custom themes. Must be very accurate, as this is a legal consideration. If paywalling is not allowed, check whether a tip jar is. If charging is not allowed at all, explain what would be needed to start charging (e.g. paying for a licence), how much it would cost per month, and whether it is something to do at a later stage. If swapping data sources is the only way, assess whether it is worth it, whether it is possible, and whether it would affect quality. Also consider whether we can avoid any external API/service for paywalling and build all the logic (entitlement/licensing) internally, to stay independent.
6. **Bug: widget shows a title as watched when it is not.** The home widget showed a title with a dimmed yellow "NEW" chip (the watched look), but the details screen showed it was not marked as watched. It may have been marked and unmarked in the past; the owner is not sure. Needs investigation (possible stale widget state after un-marking watched).
