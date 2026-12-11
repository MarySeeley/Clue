package com.example.clue.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.clue.data.*
import com.example.clue.domain.*
import kotlinx.coroutines.launch

val CellPalette = linkedMapOf(
    "LIGHT_GRAY" to Color(0xFFF2F3F5), "PALE_BLUE" to Color(0xFFEAF2FF),
    "PALE_GREEN" to Color(0xFFEAF6EC), "PALE_YELLOW" to Color(0xFFFFF6D9),
    "PALE_PINK" to Color(0xFFFCE9EE), "PALE_SAGE" to Color(0xFFEAF2EC)
)
val CellLabels = mapOf("LIGHT_GRAY" to "Light gray", "PALE_BLUE" to "Pale blue", "PALE_GREEN" to "Pale green", "PALE_YELLOW" to "Pale yellow", "PALE_PINK" to "Pale pink", "PALE_SAGE" to "Pale sage")

@Composable
fun InitialHandScreen(snapshot: GameSnapshot, vm: ClueViewModel, editMode: Boolean, onDone: () -> Unit) {
    val game = snapshot.game ?: return
    val local = snapshot.players.firstOrNull { it.isLocal } ?: return
    var checked by remember(game.id) {
        val savedDraft = snapshot.setupDrafts.filter { it.key.startsWith("hand:") && it.value == "true" }.map { it.key.removePrefix("hand:") }.toSet()
        mutableStateOf(savedDraft.ifEmpty { snapshot.hands.filter { it.playerId == local.id }.map { it.cardId }.toSet() })
    }
    var mismatch by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val expected = ((snapshot.cards.size - CardType.entries.size).coerceAtLeast(0) / snapshot.players.size.coerceAtLeast(1))

    fun updateSelection(ids: Set<String>) {
        checked = ids
        scope.launch { vm.saveDrafts(game.id, "hand:", ids.associateWith { "true" }) }
    }

    fun save(allowMismatch: Boolean) {
        if (checked.isEmpty()) { error = "Select at least one card, or skip for now."; return }
        if (!allowMismatch && checked.size != expected) { mismatch = true; return }
        scope.launch {
            if (vm.saveHand(game.id, local.id, checked, ready = true)) onDone()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (editMode) "Update the cards in your starting hand." else "Select the cards you were dealt.")
        Text("After you save, selected cards are marked as yours and all other cards are marked as not in your hand.", style = MaterialTheme.typography.bodySmall)
        game.variationName?.let { Text("Version: $it", style = MaterialTheme.typography.titleSmall) }
        CardType.entries.forEach { type ->
            val cards = snapshot.cards.filter { it.type == type.key }.sortedBy { it.cardIndex }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(type.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                cards.forEach { card ->
                    Row(Modifier.fillMaxWidth().clickable { updateSelection(checked.toMutableSet().also { if (card.cardId in it) it.remove(card.cardId) else it.add(card.cardId) }.toSet()) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = card.cardId in checked, onCheckedChange = { isChecked -> updateSelection(checked.toMutableSet().also { if (isChecked) it.add(card.cardId) else it.remove(card.cardId) }.toSet()) })
                        Text(card.displayName)
                    }
                }
            }
        }
        Text("Expected hand: about $expected cards. Uneven deals are okay.", style = MaterialTheme.typography.bodySmall)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = { save(false) }, modifier = Modifier.fillMaxWidth()) { Text("Save Hand") }
        if (!editMode) TextButton(onClick = {
            scope.launch { if (vm.saveHand(game.id, local.id, emptySet(), ready = true)) onDone() }
        }, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
    }
    if (mismatch) AlertDialog(onDismissRequest = { mismatch = false }, title = { Text("Check hand size") }, text = { Text("You selected ${checked.size} cards; about $expected are expected. Save this hand anyway?") }, confirmButton = { TextButton(onClick = { mismatch = false; save(true) }) { Text("Save Anyway") } }, dismissButton = { TextButton(onClick = { mismatch = false }) { Text("Go Back") } })
}

