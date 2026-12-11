# Data Model & Storage Design

## Overview

This document captures the data structures, storage strategy, and inference model for the Clue companion app, based on the four distinct ways a player can gain information during a game.

---

## The Four Information Types

### 1. Your Initial Hand
Cards dealt to you at the start of the game. These are absolute certainties — you know exactly which cards you hold, and therefore that those cards are not in the case file or in any other player's hand.

### 2. Cards Shown Directly to You
When another player reveals a card to you in response to your suggestion. You know with certainty which card that player holds.

### 3. A Player Cannot Show Any Card
When a player is asked and responds that they have none of the three suggested cards (suspect, weapon, room). This eliminates all three cards from that player's hand in your model.

### 4. A Card Shown to Another Player (Unknown Card)
When a player shows a card to someone else and you do not see which card it was. You know only that the showing player holds at least one of the three suggested cards. Later, if you eliminate two of the three cards from that player through other information, the remaining card is confirmed — this is the key deductive inference this app enables.

---

## Recommended Data Structure

Use an **event-sourced log** (immutable suggestion/ask events) combined with a **derived in-memory candidate matrix** and a **constraint list**.

- **Event log** — full auditable history; supports corrections and replay.
- **Candidate matrix** — compact per-(player, card) inference state rebuilt from the log.
- **Constraint list** — tracks "player has at least one of these cards" for type-4 reveals; drives deductions when cards are later eliminated.

---

## Persistent Tables (Room / SQLite)

All tables are stored locally on-device using Android Room (SQLite). No server or internet connection is required.

### `games`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | UUID |
| `name` | TEXT | Display name |
| `variation_source` | TEXT | `DEFAULT` \| `SAVED` \| `BLANK` |
| `variation_name` | TEXT NULLABLE | Selected saved variation name; null for Default or Blank |
| `saved_variation_id` | TEXT NULLABLE FK | → saved_variations.id; null unless a reusable saved variation was selected; set null if that edition is deleted |
| `variant` | TEXT | Rule variant (e.g., "standard") |
| `started_at` | INTEGER | Epoch ms |
| `setup_step` | TEXT | `players` \| `roster` \| `blank` \| `version_editor` \| `hand` \| `ready` \| `completed`; resume pending setup at this step after app relaunch |

At most one game may be stored at a time. When the user confirms creating a new game while one exists, delete the current game and all game-specific rows in one transaction before saving the replacement. Do not delete reusable saved variations. The home screen derives whether a game exists from this table.

Create the game row when New Game Setup opens. It remains the single pending game until initial-hand entry is saved or skipped. Store the current setup screen in `setup_step`; preserve unfinished roster-editor and hand selections in `setup_drafts`. `completed` is derived from a correct accusation and is recalculated from the turn log when turns are edited.

### `setup_drafts`

| Column | Type | Notes |
|---|---|---|
| `game_id` | TEXT FK | The pending game |
| `key` | TEXT | Draft group and stable field/card key |
| `value` | TEXT | Saved text or selection value |

Composite PK on `(game_id, key)`. Use this table for unfinished blank-roster, version-editor, and initial-hand selections so relaunch restores the pending setup. Clear a draft group when its step is committed or canceled. Delete all setup drafts when replacing or deleting the game.

Game completion and player turn eligibility are derived by replaying turn records: a correct accusation completes the game, and an incorrect accusation removes its accuser from later turns. The turn history remains the source of truth, so correcting an accusation recalculates these states.

### `players`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | UUID |
| `game_id` | TEXT FK | → games.id |
| `name` | TEXT | Player name or label |
| `seat_order` | INTEGER | Turn order position; set by drag-to-reorder on setup screen |
| `character_name` | TEXT NULLABLE | The suspect token the player is using (e.g., "Scarlett"); optional |
| `is_local` | INTEGER | 1 if this is the device user |

### `cards`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | Stable ID for a card identity, including custom identities |
| `type` | TEXT | `SUSPECT` \| `WEAPON` \| `ROOM` |

The Default roster is preloaded. Custom variation cards receive their own stable IDs and category; the name and ordering displayed in a variation or game are held by the roster rows below.

