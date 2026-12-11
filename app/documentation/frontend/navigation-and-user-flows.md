# Frontend: Navigation and User Flows

## Purpose

This document gathers the navigation and user flows described across the frontend specs. It defines the bottom-tab destinations and cross-screen behavior that the Android implementation should follow. The implementation is in progress; this document remains the product behavior reference.

## App Entry and Game Setup

```mermaid
flowchart TD
    A([App launch]) --> H[Home]
    H -->|No saved game: Start Game| S[New Game Setup]
    H -->|No saved game: side menu Add Version| VE[Version Editor]
    H -->|Saved game: side menu Manage Versions| VM[Version Manager]
    H -->|Saved game: Resume Game| B[Game Board]
    H -->|Saved game: Create New Game| C{Confirm deleting saved game?}
    C -->|Cancel| H
    C -->|Delete and continue| S
    S -->|Start Game| V[Select card edition]
    V -->|Default, saved edition, or Blank| I[Initial Hand]
    V -->|Add Clue Variation| E[Create/Edit Edition]
    E --> V
    I -->|Save Hand or Skip| B
```

The app supports one saved game at a time. Replacing it requires confirmation and deletes that game's data; reusable versions remain available. With no saved game, the only actions are **Start Game** and **Add Version** from the side menu; game tabs are hidden. **Add Version** opens the version editor directly and returns Home after saving. A completed game remains saved and can be resumed for review and note entry. A game can proceed from Initial Hand to Game Board by saving the starting hand or skipping it. See [Home Screen and Saved Game](home-screen.md) and [Start a Game and Select a Variation](start-game.md).

## Game Bottom Navigation

When a game is active, the documented bottom navigation has these three destinations:

| Tab label | Root screen | Main actions documented |
|---|---|---|
| **Game Board** | `GameBoardScreen` | Review the card/player grid; log a turn; inspect a cell; view solution candidates; edit the local player's starting hand. |
| **Players** | `PlayerListScreen` | View players in seat order and known-card counts; open a player's detail. |
| **History** | `HistoryListScreen` | Review turns chronologically; open a turn detail; edit and save a turn. |

The README calls the first tab **Board** in its sketch, while the current request calls it **Game Board**. This document uses **Game Board** as the visible label for consistency with the named screen. Switching tabs always returns to that tab's root screen and resets its scroll position and nested navigation state.

```mermaid
flowchart LR
    T[Bottom navigation]
    T --> B[Game Board]
    T --> P[Players]
    T --> H[History]
    P -->|Tap player| PD[Player Detail]
    PD -->|Back| P
    H -->|Tap turn| TD[Turn Detail sheet]
    TD -->|Edit this turn| ET[Edit Turn sheet]
    ET -->|Save| R[Save changes and rebuild inference]
    R --> H
    ET -->|Cancel| TD
    TD -->|Dismiss| H
```

### Game Board Flows

- **Log a turn:** Game Board → **+ Log Turn** → select eligible player → choose Move, Move & Guess, Guess, or Make an Accusation → enter the required cards and responses/result → save → refresh inference and the board. A suggestion may be followed immediately by an accusation in the same turn.
- **Inspect and annotate a cell:** Game Board -> tap a player/card cell -> Cell Detail dialog -> inspect evidence, add/edit/delete notes, and choose a personal icon and light background color. Computer-set icons use white; changing the icon changes the background to light gray unless the user chooses another color in that same edit. A color-only edit keeps the current icon -> dismiss to return to Game Board. Notes are saved against that player/card pair and shown after evidence for the turn when entered. A note entered before play is shown before turn 1. "View turn" opens that turn's Turn Detail Sheet in the current game's History; Back/dismiss returns to the source screen.
- **Review solution:** when one card in each category is confirmed, a dismissible banner offers **See Why**. The in-game side menu's **Solution Candidates** entry opens the candidate list again after the banner is dismissed.
- **Edit Starting Hand:** Game Board -> **Edit Starting Hand** in the overflow menu -> Initial Hand with prior selections checked -> save to replace the local player's hand, or return to the board.
- **Manage versions:** Game Board → side menu → **Manage Versions** → create, edit, or delete a reusable version → return to Game Board. Editing/deleting a version does not change the active game's copied card roster.
- **Revert cell appearance:** Game Board → overflow menu → **Revert all to auto** (available when custom icons or colors exist) → clear appearance customization and return to inferred defaults; keep notes → return to Game Board.
- **Confirm inferred cell state:** when a custom appearance is applied to a cell already confirmed yes/no, or a customized cell becomes confirmed, choose **Reset to check/X** (white background and inferred check/X) or **Keep my style**. The prompt is not repeated until inference changes.