@Composable
fun GameBoardScreen(snapshot: GameSnapshot, inference: InferenceResult, onCell: (String, String) -> Unit, onLogTurn: () -> Unit, onSolution: () -> Unit) {
    val game = snapshot.game ?: return
    val horizontal = rememberScrollState()
    val players = snapshot.players.sortedBy { it.seatOrder }
    val cardsByType = snapshot.cards.groupBy { it.type }
    val noteCells = remember(snapshot.notes) { snapshot.notes.mapTo(hashSetOf()) { CellKey(it.playerId, it.cardId) } }
    val local = players.firstOrNull { it.isLocal }
    val complete = snapshot.isCompleted
    val cellSize = 52.dp
    val playerHeaderHeight = 112.dp
    Column(Modifier.fillMaxSize()) {
        if (complete) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Text("Game complete${snapshot.actions.firstOrNull { it.accusationResult == "correct" }?.let { " — ${players.firstOrNull { p -> p.id == it.guesserId }?.name} won" }.orEmpty()}", Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold)
            }
        } else if (inference.solutionTriple != null) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Solution found — ${inference.solutionTriple.mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }.joinToString(" / ")}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = onSolution) { Text("See Why") }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(150.dp).height(playerHeaderHeight).padding(8.dp), contentAlignment = Alignment.BottomStart) { Text("Card", fontWeight = FontWeight.Bold) }
            Row(Modifier.weight(1f).horizontalScroll(horizontal)) {
                players.forEach { player ->
                    Box(Modifier.width(cellSize).height(playerHeaderHeight), contentAlignment = Alignment.Center) {
                        Row(
                            Modifier.requiredSize(width = playerHeaderHeight, height = cellSize)
                                .graphicsLayer { rotationZ = 270f }
                                .horizontalScroll(rememberScrollState())
                                .widthIn(min = playerHeaderHeight),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                if (player.isLocal) "${player.name} (You)" else player.name,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            CardType.entries.forEach { type ->
                val cards = cardsByType[type.key].orEmpty().sortedBy { it.cardIndex }
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Text(type.label.uppercase(), Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
                cards.forEach { card ->
                    Row(Modifier.fillMaxWidth().height(cellSize), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.width(150.dp).height(cellSize).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val solutionIcon = when {
                                card.cardId in inference.solutionCards -> "★"
                                players.any { inference.cells[CellKey(it.id, card.cardId)]?.status == CandidateStatus.KNOWN } -> "✓"
                                else -> ""
                            }
                            Text(solutionIcon, color = if (solutionIcon == "★") MahoganyRed else ForestGreen, fontWeight = FontWeight.Bold)
                            Text(card.displayName, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.weight(1f).horizontalScroll(horizontal)) {
                            players.forEach { player ->
                                val key = CellKey(player.id, card.cardId)
                                val inferred = inference.cells[key] ?: Candidate(CandidateStatus.POSSIBLE)
                                val custom = snapshot.customizations.firstOrNull { it.playerId == player.id && it.cardId == card.cardId }
                                val hasNote = key in noteCells
                                val icon = custom?.icon?.let(::iconGlyph) ?: inferredGlyph(inferred)
                                val colorKey = custom?.backgroundColor ?: if (custom?.icon != null) "LIGHT_GRAY" else null
                                val bg = CellPalette[colorKey] ?: if (colorKey == "PALE_PURPLE") Color(0xFFEAF2EC) else Color.White
                                Box(Modifier.size(cellSize).padding(2.dp).border(1.dp, Color(0xFFE4E1DE), RoundedCornerShape(4.dp)).background(bg, RoundedCornerShape(4.dp)).clickable { onCell(player.id, card.cardId) }, contentAlignment = Alignment.Center) {
                                    if (custom?.icon in setOf("eye", "hand", "envelope", "speech_bubble", "ear")) {
                                        CustomMarkerIcon(custom!!.icon!!, tint = ForestGreen)
                                    } else {
                                        Text(icon, color = ForestGreen, fontWeight = FontWeight.Bold)
                                    }
                                    if (custom?.icon != null || custom?.backgroundColor != null || hasNote) Text("•", Modifier.align(Alignment.TopEnd).padding(end = 4.dp), color = MahoganyRed, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
        if (!complete) Button(onClick = onLogTurn, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { Text("+ Log Turn") }
    }
}

private fun inferredGlyph(candidate: Candidate): String = when (candidate.status) {
    CandidateStatus.KNOWN -> "✓"
    CandidateStatus.EXCLUDED -> "×"
    CandidateStatus.POSSIBLE -> if (candidate.hasConstraint) "%" else ""
}

private fun iconGlyph(key: String): String = when {
    key.startsWith("number_") -> key.removePrefix("number_")
    key == "question" -> "?"
    key == "check" -> "✓"
    key == "x" -> "×"
    key == "possible" -> "%"
    key == "none" -> ""
    key == "exclamation" -> "!"
    key == "eye" -> "◉"
    key == "hand" -> "✋"
    key == "envelope" -> "✉"
    key == "speech_bubble" -> "☏"
    key == "ear" -> "♪"
    else -> "?"
}

@Composable
fun PlayerListScreen(snapshot: GameSnapshot, inference: InferenceResult, onPlayer: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        snapshot.players.sortedBy { it.seatOrder }.forEach { player ->
            val known = snapshot.cards.count { inference.cells[CellKey(player.id, it.cardId)]?.status == CandidateStatus.KNOWN }
            val eliminated = snapshot.actions.any { it.guesserId == player.id && it.accusationResult == "incorrect" }
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onPlayer(player.id) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F6F2))
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${player.name}${if (player.isLocal) " (You)" else ""}", fontWeight = FontWeight.SemiBold)
                        player.characterName?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    Text("$known cards known${if (eliminated) " · Eliminated" else ""}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun PlayerDetailScreen(snapshot: GameSnapshot, inference: InferenceResult, playerId: String, onTurn: (Int) -> Unit) {
    val player = snapshot.players.firstOrNull { it.id == playerId } ?: return
    val knownCards = snapshot.cards.filter { inference.cells[CellKey(playerId, it.cardId)]?.status == CandidateStatus.KNOWN }
    val constraints = inference.constraints.filter { it.playerId == playerId && it.remainingCards.size > 1 }
    val localPlayerId = snapshot.players.firstOrNull { it.isLocal }?.id
    val shownByLocalPlayer = snapshot.asks.mapNotNull { ask ->
        if (ask.response != "shown" || ask.askedPlayerId != localPlayerId) return@mapNotNull null
        val action = snapshot.actions.firstOrNull { it.id == ask.guessId } ?: return@mapNotNull null
        if (action.guesserId == localPlayerId || (!player.isLocal && action.guesserId != playerId)) return@mapNotNull null
        val card = snapshot.cards.firstOrNull { it.cardId == ask.shownCardId } ?: return@mapNotNull null
        Triple(card, action, ask)
    }.sortedBy { it.second.turnNumber }
    val scope = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(scope).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${player.name}${player.characterName?.let { " ($it)" }.orEmpty()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        SectionCard("Known cards") { if (knownCards.isEmpty()) Text("No confirmed cards yet.") else knownCards.forEach { Text("• ${it.displayName}") } }
        if (!player.isLocal) SectionCard("Why these cards are known") {
            if (knownCards.isEmpty()) Text("Confirmed card explanations will appear here.")
            knownCards.forEach { card ->
                val candidate = inference.cells[CellKey(playerId, card.cardId)]
                val evidence = candidate?.evidence.orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(card.displayName, fontWeight = FontWeight.SemiBold)
                    if (evidence.any { it.kind == "INITIAL" }) Text("Recorded in ${player.name}'s starting hand.", style = MaterialTheme.typography.bodySmall)
                    val directTurns = evidence.filter { it.kind == "TURN" }.mapNotNull { ref ->
                        snapshot.actions.firstOrNull { it.id == ref.actionId }?.let { action ->
                            val ask = snapshot.asks.firstOrNull { it.guessId == action.id && it.askedPlayerId == playerId && it.response == "shown" && it.shownCardId == card.cardId }
                            ask?.let { action }
                        }
                    }.distinctBy { it.id }
                    directTurns.forEach { action ->
                        val guesserName = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "the guesser"
                        Text("${player.name} showed ${card.displayName} to $guesserName on turn ${action.turnNumber}.", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { onTurn(action.turnNumber) }) { Text("View turn ${action.turnNumber}") }
                    }
                    val proofs = evidence.filter { it.kind == "CONSTRAINT" }.mapNotNull { ref ->
                        inference.constraints.firstOrNull { it.actionId == ref.actionId && it.playerId == playerId && it.remainingCards == setOf(card.cardId) }
                    }.distinctBy { it.actionId }
                    proofs.forEach { proof ->
                        Text(constraintExplanation(snapshot, inference, playerId, proof), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { onTurn(proof.turnNumber) }) { Text("View turn ${proof.turnNumber}") }
                    }
                    if (evidence.any { it.kind == "ONLY_REMAINING_PLAYER" }) {
                        val envelopeCard = snapshot.cards.firstOrNull { it.cardId in inference.solutionCards && it.type == card.type }
                        Text(
                            if (envelopeCard != null) "Every other player is ruled out, and ${envelopeCard.displayName} is in the envelope as the ${envelopeCard.type.lowercase()} card. That leaves ${player.name} holding ${card.displayName}."
                            else "Every other player is ruled out from holding this card.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        evidence.filter { it.kind == "ONLY_REMAINING_PLAYER" }.mapNotNull { it.turnNumber }.distinct().forEach { turn ->
                            TextButton(onClick = { onTurn(turn) }) { Text("Review turn $turn") }
                        }
                    }
                    if (evidence.none { it.kind in setOf("INITIAL", "TURN", "CONSTRAINT", "ONLY_REMAINING_PLAYER") }) {
                        Text("Confirmed by the recorded game information.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (!player.isLocal) SectionCard("Suspected cards") {
            if (constraints.isEmpty()) Text("No active constraints — no suspected cards yet.")
            constraints.groupBy { it.remainingCards.sorted().joinToString("|") }.values.forEach { relatedConstraints ->
                val remainingIds = relatedConstraints.first().remainingCards
                val remainingNames = snapshot.cards.filter { it.cardId in remainingIds }.map { it.displayName }
                Text(formatCardNames(remainingNames), fontWeight = FontWeight.SemiBold)
                relatedConstraints.sortedBy { it.turnNumber }.forEach { constraint ->
                    Text("Turn ${constraint.turnNumber}", style = MaterialTheme.typography.labelLarge)
                    Text(constraintExplanation(snapshot, inference, playerId, constraint, suspected = true, includeTurn = false), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { onTurn(constraint.turnNumber) }) { Text("View turn ${constraint.turnNumber}") }
                }
            }
        }
        SectionCard(if (player.isLocal) "Cards you showed" else "Cards you showed them") {
            if (shownByLocalPlayer.isEmpty()) Text("No cards recorded as shown by you to ${if (player.isLocal) "other players" else player.name} yet.")
            shownByLocalPlayer.forEach { (card, action, _) ->
                val recipient = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "another player"
                Text("You showed ${card.displayName} to $recipient on turn ${action.turnNumber}.")
                TextButton(onClick = { onTurn(action.turnNumber) }) { Text("View turn ${action.turnNumber}") }
            }
        }
        SectionCard("Their guesses and accusations") {
            val own = snapshot.actions.filter { it.guesserId == playerId }.distinctBy { it.turnNumber }
            if (own.isEmpty()) Text("No turns recorded yet.")
            own.forEach { action ->
                val cards = listOfNotNull(action.suspectId, action.weaponId, action.roomId).mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
                Text("Turn ${action.turnNumber}: ${action.actionType.replace('_', ' ').replaceFirstChar { it.uppercase() }}${if (cards.isNotEmpty()) " — ${cards.joinToString(" / ")}" else ""}${action.accusationResult?.let { " ($it)" }.orEmpty()}")
                TextButton(onClick = { onTurn(action.turnNumber) }) { Text("View turn ${action.turnNumber}") }
            }
        }
        SectionCard("Turn history") {
            val relevantActions = snapshot.actions.filter { action ->
                action.guesserId == playerId || snapshot.asks.any { it.guessId == action.id && it.askedPlayerId == playerId }
            }
            relevantActions.groupBy { it.turnNumber }.toSortedMap().forEach { (turn, turnActions) ->
                val orderedActions = turnActions.sortedBy { it.actionIndex }
                val action = orderedActions.first()
                val guesserName = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "Another player"
                val suggestion = listOfNotNull(action.suspectId, action.weaponId, action.roomId)
                    .mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
                Text("Turn $turn · $guesserName's turn", fontWeight = FontWeight.SemiBold)
                if (action.guesserId == playerId) {
                    val detail = when (action.actionType) {
                        "move" -> "${player.name} moved."
                        "accusation" -> "${player.name} accused ${formatCardNames(suggestion)}${action.accusationResult?.let { " ($it)" }.orEmpty()}."
                        else -> "${player.name} suggested ${formatCardNames(suggestion)}."
                    }
                    Text(detail)
                    orderedActions.firstOrNull { it.actionType == "accusation" && it.actionIndex > action.actionIndex }?.let { followUp ->
                        val accusation = listOfNotNull(followUp.suspectId, followUp.weaponId, followUp.roomId)
                            .mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
                        Text("${player.name} accused ${formatCardNames(accusation)}${followUp.accusationResult?.let { " ($it)" }.orEmpty()}.")
                    }
                } else {
                    val ask = snapshot.asks.firstOrNull { it.guessId == action.id && it.askedPlayerId == playerId }
                    val detail = when (ask?.response) {
                        "none" -> "${player.name} could not show any of ${formatCardNames(suggestion)} to $guesserName."
                        "shown" -> {
                            val cardName = snapshot.cards.firstOrNull { it.cardId == ask.shownCardId }?.displayName ?: "a card"
                            "${player.name} showed $cardName to $guesserName."
                        }
                        "shown_unknown" -> "${player.name} showed one of ${formatCardNames(suggestion)} to $guesserName."
                        else -> "${player.name} was asked about ${formatCardNames(suggestion)} by $guesserName."
                    }
                    Text(detail)
                }
                TextButton(onClick = { onTurn(turn) }) { Text("View turn $turn") }
            }
        }
    }
}

private fun constraintExplanation(
    snapshot: GameSnapshot,
    inference: InferenceResult,
    playerId: String,
    constraint: ConstraintState,
    suspected: Boolean = false,
    includeTurn: Boolean = true
): String {
    val playerName = snapshot.players.firstOrNull { it.id == playerId }?.name ?: "This player"
    val action = snapshot.actions.firstOrNull { it.id == constraint.actionId }
    val guesserName = action?.let { row -> snapshot.players.firstOrNull { it.id == row.guesserId }?.name } ?: "the guesser"
    val orderedIds = action?.let { listOfNotNull(it.suspectId, it.weaponId, it.roomId) } ?: constraint.originalCards.toList()
    val originalNames = orderedIds.mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
    val opening = "${if (includeTurn) "Turn ${constraint.turnNumber}: " else ""}$playerName showed one of ${formatCardNames(originalNames)} to $guesserName."
    val reasons = orderedIds.filterNot { it in constraint.remainingCards }.mapNotNull { cardId ->
        val cardName = snapshot.cards.firstOrNull { it.cardId == cardId }?.displayName ?: return@mapNotNull null
        val owner = snapshot.players.firstOrNull { other ->
            other.id != playerId && inference.cells[CellKey(other.id, cardId)]?.status == CandidateStatus.KNOWN
        }
        owner?.let { "${it.name} is known to have $cardName" } ?: "$cardName is ruled out for $playerName"
    }
    val remainingNames = orderedIds.filter { it in constraint.remainingCards }.mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
    val conclusion = if (suspected) {
        if (reasons.isEmpty()) "$playerName may have ${formatCardNames(remainingNames)}."
        else "${reasons.joinToString("; ")}, so $playerName may have ${formatCardNames(remainingNames)}."
    } else {
        if (reasons.isEmpty()) "This is the only remaining possibility, so $playerName must have ${remainingNames.firstOrNull() ?: "this card"}."
        else "${reasons.joinToString("; ")}, so $playerName must have ${remainingNames.firstOrNull() ?: "this card"}."
    }
    return "$opening $conclusion"
}

private fun formatCardNames(names: List<String>): String = when (names.size) {
    0 -> "no remaining cards"
    1 -> names.single()
    2 -> names.joinToString(" or ")
    else -> "${names.dropLast(1).joinToString(", ")}, or ${names.last()}"
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F6F2))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
fun HistoryScreen(snapshot: GameSnapshot, onTurn: (Int) -> Unit) {
    val players = snapshot.players.associateBy { it.id }
    val cards = snapshot.cards.associateBy { it.cardId }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val before = snapshot.notes.filter { it.turnNumber == 0 }
        if (before.isNotEmpty()) SectionCard("Before turn 1") { before.sortedBy { it.enteredAt }.forEach { note -> Text("${players[note.playerId]?.name.orEmpty()} · ${cards[note.cardId]?.displayName}: ${note.text} · ${timestamp(note.enteredAt)}") } }
        snapshot.actions.groupBy { it.turnNumber }.toSortedMap().forEach { (turn, actions) ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onTurn(turn) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F6F2))
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    actions.sortedBy { it.actionIndex }.forEach { action ->
                        val triple = listOfNotNull(action.suspectId, action.weaponId, action.roomId).mapNotNull { cards[it]?.displayName }
                        Text("Turn $turn · ${players[action.guesserId]?.name.orEmpty()} — ${action.actionType.replace('_', ' ').replaceFirstChar { it.uppercase() }}${triple.takeIf { it.isNotEmpty() }?.joinToString(" / ", prefix = ": ").orEmpty()}${action.accusationResult?.let { " · $it" }.orEmpty()}${if (action.correctedAt != null) " · Edited" else ""}", fontWeight = FontWeight.SemiBold)
                        snapshot.asks.filter { it.guessId == action.id }.sortedBy { it.askedIndex }.forEach { ask ->
                            val response = when (ask.response) { "none" -> "could not show"; "shown" -> "showed ${ask.shownCardId?.let { cards[it]?.displayName } ?: "a card"}"; else -> "showed a card" }
                            Text("  ${players[ask.askedPlayerId]?.name.orEmpty()} $response", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    snapshot.notes.filter { it.turnNumber == turn }.sortedBy { it.enteredAt }.forEach { note ->
                        Text("Note · ${players[note.playerId]?.name.orEmpty()} · ${cards[note.cardId]?.displayName}: ${note.text} · ${timestamp(note.enteredAt)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (snapshot.actions.isEmpty() && snapshot.notes.isEmpty()) Text("No turns or notes yet. They will appear here as you play.", Modifier.padding(20.dp))
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TurnDetailDialog(snapshot: GameSnapshot, turn: Int, onDismiss: () -> Unit, onEdit: () -> Unit = {}) {
    val players = snapshot.players.associateBy { it.id }
    val cards = snapshot.cards.associateBy { it.cardId }
    val actions = snapshot.actions.filter { it.turnNumber == turn }.sortedBy { it.actionIndex }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFFF1F6F2)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Turn $turn · ${actions.firstOrNull()?.let { players[it.guesserId]?.name }.orEmpty()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEach { action ->
                Text(action.actionType.replace('_', ' ').replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold)
                val triple = listOfNotNull(action.suspectId, action.weaponId, action.roomId).mapNotNull { cards[it]?.displayName }
                if (triple.isNotEmpty()) Text(triple.joinToString(" / "))
                action.accusationResult?.let { Text("Result: $it") }
                snapshot.asks.filter { it.guessId == action.id }.sortedBy { it.askedIndex }.forEach { ask ->
                    Text("${players[ask.askedPlayerId]?.name}: ${when (ask.response) { "none" -> "Could not show"; "shown" -> "Showed ${cards[ask.shownCardId]?.displayName ?: "a card"}"; else -> "Showed a card (unknown)" }}")
                }
            }
            snapshot.notes.filter { it.turnNumber == turn }.forEach { Text("Note · ${players[it.playerId]?.name}: ${cards[it.cardId]?.displayName} — ${it.text} (${timestamp(it.enteredAt)})") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Done") }
            TextButton(onClick = onEdit) { Text("Edit this turn") }
            }
        }
    }
}

@Composable
fun SolutionScreen(snapshot: GameSnapshot, inference: InferenceResult, onTurn: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (inference.solutionTriple != null) {
            val names = inference.solutionTriple.mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
            Text("Solution found", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(names.joinToString(" / "), style = MaterialTheme.typography.titleLarge)
        } else Text("Solution candidates", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        CardType.entries.forEach { type ->
            SectionCard(type.label) {
                snapshot.cards.filter { it.type == type.key }.sortedBy { it.cardIndex }.forEach { card ->
                    val knownHolders = snapshot.players
                        .filter { player -> inference.cells[CellKey(player.id, card.cardId)]?.status == CandidateStatus.KNOWN }
                        .sortedBy { it.seatOrder }
                    val categoryHasSolution = snapshot.cards.any { it.type == card.type && it.cardId in inference.solutionCards }
                    val status = when {
                        card.cardId in inference.solutionCards -> "Confirmed in solution"
                        knownHolders.isNotEmpty() -> "Held by ${knownHolders.joinToString { it.name }}"
                        categoryHasSolution -> "In a player's hand; holder unknown"
                        else -> "Still possible"
                    }
                    Text("${card.displayName} — $status")
                    if (card.cardId in inference.solutionCards) {
                        val evidence = inference.cells.filterKeys { it.cardId == card.cardId }.values.flatMap { it.evidence }.distinctBy { it.actionId }
                        evidence.mapNotNull { it.turnNumber }.forEach { turn -> TextButton(onClick = { onTurn(turn) }) { Text("See evidence from turn $turn") } }
                    }
                }
            }
        }
    }
}

private fun timestamp(value: Long): String = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(value))
