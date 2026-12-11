# Frontend: Game Board (Main Game Screen)

## Overview

The Game Board is the primary screen during an active game. Its centerpiece is a scrollable grid showing the relationship between every player and every card, with icons reflecting the current inference state. The grid updates automatically after each logged suggestion. The board also shows when an accusation has ended the game.

---

## Screen Layout

**Overall structure:**
```
TopAppBar:  [☰ Side menu]   My Clue Game   [Eye] [⋮ Menu]
────────────────────────────────────────────────
  Grid (horizontally + vertically scrollable)
────────────────────────────────────────────────
                            [+ Log Turn]   ← FAB
```

**Grid example (4 players):**

| Card | You | Alice | Bob | Carol |
|---|:---:|:---:|:---:|:---:|
| **— SUSPECTS —** | | | | |
| ✓ Scarlett | ✓ | ✗ | ✗ | ✗ |
| ✓ Mustard | ✗ | ✓ | ✗ | ✗ |
| ★ Plum | ✗ | ✗ | ✗ | ✗ |
| **— WEAPONS —** | | | | |
| ? Knife | ✗ | | % | ✗ |
| **— ROOMS —** | | | | |
| ✓ Kitchen | ✓ | ✗ | ✗ | ✗ |

- **Left column** (card names) — pinned, does not scroll horizontally.
- **Top row** (player names) — pinned, does not scroll vertically.
- **Grid body** — scrolls both horizontally (more players) and vertically (more cards).
- **FAB** — opens the Log Turn sheet while the game is active. It is hidden or disabled after a correct accusation ends the game.

---

## Card Name Solution Indicators

Each card name in the pinned left column carries an icon showing whether the card is still a candidate for the case file (the winning cards). Icons are subject to change.

| Indicator | Meaning | Derivation |
|---|---|---|
| *(none / neutral)* | Unknown — could be held by a player or be in the case file | No player is `KNOWN` for this card |
| ✓ (accounted for) | Confirmed held by a player — not in the case file | At least one player has `CandidateStatus.KNOWN` |
| ★ (solution) | Confirmed in the case file — this IS one of the winning cards | All players have `CandidateStatus.EXCLUDED` |

These indicators let the player scan down the card list at a glance to see which cards are still unaccounted for across all three types (suspect, weapon, room) and therefore still candidates for the solution.

## Cell Status Icons

Icons displayed inside each grid cell (per player per card). Icons are subject to change.
|---|---|---|
| No information | blank on white | No confirmed evidence for or against this player holding this card |
| Has the card | ✓ on white | Confirmed in this player's hand |
| Does not have the card | ✗ on white | Confirmed not in this player's hand |
| Possible | % on white | Active constraint exists linking this player to this card — they may hold it |

### Mapping from Inference State

This table describes only the computer-generated inferred icon. The computer generates only check, X, and %; if no icon applies, the cell is blank on white. `CandidateStatus` does not map to, control, or carry any meaning for a user-chosen icon. If the user selects `?`, `%`, a check, an X, or any other icon, that icon is only their personal marker; it does not indicate `POSSIBLE`, `KNOWN`, `EXCLUDED`, or any other candidate state. In particular, the user-chosen `?` is never computer-generated and never appears on white as an inferred status. The inferred status remains available separately in the cell details.

| `CandidateStatus` | Evidence condition | Computer-set inferred icon |
|---|---|---|
| `KNOWN` | any | ✓ on white |
| `EXCLUDED` | any | ✗ on white |
| `POSSIBLE` | no constraint references this (player, card) | blank on white |
| `POSSIBLE` | at least one active `Constraint` includes this card for this player | % on white |

The % icon is driven by the `Constraint` list in the ViewModel — if any constraint for a player still has this card in its `cardIds` set, show %. Blank means no computer-set icon applies; % means the player may hold the card based on an unknown reveal. A user-chosen icon is a separate display layer and does not change inference.