### `player_hands`
| Column | Type | Notes |
|---|---|---|
| `game_id` | TEXT FK | → games.id |
| `player_id` | TEXT FK | → players.id |
| `card_id` | TEXT FK | → cards.id |

Rows here represent information type 1 (initial hand). Composite PK on `(game_id, player_id, card_id)`. `card_id` must identify a row in the game's `game_cards` roster.

The Initial Hand screen presents the selected game's cards as checkboxes grouped under Suspect, Weapon, and Location. These labels map to `SUSPECT`, `WEAPON`, and `ROOM`. When the user saves, replace that game's local player's `player_hands` rows with one row for each checked card. The checkbox uses the card's stable ID. Rebuild the derived inference state after the transaction commits.

### `saved_variations`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | UUID |
| `name` | TEXT | User-provided variation name (e.g., "Harry Potter") |
| `created_at` | INTEGER | Epoch ms |

Saved variations (called game versions in the UI) are reusable named card rosters, independent of any specific game. With no saved game, users can create one from **Add Version** in the Home side menu. When a game is saved, **Manage Versions** on Home or in the in-game side menu supports creating, editing, and deleting versions. The preloaded Default roster is fixed and is not stored as an editable saved variation.

### `variation_cards`
| Column | Type | Notes |
|---|---|---|
| `variation_id` | TEXT FK | → saved_variations.id |
| `card_id` | TEXT FK | → cards.id |
| `type` | TEXT | `SUSPECT` \| `WEAPON` \| `ROOM` |
| `display_name` | TEXT | Name shown for this card in this variation |
| `card_index` | INTEGER | Order within the variation; also suitable for compact card indexing |

Composite PK on `(variation_id, card_id)` and unique `(variation_id, type, card_index)`. Each saved variation must have at least one row for each type. Multiple cards of each type are allowed. Creating or editing a saved variation writes its metadata and card rows in one transaction. Deleting one requires user confirmation. If it was selected for the current game, clear `games.saved_variation_id`; retain `games.variation_name` as the name originally selected and keep `game_cards` unchanged.

### `game_cards`
| Column | Type | Notes |
|---|---|---|
| `game_id` | TEXT FK | → games.id |
| `card_id` | TEXT FK | → cards.id |
| `type` | TEXT | `SUSPECT` \| `WEAPON` \| `ROOM` |
| `display_name` | TEXT | Snapshot name for this game |
| `card_index` | INTEGER | Order/index within the game roster |

Composite PK on `(game_id, card_id)` and unique `(game_id, type, card_index)`. This is the selected game's complete card roster snapshot. Copy the Default or saved variation rows here before initial-hand entry. A Blank game-only roster is built directly here. A roster must have at least one card of each type before the game can proceed. Keeping this snapshot means edits or deletion of a saved variation cannot change an existing game. `game_card_overrides` is replaced by this roster table.

### `cell_customizations`
| Column | Type | Notes |
|---|---|---|
| `game_id` | TEXT FK | → games.id |
| `player_id` | TEXT FK | → players.id |
| `card_id` | TEXT FK | → cards.id |
| `icon` | TEXT NULLABLE | User-chosen icon key: question, check, X, possible, none, exclamation, eye, hand, envelope, speech bubble, or number 1–9; null uses computer-set check/X/% or blank |
| `background_color` | TEXT NULLABLE | User-chosen pale color key (white is not user-selectable); null means white for a computer-set icon, or light gray for a user-chosen icon |
| `confirmed_prompt_status` | TEXT NULLABLE | `has_card` or `not_card` after choosing to keep custom styling; prevents repeat prompts for the same confirmed state |

Composite PK on `(game_id, player_id, card_id)`. This row stores the user's chosen icon/color and response to a confirmation prompt; it never changes inference. Icons and colors are personal visual markers, not semantic evidence. A missing row means no customization. Computer-set icons are limited to check, X, and %, with blank when none applies, always on white. The question mark is only a user-chosen icon and is never shown on white; white is not in the user color palette. When the user changes an icon, save the color chosen in that same edit or clear any previous custom color; with no color choice, the custom icon uses light gray. A color-only edit keeps the inferred/current icon and saves the chosen color. Clear the row when all customization and prompt state are reset. This replaces the prior `cell_icon_overrides` design; migrate any saved `override_display` into the corresponding icon key, with no custom color.

