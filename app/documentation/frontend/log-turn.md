# Frontend: Log a Turn

## Overview

The Log Turn sheet records a player's turn action. The user selects one of four actions: **Move**, **Move & Guess**, **Guess**, or **Make an Accusation**. A guess or accusation includes a suspect, weapon, and room card. Suggestions also record the response sequence; accusations instead record whether the complete three-card accusation was correct.

An incorrect accusation eliminates that player from future turns. A correct accusation ends the game and records that player as the winner. The app records the result the user reports from the physical game; it does not determine correctness by checking individual card names.

Accessed via the **+ Log Turn** action on the Game Board.

## Turn Flow

```mermaid
flowchart TD
    A([Log Turn]) --> B[Select eligible player]
    B --> C{Choose action}
    C -- Move --> D[Record move with no cards]
    C -- Move & Guess --> E[Select suggestion cards]
    C -- Guess --> E
    E --> F[Record who was asked and responses]
    F --> L{Make an accusation\nright after?}
    L -- No --> K[Save turn]
    L -- Yes --> G
    C -- Make an Accusation --> G[Select suspect, weapon, and room]
    G --> H{Record accusation result}
    H -- Correct --> I[End game and record winner]
    H -- Incorrect --> J[Eliminate accuser from future turns]
    D --> K
    I --> K
    J --> K
```

## Turn Action Behavior

| Action | Cards required | Ask sequence | Result |
|---|---|---|---|
| Move | None | None | Records a turn with no guess. |
| Move & Guess | Suggestion: suspect, weapon, room | Required | Records a regular suggestion and responses; the player may make an accusation immediately afterward in the same turn. |
| Guess | Suggestion: suspect, weapon, room | Required | Records a regular suggestion and responses without recording a move; the player may make an accusation immediately afterward in the same turn. |
| Make an Accusation | Suspect, weapon, room | None | Requires a Correct or Incorrect result for the full combination. |

Move & Guess and Guess use the same response flow; keeping them as separate actions preserves what happened during the turn. After completing a suggestion's response sequence, offer an optional **Make an Accusation now** action before ending the turn. The accusation has its own three card selections and result, even if one or more cards match the suggestion. The current design does not record the destination square for a move.

## State Model

```kotlin
enum class TurnAction {
    MOVE,
    MOVE_AND_GUESS,
    GUESS,
    ACCUSATION
}

enum class AccusationResult { CORRECT, INCORRECT }

data class CardTriple(
    val suspect: CardSummary,
    val weapon: CardSummary,
    val room: CardSummary
)

data class LogTurnUiState(
    val turnNumber: Int,
    val eligiblePlayers: List<PlayerSummary>,
    val guesser: PlayerSummary?,
    val action: TurnAction = TurnAction.MOVE,
    val selectedSuggestion: CardTriple? = null,
    val askEntries: List<AskEntry> = emptyList(),
    val makeAccusationAfterSuggestion: Boolean = false,
    val selectedAccusation: CardTriple? = null,
    val accusationResult: AccusationResult? = null,
    val validationError: String? = null
)
```

Only suggestion actions (`MOVE_AND_GUESS` and `GUESS`) use `askEntries`. A follow-up accusation has a separate `selectedAccusation` and result. An accusation has no ask sequence: the user records its overall result after the physical game confirms it.

The ViewModel should keep the suggestion and accusation card triples separate and submit them as ordered actions in one turn when the user adds an accusation after a suggestion.

```kotlin
class LogTurnViewModel(
    private val gameId: String,
    private val gameRepository: GameRepository
) : ViewModel() {
    val uiState: StateFlow<LogTurnUiState>

    fun onGuesserSelected(player: PlayerSummary) { ... }
    fun onActionSelected(action: TurnAction) { ... }
    fun onSuggestionSelected(cards: CardTriple) { ... }
    fun onAskResponseSet(index: Int, response: AskResponse) { ... }
    fun onFollowUpAccusationToggled(enabled: Boolean) { ... }
    fun onAccusationSelected(cards: CardTriple) { ... }
    fun onAccusationResultSelected(result: AccusationResult) { ... }
    fun onSubmit(onSuccess: () -> Unit) { ... }
}
```

## Turn Order and Player Eligibility

Preselect the next eligible player after the last recorded turn, following seat order and skipping anyone with a previous incorrect accusation. If the first turn has no history, preselect the first eligible player. The user may correct the selected player when recording history, but an eliminated player cannot be selected for a new turn.

