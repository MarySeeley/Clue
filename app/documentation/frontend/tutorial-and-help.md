# Frontend: Tutorial and Help Guide

## Purpose

Specify how the app teaches its workflows to people who already know Clue but are new to using the app. The tutorial explains how to record the physical game and read the app's deductions; it does not teach Clue's general rules or strategy.

Use clear, friendly language, short paragraphs, and examples. Explain a status in words as well as by its icon or color. The tutorial and Help content must describe only what follows from information the user recorded.

## Learning Goals

After the walkthrough, a user should be able to:

1. Set up players in the order they take turns and choose the card roster for the game.
2. Enter a complete starting hand or intentionally skip it.
3. Read the difference between a confirmed status, a possibility, and a card that remains a solution candidate.
4. Log a turn's action, guessed cards, and response sequence accurately.
5. Find explanations in cell details, player profiles, turn history, and Solution Candidates.
6. Correct a logged mistake and understand that inference is rebuilt from the corrected record.

## Entry, Navigation, and State

- When the user first reaches a playable Game Board on this installation, offer the walkthrough with **Take a quick tour** and **Not now**. A playable board is reached after setup and roster selection, whether the user saved or skipped the starting hand.
- Showing this offer consumes the one-time offer. Do not show it automatically for later games or after process restarts. The user can replay the walkthrough from **Tutorial** at any time.
- Add **Tutorial** to the home and in-game side menus only. Do not add it to the bottom navigation; that bar remains for **Game Board**, **Players**, and **History**. **Tutorial** opens a landing page with **Start walkthrough** and **Browse topics** actions. The guide links to the walkthrough, and the walkthrough links to relevant guide topics.
- Use **Clued In** as the app brand at the top of the main app screens. Keep the current screen or game name visible beneath it so users retain their place in the app.
- Opening Help from an in-game screen must preserve that screen; closing Help returns to it. Opening Help from Home returns to Home.
- The walkthrough is a sequence of short, read-only pages. Provide **Back**, **Next**, **Skip tour**, and a final **Done** action. Do not require completion to use the app. If the app closes during the walkthrough, the next automatic offer is not repeated; the user can restart it from **Tutorial**.
- Persist the one-time-offer state as an on-device preference, independent of game data. Do not add tutorial data to game records or change database schemas.

## Walkthrough Sequence and Proposed Copy

Keep each page to one main idea, with a progress indicator such as **2 of 6**. The sample turn is illustrative and must never write to the user's game.

Show a compact, labeled screen illustration on each walkthrough page. Illustrations should resemble the relevant app screen (setup, board, turn entry, inference explanation, or player/evidence views), use readable labels and the app's green styling, and remain non-interactive. Keep examples generic rather than presenting them as live game data. The illustrations are explanatory UI previews, not screenshots captured from the user's game.

### 1. Welcome

**App name at top:** Clued In

**Title:** Your Clue game, easier to track

**Copy:** “Use Clued In alongside your physical game. Record the cards you know and what happens on each turn. The board keeps track of what the recorded information confirms—and what is still possible.”

### 2. Set up the game

**Title:** Set the players and cards

**Copy:** “Enter players in turn order; this order is used when you log responses. Choose the card roster for this game. When you enter your starting hand, select every card you were dealt. Saving tells the app that the selection is your complete hand. If you skip, your hand remains unknown to the app.”

Explain that a saved starting hand marks selected cards as yours and unselected cards as not yours. Skipping does not mark unselected cards as not yours.

### 3. Read the board

**Title:** The grid tracks each player and card

**Copy:** “Each cell is one player and one card. A check means the recorded information confirms they have it. An X means it confirms they do not. A percent sign means the card is still possible under a recorded clue. A blank cell has no confirmed status to show. Tap any cell to see its evidence and related turns.”

Clarify that custom icons and colors can cover the computer's icon; the cell detail still shows the inferred status. A user's notes, icons, and colors are personal markers and never change inference.

Also explain the symbols shown beside card names: a check means the card is confirmed in a player's hand; a star means the card is confirmed in the envelope; no confirmation symbol means it may still be either.

### 4. Log each turn

**Title:** Record what happened at the table

**Copy:** “Tap **+ Log Turn**, choose whose turn it was, and record the action. For a guess, enter the suspect, weapon, and location, then record each asked player's response in turn order. Choose **No** when they could not show and **Showed** when they did. Stop after the first player who showed a card.”

“If you were the guesser or the person who showed, choose the card you know was shown. Otherwise, record that a card was shown without guessing its identity. A player may hold more than one of the three guessed cards but shows only one.”

Briefly identify **Move**, **Move & Guess**, **Guess**, and **Accusation**. Explain that an accusation records whether the full three-card combination was correct; an incorrect accusation does not identify which individual card was wrong.

### 5. Example: what a turn tells you

**Title:** One response can narrow things down

**Copy:** “Suppose Alex guesses Miss Scarlett, Wrench, and Hall. Bob says **No**, then Carol says **Showed**. Bob is ruled out of all three guessed cards. Carol has at least one of the three, but unless you know which card Carol showed, the app keeps those remaining options together. Carol may hold more than one of them.”

“A show does not mean the player holds only the card they showed. It means they showed one card from the guess.”

Add a second brief callout: “If every other player says **No**, the guesser could hold one or more of the guessed cards. The app must not claim which one from that response alone; a card may also remain a candidate for the envelope.”

### 6. Review and correct

**Title:** Follow the evidence

**Copy:** “Open **Players** to review what is known or suspected about each player. Open **History** to review a turn. **Solution Candidates** shows cards that may still be in the envelope and explains confirmed results. Tap a grid cell to see why its status was inferred. If you logged something incorrectly, edit or remove the turn so the app can recalculate from the corrected game record.”