When a custom appearance is added to a cell already `KNOWN` or `EXCLUDED`, or when a customized cell becomes `KNOWN` or `EXCLUDED`, ask whether to clear its custom appearance and show the inferred check/X on white. If the user keeps the styling, retain it and set `confirmed_prompt_status` to the current inferred state so the prompt is not repeated while that state remains confirmed. Clear the acknowledgement when inference changes; if a later replay confirms a state again, ask again. A choice to clear resets the custom icon/color and the acknowledgement. This acknowledgement is presentation metadata, not evidence.

### `cell_notes`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | UUID |
| `game_id` | TEXT FK | → games.id |
| `player_id` | TEXT FK | → players.id |
| `card_id` | TEXT FK | → cards.id |
| `text` | TEXT | User-entered note; nonblank after trimming and at most 1,000 characters |
| `turn_number` | INTEGER | Current game turn when saved; `0` means entered before the first turn |
| `entered_at` | INTEGER | Epoch ms; display timestamp and order notes within a turn |

Each note is a separate entry belonging to a specific player/card cell, and notes are independent of inference. Enforce the 1,000-character maximum in the note editor and before saving; the editor reveals a subtle counter at 800 characters. Order by `(turn_number, entered_at, id)`. Editing or deleting a note is available from the cell detail view and updates/removes that note in History; it does not modify a turn. Replacing a game deletes its notes. Turn corrections do not move notes: `turn_number` records the game turn when the user entered the note.

### `guesses`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | UUID |
| `game_id` | TEXT FK | → games.id |
| `turn_number` | INTEGER | |
| `action_index` | INTEGER | Order of this action within the turn; unique with `(game_id, turn_number)` |
| `guesser_id` | TEXT FK | → players.id |
| `suspect_id` | TEXT FK | → cards.id |
| `weapon_id` | TEXT FK | → cards.id |
| `room_id` | TEXT FK | → cards.id |
| `action_type` | TEXT | `move` \| `move_and_guess` \| `guess` \| `accusation` |
| `accusation_result` | TEXT NULLABLE | `correct` \| `incorrect`; set only for an accusation |
| `created_at` | INTEGER | Epoch ms |
| `corrected_at` | INTEGER NULLABLE | Epoch ms of the most recent edit; null = never corrected |
| `correction_note` | TEXT NULLABLE | Optional user note explaining what was fixed |

All card IDs in this table must belong to the same game's `game_cards` roster. Every action has one `guesses` row, ordered by `(turn_number, action_index)`. Usually a turn has one action row. If the player makes an accusation immediately after a suggestion, both rows share the same `turn_number`: the suggestion row comes first and stores its `asks`, followed by an `accusation` row with the accused cards and result. A standalone accusation is the only action row for that turn. For `move`, all three card IDs are null and there are no `asks` rows. `move_and_guess` and `guess` store all three suggestion cards and the suggestion's `asks` rows. Add a Room migration for the new columns. For legacy rows, infer `guess` when all three card IDs are set and `move` when they are null; the old records do not distinguish Move & Guess from Guess, so migrated rows cannot recover that detail.

### `asks`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | UUID |
| `guess_id` | TEXT FK | → guesses.id |
| `asked_player_id` | TEXT FK | → players.id |
| `asked_index` | INTEGER | Order asked after suggester |
| `response` | TEXT | `none` \| `shown` \| `shown_unknown` |
| `shown_card_id` | TEXT NULLABLE FK | → cards.id; set only when `response = 'shown'` |
| `created_at` | INTEGER | Epoch ms |

`response` values map directly to the four suggestion information types:
- `shown` + `shown_card_id` set → type 2 (card shown to you)
- `none` → type 3 (player cannot show)
- `shown_unknown` + `shown_card_id` null → type 4 (card shown to another player)