### Players Flows

Players tab -> Player List -> tap a player -> Player Detail. Player Detail shows known cards, suspected cards and their constraint explanations, that player's guesses, and their chronological turn history. "View turn" opens the matching Turn Detail Sheet in the current game's History; Back/dismiss returns to Player Detail. Back from Player Detail returns to Player List.

### History Flows

History tab → History List → tap a turn → Turn Detail sheet → **Edit this turn** → edit all actions and responses → **Save** → persist the edits and rebuild inference, player eligibility, and game completion → History List. Cancel returns to Turn Detail; dismissing the sheet returns to History List. Corrected turns have a small edit marker (✎) on the History row; this is a row badge, not a bottom-tab badge.

See [Game Board](game-board.md), [Player Profiles](player-profiles.md), [Turn History](turn-history.md), and [Log a Turn](log-turn.md) for the screen details.

## Side Menus

- **Home side menu:** With no saved game, **Add Version** opens the version editor and returns Home after saving; this and **Start Game** are the only available actions. When a game is saved, **Manage Versions** opens the version manager.
- **In-game side menu:** Show the side-menu button on every full-screen in-game page, including Game Board, Players, Player Detail, and History. Modal sheets and dialogs do not add a separate side-menu button. **Manage Versions** and **Solution Candidates** are available while a game is saved, including after it is completed. Opening a menu destination closes any open detail view and navigates to that destination's root. Menu destinations remain within the current game.
- **Game Board overflow menu:** **Revert all to auto** is available when cell appearance customizations exist; it never deletes notes.

Tab switching and side-menu navigation both reset the destination to its root screen and reset its scroll position. Returning to a tab does not restore a previously open detail screen.

## Badges and Deep Links: Documented Status

Do not show badges on the Game Board, Players, or History bottom tabs for now. Content-level markers such as corrected-turn symbols, known-card counts, eliminated-player status, probabilities, and board-cell icons remain inside their respective screens and are not tab badges.

All "View turn" links stay within the currently saved game and open the matching Turn Detail Sheet in its History. Back/dismiss returns to the screen that opened the sheet. The app provides no external links; every link stays within the current game.

## No Saved Game

The app opens Home when no game is saved. The only available actions are **Start Game** and **Add Version** from the side menu. Hide the game bottom navigation and all gameplay actions until a game is saved. After a game is completed, it remains saved and its board and History stay available for review and cell-note entry.


## Related Documentation

- [Home Screen and Saved Game](home-screen.md)
- [Start a Game and Select a Variation](start-game.md)
- [Initial Hand Entry](initial-hand.md)
- [Game Board](game-board.md)
- [Solution Candidates and Evidence](solution-candidates.md)
- [Player Profiles](player-profiles.md)
- [Turn History and Edit](turn-history.md)
- [Log a Turn](log-turn.md)

## Edit History

- 2026-12-02 4:30 PM — Consolidated documented navigation flows and listed unresolved tab, badge, deep-link, and no-game behavior.
- 2026-12-05 10:09 PM — Added note entry, custom cell appearance, reset prompt, and history navigation flows.
- 2026-12-05 10:09 PM — Clarified background color behavior when users change a cell icon.
- 2026-12-06 2:28 PM — Specified the no-saved-game actions and retained note entry after a game is completed.
- 2026-12-06 2:42 PM — Specified that switching tabs resets to each tab's root and scroll position.
- 2026-12-06 3:17 PM - Specified current-game Turn Detail Sheet navigation and return behavior; ruled out external game links.
- 2026-12-06 5:32 PM - Recorded no bottom-tab badges for now and named the Edit Starting Hand menu action.
- 2026-12-06 — Made the in-game side menu available throughout the primary game pages and specified root navigation behavior.
