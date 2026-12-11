package com.example.clue.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class TutorialPage(
    val title: String,
    val body: String,
    val note: String? = null,
    val relatedTopicId: String? = null
)

internal val tutorialPages = listOf(
    TutorialPage(
        title = "Your Clue game, easier to track",
        body = "Use Clued In alongside your physical game. Record the cards you know and what happens on each turn. The board keeps track of what the recorded information confirms—and what is still possible.",
        relatedTopicId = "getting_started"
    ),
    TutorialPage(
        title = "Set the players and cards",
        body = "Enter players in turn order; this order is used when you log responses. Choose the card roster for this game. When you enter your starting hand, select every card you were dealt. Saving tells the app that selection is your complete hand. If you skip, your hand remains unknown to the app.",
        note = "A saved hand marks selected cards as yours and unselected cards as not yours. Skipping does not mark unselected cards as not yours.",
        relatedTopicId = "getting_started"
    ),
    TutorialPage(
        title = "Read the board",
        body = "Each cell is one player and one card. A check means the recorded information confirms they have it. An X means it confirms they do not. A percent sign means the card is still possible under a recorded clue. A blank cell has no confirmed status to show. Tap any cell to see its evidence and related turns.",
        note = "The check or star beside a card name describes whether it is accounted for or confirmed in the envelope. A blank card-name marker means it may still be either.",
        relatedTopicId = "game_board"
    ),
    TutorialPage(
        title = "Record what happened at the table",
        body = "Tap + Log Turn, choose whose turn it was, and record the action. For a guess, enter the suspect, weapon, and location, then record each asked player's response in turn order. Choose No when they could not show and Showed when they did. Stop after the first player who showed a card.",
        note = "If you were the guesser or the person who showed, choose the card you know was shown. Otherwise, record that a card was shown without guessing its identity. A player may hold more than one of the three guessed cards but shows only one.",
        relatedTopicId = "logging_turns"
    ),
    TutorialPage(
        title = "One response can narrow things down",
        body = "Example only: Alex guesses Miss Scarlett, Wrench, and Hall. Bob says No, then Carol says Showed. Bob is ruled out of all three guessed cards. Carol has at least one of the three, but unless you know which card Carol showed, the app keeps those remaining options together. Carol may hold more than one of them.",
        note = "If every other player says No, the guesser could hold one or more of the guessed cards. The app does not claim which one from that response alone; a card may also remain a candidate for the envelope.",
        relatedTopicId = "understanding_inference"
    ),
    TutorialPage(
        title = "Follow the evidence",
        body = "Open Players to review what is known or suspected about each player. Open History to review a turn. Solution Candidates shows cards that may still be in the envelope and explains confirmed results. Tap a grid cell to see why its status was inferred.",
        note = "If you logged something incorrectly, edit or remove the turn so the app can recalculate from the corrected game record. Notes and custom icons or colors are personal markers and do not affect inference.",
        relatedTopicId = "fixing_records"
    )
)

internal data class TutorialTopic(
    val id: String,
    val title: String,
    val summary: String,
    val details: List<String>
)

