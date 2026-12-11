# Frontend: Turn History & Edit

## Overview

The History screen shows every logged turn in chronological order and lets a player correct a turn they entered incorrectly. A turn can contain a suggestion followed immediately by an accusation; show both actions together under the same turn number and preserve their order. Also show user-entered cell notes in the timeline at the turn when each note was entered, with its card, player/character, and entry timestamp. Editing a turn updates its `guesses` action rows and `asks` rows in Room, then rebuilds inference, player eligibility, and game status from the event log. Notes remain independent of turn corrections.

Accessed via a **"History"** tab in the bottom navigation bar.

---

## Navigation

```mermaid
flowchart LR
    A([Bottom Nav — History tab]) --> B[HistoryListScreen]
    B -- tap turn row --> C[TurnDetailSheet\nbottom sheet]
    C -- tap Edit --> D[EditTurnSheet\nsame fields as Log Turn]
    D -- Save --> E[Room updated\nInference rebuilt]
    E --> B
    D -- Cancel --> C
    C -- dismiss --> B
```

---

## Screen 1: History List

Chronological list of every logged turn. Each row gives a one-line summary of what happened.

### Layout

```
┌──────────────────────────────────────────┐
│  Turn History                            │  ← TopAppBar
├──────────────────────────────────────────┤
│  Turn 1   You — Scarlett/Knife/Library   │
│           Alice showed you a card        │
│  Turn 2   Alice — moved; no guess         │
│  Turn 3   Bob — Plum/Rope/Kitchen        │
│           Nobody showed            ✎    │  ← ✎ = corrected turn badge
│  Turn 4   Carol — Plum/Rope/Kitchen      │
│           You showed a card              │
│  Turn 5   You — Guessed Plum/Rope/Kitchen│
│           Then accused. Incorrect — out  │
│  ...                                     │
└──────────────────────────────────────────┘
```

Turns that have been corrected show a small edit badge (✎) so the player can see the history has been revised.

### State Model

```kotlin
data class HistoryListUiState(
    val turns: List<TurnSummaryItem>,
    val notesBeforeTurnOne: List<HistoryCellNote>
)

data class TurnSummaryItem(
    val turnNumber: Int,
    val guesserName: String,
    val actions: List<TurnActionDetail>, // ordered by action_index; may include suggestion then accusation
    val summary: String,
    val wasCorrected: Boolean,           // true if any action in this turn was corrected
    val notes: List<HistoryCellNote>     // entered on this turn, ordered by enteredAt
)

data class HistoryCellNote(
    val noteId: String,
    val playerName: String,
    val cardDisplayName: String,
    val text: String,
    val turnNumber: Int,
    val enteredAt: Long                  // epoch ms; display date and time
)
```

Render each turn's notes directly after that turn's action summary, labeled with the player/character and card, note text, and date/time (for example: `Turn 3 note · Sally · Rope — “probably has it” · 7:42 PM`). Notes entered before any turns appear in a **Before turn 1** group at the start of History. Notes do not count as turns or change turn numbering. Tapping a note opens its player/card detail dialog; edits and deletions there update History immediately. History and cell-note entry remain available after game completion, so the user can continue adding, editing, or deleting notes. Adding or editing a note uses the same 1,000-character maximum and subtle counter shown from 800 characters. Editing note text preserves its original `entered_at`; deleting a note removes it from both views.

### Summary Formatting

| Scenario | Summary text |
|---|---|
| Made a guess, someone showed | `"[Guesser] — [Suspect]/[Weapon]/[Room]. [Shower] showed a card."` |
| Made a guess, you showed | `"[Guesser] — [Suspect]/[Weapon]/[Room]. You showed a card."` |
| Made a guess, nobody showed | `"[Guesser] — [Suspect]/[Weapon]/[Room]. Nobody showed."` |
| Move | `"[Guesser] — moved."` |
| Move & Guess | `"[Guesser] — moved and guessed [Suspect]/[Weapon]/[Room]. [response summary]"` |
| Guess | `"[Guesser] — guessed [Suspect]/[Weapon]/[Room]. [response summary]"` |
| Correct accusation | `"[Guesser] — accused [Suspect]/[Weapon]/[Room]. Correct — game won."` |
| Incorrect accusation | `"[Guesser] — accused [Suspect]/[Weapon]/[Room]. Incorrect — no more turns."` |
| Suggestion followed by accusation | `"[Guesser] — guessed [cards] ([response summary]), then accused [cards]. [result]."` |