Accusations do not create `asks` rows. Their result is the user's record of the physical game's outcome. A correct accusation makes the accuser the winner and completes the game. An incorrect accusation makes that player ineligible for later turns, including when it follows a suggestion in the same turn. Derive both states by replaying the event log instead of maintaining duplicate player/game status fields.

An incorrect accusation falsifies the complete suspect/weapon/room combination. It does not establish which individual cards are wrong: one or two may still match the solution. Do not mark the three cards individually as incorrect or use the result to change hand ownership. The current inference matrix tracks player hands, not candidate solutions, so the result updates turn eligibility but adds no individual-card deduction.

---

## In-Memory Inference Structures

These are **derived** — rebuilt by replaying `guesses`, `asks`, and `player_hands` on app start. Do not persist them separately. Replay turn actions in `(turn_number, action_index)` order. The same replay derives which players remain eligible, whether the game has ended, and which cards remain solution candidates. A nonempty saved local-player hand is treated as the complete starting hand: selected cards are `KNOWN`, and every unselected game card is `EXCLUDED` for that player. Skipping hand entry leaves the hand unspecified and adds no such exclusions.

A card is `CONFIRMED_SOLUTION` when every player is excluded from holding it. Report a solution when exactly one card of each type is confirmed. Use inferred states rather than custom cell icons, colors, or notes. The solution details view reads the supporting `Evidence` and event records so the user can inspect why each player is excluded and which other cards are known to be held.

When a category has one confirmed solution card, the one-card-per-type rule also establishes that every other card of that type is in a player's hand. Show a specific holder only when the candidate matrix confirms one; otherwise present the card as player-held with an unknown holder. This roster-level conclusion must not be written as a `KNOWN` player/card cell.

### Candidate Matrix
```
Map<PlayerId, Map<CardId, Candidate>>
```

```kotlin
enum class CandidateStatus { POSSIBLE, KNOWN, EXCLUDED }

data class Candidate(
    val status: CandidateStatus,
    val probability: Float? = null, // null until probabilistic scoring is run
    val evidence: List<Evidence> = emptyList()
)
```

### Evidence (audit trail per candidate entry)
```kotlin
data class Evidence(
    val type: EvidenceType,  // INITIAL | SHOWN_TO_YOU | SHOWN_TO_OTHER | CANNOT_SHOW | DEDUCTION
    val guessId: String? = null,
    val askId: String? = null,
    val shownCardId: String? = null,
    val supportingFacts: List<EvidenceFactRef> = emptyList(), // source cells/events that justify a DEDUCTION
    val timestamp: Long
)

data class EvidenceFactRef(
    val playerId: String,
    val cardId: String,
    val type: EvidenceType,
    val guessId: String? = null,
    val askId: String? = null
)
```

`EvidenceFactRef` identifies the player/card fact and source event needed to explain a deduction. Populate it while replaying inference so the solution explanation can expand deduction chains to their underlying hand or turn records. This provenance is derived in memory and is rebuilt after edits; do not store a second copy of the event history.

### Constraint List
```
List<Constraint>
```
```kotlin
data class Constraint(
    val playerId: String,
    val cardIds: MutableSet<String>, // shrinks as cards are excluded for this player
    val guessId: String
)
```
A constraint means "this player holds at least one card from this set." When `cardIds` is trimmed to size 1 by exclusions, that card is confirmed `KNOWN`.

---

## Deduction Algorithm (Fixpoint Loop)

Run after every new event until no state changes occur:

```
1. Apply the new event:
   - player_hands row         → set KNOWN for (player, card); attach INITIAL evidence
   - asks.response=shown      → set KNOWN for (asked_player, shown_card); attach SHOWN_TO_YOU evidence
   - asks.response=none       → set EXCLUDED for (asked_player, each of suspect/weapon/room); attach CANNOT_SHOW evidence
   - asks.response=shown_unknown → add Constraint(asked_player, {suspect, weapon, room})

2. Uniqueness propagation (run after every step that produces a KNOWN):
   For every (player, card) where status = KNOWN:
     set EXCLUDED for all (otherPlayer, card) where otherPlayer ≠ player; attach DEDUCTION evidence.
   Reason: each card exists exactly once — if one player has it, nobody else can.

3. For each Constraint:
   a. Remove cards that are now EXCLUDED for that player from constraint.cardIds
   b. If constraint.cardIds.size == 1 → set KNOWN for (player, that card); attach DEDUCTION evidence
      → immediately re-run step 2 for the newly KNOWN cell

4. For each Card:
   a. Collect all players whose status for this card is POSSIBLE
   b. If only one player remains → set KNOWN; attach DEDUCTION evidence
      → immediately re-run step 2 for the newly KNOWN cell

5. Repeat from step 3 until no state changes occur.
```