internal val tutorialTopics = listOf(
    TutorialTopic(
        "getting_started", "Getting started", "Set up players, cards, and your hand.", listOf(
            "Start a game, enter the game name, and add players in the order they take turns. This order determines the response order when logging a suggestion.",
            "Choose the Default roster, a saved card variation, or a blank roster for this game. A saved variation is copied into the game; later changes to that variation do not change this game's cards.",
            "Select every card in your starting hand and save it to tell Clued In that the selection is complete. The app marks selected cards as yours and unselected cards as not yours. If you skip, your hand stays unknown until you enter it later."
        )
    ),
    TutorialTopic(
        "game_board", "The game board", "Read the player-by-card grid and inspect evidence.", listOf(
            "Each row is a card and each player column shows that player's inferred status for the card. Scroll to see more cards or players. Tap a cell to read the reason and open related turns.",
            "A check means known to be held by that player; X means excluded; % means possible under an active unknown-show constraint; blank means no confirmed status or active possibility marker is shown.",
            "A check beside a card name means it is accounted for in a player's hand. A star means it is confirmed in the envelope. No marker means it could still be in a hand or the envelope."
        )
    ),
    TutorialTopic(
        "logging_turns", "Logging a turn", "Record actions and card responses in order.", listOf(
            "Tap + Log Turn, choose the player whose turn it is, then choose Move, Move & Guess, Guess, or Accusation. For a guess, choose a suspect, weapon, and location.",
            "Record asked players in seat order. No excludes that player from all three guessed cards. Showed means they have at least one of the three; stop logging responses after the first player who showed.",
            "A player can hold two or all three guessed cards but shows only one. If you were the guesser or the player who showed, select the known card. For other players' turns, record an unknown show instead of guessing the card.",
            "An incorrect accusation applies to the complete three-card combination. It does not identify which individual cards were wrong. An incorrect accuser is ineligible for future turns; a correct accusation completes the game."
        )
    ),
    TutorialTopic(
        "understanding_inference", "Understanding inference", "Learn what the board can and cannot conclude.", listOf(
            "Known means recorded evidence confirms ownership. Excluded means recorded evidence confirms the player does not have that card. Possible means the card remains possible; it does not mean likely or confirmed. A blank cell is not the same as No.",
            "An unknown show creates a group of possibilities among the guessed cards. If a player says No, all three guessed cards are ruled out for that player. If nobody can show, the guesser may hold one or more of the guessed cards, and cards may also be in the envelope.",
            "If all but one player are ruled out for a card, that last player remains Possible while the card could still be in the envelope. Do not treat them as confirmed until another card in that category is known to be in the envelope.",
            "A saved starting hand is complete: selected cards belong to you and unselected cards do not. Skipping the hand does not establish either fact. Notes, icons, and colors never change inference."
        )
    ),
    TutorialTopic(
        "players_history", "Players and turn history", "Review what each player did and why cards are known or suspected.", listOf(
            "Players lists everyone in turn order. Open a player's profile to review known cards, suspected cards and their reasoning, cards you showed them, their guesses, and their turn history.",
            "History lists recorded actions and responses by turn. Open a turn to see its details. Evidence links from a cell or profile open the turn that supports the explanation."
        )
    ),
    TutorialTopic(
        "solution_candidates", "Solution Candidates", "Distinguish envelope cards from cards with an unknown holder.", listOf(
            "The candidate list explains whether each card may be in the envelope, is confirmed there, or is known to be in a player's hand. A card can be confirmed in a player's hand while the holder remains unknown.",
            "A card that is the only remaining possible player card is not automatically owned by that player; it may still be in the envelope. Open the evidence view to see the supporting turns and deductions."
        )
    ),
    TutorialTopic(
        "cell_evidence", "Cell evidence, notes, and personal markers", "Inspect reasoning and add private visual reminders.", listOf(
            "Tap a grid cell to see its inferred status, why the status was reached, and any relevant turns. Use the turn links to review the recorded evidence.",
            "Add notes or change a cell's icon and color to help organize your thinking. A dot indicates a cell has a note or custom appearance. These are personal markers and never affect the app's deductions.",
            "Reset a custom icon to return to the inferred check, X, percent, or blank. Computer-set icons use a white background; personal colors remain separate from the inference status."
        )
    ),
    TutorialTopic(
        "fixing_records", "Fixing a record", "Edit mistaken turns so the board can recalculate.", listOf(
            "Open a turn from History or an evidence link and choose Edit this turn. Correct the player, action, cards, responses, or accusation result, then save. Delete a turn if it should not be recorded.",
            "The app rebuilds inference from the corrected turn history. If two turns say different players showed the same card, review the conflict prompt and choose which claim to keep; edit or discard the conflicting turn."
        )
    ),
    TutorialTopic(
        "custom_versions", "Custom card versions", "Create reusable card lists for different editions.", listOf(
            "Use the side menu to add, manage, edit, or remove saved versions. Each version needs a name and at least one suspect, weapon, and location.",
            "Selecting a version copies its cards into the game. Editing or deleting the saved version later does not change a game already using its copied roster. A blank roster belongs only to the current game."
        )
    ),
    TutorialTopic(
        "privacy_completion", "Privacy and game completion", "Hide the board and understand what happens after an accusation.", listOf(
            "Tap the eye control to cover the board when you want to keep it private. Tap the screen or reveal control to show it again.",
            "A correct accusation ends turn logging and records the winner. You can still review the board, players, history, notes, and evidence. An incorrect accusation removes that player from future turns."
        )
    )
)

