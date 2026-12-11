# Frontend: Initial Hand Entry

## Overview

After the player starts a game and selects its variation, they record the cards dealt to them. The screen shows every card in the selected variation as a checkbox, grouped under Suspect, Weapon, and Location. Saving the selection records the local player's starting hand and makes it available to the inference model.

The selected variation can define its own card identities and counts, including themed variations such as Harry Potter or Disney. The screen loads the selected game's copied card roster and groups every card under Suspect, Weapon, and Location.

## Screen Flow

```mermaid
flowchart TD
    A([Start Game]) --> B[Select game variation]
    B --> C[InitialHandScreen]
    C --> D{Check cards in hand}
    D --> E[Toggle card checkboxes in Suspect, Weapon, and Location groups]
    E --> D
    D --> F[Tap Save Hand]
    F --> G[Persist local player's cards]
    G --> H[Game Board]
    C -- Skip for now --> H
```

The hand screen can also be reopened from the game board to correct the local player's starting cards. On re-entry, previously saved cards are checked.

## Screen Layout

```text
┌──────────────────────────────────────────┐
│  Your Starting Hand                      │
├──────────────────────────────────────────┤
│  Variation: Harry Potter                 │
│  Select the cards you were dealt.        │
│                                          │
│  SUSPECT                                 │
│  [ ] Harry Potter                        │
│  [x] Hermione Granger                    │
│  [ ] Ron Weasley                         │
│                                          │
│  WEAPON                                  │
│  [x] Wand                                │
│  [ ] Potion                              │
│                                          │
│  LOCATION                                │
│  [ ] Great Hall                          │
│  [x] Library                             │
│                                          │
│                    [Save Hand]           │
└──────────────────────────────────────────┘
```

The example names are illustrative. Each checkbox displays the card name stored in the selected game's roster snapshot.

## State and Behavior

The screen loads the selected game's `game_cards` snapshot and the local player's saved hand (if any). Checking or unchecking a box updates the draft selection. A card can appear at most once because each checkbox is tied to one card identity. The selected roster may contain different card counts than the Default variation.

The UI labels map to the existing card types as follows:

| Screen group | Stored card type |
|---|---|
| Suspect | `SUSPECT` |
| Weapon | `WEAPON` |
| Location | `ROOM` |

Each selected game's card roster supplies both the card identities and display names used for persistence and inference. Saved variation cards are copied into the game when selected, so later variation edits do not change the hand screen for an existing game.

## Save and Validation

`Save Hand` is enabled when at least one card is checked. If the selected count differs from the expected dealt-card count, show the expected count as a warning and ask the player to confirm before saving; do not silently add or remove cards because deals can be uneven.

On save, perform a Room transaction:

1. Replace the existing `player_hands` rows for the current game and local player with one row for each checked card.
2. Rebuild inference from the saved hand and game history. Each selected card is known to be held by the local player and excluded from every other player's hand. Because a saved hand contains at least one card and represents the complete hand, every unselected card is excluded from the local player's hand as well. The local player's row therefore shows a check for each selected card and an X for each unselected card.
3. Navigate to the game board after the write succeeds.

When the player skips, navigate to the game board without writing an incomplete hand. With no saved cards, inference does not assume the local hand is complete and leaves unselected cards possible. They can enter or correct it later from the board. On re-entry, show the saved hand as the initial checkbox state; saving replaces the previous selection and rebuilds inference.

## ViewModel Responsibilities

The screen state should provide the selected variation name, grouped card rows with display names and checked state, expected hand size, and any validation or save error. The ViewModel loads the game's card roster snapshot and the local player's saved hand through the repository. It handles checkbox changes, confirmation of a count mismatch, transactional save, and successful navigation.

## Navigation

```text
NewGameScreen --[Start Game]--> VariationSelectionScreen
VariationSelectionScreen --[select/save variation]--> InitialHandScreen
InitialHandScreen --[Save Hand / Skip]--> GameBoardScreen
GameBoardScreen --[Edit Starting Hand]--> InitialHandScreen (pre-checked)
```

## Edit History

- 2026-09-30 1:47 PM — Initial draft created.
- 2026-12-02 2:33 PM — Reworked initial-hand entry around variation selection and grouped card checkboxes; documented persistence and inference effects.
- 2026-12-02 2:44 PM — Renamed the character card group to Suspects.
- 2026-12-06 5:32 PM — Aligned the board menu action label with Edit Starting Hand.
- 2026-12-02 4:15 PM — Updated hand entry to use each game's copied roster, including custom card identities and counts.
