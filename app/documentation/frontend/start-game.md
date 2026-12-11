# Frontend: Start a Game and Select a Variation

## Overview

The home screen leads into a new game setup. After player setup, the user chooses the card roster: the preloaded Default variation, a saved variation, or a blank game-only roster. They can also create and save named variations for future games. The selected roster is copied into the game before the user records their starting hand.

The app stores at most one current game. See [Home Screen and Saved Game](home-screen.md) for resume, replacement, and deletion behavior.

Saved game versions can be managed from **Manage Versions** in the Home or in-game side menu when a game is saved. When no game is saved, **Add Version** in the Home side menu opens the version editor directly. These actions change reusable card variations; a started game's copied card roster remains unchanged.

## Screen Flow

```text
Home
  ├─ no game: [Start Game] ─────────────┐
  └─ saved game: [Create New Game] ─────┤
       └─ confirm deleting saved game ──┘
                         ↓
                  New Game Setup
                         ↓
                    [Start Game]
                         ↓
                  Variation Selection
                    ├─ Default
                    ├─ Saved variation
                    ├─ Blank roster
                    └─ [+ Add Clue Variation]
                              ↓
                       Initial Hand
                              ↓
                        Game Board
```

## New Game Setup

Collect the game name and player list. The local player is first and cannot be removed; other players have names, optional character-token assignments, and a seating order. The user can add up to six players total and reorder the other seats.

When New Game Setup opens, create or load its pending game draft. Persist the game name and player list as the user edits them. The **Start Game** button validates the game name, player count, and player names. On success, save the players to the pending game and navigate to variation selection. A game is not ready for hand entry until a card roster has been selected and copied into it. Closing the app at any setup step resumes that step with its saved inputs.

## Variation Selection

Show a selectable list with **Default** first, followed by saved variations. Include **Blank** for a game-only roster that starts with no cards, and a bottom action labeled **+ Add Clue Variation**.

- **Default** uses the preloaded standard Suspect, Weapon, and Location cards.
- **Saved variation** uses the saved card names and roster. Starting a game copies the roster into the game so later edits or deletion of the saved variation do not affect the game.
- **Blank** opens an empty, game-only roster editor with the same Suspect, Weapon, and Location groups and plus buttons, but no variation-name field. The user adds at least one card in each category and taps **Continue**; those cards are saved only to this game. To make a reusable named variation, use **+ Add Clue Variation** instead.
- **+ Add Clue Variation** opens the variation editor described below.

Selecting Default or a saved variation applies it to the pending game. The picker must not silently change the roster of an already-started game.

## Add Clue Variation

The editor has three sections headed **Suspect**, **Weapon**, and **Location**. Each section has a plus button. Tapping it adds a text-entry row for a card in that category. The user can add multiple cards to each group and edit or remove draft rows before saving.

Ask for a variation name and provide **Save Variation** at the bottom. Enable saving only when the name is nonblank and there is at least one card in each category. Save the variation and its card roster as reusable data, then return to the variation picker with the new variation available for selection. Creating a variation does not replace the current game's roster until the user selects it.

The same editor supports editing an existing saved edition: prefill its name and card rows, then save the changes to that edition. The edition manager also provides a delete action with confirmation. The **Default** roster is fixed and has no edit or delete action. Changes to saved editions apply to future game selections; never replace a current game's `game_cards` snapshot as a side effect of editing or deleting an edition.

## State and Validation

| Rule | Behavior |
|---|---|
| Blank game name | Ask for a game name. |
| Fewer than two players | Ask the user to add another player. |
| Blank or duplicate player name | Show an inline validation message. |
| More than six players | Disable or hide Add Player. |
| Blank variation name | Keep Save Variation disabled and show a name prompt. |
| Missing a card category in a new variation | Keep Save Variation disabled until there is at least one Suspect, Weapon, and Location. |
| Blank game-only roster missing a category | Keep Continue disabled until the roster contains at least one card in each category. |
| Deleting a saved edition | Ask for confirmation before deleting. Keep any current game's copied roster intact. |

Card names must be nonblank and unique within their category in each version or game-only roster. Compare names after trimming surrounding whitespace and without regard to letter case, so `Rope` and ` rope ` count as duplicates. Show an inline validation message and prevent saving or continuing until the duplicate is corrected. The same name may appear in different categories because those are distinct cards.

## Persistence and Navigation

Create the pending game and save its players in Room transactions. Keep the pending game ID while the user chooses a roster. When they select Default, a saved variation, or finish a blank game-only roster, copy the selected card identities, category, display names, and order into that game's `game_cards` snapshot. Record the selected saved variation ID when applicable; use null for Default and Blank. Then navigate to Initial Hand Entry. Persist roster-editor drafts and initial-hand selections so app relaunch resumes the last incomplete step.

Saved variations remain available when a game is replaced. Their cards are separate from a game's copied roster. A game-only Blank roster belongs only to that game.

```text
NewGameScreen --[Start Game]--> VariationSelectionScreen
VariationSelectionScreen --[select roster]--> InitialHandScreen(gameId)
VariationSelectionScreen --[+ Add Clue Variation]--> VariationEditorScreen
VariationEditorScreen --[Save Variation]--> VariationSelectionScreen
Home or GameBoard --[Side menu: Manage Versions]--> VersionManagerScreen
VersionManagerScreen --[Create / Edit]--> VariationEditorScreen
VersionManagerScreen --[Delete + confirm]--> VersionManagerScreen (updated list)
VersionManagerScreen --[Back]--> Previous screen (Home or GameBoard)
InitialHandScreen --[Save Hand / Skip]--> GameBoardScreen(gameId)
```

Initial-hand checkboxes load from the game's `game_cards` snapshot and use those card IDs for persistence and inference. See [Initial Hand Entry](initial-hand.md).

## Edit History

- 2026-09-29 8:25 PM — Initial draft created.
- 2026-09-29 8:35 PM — Added saved variation selection and custom card-name persistence design.
- 2026-12-02 2:33 PM — Moved card variation selection to after game creation and linked the flow to initial-hand entry.
- 2026-12-02 2:44 PM — Renamed the character card group to Suspects.
- 2026-12-02 4:11 PM — Added home-screen entry, reusable card rosters, blank game-only roster, and variation editor validation.
- 2026-12-02 4:15 PM — Specified the blank roster editor and its game-only Continue action.
- 2026-12-02 4:18 PM — Added saved-edition management from both side menus and defined edit/delete effects on current games.
- 2026-12-02 4:20 PM — Clarified that the edition manager returns to its originating screen.
- 2026-12-06 2:28 PM — Updated the side-menu label to Manage Versions.
- 2026-12-06 — Specified duplicate card-name validation within each category.