@Composable
internal fun TutorialLandingScreen(onStart: () -> Unit, onBrowseTopics: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Welcome to Clued In", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Use Clued In alongside your physical game to record what happens and understand what the recorded clues tell you.")
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Start walkthrough") }
        OutlinedButton(onClick = onBrowseTopics, modifier = Modifier.fillMaxWidth()) { Text("Browse topics") }
        Text("The walkthrough is optional. You can leave at any time and return here from the side menu.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun TutorialWalkthroughScreen(
    pageIndex: Int,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
    onReadTopic: (String) -> Unit
) {
    val page = tutorialPages[pageIndex.coerceIn(tutorialPages.indices)]
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Step ${pageIndex + 1} of ${tutorialPages.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(page.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(page.body, style = MaterialTheme.typography.bodyLarge)
        TutorialScreenPreview(pageIndex)
        page.note?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(it, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        page.relatedTopicId?.let { topicId ->
            val topic = tutorialTopics.firstOrNull { it.id == topicId }
            if (topic != null) TextButton(onClick = { onReadTopic(topicId) }) { Text("Read: ${topic.title}") }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text(if (pageIndex == 0) "Exit tour" else "Back") }
            if (pageIndex == tutorialPages.lastIndex) {
                Button(onClick = onDone) { Text("Done") }
            } else {
                Button(onClick = onNext) { Text("Next") }
            }
        }
        TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip tour") }
    }
}

/** Compact, non-interactive screen illustrations that show where each tutorial idea lives. */
@Composable
private fun TutorialScreenPreview(pageIndex: Int) {
    Card(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Illustration of the ${tutorialPages[pageIndex].title} screen" },
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF3F7F4)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD5E4D8))
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SCREEN PREVIEW", style = MaterialTheme.typography.labelSmall, color = Color(0xFF52745A), fontWeight = FontWeight.Bold)
            when (pageIndex) {
                0 -> BoardPreview()
                1 -> SetupPreview()
                2 -> BoardPreview()
                3 -> TurnPreview()
                4 -> InferencePreview()
                else -> FollowEvidencePreview()
            }
        }
    }
}