### Components

**`HistoryListScreen`** — `Scaffold` with a `TopAppBar` (side-menu button and "Turn History") and `LazyColumn`. Each item is a `TurnSummaryRow` that opens `TurnDetailSheet` on tap. Choosing a side-menu destination returns to that destination's root; switching back to History opens the History List.

**`TurnSummaryRow`** — two-line row: turn number + summary text. Trailing `✎` badge when `wasCorrected = true`.

---

## Screen 2: Turn Detail Sheet

A `ModalBottomSheet` opened when a row is tapped. Shows the full turn record and an **Edit** button. It also opens from an in-app **View turn** link in Game Board or Player Detail, always targeting the current game. Dismissing it returns to the source screen (History List, cell detail, or Player Detail); it never opens another game or external app.

### Layout

```
Turn 3 — Bob                         ✎ Corrected
──────────────────────────────────────────────────
Action: Guess
Cards:  Plum / Rope / Kitchen

Asked:
  You       — Could not show
  Alice     — Could not show
  Carol     — Showed a card  (card unknown to you)

Action: Accusation — Plum / Rope / Kitchen
Result: Incorrect — Bob is eliminated from future turns

                              [Edit this turn]
```

### State Model

```kotlin
data class TurnDetailUiState(
    val turnNumber: Int,
    val guesserName: String,
    val actions: List<TurnActionDetail>, // each action has its own cards, result, and ask details
    val wasCorrected: Boolean,
    val correctedAt: Long?               // latest correction time, null if never edited
)

data class TurnActionDetail(
    val action: TurnAction,
    val suspect: CardSummary?,
    val weapon: CardSummary?,
    val room: CardSummary?,
    val accusationResult: AccusationResult?,
    val askDetails: List<AskDetailItem>
)

data class AskDetailItem(
    val playerName: String,
    val response: AskResponse           // DidNotShow | ShowedCard(card?)
)
```

---

## Edit Turn Flow

Tapping **"Edit this turn"** opens `EditTurnSheet` pre-filled with every action in the turn, in order. A turn containing a suggestion and a follow-up accusation shows separate card sets and the accusation result. The guesser dropdown is editable in case the wrong person was selected.

### What "Save" does

`EditTurnViewModel.onSave()` runs a single Room transaction:

1. Update the action rows for this turn: overwrite action order, `guesser_id`, action type, card IDs, and any accusation result; set `corrected_at = now()`.
2. Delete existing `asks` rows for suggestion actions in this turn.
3. Insert the new `asks` rows from the edited suggestion response sequence(s), linked to their suggestion action rows.
4. **Rebuild derived game state from scratch** — replay turns to recalculate hand inference, eliminated players, and whether a correct accusation has completed the game.
5. Preserve cell notes and their originally entered turn numbers. Preserve custom cell appearance; if replay newly confirms a customized cell as `KNOWN` or `EXCLUDED`, ask whether to reset it to the inferred check/X on white or keep the custom style. Do not let notes or appearance choices affect inference.

### EditTurnViewModel