Computer-set cell icons always use a white background. The app generates only %, check, and X; when no icon applies, the cell is blank. The question mark is available only as a user-chosen icon. If the user changes a cell's icon, set its background to light gray by default. During that same edit, let the user choose a different light background color; the user's chosen color takes precedence over light gray. User-chosen icons and colors are personal visual markers and never change inference.

User-chosen icon options: question mark, check, X, possible (%), none, exclamation mark (!), eye, hand, envelope, speech bubble, and number icons 1–9. The selected custom icon replaces the displayed default/inferred icon until cleared.

User-chosen light color palette: light gray `#F2F3F5`, pale blue `#EAF2FF`, pale green `#EAF6EC`, pale yellow `#FFF6D9`, pale pink `#FCE9EE`, and pale purple `#F1EAFE`. These personal cell colors are separate from the app-wide theme colors in the [README](../../../README.md). Reserve white `#FFFFFF` for computer-set icons and the inferred check/X reset; do not offer white in the user color picker. This ensures a user-chosen `?` is never on white. Do not offer dark or high-saturation backgrounds. A color choice is a personal visual preference, not evidence.

---

## State Model

```kotlin
data class CellState(
    val playerId: String,
    val cardId: String,
    val candidateStatus: CandidateStatus, // inference state; POSSIBLE can render blank or %
    val hasActiveConstraint: Boolean,    // true when a live constraint includes this player/card
    val customIcon: CellIcon?,           // null = derive grid icon from status and constraint
    val customColor: CellColor?,       // null = white for auto icon; light gray for custom icon
    val notes: List<CellNoteSummary>,  // ordered by turn, then entry time
    val shouldPromptForConfirmedState: Boolean
) {
    val isCustomized: Boolean get() = customIcon != null || customColor != null
}

enum class CellIcon {
    QUESTION, CHECK, X, POSSIBLE, NONE,
    EXCLAMATION, EYE, HAND, ENVELOPE, SPEECH_BUBBLE,
    NUMBER_1, NUMBER_2, NUMBER_3, NUMBER_4, NUMBER_5,
    NUMBER_6, NUMBER_7, NUMBER_8, NUMBER_9
}
enum class CellColor { LIGHT_GRAY, PALE_BLUE, PALE_GREEN, PALE_YELLOW, PALE_PINK, PALE_PURPLE }

data class CellNoteSummary(
    val id: String,
    val text: String,
    val turnNumber: Int,  // 0 = before the first turn
    val enteredAt: Long   // epoch ms
)

// Reflects whether this card is still a candidate for the case file
enum class CardSolutionStatus { UNKNOWN, ACCOUNTED_FOR, CONFIRMED_SOLUTION }

data class EvidenceDisplayItem(
    val text: String,        // human-readable sentence (see Evidence Formatting below)
    val turnNumber: Int?,    // used for chronological ordering
    val askId: String?       // non-null = tapping navigates to that turn in the history tab
)

data class CellDetailUiState(
    val playerName: String,
    val characterName: String?,             // assigned Clue character, when set
    val cardDisplayName: String,
    val candidateStatus: CandidateStatus, // shown separately from any custom appearance
    val hasActiveConstraint: Boolean,
    val customIcon: CellIcon?,
    val customColor: CellColor?,
    val notes: List<CellNoteSummary>,
    val currentTurnNumber: Int,
    val probability: Float?,           // null = probabilistic scoring not enabled
    val evidenceItems: List<EvidenceDisplayItem>
)

data class GameBoardUiState(
    val gameId: String,
    val gameName: String,
    val players: List<PlayerSummary>,      // ordered by seat_order
    val cardRows: List<CardRowGroup>,
    val confirmedSolution: SolutionTriple?,       // non-null when exactly one solution card exists per type
    val isSolutionBannerDismissed: Boolean,        // hides only the board banner; menu access remains
    val isGameComplete: Boolean,
    val winnerName: String?,                  // non-null after a correct accusation
    val hasCellCustomizations: Boolean,    // true = show Revert All action
    val cellDetail: CellDetailUiState?,    // non-null = detail dialog is open
    val isPrivacyScreenEnabled: Boolean = false,
    val isLoading: Boolean = false
)

data class PlayerSummary(
    val id: String,
    val name: String,
    val isLocalPlayer: Boolean,
    val isEligibleForTurn: Boolean            // false after this player makes an incorrect accusation
)

data class CardRowGroup(
    val type: CardType,                  // SUSPECT | WEAPON | ROOM
    val label: String,                   // "SUSPECTS", "WEAPONS", "ROOMS"
    val rows: List<CardRow>
)

data class CardRow(
    val cardId: String,
    val displayName: String,                // name from this game's game_cards snapshot
    val solutionStatus: CardSolutionStatus, // drives the indicator icon on the card name cell
    val cells: List<CellState>              // one per player, in seat_order
)
```