@Composable
private fun PreviewTopBar(title: String, board: Boolean = false, back: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(Color(0xFFFFFBF7)).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (back) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.Menu,
            contentDescription = if (back) "Back" else "Open menu",
            modifier = Modifier.padding(end = 16.dp).size(20.dp),
            tint = Color(0xFF1B4332)
        )
        Column(Modifier.weight(1f)) {
            Text("Clued In", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(title, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        if (board) Icon(Icons.Default.Visibility, contentDescription = "Hide game board", modifier = Modifier.padding(horizontal = 8.dp).size(20.dp), tint = Color(0xFF1B4332))
    }
}

@Composable
private fun BoardPreview() {
    PreviewTopBar("Game Board", board = true)
    val names = listOf("You", "Sally", "John")
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.Bottom) {
            Box(Modifier.width(120.dp).height(86.dp).padding(8.dp), contentAlignment = Alignment.BottomStart) { Text("Card", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
            names.forEach { name ->
                Box(Modifier.width(38.dp).height(86.dp), contentAlignment = Alignment.Center) {
                    Text(name, Modifier.requiredSize(width = 86.dp, height = 38.dp).graphicsLayer { rotationZ = 270f }, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
        listOf("SUSPECTS" to listOf("Miss Scarlett", "Professor Plum"), "WEAPONS" to listOf("Wrench"), "ROOMS" to listOf("Hall")).forEach { (group, cards) ->
            Surface(color = Color(0xFFF0F3EF), modifier = Modifier.width(234.dp)) {
                Text(group, Modifier.padding(horizontal = 8.dp, vertical = 5.dp), fontWeight = FontWeight.Bold, fontSize = 9.sp)
            }
            cards.forEachIndexed { rowIndex, card ->
                Row(Modifier.width(234.dp).height(38.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.width(120.dp).height(38.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (rowIndex == 0 && group == "WEAPONS") "✓" else "", Modifier.width(14.dp), fontSize = 10.sp, color = Color(0xFF1B4332), fontWeight = FontWeight.Bold)
                        Text(card, Modifier.width(96.dp), fontSize = 9.sp, maxLines = 2)
                    }
                    listOf("✓", "×", "%").forEach { mark ->
                        Box(Modifier.size(38.dp).padding(2.dp).border(1.dp, Color(0xFFE4E1DE), RoundedCornerShape(4.dp)).background(Color.White, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                            Text(mark, fontSize = 12.sp, color = Color(0xFF1B4332), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    Button(onClick = {}, modifier = Modifier.fillMaxWidth().height(38.dp)) { Text("+ Log Turn", fontSize = 11.sp) }
}

@Composable
private fun SetupPreview() {
    PreviewTopBar("New Game", back = true)
    Text("Game details", style = MaterialTheme.typography.titleSmall)
    Text("Game name", Modifier.fillMaxWidth().border(1.dp, Color(0xFF70796F), RoundedCornerShape(4.dp)).padding(7.dp), fontSize = 9.sp)
    Text("Players", style = MaterialTheme.typography.titleSmall)
    Text("Player order matters for turn logging. Arrange players in the order they take turns.", style = MaterialTheme.typography.labelSmall)
    listOf("You (first seat)", "Player 2").forEach { player ->
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(8.dp)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(player, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text("Player name", Modifier.fillMaxWidth().border(1.dp, Color(0xFF70796F), RoundedCornerShape(4.dp)).padding(6.dp), fontSize = 9.sp)
            Text("Character token (optional)", Modifier.fillMaxWidth().border(1.dp, Color(0xFF70796F), RoundedCornerShape(4.dp)).padding(6.dp), fontSize = 9.sp)
            if (player != "You (first seat)") Text("Move up     Move down     Remove", fontSize = 8.sp, color = Color(0xFF1B4332))
        }
    }
    Button(onClick = {}, modifier = Modifier.fillMaxWidth().height(38.dp)) { Text("Start Game", fontSize = 11.sp) }
    Text("Then choose a roster and enter your hand:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    Text("Your Starting Hand", style = MaterialTheme.typography.titleSmall)
    Text("Select the cards you were dealt.", style = MaterialTheme.typography.bodySmall)
    listOf("SUSPECTS" to listOf("Miss Scarlett", "Colonel Mustard"), "WEAPONS" to listOf("Rope", "Wrench"), "ROOMS" to listOf("Study")).forEach { (group, cards) ->
        Text(group.replaceFirstChar { it.titlecase() }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        cards.forEachIndexed { index, card ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(checked = index == 0, onCheckedChange = {}, modifier = Modifier.size(34.dp))
                Text(card, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Button(onClick = {}, modifier = Modifier.fillMaxWidth().height(38.dp)) { Text("Save Hand", fontSize = 11.sp) }
    Text("Skip for now", Modifier.fillMaxWidth(), fontSize = 10.sp, textAlign = TextAlign.Center, color = Color(0xFF1B4332))
}

@Composable
private fun TurnPreview() {
    Column(Modifier.fillMaxWidth().background(Color(0xFFF1F6F2), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Log a turn", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Player taking this turn", style = MaterialTheme.typography.labelSmall)
        Text("Sally                                      ▾", Modifier.fillMaxWidth().border(1.dp, Color(0xFF70796F), RoundedCornerShape(4.dp)).padding(8.dp), fontSize = 10.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("Move", "Move & Guess", "Guess", "Accusation").forEach { label ->
                Text(label, Modifier.weight(1f).defaultMinSize(minHeight = 30.dp).border(1.dp, if (label == "Move & Guess") Color(0xFF1B4332) else Color(0xFFC8D0C9), RoundedCornerShape(18.dp)).background(if (label == "Move & Guess") Color(0xFFD8E8DC) else Color.Transparent, RoundedCornerShape(18.dp)).padding(horizontal = 3.dp, vertical = 7.dp), fontSize = 8.sp, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        Text("Guessed cards", style = MaterialTheme.typography.titleSmall)
        listOf("Suspect: Miss Scarlett", "Weapon: Wrench", "Room: Hall").forEach { label ->
            Text(label, Modifier.fillMaxWidth().border(1.dp, Color(0xFF70796F), RoundedCornerShape(4.dp)).padding(7.dp), fontSize = 9.sp)
        }
        Text("Record the response sequence in seat order.", style = MaterialTheme.typography.bodySmall)
        Text("John", fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("No", "Showed").forEach { label ->
                Text(label, Modifier.border(1.dp, Color(0xFF70796F), RoundedCornerShape(16.dp)).background(if (label == "Showed") Color(0xFFD8E8DC) else Color.Transparent, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 5.dp), fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun InferencePreview() {
    PreviewTopBar("Game Board")
    Column(Modifier.fillMaxWidth().background(Color(0xFFEAF2EC), RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Wrench · Alex", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Inferred status: Possible", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text("This card is possible under an active constraint.", style = MaterialTheme.typography.bodySmall)
        Text("Alex showed one of Miss Scarlett, Wrench, or Hall to Sally. The exact card is not known.", style = MaterialTheme.typography.bodySmall)
        Text("Evidence and notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("After turn 4 - View turn", style = MaterialTheme.typography.labelMedium, color = Color(0xFF1B4332))
        Text("Showed: one of the three guessed cards", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Add Note", "Change Icon / Color").forEach { label ->
                Text(label, Modifier.weight(1f).border(1.dp, Color(0xFF70796F), RoundedCornerShape(4.dp)).padding(7.dp), fontSize = 8.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun FollowEvidencePreview() {
    PreviewTopBar("Sally", back = true)
    Text("Sally", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Column(Modifier.fillMaxWidth().background(Color(0xFFF1F6F2), RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Known cards", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("No confirmed cards yet.", style = MaterialTheme.typography.bodySmall)
    }
    Column(Modifier.fillMaxWidth().background(Color(0xFFF1F6F2), RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Suspected cards", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("Miss Scarlett, Wrench, or Hall", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text("Turn 4 · Sally showed one of these cards to Alex.", style = MaterialTheme.typography.bodySmall)
        Text("View turn 4", style = MaterialTheme.typography.labelMedium, color = Color(0xFF1B4332))
    }
    Text("Their guesses and accusations", Modifier.fillMaxWidth().background(Color(0xFFF1F6F2), RoundedCornerShape(12.dp)).padding(12.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Column(Modifier.fillMaxWidth().background(Color(0xFFF1F6F2), RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Turn History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("Turn 4 · Sally's turn", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
        Text("Sally suggested Miss Scarlett / Wrench / Hall.", style = MaterialTheme.typography.bodySmall)
        Text("View turn 4", style = MaterialTheme.typography.labelMedium, color = Color(0xFF1B4332))
    }
    Column(Modifier.fillMaxWidth().background(Color(0xFFF1F6F2), RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Solution Candidates", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("Suspects", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("Miss Scarlett — Still possible", style = MaterialTheme.typography.bodySmall)
        Text("Colonel Mustard — Held by Sally", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun TutorialTopicsScreen(
    expandedTopicId: String?,
    onToggleTopic: (String) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Browse topics", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Choose a topic to read more.")
        tutorialTopics.forEach { topic ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onToggleTopic(topic.id) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F6F2))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(topic.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(topic.summary, style = MaterialTheme.typography.bodySmall)
                    if (expandedTopicId == topic.id) {
                        topic.details.forEach { detail -> Text(detail, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }
}