After replay, derive each card's solution status from the inferred state for every player. A card excluded for every player is a solution candidate confirmed by the one-card-per-type game rule. If exactly one card of each type is confirmed, surface that triple in the Game Board. Keep the candidate and evidence views derived so corrections to hands or turn history recalculate the result.

---

## Android Storage Details

| Layer | Technology | Purpose |
|---|---|---|
| Persistent store | Room (SQLite `.db` file) | All tables above |
| Active game pointer | `SharedPreferences` | Stores current `game_id` only |
| In-memory model | Kotlin data classes in ViewModel | Candidate matrix + constraints |

The database file lives at:
```
/data/data/com.example.clue/databases/clue.db
```

It is private to the app, requires no permissions, and works fully offline. The app architecture is:

```
Jetpack Compose UI
       ↓
   ViewModel  (holds candidate matrix + constraint list in memory)
       ↓
   Room DAO   (Kotlin @Query interfaces)
       ↓
   SQLite .db (on-device, private storage)
```

---

## Edit History

- 2026-09-29 8:08 PM — Initial draft created from design discussion.
- 2026-09-29 8:08 PM — Added `edition_name` + `saved_edition_id` to `games`; added `character_name` to `players`; added `game_card_overrides` table for themed edition card renaming.
- 2026-09-29 8:25 PM — Added `saved_editions` and `edition_card_overrides` tables for reusable custom editions.
- 2026-09-30 11:30 AM — Added `cell_icon_overrides` table for user manual icon overrides.
- 2026-09-30 11:45 AM — Added uniqueness propagation step to deduction algorithm: KNOWN on any cell immediately excludes all other players for that card.
- 2026-09-30 1:26 PM — Added `corrected_at` and `correction_note` to `guesses` table to support turn editing from the History screen.
- 2026-12-02 2:33 PM — Documented checkbox-based initial-hand persistence and post-creation card-variation selection.
- 2026-12-02 2:44 PM — Renamed the character card group to Suspects.
- 2026-12-02 2:58 PM — Added turn action and accusation outcome fields; documented elimination, game completion, and false-combination handling.
- 2026-12-02 3:00 PM — Allowed a suggestion and follow-up accusation to be stored as ordered actions in one turn.
- 2026-12-02 3:12 PM — Documented legacy-row migration behavior for the new action type.
- 2026-12-02 4:15 PM — Replaced card-name overrides with reusable card rosters and per-game card snapshots; documented the one-saved-game limit.
- 2026-12-02 4:18 PM — Documented saved-edition management and safe edit/delete behavior for the active game's roster snapshot.
- 2026-12-02 4:20 PM — Aligned the storage terminology with the Editions label in the UI.
- 2026-12-02 4:21 PM — Documented derived solution candidates and the evidence used to explain confirmed cards.
- 2026-12-02 4:24 PM — Specified deduction provenance needed to show the reasoning behind a confirmed solution.
- 2026-12-02 4:25 PM — Added roster-level accounting for other cards when a category's solution is confirmed.
- 2026-12-05 10:09 PM — Added per-cell notes and appearance customization with confirmed-state prompt persistence.
- 2026-12-05 10:09 PM — Documented background behavior for computer-set versus user-chosen icons.
- 2026-12-05 10:27 PM — Reserved white for computer-set icons and clarified `?` is user-chosen only.
- 2026-12-06 2:21 PM — Set the cell-note character limit to 1,000 and the counter threshold to 800.
- 2026-12-06 2:28 PM — Aligned the saved variation terminology with the Manage Versions menu and documented post-game notes.