---

## ViewModel

```kotlin
class GameBoardViewModel(
    private val gameId: String,
    private val gameRepository: GameRepository,
    private val inferenceEngine: InferenceEngine
) : ViewModel() {

    val uiState: StateFlow<GameBoardUiState>

    // Called after every new guess is logged; reruns the deduction fixpoint loop
    fun refreshInference() { ... }

    // Opens the cell detail dialog; loads evidence from Room and formats display strings
    fun onCellTap(playerId: String, cardId: String) { ... }

    fun onDismissCellDetail() { ... }

    // Save or clear the user's icon and optional chosen color as one appearance edit.
    fun onCustomizeCell(playerId: String, cardId: String, icon: CellIcon?, color: CellColor?) { ... }

    // Appends a note with the current turn number and entry timestamp.
    fun onAddCellNote(playerId: String, cardId: String, text: String) { ... }
    fun onEditCellNote(noteId: String, text: String) { ... }
    fun onDeleteCellNote(noteId: String) { ... }

    // Called after the user answers the confirmed-state styling prompt.
    fun onConfirmedStatePromptAnswered(playerId: String, cardId: String, clearCustomization: Boolean) { ... }

    // Deletes all cell_customizations rows for this game; notes are retained
    fun onRevertAllOverrides() { ... }

    // Toggles the privacy screen overlay on/off
    fun onTogglePrivacyScreen() { ... }
}
```

`uiState` is derived by:
1. Loading players, the game's `game_cards` roster snapshot, and all asks from Room.
2. Running `InferenceEngine.buildMatrix()` to produce the candidate matrix and constraint list.
3. For each `(player, card)` pair, retain its `CandidateStatus` and whether any active constraint includes that pair. The grid derives the computer-set icon directly from those values: `KNOWN` → check, `EXCLUDED` → X, `POSSIBLE` with an active constraint → %, and other `POSSIBLE` → blank. The blank appearance does not change the underlying `POSSIBLE` candidate status.
4. Loading its optional `cell_customizations` row and chronological `cell_notes`.
5. Applying the user's chosen icon/color when set, otherwise using the computer-set inferred check/X/% or blank on white. On an icon change, use the color chosen in that same edit or clear the prior custom color; with no color choice, the custom icon uses light gray. A color-only edit keeps the inferred icon and applies the chosen color.
6. Detecting a newly confirmed `KNOWN` or `EXCLUDED` status on a customized cell and prompting once for that status. If the user keeps the style, persist the acknowledgement until inference changes; if cleared, show the inferred check/X on white.
7. Grouping cards into `CardRowGroup` by type.

Use `Flow` from the Room DAOs so the board reacts automatically when new asks are inserted.

---

## Evidence Formatting

When a cell is tapped, `onCellTap` loads the relevant `Evidence` entries and associated `asks`/`guesses` rows from Room, then formats each into a human-readable `EvidenceDisplayItem.text`:

