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

### 4. Randomized Top shows and refreshable suggestions
- **Top shows:** some randomization so the first 10 Top titles are not always the same.
- **Suggestions ("Because you liked"):** the list keeps working as it does today, but the owner can refresh it; pressing refresh gives a different list.
- Use the designer? Yes (owner 2026-11-07). Idea approved by the owner; not yet approved for building (design first).

### 5. "For you" row on Home
A new Home row named **For you**, placed just before the Top row. It suggests titles based on **all** liked titles together, not on one show (unlike the "Because you liked <Title>" rows).
- Open points: how many titles, whether it shares the disliked/filter rules of the Because rows, See all behaviour.
- Use the designer? Not yet answered (ask when it starts). Not approved for building.
