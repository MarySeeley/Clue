# Clued In

> Class project | Android | Kotlin

## Project summary

Clued In is an offline Android companion for the board game *Clue*. It records players' hands and turn responses, then uses those records to show which cards are known, excluded, still possible, or candidates for the envelope.

## Diagrams

- [Entity relationship diagram](#initial-erd) — the local data model.
- [System design diagram](#rough-system-design) — how the Compose UI, ViewModel, inference logic, and Room storage fit together.
- [Board wireframe](#initial-ux-sketch) — a text sketch of the game board.

## Demo video or GIF

A demo video or GIF has not been recorded yet. A useful demo would show game setup, entering a starting hand, logging a turn, and the board updating its deductions.

## What I learned

- I learned how to build a project by writing detailed documentation specs first, then handing those specs to AI to help implement the app.
- I learned to break a large app into clear flows and data models before building individual screens.
- I learned that inference needs careful rules and examples: a possible card must not be reported as confirmed, and a card may still be in the envelope even when only one player remains possible.
- I learned how local persistence and editable turn history connect to the inference results shown in the UI.

## Does the project integrate with AI?

Clued In does not use AI at runtime. Its card deductions come from deterministic rules over the starting hand and recorded turns; the app does not send game data to an AI service.

## How I used AI to build the project

I used AI as a development assistant to turn the written specifications into Kotlin and Jetpack Compose features, refine the interface and help content, troubleshoot build issues, and develop inference test ideas. I reviewed the results against the project requirements and compiled the Android app during development.

## Why this project is interesting to me

I enjoy playing board games. When I play *Clue*, I feel a computer can keep track of the information more reliably than a person and make deductions from it, so I wanted to build a companion that helps players follow the clues without losing track.

## Reliability and system considerations

- **Failover and data recovery:** The app works offline and stores game records in a local Room database. It can reload saved records after an app restart. There is no cloud backup or cross-device recovery, so uninstalling the app or losing the device can lose its local game data.
- **Scaling:** The app is designed for one local game and the small player/card rosters used by *Clue*. It has no server or horizontal scaling layer.
- **Performance:** Inference is rebuilt from the compact local hand and turn history, including after turn edits. This keeps the results reproducible and fits the small game data set.
- **Authentication:** There are no accounts or sign-in because game data stays on the device and the app has no online service.
- **Concurrency:** The app is designed for one person recording a game on one device. It uses Android coroutine-based operations with Room; simultaneous edits from multiple devices are not supported.

## Project at a glance

Clued In helps players record their starting hand and what happens after each suggestion, then organize that information to narrow down which suspect, weapon, and room may be in the case file.

```text
Set up a game -> Enter your hand -> Record turns -> Track deductions -> Solve the case
```

The design goals documented for the project are:

- Set up a game with a name, players, seat order, and optional character assignments.
- Support the preloaded Default roster, reusable custom card variations, and a game-only Blank roster.
- Add a game version from Home when no game is saved; manage saved versions from Home or the in-game side menu when a game is saved.
- Keep one saved game at a time; replacing it requires confirmation and leaves reusable variations intact.
- Record the local player's initial cards and each suggestion, who was asked, and their response.
- Track cards known, excluded, or still possible for each player, with evidence for inferred statuses.
- Keep a chronological, editable turn history and player profiles.
- Let players save notes on each player/card cell and choose its icon and light background color; notes appear in turn order in the cell details and History.
- Keep game data on the device and make the game work offline.
- Give players a privacy overlay to hide the board during play.

## App Color Theme

Use these colors as the app-wide theme colors:

| Role | Name | Hex |
|---|---|---|
| Primary | Dark Forest / Billiard Green | `#1B4332` |
| Accent | Crimson / Mahogany Red | `#9E2A2B` |

Use a light theme only for the first version; do not switch to dark mode based on the device setting. These theme colors apply to the app interface. The pale cell-background palette in the Game Board spec is a separate set of user-selected personal markers; computer-generated cell icons remain on white.

## Current status

The repository contains an Android/Kotlin app implementation in progress, alongside detailed frontend and backend design documents. The app now has a Compose entry point, Room persistence, saved game setup, card versions, the inference-backed grid, player and history screens, turn entry and editing, notes, and cell appearance controls. The diagrams below describe the intended project, not an app screenshot.

## Initial ERD

This sketch is based on the persistent tables in [`app/documentation/backend/data-model-and-storage.md`](app/documentation/backend/data-model-and-storage.md). Each game contains players, a copied card roster, and turns. Saved variations define reusable rosters; a game gets a snapshot when one is selected. The app allows one saved game at a time.

```mermaid
erDiagram
    GAME ||--|{ PLAYER : includes
    GAME ||--o{ PLAYER_HAND : records
    PLAYER ||--o{ PLAYER_HAND : holds
    CARD ||--o{ PLAYER_HAND : identifies
    GAME ||--o{ GUESS : has
    PLAYER ||--o{ GUESS : makes
    GUESS ||--o{ ASK : prompts
    PLAYER ||--o{ ASK : responds
    CARD ||--o{ ASK : may_be_shown
    CARD ||--o{ GUESS : suggested_as
    GAME ||--|{ GAME_CARD : snapshots
    CARD ||--o{ GAME_CARD : identifies
    GAME ||--o{ CELL_CUSTOMIZATION : styles
    PLAYER ||--o{ CELL_CUSTOMIZATION : styles
    CARD ||--o{ CELL_CUSTOMIZATION : styles
    GAME ||--o{ CELL_NOTE : records
    PLAYER ||--o{ CELL_NOTE : annotates
    CARD ||--o{ CELL_NOTE : annotates
    SAVED_VARIATION ||--|{ VARIATION_CARD : defines
    CARD ||--o{ VARIATION_CARD : identifies
    SAVED_VARIATION o|--o{ GAME : selected_for

    GAME {
        string id PK
        string name
        string variation_source
        string variation_name
        string saved_variation_id FK
        string variant
        integer started_at
    }
    PLAYER {
        string id PK
        string game_id FK
        string name
        integer seat_order
        string character_name
        boolean is_local
    }
    CARD {
        string id PK
        string type
    }
    GAME_CARD {
        string game_id PK,FK
        string card_id PK,FK
        string type
        string display_name
        integer card_index
    }
    SAVED_VARIATION {
        string id PK
        string name
        integer created_at
    }
    VARIATION_CARD {
        string variation_id PK,FK
        string card_id PK,FK
        string type
        string display_name
        integer card_index
    }
    PLAYER_HAND {
        string game_id PK,FK
        string player_id PK,FK
        string card_id PK,FK
    }
    GUESS {
        string id PK
        string game_id FK
        integer turn_number
        string guesser_id FK
        string suspect_id FK
        string weapon_id FK
        string room_id FK
        integer created_at
        integer corrected_at
        string correction_note
    }
    ASK {
        string id PK
        string guess_id FK
        string asked_player_id FK
        integer asked_index
        string response
        string shown_card_id FK
        integer created_at
    }
    CELL_CUSTOMIZATION {
        string game_id PK,FK
        string player_id PK,FK
        string card_id PK,FK
        string icon
        string background_color
        string confirmed_prompt_status
    }
    CELL_NOTE {
        string id PK
        string game_id FK
        string player_id FK
        string card_id FK
        string text
        integer turn_number
        integer entered_at
    }
```

The candidate matrix, evidence trail, "at least one of these cards" constraints, and solution-candidate list are derived in memory by replaying the hand and turn records. They are not additional persistent tables. Cell notes and appearance customizations are saved per player/card pair; they do not affect inference. See [solution candidates and evidence](app/documentation/frontend/solution-candidates.md) for the explanation view.

## Rough system design

```mermaid
flowchart TD
    subgraph Android[Android app - proposed]
        UI[Compose screens: setup, board, history, players]
        VM[ViewModels: screen state and actions]
        REPO[Repositories: game operations]
        INFER[Inference engine: candidate matrix and constraints]
        DAO[Room DAOs]
        DB[(Room / SQLite: local game data)]
        PREFS[(SharedPreferences: active game ID)]
        UI -->|user actions| VM
        VM -->|load and save| REPO
        REPO -->|read and write| DAO
        DAO <-->|queries and records| DB
        REPO -->|initial hand and turn events| INFER
        INFER -->|inferred statuses and evidence| VM
        VM -->|screen state| UI
        VM <-->|active game| PREFS
    end
```

**Application architecture:** Kotlin on Android, Jetpack Compose for the UI, a ViewModel for shared screen state, and Room over SQLite for local persistence. `SharedPreferences` stores the active game ID; Room remains the source of truth for whether a game exists. The app works offline and has no server.

## Initial UX sketch

The game-board document describes a two-axis scrollable grid: card labels stay pinned on the left and player names stay pinned at the top. A turn can be logged from the board; tapping a cell opens its evidence and display controls. The intended bottom navigation has Board, History, and Players sections.

```text
+---------------------------------------------------------+
| My Clue Game                                      [Eye] |
| Card / solution    You       Alice      Bob              |
| SUSPECTS                                                |
|   Scarlett          X           X        X              |
|   Peacock           X           %        %              |
| WEAPONS                                                 |
| * Candlestick       X           X        X              |
| ROOMS                                                   |
|   Kitchen           X           X        X              |
|                                                         |
| Board           History           Players     [+ Turn]  |
+---------------------------------------------------------+

Cell display: blank = no icon, check = has card, X = excluded,
              % = possible from an unknown reveal (computer-set icons use white)
Card label:  check = accounted for, star = confirmed solution
Tap cell -> card/player evidence, turn-ordered notes, and custom icon/color
User chooses icons (including ?) and light colors; custom icons default to light gray
Eye toggle -> privacy overlay
```

This is a text wireframe based on [`app/documentation/frontend/game-board.md`](app/documentation/frontend/game-board.md), not an app screenshot. The other UX specs describe setup, initial-hand entry, turn logging, history/editing, and player profiles under [`app/documentation/frontend/`](app/documentation/frontend/).

## Initial daily goals

The documentation does not include the class end date or number of remaining meetings. This draft divides the documented project flow into ten work sessions, starting on the next project work day. Combine or stretch sessions to fit the actual class calendar and reserve the last session for the hand-in or demo.

| Session | Goal | Checkpoint |
|---|---|---|
| 1 | Confirm class requirements and scope; turn the documented game flow and data model into tasks. | Agree on a first-release scope. |
| 2 | Set up the app structure and configure the documented Compose, ViewModel, and Room approach. | A launchable app shell is in place. |
| 3 | Build home and game setup, including one-game replacement, player list, seat order, and card variation selection. | Setup flow reflects `home-screen.md` and `start-game.md`. |
| 4 | Add initial-hand entry and persist game, players, hand, and card definitions. | A game and starting hand can be saved. |
| 5 | Build the board grid, card groups, player columns, status cells, and log-turn action. | Board structure reflects `game-board.md`. |
| 6 | Implement turn logging for suggestions, ask order, and the three response types. | Turns are stored as guesses and asks. |
| 7 | Implement inference replay, evidence, uniqueness propagation, and unknown-reveal constraints. | Board statuses update from entered information. |
| 8 | Add history and turn editing; rebuild inference after corrections. | Corrected turns do not leave stale deductions. |
| 9 | Add player profiles and cell details; implement per-cell notes, appearance choices, and privacy behavior. | Supporting screens reflect their specs. |
| 10 | Review against the class rubric, fix key gaps, prepare demo data, and finish the hand-in/presentation. | Core project flow is ready to show. |

## Design documentation

- Backend data model and storage: [`app/documentation/backend/data-model-and-storage.md`](app/documentation/backend/data-model-and-storage.md)
- Game setup: [`app/documentation/frontend/start-game.md`](app/documentation/frontend/start-game.md)
- Home screen and saved game: [`app/documentation/frontend/home-screen.md`](app/documentation/frontend/home-screen.md)
- Navigation and user flows: [`app/documentation/frontend/navigation-and-user-flows.md`](app/documentation/frontend/navigation-and-user-flows.md)
- Initial hand: [`app/documentation/frontend/initial-hand.md`](app/documentation/frontend/initial-hand.md)
- Solution candidates and evidence: [`app/documentation/frontend/solution-candidates.md`](app/documentation/frontend/solution-candidates.md)
- Game board: [`app/documentation/frontend/game-board.md`](app/documentation/frontend/game-board.md)
- Turn logging: [`app/documentation/frontend/log-turn.md`](app/documentation/frontend/log-turn.md)
- Turn history and editing: [`app/documentation/frontend/turn-history.md`](app/documentation/frontend/turn-history.md)
- Player profiles: [`app/documentation/frontend/player-profiles.md`](app/documentation/frontend/player-profiles.md)
- Time log: [`time-log.md`](time-log.md)