| Evidence type | Formatted sentence |
|---|---|
| `INITIAL` | "You have this card in your starting hand." |
| `SHOWN_TO_YOU` | "[Player] showed you this card on turn [N]." |
| `SHOWN_TO_OTHER` | "[Player] showed [Other] one of: [Card1], [Card2] or [Card3] (turn [N])." |
| `CANNOT_SHOW` | "[Player] could not show [Card1], [Card2] or [Card3] (turn [N])." |
| `DEDUCTION` | "Deduced: only remaining candidate after all others were excluded." |

If `probability` is non-null: append `"Estimated likelihood: [N]%."` as a final item with no `askId`.

Each item with a non-null `askId` shows an active **"View turn ->"** link that opens the matching Turn Detail Sheet in the current game's History. Dismissing the sheet returns to the source screen.

---

## Compose Components

### `GameBoardScreen`

Root composable. Hosts a `Scaffold` with a `TopAppBar`, a `FloatingActionButton` ("+ Log Turn"), and (when `uiState.cellDetail != null`) a `CellDetailDialog`.

When `isGameComplete` is true, show a completed-game banner naming `winnerName` and hide or disable the Log Turn button. Keep the completed board and History available for review; the user may continue adding, editing, and deleting cell notes after the game ends. If an individual player is ineligible after an incorrect accusation, the turn log excludes that player while keeping them visible in the board.

When inference confirms exactly one Suspect, one Weapon, and one Location as `CONFIRMED_SOLUTION`, show a dismissible **Solution found** banner naming all three cards with a **See Why** action. Dismissing it does not clear the inference; the side-menu **Solution Candidates** entry reopens the result and evidence. This inference banner does not end the game; a correct accusation still records the winner and completes play. See [Solution Candidates and Evidence](solution-candidates.md).

The `TopAppBar` contains:
- **Side menu button** — opens the app drawer, including **Manage Versions**. This opens the same saved-version manager as the Home side menu.
- The side menu also includes **Solution Candidates**, which opens the current game's remaining solution cards and evidence. The entry remains available after the solution banner is dismissed.
- **Privacy toggle button** — an eye / eye-off icon (`Icons.Default.Visibility` / `Icons.Default.VisibilityOff`) that calls `onTogglePrivacyScreen()`. Always visible so the user can reach it quickly without navigating.
- **Overflow menu (`⋮`)** — includes **Edit Starting Hand** and shows **Revert all to auto** when `uiState.hasCellCustomizations == true`.

When `isPrivacyScreenEnabled = true`, `PrivacyScreenOverlay` is rendered on top of the entire `Scaffold` content, hiding the grid.

### `GameGrid`

The synchronized two-axis scrollable grid. Implementation approach:

```kotlin
@Composable
fun GameGrid(
    players: List<PlayerSummary>,
    cardRows: List<CardRowGroup>
) {
    val horizontalScroll = rememberScrollState()

    Column {
        // Pinned player header — scrolls horizontally with the body
        PlayerHeaderRow(players, horizontalScroll)

        // Scrollable card rows with pinned left label column
        LazyColumn {
            cardRows.forEach { group ->
                stickyHeader { CardGroupHeader(group.label) }
                items(group.rows) { row ->
                    CardGridRow(row, horizontalScroll)
                }
            }
        }
    }
}
```

Both `PlayerHeaderRow` and each `CardGridRow` share the same `horizontalScroll` `ScrollState` so horizontal scrolling stays synchronized.

### `PlayerHeaderRow`

A `Row` (inside a `horizontalScroll` modifier) with one `PlayerHeaderCell` per player. The local player's column is visually highlighted (e.g., bold name or tinted background).

### `CardNameCell`

Displays the card's display name with a leading solution indicator icon:

```kotlin
@Composable
fun CardNameCell(displayName: String, solutionStatus: CardSolutionStatus) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when (solutionStatus) {
            CardSolutionStatus.ACCOUNTED_FOR      -> Icon(Icons.Default.Check, tint = Color.Gray, contentDescription = "Accounted for")
            CardSolutionStatus.CONFIRMED_SOLUTION -> Icon(Icons.Default.Star,  tint = Color(0xFFFFD700), contentDescription = "In case file")
            CardSolutionStatus.UNKNOWN            -> Spacer(Modifier.size(24.dp)) // preserve alignment
        }
        Spacer(Modifier.width(4.dp))
        Text(displayName)
    }
}
```

The `ACCOUNTED_FOR` icon is intentionally muted — it means the card is ruled out as a solution. The `CONFIRMED_SOLUTION` star is prominent because it is a key deduction.

### `CardGroupHeader`

A full-width sticky header row showing the card type label ("SUSPECTS", "WEAPONS", "ROOMS") with a distinct background so it floats above the grid while scrolling vertically.

### `CardGridRow`

```kotlin
Row {
    CardNameCell(row.displayName, row.solutionStatus) // pinned, not in horizontal scroll
    Row(Modifier.horizontalScroll(scroll)) {
        row.cells.forEach { cell ->
            StatusIconCell(cell)
        }
    }
}
```

### `StatusIconCell`

Tappable cell; calls `onCellTap` when pressed. Shows the computer-set inferred check/X/% or blank on white by default. The question mark is only shown if the user chooses it. When the user chooses a custom icon, use light gray unless they also choose another color; chosen color takes precedence. A custom color can also be selected independently. Available background choices are limited to the user-chosen light palette. A small edit badge indicates a user customization. Custom display never changes the inferred state or solution candidates.

```kotlin
@Composable
fun StatusIconCell(
    cell: CellState,
    onTap: () -> Unit
) {
    Box(
        Modifier.size(48.dp).background(
            cell.customColor?.toColor()
                ?: if (cell.customIcon != null) Color(0xFFF2F3F5) else Color.White
        )
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        IconOrText(cell.customIcon ?: defaultIcon(cell.candidateStatus, cell.hasActiveConstraint))
        if (cell.isCustomized) {
            Icon(
                Icons.Default.Edit,
                modifier = Modifier.size(12.dp).align(Alignment.BottomEnd),
                contentDescription = "Custom icon or color"
            )
        }
    }
}
```

---

### `CellDetailDialog`

An `AlertDialog` (or `Dialog` with custom layout) shown when a cell is tapped.

**Layout:**
```
┌──────────────────────────────────────────────┐
│  Alice — Mustard                   [ Auto ✓ ]│  ← title + inferred icon badge
├──────────────────────────────────────────────┤
│  Estimated likelihood: 72%                   │
│                                              │
│  Evidence:                                   │
│  • Alice showed you this card on turn 4.     │
│    [View turn →]                             │
│  • Alice could not show Knife, Scarlett or   │
│    Study (turn 2).  [View turn →]            │
├──────────────────────────────────────────────┤
│  Add note: [text field] [Save note]           │
│  Turn 3: Sally probably has the Rope           │
│  User-chosen icon: [!] [eye] [hand] [envelope] │
│                      [speech] [1] [2] [3] ...  │
│  User-chosen color: [light gray] [pale blue]   │
├──────────────────────────────────────────────┤
│                             [Done]           │
└──────────────────────────────────────────────┘
```

