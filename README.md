# TV Guide

Personal Android app to track TV shows and movies across streaming services (Netflix, HBO, Apple TV+, Prime, etc.), see what's new, and get suggestions.

> This README is expanded by the developer agent as the project is built. See `CLAUDE.md` for the project brief and workflow.

## Tech stack

| Technology | What it's used for | Why |
|---|---|---|
| Kotlin | All app code | Android's primary language; concise and null-safe. |
| Jetpack Compose (Material 3) | The whole UI: carousels, hero banner, animations | Declarative UI makes poster-driven, animated screens easy to build and adapt to any screen size. |
| MVVM + Repository | App architecture (screens → ViewModels → repositories → data) | Keeps UI, logic and data separate, so each part is easy to test. |
| Room | Local database for tracked titles and cached results | Works offline and survives restarts; avoids re-fetching data. |
| DataStore | Saves filter choices and settings | Simple, safe on-device storage for small preferences. |
| Retrofit + kotlinx.serialization | Calls web APIs and parses the JSON | Standard, light way to turn API responses into Kotlin objects. |
| TVmaze API | TV show data: schedules, episodes, networks | Free and needs no API key or sign-up. |
| Cinemeta API | Movie catalogue data | Free and needs no API key (unofficial, so streaming-service info is limited). |
| Coil | Loads and caches poster images | Built for Compose and lightweight. |
| Hilt | Dependency injection (supplies classes with what they need) | Less boilerplate and makes swapping in fakes for tests easy. |
| WorkManager | Background checks for new episodes and notifications | Reliable scheduled work, even when the app is closed. |
| JUnit, MockK, Turbine, Compose UI tests | Unit, Flow and UI testing | Lets us write tests first (TDD) and catch regressions early. |

## How AI is used in this project
The project is built by a team of AI agents (Claude Code subagents defined in `.claude/agents/`), coordinated by a "general manager" session:
- **designer** – mockups and visual sign-off
- **developer** – test-first implementation on feature branches
- **code-reviewer** – reviews tests and code before commits
- **qa** – tests each feature branch before it is merged
- **brainstormer** – discusses new feature ideas with the owner

Every feature follows: approved design → branch → tests → review → implementation → review → commit → QA → merge. Full rules in `CLAUDE.md`.

## Project structure
_To be filled in once the app is scaffolded._