After an incorrect accusation, the accuser remains visible in player and history screens but is excluded from future turn selection. After a correct accusation, end the game and disable creation of new turns. Editing history remains available to correct a mistaken entry; rebuilding history must recalculate eligibility and game completion.

## Suggestion Response Sequence

For **Move & Guess** and **Guess**, players are asked in seat order starting immediately after the guesser and wrapping around. The guesser is not included. Asking stops after the first player shows a card. For each player, record **No** or **Showed**. When the local player is the guesser, select the shown card from the three suggested cards if known; when another player is the guesser, record the shown card as unknown. If nobody shows a card, record each player asked as unable to show.

After a turn is saved or edited, compare explicitly identified shown cards across turns. If the same card is attributed to different holders, prompt the user to choose which holder claim to keep and which conflicting turns to edit or discard. Discarding a turn removes its recorded actions and notes; rebuild inference after each resolution.

## Screen Controls

The sheet contains:

- A player selector populated only with eligible players.
- An action selector with **Move**, **Move & Guess**, **Guess**, and **Make an Accusation**.
- For Move & Guess and Guess, show three suggestion-card selectors populated with the selected game's Suspect, Weapon, and Location cards and their variation-specific display names.
- For Move & Guess and Guess, an ask-sequence section with **No** and **Showed** response controls. When the local player is taking the turn, **Showed** reveals one **Card shown** picker populated with the suspect, weapon, and location already entered for that suggestion, plus an unknown option. For another player's turn, **Showed** records an unknown card without showing the picker.
- After a Move & Guess or Guess response sequence, offer **Make an Accusation now**. If chosen, show a second set of three card selectors and a required **Correct** or **Incorrect** result selection.
- For a standalone Make an Accusation action, show its own three card selectors and required result selection directly.
- Explain that an Incorrect result applies to the complete combination and does not say which individual card or cards differ.
- A **Log Turn** button. For an accusation, use a confirmation step that repeats the three selected cards and the chosen result before saving.

## Validation

| Rule | Behavior |
|---|---|
| No eligible player selected | Require a player. |
| Guess or accusation missing any card | Require a suspect, weapon, and room. |
| Suggestion has no ask response | Require at least one response entry or an explicit no-show for all other players. |
| Ask sequence is out of seat order or repeats a player | Reject and explain the correct order. |
| Accusation has no result | Require Correct or Incorrect. |
| Selected player was eliminated by an earlier incorrect accusation | Reject the turn and prompt the user to choose an eligible player. |
| Game already has a correct accusation | Reject new turns because the game is complete. |

## Persistence and Outcomes

Store every action as a `guesses` row with its `action_type`. For Move, leave the three card IDs null and insert no `asks` rows. For Move & Guess and Guess, store the three card IDs and corresponding `asks` rows.

For an accusation, store the three accused card IDs in a separate action row with `action_type = 'accusation'` and `accusation_result` as `correct` or `incorrect`. Do not create `asks` rows for the accusation. If it follows a suggestion, its action row shares the same `turn_number` and has the next `action_index`; the suggestion row retains its own card IDs and `asks` rows. A standalone accusation is the only action row in its turn.

- **Correct:** mark the game complete in derived game state and the accuser as the winner. No more turns can be added.
- **Incorrect:** show the accusation as incorrect in history and exclude that player from future turns.
- The three cards are evaluated as one combination. An incorrect result means that exact combination did not win; one or two individual cards could still match the solution. Do not mark all three cards incorrect or eliminate them individually from inference based only on this result.

The game is played with a physical deck, so the app records the user-reported accusation result. It does not need to store the hidden solution to process the result.

On submit, write all action rows for the turn and any suggestion ask rows in one Room transaction. Then refresh the event-derived inference and game state. Only ordinary suggestion responses update hand inference; accusation results update turn eligibility and game completion, not individual card ownership.

## Edit History

- 2026-09-30 11:30 AM — Initial draft created.
- 2026-12-02 2:58 PM — Added four turn actions, accusation results, elimination, and game-ending behavior.
- 2026-12-02 3:11 PM — Allowed a suggestion and its immediate accusation to be recorded as separate actions within one turn.
- 2026-12-02 3:12 PM — Added separate suggestion and accusation card state to the turn-entry ViewModel design.