- **Title row** — player name, assigned character when present, and card name. Show the inferred status separately from the custom appearance so the user can distinguish a deduction from a visual choice.
- **Probability** — shown only when `probability != null`; format as `"Estimated likelihood: [N]%."`
- **Evidence and notes** - each `EvidenceDisplayItem` is a bullet. Items with a non-null `askId` have a **"View turn ->"** tappable link to the matching Turn Detail Sheet in this game's History. Dismissing the sheet returns to the cell detail. Interleave notes in turn order immediately after that turn's evidence, showing the turn number and entry date/time. Notes made before the first turn appear before turn 1.
- **Turn response wording** - identify the player who responded and the guesser by their player names. For a known reveal, say `John showed Wrench to Sally`; for an unknown reveal, name the suggested cards and say the card is unknown, such as `John showed one of Mr. Greene, Wrench, or Hall to Sally`.
- **Notes** — show saved notes in ascending turn order, grouped under `Before turn 1` or `Turn N`. Place each note immediately after the evidence for its turn; for example, a note entered on turn 3 appears after turn 3's evidence. Show the entry date/time and allow the user to add, edit, or delete notes. Limit each note to 1,000 characters. Reveal a subtle character counter when the note reaches 800 characters; keep it visible thereafter and show the current count out of 1,000. At 1,000 characters, stop accepting additional characters without silently truncating saved text. Apply the same limit and counter when editing. Saving records the current game turn (the latest logged turn, or 0 before play) and `entered_at`. Notes do not alter inference.
- **Icon controls** — show one user-icon picker containing all personal choices together: question mark, check, X, possible (%), none, exclamation mark (!), eye, hand, envelope, speech bubble, and numbers 1–9. Check, X, and % are available to the user as well as being used by inference. Computer-set icons are limited to check, X, and %, with blank for no icon, always on white. The question mark is available only as a user-chosen icon and is never computer-generated or displayed on white as an inferred status. When a user changes the icon, change the background to light gray unless the user chooses another color during that same edit. Replacing the icon clears any previously chosen color unless a new color is chosen in the same edit. A color-only edit keeps the current icon and applies the chosen color. Custom icons do not change inferred state.
- **Color controls** — let the user choose a background color for this box from the user-chosen light palette listed above. White is reserved for computer-set icons and inferred check/X resets, so it is not a user-selectable color. Light gray is the default background for a user-chosen icon; the user's chosen pale color takes precedence. Clearing custom appearance returns to the computer-set icon on white.
- **Confirmed yes/no prompt** — when a custom appearance is added to a cell already confirmed yes (`KNOWN`) or no (`EXCLUDED`), or inference newly confirms a customized cell, ask whether to clear its custom appearance and show the inferred check or X on white. **Reset to check/X** clears custom icon/color and returns to that default confirmed appearance; **Keep my style** retains the custom appearance and suppresses another prompt while that same inference remains. Ask again if inference changes and later confirms the cell.
- **Revert all** — clears custom icons and colors for the game, but leaves all notes in place.
- **Done** — dismisses the dialog.

```kotlin
@Composable
fun CellDetailDialog(
    detail: CellDetailUiState,
    onCustomize: (CellIcon?, CellColor?) -> Unit,
    onAddNote: (String) -> Unit,
    onEditNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onViewTurn: (askId: String) -> Unit, // navigate to history tab
    onDismiss: () -> Unit
) { ... }
```

Show the confirmation as a separate confirm dialog or an in-dialog prompt with clear **Reset to check/X** and **Keep my style** actions. Do not show it again for a status the user has already acknowledged; clear that acknowledgement when inference changes. If the customization is reset, clear both the custom icon and background color so the inferred check/X appears on white.

---

## Privacy Screen

When enabled, the entire game board content is replaced by a blank overlay so other players cannot see the grid, cell details, or any inferred information. Tapping anywhere on the overlay (or pressing the toggle button again) restores the previous screen.

### `PrivacyScreenOverlay`

```kotlin
@Composable
fun PrivacyScreenOverlay(onReveal: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onReveal),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("Tap anywhere to reveal", style = MaterialTheme.typography.bodyLarge)
        }
    }
}
```

- The overlay covers the full screen including the `TopAppBar` so the game name and player count are also hidden.
- The `TopAppBar` privacy toggle button remains visible above the overlay so the user does not have to tap a specific spot.
- The eye-off icon in the `TopAppBar` is the only element rendered outside the overlay.
- `isPrivacyScreenEnabled` lives in `GameBoardViewModel` only — it is intentionally **not** persisted to Room or `SharedPreferences`. Closing and reopening the app always starts with the screen visible.