```kotlin
class EditTurnViewModel(
    private val gameId: String,
    private val turnNumber: Int,
    private val gameRepository: GameRepository,
    private val inferenceEngine: InferenceEngine
) : ViewModel() {

    // Pre-filled from all action and ask rows for the selected turn
    val uiState: StateFlow<LogTurnUiState>

    // Same action handlers as LogTurnViewModel
    fun onGuesserSelected(player: PlayerSummary) { ... }
    fun onActionSelected(action: TurnAction) { ... }
    fun onSuggestionSelected(cards: CardTriple) { ... }
    fun onAccusationResultSelected(result: AccusationResult) { ... }
    fun onFollowUpAccusationToggled(enabled: Boolean) { ... }
    fun onAccusationSelected(cards: CardTriple) { ... }
    fun onAskResponseSet(index: Int, response: AskResponse) { ... }
    fun onAddAskEntry() { ... }

    // Replaces the turn's action/ask sequence, sets corrected_at, rebuilds derived state
    fun onSave(onSuccess: () -> Unit) { ... }
}
```

---

## Inference Rebuild on Edit

Because constraints are entirely **derived** from the event log, no separate constraint history is needed. Editing a turn triggers a full replay:

```
1. Clear the in-memory candidate matrix, constraint list, and derived player/game status.
2. Re-initialize all (player, card) candidates to POSSIBLE; all players are eligible and the game is active.
3. Replay every guesses + asks row for this game in `(turn_number, action_index)` order.
   Apply suggestion deductions for ordinary guesses; for accusations, derive elimination or game completion from the recorded result.
4. Do not treat an incorrect accusation as proof that any one of its three cards is individually wrong.
5. The resulting inference, eligible-player list, and game status are the correct post-edit state.
```

This replay is cheap — a typical game has ≤ 30 turns and ≤ 21 cards × 6 players = 126 cells. It completes in milliseconds.

After rebuild, emit a new `GameBoardUiState` so the grid and player profiles update automatically via their shared `Flow`.

---

## Data Model Changes

Turn actions are grouped in history by `turn_number` and ordered by `action_index`. A suggestion followed by an accusation appears as two action details within one turn. The `guesses` table also stores the action type and, for accusations, the result. Correction metadata and notes are stored separately; see [Data Model & Storage](../backend/data-model-and-storage.md) for the `cell_notes` columns and migration requirements. Each note retains its cell, entry time, and turn number even if that turn is later corrected. Correction metadata:

| Column | Type | Notes |
|---|---|---|
| `corrected_at` | INTEGER NULLABLE | Epoch ms of the most recent edit; null = never corrected |
| `correction_note` | TEXT NULLABLE | Optional free-text note the user can add explaining what they fixed |

These columns require a Room migration (schema version bump).

No separate constraint history table is needed — the event log is the source of truth and constraints are always rebuilt from it.

---

## Validation on Edit

Same rules as Log Turn, plus:

| Rule | Error message |
|---|---|
| Edited guesser conflicts with a future turn's ask sequence player order | "Changing the guesser may affect later turns — review the turns below." (warning, not a block) |
| An accusation is edited without selecting a result | "Record whether the accusation was correct or incorrect." |

Editing an accusation can restore a player who was incorrectly eliminated or reopen a game that was incorrectly marked complete. Recompute these states from the corrected turn history rather than patching the previous result in place.

---

## Edit History

- 2026-09-30 1:26 PM — Initial draft created.
- 2026-12-02 2:58 PM — Added accusation details and results to turn summaries, editing, and derived game-state replay.
- 2026-12-02 3:00 PM — Grouped suggestions and immediate follow-up accusations as ordered actions within one turn.
- 2026-12-02 3:11 PM — Clarified that history displays a suggestion and its follow-up accusation together in one turn.
- 2026-12-02 3:12 PM — Added separate suggestion and accusation card sets to turn-entry state handling.
- 2026-12-05 9:25 PM — Added cell notes to the chronological history timeline with card, player, turn, and entry time.
- 2026-12-06 2:21 PM — Applied the 1,000-character note limit and 800-character counter to notes shown in History.
- 2026-12-06 2:28 PM — Confirmed notes remain editable and available in History after game completion.
- 2026-12-06 3:17 PM - Documented in-app entry to Turn Detail Sheet and return to the originating screen.