Finish with **Done**. Link to the Help topics for reading inference, turn logging, and correcting records.

## Inference Language and Guardrails

Use the following definitions consistently in the tutorial, Help guide, and examples:

| App status | Plain-language meaning | Do not imply |
|---|---|---|
| **Known / check** | Recorded evidence confirms this player has this card. | A guess, possibility, custom icon, or note is not confirmation. |
| **Excluded / X** | Recorded evidence confirms this player does not have this card. | An incorrect accusation alone does not exclude its individual cards. |
| **Possible / %** | The card remains a possibility for this player under a recorded unknown show. | Possible does not mean likely or confirmed. |
| **Blank cell** | The app has no confirmed status or active possibility marker to show for that cell. | Blank is not the same as “No.” |
| **Solution candidate** | The card may still be in the envelope. | Unaccounted for does not mean confirmed in the envelope. |
| **Holder unknown** | Evidence establishes a card is in a player's hand, but does not identify the player. | Do not choose a player just because they are the only player not ruled out while the card could still be in the envelope. |

Additional rules for explanations:

- If all but one player are ruled out for a card, keep the last player **Possible** while the card could still be in the envelope. Confirm that player only when another card in the same category is confirmed in the envelope.
- A **No** response rules the responder out of all three cards in that suggestion.
- A **Showed** response means the player has at least one of the three cards. If the card identity is unknown, retain the set of remaining possibilities; do not claim which card was shown.
- The response sequence ends at the first player who shows. Do not treat later players as having responded.
- If no one can show, the guesser may hold one or more of the suggested cards. Do not assign a particular suggested card to the guesser from that fact alone.
- Entering a complete starting hand confirms selected cards as held and unselected cards as not held by the local player. Skipping the hand makes neither claim.
- Notes and custom icons/colors are personal markers. They do not create, remove, or alter inferred facts.

## Reusable Help Guide Outline

The Help index should link to concise, independently readable topics:

1. **Getting started:** Start, resume, or replace a game; set player names and turn order; choose Default, a saved variation, or a blank roster; enter or skip the starting hand.
2. **The game board:** Rows, columns, scrolling, card-name solution symbols, cell statuses, unknowns, and opening cell details.
3. **Logging a turn:** Move and guess actions, choosing the current player, selecting guessed cards, recording No/Showed in order, selecting a known shown card, unknown shows, and accusations.
4. **Understanding inference:** Known, Excluded, Possible, blank, constraints from unknown shows, envelope candidates, and examples of what the app cannot conclude.
5. **Players and turn history:** Known and suspected cards, who showed a card to whom, turn history, evidence links, and reviewing a turn.
6. **Solution Candidates:** Candidate meanings, confirmed envelope cards, cards held by players with unknown holders, and why a remaining player is not automatically confirmed as the holder.
7. **Cell evidence, notes, and personal markers:** Inference explanations, turn links, notes, custom icons/colors, note indicators, reset-to-inferred appearance, and the fact these markers do not affect inference.
8. **Fixing a record:** Edit or delete a turn; understand that inference is rebuilt; resolve a conflicting-card prompt by keeping the correct record and editing or discarding conflicting turns.
9. **Custom card versions:** Create, edit, and delete reusable card variations; understand that editing a version does not change the card roster already copied into a game.
10. **Privacy and game completion:** Hide the board with the eye control; understand that a correct accusation ends turn logging and an incorrect accusation eliminates that player from future turns.

Use names from the current selected roster in the UI. Example names in Help are examples only; do not assume every game uses the standard Clue roster.

## Accessibility and Content Requirements

- Never communicate an inference distinction using color alone; include the status name and its meaning in text.
- Use readable body text, short paragraphs, clear headings, and large, labeled controls. Support screen readers for navigation, progress, and actions.
- Keep each walkthrough page focused on one task and allow users to leave without losing access to the rest of the app.
- Use the app's exact visible labels, including **Clued In**, **Game Board**, **Players**, **History**, **Tutorial** (in the side menu only), **Start walkthrough**, **Browse topics**, **Solution Candidates**, **Guessed cards**, **No**, and **Showed**.
- Avoid implying probability or certainty the inference engine does not calculate.

## Acceptance Criteria for the Later App Implementation

- The first playable board offers the tour once per installation; **Not now** and **Skip tour** both dismiss it without blocking play.
- The **Tutorial** entry is reachable from the Home and in-game side menus only; it does not appear in the bottom navigation. It opens the tutorial landing page, from which users can replay the walkthrough or browse Help topics.
- **Clued In** is visible as the app brand at the top of main app screens, with the current screen or game name beneath it.
- Opening or closing Help returns the user to the screen from which Help was opened.
- The walkthrough's sample is illustrative only: completing, skipping, or restarting it creates no players, turns, asks, notes, or inference changes.
- Content review confirms every example follows the inference guardrails above, including the envelope possibility, multi-card hands, and first-show stop rule.
- Manual UI checks cover first offer, dismiss/skip, app restart after dismissal, replay, navigation return, and accessibility labels/progress.

## Implementation Constraints

- This document is the behavior reference for the tutorial and guide implementation.
- No public inference API, game schema, or gameplay behavior change is required. The one-time tutorial offer is device-level presentation state, not game data.
- Keep Help available after a game is completed so users can review history and notes.

## Edit History

- 2026-12-10 — Initial tutorial and Help guide specification, including walkthrough copy, inference guardrails, navigation, and acceptance criteria.
- 2026-12-10 — Clarified that Tutorial belongs only in side menus, branded the Welcome page and app header as Clued In, and retained screen/game context in the header.
- 2026-12-10 — Added labeled, non-interactive screen illustrations to the walkthrough pages.