### Screenshot Prevention (Optional)

Set `WindowManager.LayoutParams.FLAG_SECURE` on the Activity window while the privacy screen is active to prevent screenshots and screen recordings from capturing the overlay or any content beneath it:

```kotlin
// In the Activity or via a side-effect in the composable
LaunchedEffect(isPrivacyScreenEnabled) {
    if (isPrivacyScreenEnabled) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
```

This is opt-in — enable it if screenshot prevention is a priority.

- Each `StatusIconCell` must have a `contentDescription` (e.g., "Alice — Kitchen: has card", "Bob — Knife: no information") so screen readers can navigate the grid.
- Player column header cells should be marked with `Role.ColumnHeader`.
- Card name cells should be marked with `Role.RowHeader`.

---

## Navigation

```
GameBoardScreen --[+ Log Turn FAB]----------> LogTurnSheet (bottom sheet, same screen)
GameBoardScreen --[cell tap]----------------> CellDetailDialog (dialog, same screen)
GameBoardScreen --[solution found]----------> Solution found banner
GameBoardScreen --[Side menu: Solution Candidates]--> Solution Candidates
Solution Candidates --[See Why]------------> Solution Evidence
Solution Evidence --[Back]------------------> Previous screen
GameBoardScreen --[View turn -> link]--------> Current game's History / Turn Detail Sheet
Turn Detail Sheet --[Back / dismiss]--------> Game Board / Cell Detail
GameBoardScreen --[back / menu]-------------> GameListScreen
```

The Log Turn sheet is a `ModalBottomSheet` overlaid on `GameBoardScreen`, not a separate destination, so the grid remains visible beneath it. It records moves, suggestions, and accusations. The cell detail dialog is similarly in-screen.

---

## Edit History

- 2026-09-29 8:40 PM — Initial draft created.
- 2026-09-29 8:41 PM — Added `CardSolutionStatus` indicator on card name cells (accounted-for vs unknown vs confirmed solution).
- 2026-09-30 11:30 AM — Added cell tap → `CellDetailDialog` with evidence list, probability, history links, and manual icon override; added cell appearance persistence and Revert All action.
- 2026-09-30 1:35 PM — Added privacy screen overlay with eye-toggle button, `PrivacyScreenOverlay` composable, and optional `FLAG_SECURE` screenshot prevention.
- 2026-12-02 3:11 PM — Documented game completion and turn eligibility on the board after accusations.
- 2026-12-02 4:15 PM — Updated board card loading to use the game's copied card roster.
- 2026-12-02 4:18 PM — Added in-game side-menu access to Manage Editions.
- 2026-12-02 4:21 PM — Added solution-found banner and persistent access to solution candidates and evidence.
- 2026-12-05 10:09 PM — Specified per-cell notes, turn-ordered note display, light icon/color customization, and confirmed yes/no reset prompts.
- 2026-12-05 10:09 PM — Clarified white backgrounds for inferred icons and light-gray default for user-chosen icons.
- 2026-12-05 10:18 PM — Separated inferred candidate status from user-chosen icon meaning, including `?`.
- 2026-12-05 10:27 PM — Removed `?` from computer-set status icons; it is user-selectable only.
- 2026-12-06 12:23 PM — Clarified that the grid derives its inferred icon from `CandidateStatus` and active constraints; blank cells retain `POSSIBLE` status.
- 2026-12-06 2:21 PM — Set a 1,000-character note limit and specified a subtle counter from 800 characters.
- 2026-12-06 2:28 PM — Kept cell note entry and editing available after game completion; renamed the side-menu action to Manage Versions.
- 2026-12-06 3:17 PM - Linked cell evidence to the current game's Turn Detail Sheet and documented return to cell details.
- 2026-12-06 5:32 PM - Added the Edit Starting Hand overflow action and specified no bottom-tab badges for now.
