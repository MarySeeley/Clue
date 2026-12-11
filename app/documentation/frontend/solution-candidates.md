# Frontend: Solution Candidates and Evidence

## Overview

Show the cards that can still be in the case file and explain the evidence behind a confirmed solution. This information is derived from the current game's card roster, initial hand, and recorded turn history; it is not a separate saved result.

## Solution Found Banner

After the inference state is rebuilt, show a prominent, dismissible banner on the Game Board when exactly one card in each category is `CONFIRMED_SOLUTION`. The banner names the Suspect, Weapon, and Location, for example:

> Solution found: Professor Plum, the Candlestick, in the Library.

Include a **See Why** action that opens the solution evidence view. Dismissing the banner hides it from the board but does not remove the solution or evidence. The user can reopen the information from **Solution Candidates** in the in-game side menu.

Do not show the found banner if a category has no confirmed solution or more than one confirmed solution. If a later correction removes a confirmed solution, update the candidate view and withdraw the stale banner state.

This is an inference result, not a recorded accusation and not a game-end event. The game ends only when a correct accusation is recorded.

## Solution Candidates Menu and Screen

Add **Solution Candidates** to the in-game side menu. It is available whether or not the found banner is visible, so the user can revisit the analysis at any time.

Group the game's cards under **Suspect**, **Weapon**, and **Location**. For each card, show its current solution status:

| Status | Meaning |
|---|---|
| Possible | The card is not confirmed to be in any player's hand and has not been confirmed as the solution. |
| Held by a player | The card is confirmed as held by at least one player, so it is ruled out of the case file. Show the player's name, such as **Held by Sally** (not the player's Clue character name). |
| In a player's hand; holder unknown | This category has one confirmed solution card, so every other card in the category must be in a player's hand. The app has not deduced which player holds this one. |
| Confirmed solution | Every player is excluded from holding this card; it is marked with ★ on the board. |

When one card per category is confirmed, keep the three-card solution visible at the top of this screen and provide **See Why**. Selecting a confirmed card can open the same explanation for that category. Keep the full candidate list available after the banner is dismissed.

Candidate states come from inference data, not custom cell icons, colors, or notes. Changing a visual customization or note must not create or remove solution candidates.

The Solution Candidates screen has a visible back arrow that returns to the screen from which it was opened. When opened from the Game Board, this returns directly to the board.

## Solution Evidence View

The **See Why** view explains the three confirmed cards and the supporting information. For each solution card, show that every player is ruled out from holding it. Expand each player's exclusion to its evidence source and, for a deduction, its supporting facts, such as:

- A recorded response that the player could not show the card in a suggestion.
- A known card held by another player, which excludes that player from holding the solution card.
- A deduction produced from earlier known or excluded cards and an unknown reveal.

For each category with a confirmed solution, show every other card as being in a player's hand, because that category has only one case-file card. For cards whose holder is known, show the player and the evidence that identifies them, including whether the knowledge came from the local player's starting hand, a card shown directly to the local player, or a deduction. If the app cannot identify a specific holder, say **Holder unknown** and explain that the card is in a player's hand by elimination from the confirmed solution card and the one-card-per-type rule.

Do not invent a specific player as the holder when the inference model has not confirmed one. The one-card-per-type rule can establish that a non-solution card belongs to a player without identifying which player. Preserve deduction provenance during inference replay so the explanation can expand a derived fact into the facts and turn records that support it.

## State and Recalculation

The screen state should include grouped cards with status and known holder, the three confirmed solution cards when available, and evidence rows that link back to the relevant turn or starting-hand record. Rebuild the view whenever the hand, turn history, or corrections change. If an edit invalidates the solution, remove the confirmed solution and refresh the banner, candidate list, and explanation together.

Track banner dismissal separately from the derived solution. Dismissal hides only the board banner while the same solution remains; it must not affect the side-menu destination. If the confirmed triple changes, show the banner for the newly derived triple.

## Navigation

```text
GameBoard --[one ★ per category]--> Solution found banner
Banner --[See Why]--> Solution Evidence
Banner --[Dismiss]--> GameBoard
GameBoard --[Side menu: Solution Candidates]--> Solution Candidates
Solution Candidates --[See Why / select ★]--> Solution Evidence
Solution Evidence --[Back]--> Previous screen
```

## Edit History

- 2026-12-02 4:21 PM — Documented the solution-found banner, persistent candidate access, and inspectable evidence view.
- 2026-12-02 4:24 PM — Added source references for explaining deduction chains in the evidence view.
- 2026-12-02 4:24 PM — Specified banner dismissal and reappearance behavior when the solution changes.
- 2026-12-02 4:25 PM — Clarified that the solution explanation accounts for every other card while distinguishing unknown holders.
- 2026-12-05 9:25 PM — Clarified that cell notes and appearance customizations do not affect solution candidates.
