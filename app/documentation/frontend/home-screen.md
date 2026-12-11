# Frontend: Home Screen and Saved Game

## Overview

The app supports one saved game at a time. The home screen reflects whether a game is currently saved and gives the user a clear way to continue or replace it.

When no game is saved, Home offers **Start Game** and the side-menu option **Add Version**. This opens the editor for a reusable version of the game (a saved card variation); saving returns to Home. These are the only available actions. No game tabs or gameplay actions are available without a saved game.

## Home Screen States

| Saved game state | Home screen actions |
|---|---|
| No game saved | Show **Start Game**; the side menu offers **Add Version**. These are the only available actions. |
| Pending setup | Resume the new-game setup at its last incomplete step with saved inputs and selections. Do not show the game tabs. |
| A game is saved, including a completed game | Show the saved game's name and **Resume Game**, plus **Create New Game**. The side menu offers **Manage Versions**. Resuming a completed game opens its board and history for review and note entry; turn logging remains unavailable. |

Starting a game with no saved game opens [New Game Setup](start-game.md). Resuming opens the saved game's board and continues from its persisted state.

## Create New Game Confirmation

When a game is saved and the user chooses **Create New Game**, show a confirmation explaining that creating a new game will delete the currently saved game and all of its game-specific data. The user can cancel and return home, or confirm and continue to New Game Setup.

On confirmation, delete the old game and dependent game data, create a pending setup, and open New Game Setup. The deletion includes the old game's players, starting hands, card roster snapshot, turn and response history, cell notes, and board appearance customizations. Reusable saved variations are not game-specific and remain available.

Do not delete the saved game before the user confirms. If deletion fails, keep the existing game and show an error; do not open setup in a state that could create a second saved game.

## Persistence Rules

- Enforce at most one saved game in persistent storage.
- The home screen derives its state from the saved game record, rather than relying only on a potentially stale active-game preference.
- Confirm replacement before deleting the game. In one Room transaction, delete the old game and dependent data and create the replacement pending setup so relaunch always finds either the old game or the pending setup, never a partially deleted game.
- Create a pending setup when New Game Setup opens, and persist its fields and selections as the user progresses. On app relaunch, resume at the last incomplete setup step with its saved values and selections; do not discard the pending setup or return to an empty Home screen.
- Keep the pending game as the one current game for the one-game limit. It is not playable and does not show game tabs until setup and initial hand entry are complete (or initial hand entry is skipped).
- Use a Room transaction for removal of the game and its dependent records so the database cannot retain a partial old game.
- Keep reusable card variations when replacing a game.

## Side Menu: Manage Versions

When a game is saved, the **Manage Versions** item is available from the Home and in-game side menus. It opens a list of user-created versions and supports creating, editing, and deleting them. The preloaded **Default** version is always available for new games and is not editable or deletable from this manager. With no saved game, the side menu offers **Add Version**, which opens the version editor directly and returns to Home after saving.

Each version is a reusable saved Clue card variation. Show **Default** at the top of the manager as read-only, followed by user-created versions. Use **Add Version** to create one.

Creating or editing a version opens the Suspect, Weapon, and Location card editor. Require a nonblank version name and at least one card in each category before saving. Deleting a version requires confirmation. Cancel returns to the version list without changes; confirm deletes that reusable version.

When opened from home, returning from the manager returns to Home. Edition changes affect the choices offered for future games. They do not alter the copied card roster of an existing game.

If the app is killed during setup, the old game remains deleted after confirmed replacement, and the pending game setup is resumed on relaunch.

## Navigation

```text
Home (no game) --[Start Game]--> New Game Setup (create pending setup)
Home (saved game) --[Resume Game]--> Saved Game Board
Home (saved game) --[Create New Game]--> Confirm delete
Confirm delete --[Cancel]--> Home
Confirm delete --[Delete and Continue]--> New Game Setup (create pending setup)
App relaunch (pending setup) --> Resume last incomplete setup step
Home (no game) --[Side menu: Add Version]--> Version Editor
Home (saved game) --[Side menu: Manage Versions]--> Version Manager
Version Manager --[Add Version]--> Version Editor
Version Manager --[Back]--> Previous Home state
```

See [Start a Game and Select a Variation](start-game.md) for setup, variation selection, and the subsequent hand-entry flow.

## Edit History

- 2026-12-02 4:11 PM — Documented home actions, one-game storage limit, and confirmed game replacement behavior.
- 2026-12-02 4:18 PM — Added home side-menu access to create, edit, and delete reusable editions.
- 2026-12-02 4:20 PM — Clarified that Editions are reusable Clue Variations and Default is read-only.
- 2026-12-05 9:25 PM — Included cell notes and board appearance customizations in game replacement cleanup.
- 2026-12-06 2:28 PM — Limited no-game Home to Start Game and adding a version from the side menu; documented note entry after game completion.
- 2026-12-06 — Pending setup survives app closure and resumes at its last saved setup step.
