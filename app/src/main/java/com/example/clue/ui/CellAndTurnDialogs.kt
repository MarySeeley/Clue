package com.example.clue.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.DialogProperties
import com.example.clue.data.*
import com.example.clue.domain.*
import kotlinx.coroutines.launch

private val userIcons = listOf(
    "question" to "?", "possible" to "%", "check" to "✓", "x" to "×", "exclamation" to "!",
    "eye" to "◉", "hand" to "✋", "envelope" to "✉", "speech_bubble" to "☏", "ear" to "♪",
    "number_1" to "1", "number_2" to "2", "number_3" to "3", "number_4" to "4", "number_5" to "5",
    "number_6" to "6", "number_7" to "7", "number_8" to "8", "number_9" to "9", "none" to "∅"
)

@Composable
internal fun CustomMarkerIcon(key: String, modifier: Modifier = Modifier, tint: Color) {
    val vector = when (key) {
        "eye" -> Icons.Filled.Visibility
        "hand" -> Icons.Filled.PanTool
        "envelope" -> Icons.Filled.Mail
        "speech_bubble" -> Icons.Filled.Phone
        "ear" -> Icons.Filled.Hearing
        else -> null
    }
    if (vector != null) {
        Icon(imageVector = vector, contentDescription = key.replace('_', ' '), modifier = modifier.size(24.dp), tint = tint)
    } else {
        Text(userIcons.firstOrNull { it.first == key }?.second.orEmpty(), modifier = modifier, color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
    }
}

@Composable
fun CellDetailDialog(snapshot: GameSnapshot, inference: InferenceResult, playerId: String, cardId: String, vm: ClueViewModel, onDismiss: () -> Unit, onTurn: (Int) -> Unit) {
    val game = snapshot.game ?: return
    val player = snapshot.players.firstOrNull { it.id == playerId } ?: return
    val card = snapshot.cards.firstOrNull { it.cardId == cardId } ?: return
    val candidate = inference.cells[CellKey(playerId, cardId)] ?: Candidate(CandidateStatus.POSSIBLE)
    val current = snapshot.customizations.firstOrNull { it.playerId == playerId && it.cardId == cardId }
    val notes = snapshot.notes.filter { it.playerId == playerId && it.cardId == cardId }.sortedWith(compareBy<CellNoteEntity> { it.turnNumber }.thenBy { it.enteredAt })
    val relevantActions = snapshot.actions.mapNotNull { action ->
        val tripleIds = listOfNotNull(action.suspectId, action.weaponId, action.roomId)
        val relatedAsks = snapshot.asks.filter { ask ->
            ask.guessId == action.id && (
                (ask.askedPlayerId == playerId && cardId in tripleIds) ||
                    (ask.response == "shown" && ask.shownCardId == cardId)
                )
        }
        val ownGuessAboutCard = action.guesserId == playerId && cardId in tripleIds
        if (!ownGuessAboutCard && relatedAsks.isEmpty()) null else Triple(action, relatedAsks, ownGuessAboutCard)
    }
    val historyTurns = (relevantActions.map { it.first.turnNumber } + notes.map { it.turnNumber }.filter { it > 0 })
        .distinct().sorted()
    val scope = rememberCoroutineScope()
    var editingNote by remember { mutableStateOf<CellNoteEntity?>(null) }
    var noteEditorOpen by remember { mutableStateOf(false) }
    var appearanceOpen by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFEAF2EC),
        title = { Text("${card.displayName} · ${player.name}${player.characterName?.let { " ($it)" }.orEmpty()}") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Inferred status: ${candidate.status.name.lowercase().replace('_', ' ')}", fontWeight = FontWeight.SemiBold)
                when (candidate.status) {
                    CandidateStatus.KNOWN -> Text("The game record confirms this player has this card.")
                    CandidateStatus.EXCLUDED -> Text("The game record confirms this player does not have this card.")
                    CandidateStatus.POSSIBLE -> Text(if (candidate.hasConstraint) "This card is possible under an active constraint." else "No confirmed evidence for or against this player holding this card.")
                }
                InferenceReasonSection(snapshot, inference, playerId, cardId, candidate, onTurn)
                if (player.isLocal) {
                    val shownTo = snapshot.asks.mapNotNull { ask ->
                        if (ask.response != "shown" || ask.askedPlayerId != playerId || ask.shownCardId != cardId) return@mapNotNull null
                        snapshot.actions.firstOrNull { it.id == ask.guessId }?.let { it to ask }
                    }.sortedBy { it.first.turnNumber }
                    Text("Shown to", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (shownTo.isEmpty()) Text("You have not recorded showing this card to anyone.", style = MaterialTheme.typography.bodySmall)
                    shownTo.forEach { (action, _) ->
                        val recipient = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "another player"
                        Text("You showed this card to $recipient on turn ${action.turnNumber}.", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { onTurn(action.turnNumber) }) { Text("View turn ${action.turnNumber}") }
                    }
                }
                Text("Evidence and notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (notes.any { it.turnNumber == 0 }) {
                    Text("Before turn 1", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    notes.filter { it.turnNumber == 0 }.forEach { note -> NoteRow(note, onEdit = { editingNote = note; noteEditorOpen = true }, onDelete = { scope.launch { vm.deleteNote(note.id) } }) }
                }
                historyTurns.forEach { turn ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onTurn(turn) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("After turn $turn - View turn", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                    }
                    relevantActions.filter { it.first.turnNumber == turn }.forEach { (action, relatedAsks, ownGuessAboutCard) ->
                        val tripleIds = listOfNotNull(action.suspectId, action.weaponId, action.roomId)
                        val triple = tripleIds.mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
                        if (ownGuessAboutCard && triple.isNotEmpty()) Text("${action.actionType.replace('_', ' ').replaceFirstChar { it.uppercase() }}: ${triple.joinToString(" / ")}")
                        relatedAsks.forEach { ask ->
                            val holderName = snapshot.players.firstOrNull { it.id == ask.askedPlayerId }?.name ?: "A player"
                            val guesserName = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "the guesser"
                            val suggestion = when (triple.size) {
                                0 -> "the suggestion"
                                1 -> triple.single()
                                2 -> triple.joinToString(" or ")
                                else -> "${triple.dropLast(1).joinToString(", ")}, or ${triple.last()}"
                            }
                            val event = when (ask.response) {
                                "none" -> "$holderName could not show $suggestion to $guesserName"
                                "shown" -> "$holderName showed ${snapshot.cards.firstOrNull { it.cardId == ask.shownCardId }?.displayName ?: "a card"} to $guesserName"
                                else -> "$holderName showed one of $suggestion to $guesserName (card unknown)"
                            }
                            Text("$event · Turn $turn")
                        }
                    }
                    notes.filter { it.turnNumber == turn }.forEach { note -> NoteRow(note, onEdit = { editingNote = note; noteEditorOpen = true }, onDelete = { scope.launch { vm.deleteNote(note.id) } }) }
                }
                if (historyTurns.isEmpty() && notes.none { it.turnNumber == 0 }) Text("No turn evidence or notes for this cell yet.")
                Text("Notes and custom icons/colors are personal markers and do not affect inference.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { noteEditorOpen = true; editingNote = null }, modifier = Modifier.fillMaxWidth()) { Text("Add Note") }
                OutlinedButton(onClick = { appearanceOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Change Icon / Color") }
                val inferredIcon = when (candidate.status) {
                    CandidateStatus.KNOWN -> "✓"
                    CandidateStatus.EXCLUDED -> "×"
                    CandidateStatus.POSSIBLE -> if (candidate.hasConstraint) "%" else ""
                }
                if (current?.icon != null) {
                    OutlinedButton(
                        onClick = { scope.launch { vm.clearAppearance(game.id, playerId, cardId) } },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (inferredIcon.isEmpty()) "Reset to blank" else "Reset to")
                            if (inferredIcon.isNotEmpty()) Text(inferredIcon, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )

    if (noteEditorOpen) NoteEditorDialog(
        existing = editingNote,
        onDismiss = { noteEditorOpen = false; editingNote = null },
        onSave = { text -> scope.launch { if (vm.saveNote(game.id, playerId, cardId, text, editingNote?.id)) { noteEditorOpen = false; editingNote = null } } }
    )
    if (appearanceOpen) AppearanceEditorDialog(
        existing = current,
        onDismiss = { appearanceOpen = false },
        onSave = { icon, color ->
            scope.launch {
                val saved = if (icon == null && color == null) vm.clearAppearance(game.id, playerId, cardId)
                else vm.saveAppearance(CellCustomizationEntity(game.id, playerId, cardId, icon, color))
                if (saved) appearanceOpen = false
            }
        }
    )
}

private data class InferenceReasonLine(val text: String, val turns: Set<Int> = emptySet())

@Composable
private fun InferenceReasonSection(
    snapshot: GameSnapshot,
    inference: InferenceResult,
    playerId: String,
    cardId: String,
    candidate: Candidate,
    onTurn: (Int) -> Unit
) {
    val reasons = cellInferenceReasons(snapshot, inference, playerId, cardId, candidate)
    Text("Why this status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    if (reasons.isEmpty()) {
        Text("No recorded information explains this status yet.", style = MaterialTheme.typography.bodySmall)
    }
    reasons.forEach { reason ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(reason.text, style = MaterialTheme.typography.bodySmall)
            reason.turns.filter { it > 0 }.distinct().sorted().forEach { turn ->
                TextButton(onClick = { onTurn(turn) }) { Text("View turn $turn") }
            }
        }
    }
}

private fun cellInferenceReasons(
    snapshot: GameSnapshot,
    inference: InferenceResult,
    playerId: String,
    cardId: String,
    candidate: Candidate,
    visited: Set<CellKey> = emptySet()
): List<InferenceReasonLine> {
    val currentKey = CellKey(playerId, cardId)
    if (currentKey in visited) return emptyList()
    val nextVisited = visited + currentKey
    val playerName = snapshot.players.firstOrNull { it.id == playerId }?.name ?: "This player"
    val cardName = snapshot.cards.firstOrNull { it.cardId == cardId }?.displayName ?: "this card"
    val reasons = mutableListOf<InferenceReasonLine>()

    when (candidate.status) {
        CandidateStatus.KNOWN -> {
            candidate.evidence.filter { it.kind == "INITIAL" }.forEach {
                reasons += InferenceReasonLine("$cardName was entered in $playerName's starting hand.")
            }
            candidate.evidence.filter { it.kind == "TURN" }.forEach { ref ->
                val action = snapshot.actions.firstOrNull { it.id == ref.actionId } ?: return@forEach
                val ask = snapshot.asks.firstOrNull { it.guessId == action.id && it.askedPlayerId == playerId && it.response == "shown" && it.shownCardId == cardId } ?: return@forEach
                val guesserName = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "the guesser"
                reasons += InferenceReasonLine("$playerName showed $cardName to $guesserName on turn ${action.turnNumber}.", setOf(action.turnNumber))
            }
            candidate.evidence.filter { it.kind == "CONSTRAINT" }.forEach { ref ->
                val constraint = inference.constraints.firstOrNull { it.actionId == ref.actionId && it.playerId == playerId && it.remainingCards == setOf(cardId) } ?: return@forEach
                reasons += knownConstraintReason(snapshot, inference, playerId, cardId, constraint)
            }
            candidate.evidence.filter { it.kind == "ONLY_REMAINING_PLAYER" }.forEach { ref ->
                val turns = (candidate.evidence.mapNotNull { it.turnNumber } +
                    snapshot.players.filter { it.id != playerId }.flatMap { other ->
                        inference.cells[CellKey(other.id, cardId)]?.evidence.orEmpty().mapNotNull { it.turnNumber }
                    }).filter { it > 0 }.toSet()
                val envelopeCard = snapshot.cards.firstOrNull { it.cardId in inference.solutionCards && it.type == snapshot.cards.firstOrNull { card -> card.cardId == cardId }?.type }
                val explanation = if (envelopeCard != null) {
                    "The other players are ruled out from $cardName, and ${envelopeCard.displayName} is already in the envelope as the ${envelopeCard.type.lowercase()} card, so $playerName must have $cardName."
                } else {
                    "The other players are ruled out from this card, so $playerName is the only possible holder."
                }
                reasons += InferenceReasonLine(explanation, turns)
                snapshot.players.filter { it.id != playerId }.forEach otherPlayer@{ other ->
                    val excluded = inference.cells[CellKey(other.id, cardId)]?.takeIf { it.status == CandidateStatus.EXCLUDED } ?: return@otherPlayer
                    val proof = cellInferenceReasons(snapshot, inference, other.id, cardId, excluded, nextVisited).firstOrNull() ?: return@otherPlayer
                    reasons += InferenceReasonLine("${other.name}: ${proof.text}", proof.turns)
                }
            }
        }
        CandidateStatus.EXCLUDED -> {
            candidate.evidence.filter { it.kind == "INITIAL_NOT_IN_HAND" }.forEach {
                reasons += InferenceReasonLine("$cardName was not selected in $playerName's complete starting hand.")
            }
            candidate.evidence.filter { it.kind == "TURN" }.forEach { ref ->
                val action = snapshot.actions.firstOrNull { it.id == ref.actionId } ?: return@forEach
                val ask = snapshot.asks.firstOrNull { it.guessId == action.id && it.askedPlayerId == playerId && it.response == "none" } ?: return@forEach
                val suggestion = actionTripleNames(snapshot, action)
                val guesserName = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "the guesser"
                reasons += InferenceReasonLine("On turn ${action.turnNumber}, $playerName could not show ${formatInferenceNames(suggestion)} to $guesserName, so they do not have $cardName.", setOf(action.turnNumber))
            }
            candidate.evidence.filter { it.kind == "KNOWN_ELSEWHERE" }.forEach {
                val owner = snapshot.players.firstOrNull { other ->
                    other.id != playerId && inference.cells[CellKey(other.id, cardId)]?.status == CandidateStatus.KNOWN
                }
                if (owner != null) {
                    val ownerCandidate = inference.cells[CellKey(owner.id, cardId)]
                    val ownerProofs = ownerCandidate?.let { cellInferenceReasons(snapshot, inference, owner.id, cardId, it, nextVisited) }.orEmpty()
                    val basis = ownerProofs.firstOrNull()?.text?.let { " ($it)" }
                        ?: knownCardSource(snapshot, inference, owner.id, cardId)?.let { " ($it)" }.orEmpty()
                    val turns = (ownerCandidate?.evidence.orEmpty().mapNotNull { it.turnNumber } + ownerProofs.flatMap { it.turns }).filter { it > 0 }.toSet()
                    reasons += InferenceReasonLine("${owner.name} is known to have $cardName$basis, so $playerName cannot also have it.", turns)
                } else {
                    reasons += InferenceReasonLine("Another player is known to have $cardName, so $playerName cannot also have it.")
                }
            }
        }
        CandidateStatus.POSSIBLE -> {
            val relevant = inference.constraints.filter { it.playerId == playerId && cardId in it.remainingCards }
            relevant.forEach { constraint ->
                val action = snapshot.actions.firstOrNull { it.id == constraint.actionId }
                val guesserName = action?.let { row -> snapshot.players.firstOrNull { it.id == row.guesserId }?.name } ?: "another player"
                val orderedIds = action?.let { listOfNotNull(it.suspectId, it.weaponId, it.roomId) } ?: constraint.originalCards.toList()
                val original = orderedIds.mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
                val removedIds = orderedIds.filterNot { it in constraint.remainingCards }
                val owners = removedIds.mapNotNull { removedId ->
                    val removedName = snapshot.cards.firstOrNull { it.cardId == removedId }?.displayName ?: return@mapNotNull null
                    val owner = snapshot.players.firstOrNull { other ->
                        other.id != playerId && inference.cells[CellKey(other.id, removedId)]?.status == CandidateStatus.KNOWN
                    }
                    owner?.let {
                        val source = knownCardSource(snapshot, inference, it.id, removedId)
                        Triple("$removedName is known to be held by ${it.name}${source?.let { detail -> " ($detail)" }.orEmpty()}", it.id, removedId)
                    }
                }
                val narrowing = if (owners.isEmpty()) "" else " ${owners.joinToString("; ") { it.first }}, so "
                val sentence = "On turn ${constraint.turnNumber}, $playerName showed one of ${formatInferenceNames(original)} to $guesserName.$narrowing$cardName remains one of the possible cards."
                val supportTurns = owners.flatMap { (_, ownerId, ownedCardId) ->
                    inference.cells[CellKey(ownerId, ownedCardId)]?.evidence.orEmpty().mapNotNull { it.turnNumber }
                }
                reasons += InferenceReasonLine(sentence, (listOf(constraint.turnNumber) + supportTurns).filter { it > 0 }.toSet())
            }
            val card = snapshot.cards.firstOrNull { it.cardId == cardId }
            val allOtherPlayersRuledOut = snapshot.players.filter { it.id != playerId }.all { other ->
                inference.cells[CellKey(other.id, cardId)]?.status == CandidateStatus.EXCLUDED
            }
            val envelopeCardKnownForType = card != null && inference.solutionCards.any { solutionId ->
                snapshot.cards.firstOrNull { it.cardId == solutionId }?.type == card.type
            }
            if (card != null && allOtherPlayersRuledOut && !envelopeCardKnownForType) {
                reasons += InferenceReasonLine("The other players are ruled out from ${card.displayName}, but it may still be in the envelope, so this player is only a possible holder—not confirmed.")
            }
        }
    }
    return reasons.distinctBy { it.text to it.turns }
}

private fun knownConstraintReason(
    snapshot: GameSnapshot,
    inference: InferenceResult,
    playerId: String,
    cardId: String,
    constraint: ConstraintState
): InferenceReasonLine {
    val playerName = snapshot.players.firstOrNull { it.id == playerId }?.name ?: "This player"
    val action = snapshot.actions.firstOrNull { it.id == constraint.actionId }
    val guesserName = action?.let { row -> snapshot.players.firstOrNull { it.id == row.guesserId }?.name } ?: "another player"
    val originalIds = action?.let { listOfNotNull(it.suspectId, it.weaponId, it.roomId) } ?: constraint.originalCards.toList()
    val originalNames = originalIds.mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }
    val eliminated = originalIds.filterNot { it in constraint.remainingCards }
    val explanations = mutableListOf<String>()
    val supportTurns = mutableSetOf(constraint.turnNumber)
    eliminated.forEach { excludedId ->
        val excludedName = snapshot.cards.firstOrNull { it.cardId == excludedId }?.displayName ?: return@forEach
        val excludedCell = inference.cells[CellKey(playerId, excludedId)]
        val owner = snapshot.players.firstOrNull { other ->
            other.id != playerId && inference.cells[CellKey(other.id, excludedId)]?.status == CandidateStatus.KNOWN
        }
        if (owner == null) explanations += "$excludedName is ruled out for $playerName"
        else {
            val source = knownCardSource(snapshot, inference, owner.id, excludedId)
            explanations += "${owner.name} is known to have $excludedName${source?.let { " ($it)" }.orEmpty()}"
            inference.cells[CellKey(owner.id, excludedId)]?.evidence.orEmpty().mapNotNullTo(supportTurns) { it.turnNumber?.takeIf { turn -> turn > 0 } }
        }
        if (excludedCell?.evidence?.any { it.kind == "INITIAL_NOT_IN_HAND" } == true) {
            explanations += "$excludedName was not in $playerName's complete starting hand"
        }
        excludedCell?.evidence?.filter { it.kind == "TURN" }?.forEach { ref ->
            val excludedAction = snapshot.actions.firstOrNull { it.id == ref.actionId } ?: return@forEach
            val noResponse = snapshot.asks.any { it.guessId == excludedAction.id && it.askedPlayerId == playerId && it.response == "none" }
            if (noResponse) {
                explanations += "$playerName could not show the suggested cards on turn ${excludedAction.turnNumber}"
                supportTurns += excludedAction.turnNumber
            }
        }
    }
    val heldName = snapshot.cards.firstOrNull { it.cardId == cardId }?.displayName ?: "this card"
    val start = "On turn ${constraint.turnNumber}, $playerName showed one of ${formatInferenceNames(originalNames)} to $guesserName."
    val reason = if (explanations.isEmpty()) "It is the only remaining possibility, so $playerName must have $heldName."
        else "${explanations.joinToString("; ")}, so $playerName must have $heldName."
    return InferenceReasonLine("$start $reason", supportTurns)
}

private fun knownCardSource(snapshot: GameSnapshot, inference: InferenceResult, playerId: String, cardId: String): String? {
    val playerName = snapshot.players.firstOrNull { it.id == playerId }?.name ?: "This player"
    val candidate = inference.cells[CellKey(playerId, cardId)] ?: return null
    if (candidate.evidence.any { it.kind == "INITIAL" }) return "recorded in $playerName's starting hand"
    val shownSource = candidate.evidence.firstNotNullOfOrNull { ref ->
        if (ref.kind != "TURN") return@firstNotNullOfOrNull null
        val action = snapshot.actions.firstOrNull { it.id == ref.actionId } ?: return@firstNotNullOfOrNull null
        val ask = snapshot.asks.firstOrNull { it.guessId == action.id && it.askedPlayerId == playerId && it.response == "shown" && it.shownCardId == cardId }
            ?: return@firstNotNullOfOrNull null
        val guesser = snapshot.players.firstOrNull { it.id == action.guesserId }?.name ?: "the guesser"
        "shown by $playerName to $guesser on turn ${action.turnNumber}"
    }
    if (shownSource != null) return shownSource
    val constraint = candidate.evidence.firstNotNullOfOrNull { ref ->
        if (ref.kind != "CONSTRAINT") return@firstNotNullOfOrNull null
        inference.constraints.firstOrNull { it.actionId == ref.actionId && it.playerId == playerId && it.remainingCards == setOf(cardId) }
    }
    if (constraint != null) return "inferred from the unknown show on turn ${constraint.turnNumber}"
    if (candidate.evidence.any { it.kind == "ONLY_REMAINING_PLAYER" }) {
        val card = snapshot.cards.firstOrNull { it.cardId == cardId }
        val envelopeCard = snapshot.cards.firstOrNull { it.cardId in inference.solutionCards && it.type == card?.type }
        if (envelopeCard != null) return "the other players were ruled out, and ${envelopeCard.displayName} is in the envelope as the ${envelopeCard.type.lowercase()} card"
        return "the only possible holder after the other players were ruled out"
    }
    return null
}

private fun actionTripleNames(snapshot: GameSnapshot, action: GuessEntity): List<String> =
    listOfNotNull(action.suspectId, action.weaponId, action.roomId).mapNotNull { id -> snapshot.cards.firstOrNull { it.cardId == id }?.displayName }

private fun formatInferenceNames(names: List<String>): String = when (names.size) {
    0 -> "none of the cards"
    1 -> names.single()
    2 -> names.joinToString(" or ")
    else -> "${names.dropLast(1).joinToString(", ")}, or ${names.last()}"
}

@Composable
private fun NoteRow(note: CellNoteEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 8.dp)) {
        Text(note.text)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${formatTime(note.enteredAt)} · ", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("Edit") }
            TextButton(onClick = onDelete) { Text("Delete") }
        }
    }
}

@Composable
private fun NoteEditorDialog(existing: CellNoteEntity?, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember(existing?.id) { mutableStateOf(existing?.text.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFEAF2EC),
        title = { Text(if (existing == null) "Add a note" else "Edit note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = text, onValueChange = { if (it.length <= 1000) text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp), placeholder = { Text("Your note") })
                if (text.length >= 800) Text("${text.length}/1000", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { if (text.isBlank()) error = "Enter a note." else onSave(text.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AppearanceEditorDialog(existing: CellCustomizationEntity?, onDismiss: () -> Unit, onSave: (String?, String?) -> Unit) {
    var icon by remember(existing) { mutableStateOf(existing?.icon) }
    var color by remember(existing) {
        mutableStateOf(existing?.backgroundColor?.let { if (it == "PALE_PURPLE") "PALE_SAGE" else it } ?: "LIGHT_GRAY")
    }
    val scrollState = rememberScrollState()
    val scrollbarTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val scrollbarThumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFEAF2EC),
        title = { Text("Personal box style") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 480.dp)
                    .drawWithContent {
                        drawContent()
                        if (scrollState.maxValue > 0) {
                            val inset = 2.dp.toPx()
                            val trackWidth = 3.dp.toPx()
                            val trackHeight = (size.height - inset * 2).coerceAtLeast(0f)
                            val thumbHeight = (trackHeight * size.height / (size.height + scrollState.maxValue))
                                .coerceAtLeast(24.dp.toPx())
                                .coerceAtMost(trackHeight)
                            val travel = (trackHeight - thumbHeight).coerceAtLeast(0f)
                            val fraction = scrollState.value.toFloat() / scrollState.maxValue
                            drawRoundRect(
                                color = scrollbarTrackColor,
                                topLeft = Offset(size.width - trackWidth - inset, inset),
                                size = Size(trackWidth, trackHeight),
                                cornerRadius = CornerRadius(trackWidth)
                            )
                            drawRoundRect(
                                color = scrollbarThumbColor,
                                topLeft = Offset(size.width - trackWidth - inset, inset + travel * fraction),
                                size = Size(trackWidth, thumbHeight),
                                cornerRadius = CornerRadius(trackWidth)
                            )
                        }
                    }
                    .verticalScroll(scrollState)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Icon", fontWeight = FontWeight.SemiBold)
                userIcons.chunked(5).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { (key, glyph) ->
                            val selected = icon == key
                            OutlinedButton(onClick = {
                                if (icon != key) icon = key
                            }, modifier = Modifier.size(40.dp), shape = CircleShape, contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (key in setOf("eye", "hand", "envelope", "speech_bubble", "ear")) {
                                        CustomMarkerIcon(key, tint = MaterialTheme.colorScheme.onSurface)
                                    } else {
                                        Text(glyph, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
                Text("Background color", fontWeight = FontWeight.SemiBold)
                CellPalette.forEach { (key, swatch) ->
                    Row(Modifier.fillMaxWidth().clickable { color = key }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = color == key, onClick = { color = key })
                        Box(Modifier.size(28.dp).background(swatch, RoundedCornerShape(4.dp)))
                        Text(CellLabels[key].orEmpty(), Modifier.padding(start = 8.dp))
                    }
                }
                Text("Custom icons default to light gray. White is reserved for computer-set icons.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(icon, color) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TurnEntrySheet(snapshot: GameSnapshot, vm: ClueViewModel, turnNumber: Int? = null, onDismiss: () -> Unit, onTurnSaved: (Set<String>) -> Unit = {}) {
    val game = snapshot.game ?: return
    val players = snapshot.players.sortedBy { it.seatOrder }
    val cards = snapshot.cards
    val playerById = players.associateBy { it.id }
    val scopes = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val originalActions = remember(game.id, turnNumber) { snapshot.actions.filter { it.turnNumber == turnNumber }.sortedBy { it.actionIndex } }
    val firstAction = originalActions.firstOrNull()
    val followUpAction = originalActions.firstOrNull { it.actionType == "accusation" && it.actionIndex > 0 }
    val ineligible = snapshot.actions.filter { it.accusationResult == "incorrect" && (turnNumber == null || it.turnNumber < turnNumber) }.map { it.guesserId }.toSet()
    val latestLoggedTurn = if (turnNumber == null) snapshot.actions.maxOfOrNull { it.turnNumber } else null
    val previousTurnPlayerId = latestLoggedTurn?.let { latest ->
        snapshot.actions.filter { it.turnNumber == latest }.minByOrNull { it.actionIndex }?.guesserId
    }
    val defaultGuesserId = if (previousTurnPlayerId == null) {
        players.firstOrNull { it.id !in ineligible }?.id.orEmpty()
    } else {
        val previousIndex = players.indexOfFirst { it.id == previousTurnPlayerId }
        if (previousIndex < 0 || players.isEmpty()) players.firstOrNull { it.id !in ineligible }?.id.orEmpty()
        else (1..players.size)
            .asSequence()
            .map { players[(previousIndex + it) % players.size] }
            .firstOrNull { it.id !in ineligible }
            ?.id.orEmpty()
    }
    var guesserId by remember(game.id, turnNumber, latestLoggedTurn) { mutableStateOf(firstAction?.guesserId ?: defaultGuesserId) }
    var action by remember(game.id, turnNumber) { mutableStateOf(firstAction?.actionType ?: "move_and_guess") }
    var triple by remember(game.id, turnNumber) { mutableStateOf(listOf(firstAction?.suspectId, firstAction?.weaponId, firstAction?.roomId)) }
    var accusation by remember(game.id, turnNumber) { mutableStateOf(followUpAction != null) }
    var accusationTriple by remember(game.id, turnNumber) { mutableStateOf(listOf(followUpAction?.suspectId, followUpAction?.weaponId, followUpAction?.roomId)) }
    var accusationResult by remember(game.id, turnNumber) { mutableStateOf(followUpAction?.accusationResult ?: firstAction?.accusationResult ?: "incorrect") }
    var responses by remember(game.id, turnNumber) {
        val initialAsks = firstAction?.let { source -> snapshot.asks.filter { it.guessId == source.id } }.orEmpty()
        val localPlayerTurn = players.firstOrNull { it.id == firstAction?.guesserId }?.isLocal == true
        mutableStateOf(initialAsks.associate { ask ->
            val localKnowsShownCard = localPlayerTurn || players.firstOrNull { it.id == ask.askedPlayerId }?.isLocal == true
            val response = if (!localKnowsShownCard && ask.response == "shown") ("shown_unknown" to null) else (ask.response to ask.shownCardId)
            ask.askedPlayerId to response
        })
    }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmUnknownShownCard by remember { mutableStateOf(false) }
    var guessingPlayerMenu by remember { mutableStateOf(false) }
    val localPlayerTakingTurn = playerById[guesserId]?.isLocal == true
    val eligiblePlayers = players.filter { it.id !in ineligible }
    val shouldAsk = action in setOf("guess", "move_and_guess")
    val orderedAskPlayers = if (guesserId.isNotBlank()) {
        val index = players.indexOfFirst { it.id == guesserId }.coerceAtLeast(0)
        (1 until players.size).map { players[(index + it) % players.size] }
    } else emptyList()
    val shownIndex = orderedAskPlayers.indexOfFirst { responses[it.id]?.first in setOf("shown", "shown_unknown") }
    val visibleAskPlayers = if (shownIndex >= 0) orderedAskPlayers.take(shownIndex + 1) else orderedAskPlayers

    fun submitTurn() {
        val actionIdsBeforeSave = snapshot.actions.map { it.id }.toSet()
        val askRows = if (!shouldAsk) emptyList() else visibleAskPlayers.mapNotNull { asked ->
            val response = responses[asked.id] ?: return@mapNotNull null
            AskEntity("", "", asked.id, 0, response.first, response.second, 0)
        }
        scope.launch {
            val saved = if (turnNumber != null) {
                val standaloneResult = if (action == "accusation") accusationResult else null
                val followUp = if (accusation && action != "accusation") accusationTriple.filterNotNull() to accusationResult else null
                vm.editTurn(game.id, turnNumber, guesserId, action, triple.takeIf { action != "move" }?.filterNotNull(), standaloneResult, askRows, followUp)
            } else if (action == "accusation") vm.recordTurn(game.id, guesserId, action, triple.filterNotNull(), accusationResult, emptyList())
            else if (accusation) vm.recordTurnWithAccusation(game.id, guesserId, action, triple.filterNotNull(), askRows, accusationTriple.filterNotNull(), accusationResult)
            else vm.recordTurn(game.id, guesserId, action, triple.takeIf { shouldAsk }?.filterNotNull(), null, askRows)
            if (saved) {
                onDismiss()
                onTurnSaved(actionIdsBeforeSave)
            }
        }
    }

    fun updateSuggestedCards(updatedTriple: List<String?>) {
        triple = updatedTriple
        val selectedCards = updatedTriple.filterNotNull().toSet()
        responses = responses.mapValues { (_, response) ->
            if (response.first == "shown" && response.second !in selectedCards) "shown_unknown" to null else response
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = scopes, containerColor = Color(0xFFF1F6F2)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (turnNumber == null) "Log a turn" else "Edit turn $turnNumber", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            ExposedDropdownMenuBox(expanded = guessingPlayerMenu, onExpandedChange = { guessingPlayerMenu = it }) {
                OutlinedTextField(value = playerById[guesserId]?.name.orEmpty(), onValueChange = {}, readOnly = true, label = { Text("Player taking this turn") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(guessingPlayerMenu) }, modifier = Modifier.fillMaxWidth().menuAnchor())
                ExposedDropdownMenu(expanded = guessingPlayerMenu, onDismissRequest = { guessingPlayerMenu = false }) {
                    eligiblePlayers.forEach { player -> DropdownMenuItem(text = { Text(player.name) }, onClick = { guesserId = player.id; guessingPlayerMenu = false; responses = emptyMap() }) }
                }
            }
            listOf("move" to "Move", "move_and_guess" to "Move & Guess", "guess" to "Guess", "accusation" to "Accusation")
                .chunked(2)
                .forEach { rowActions ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowActions.forEach { (key, label) ->
                            FilterChip(
                                selected = action == key,
                                onClick = { action = key; error = null },
                                label = { Text(label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
            }
            if (shouldAsk) {
                Text("Guessed cards", style = MaterialTheme.typography.titleMedium)
                TripleCardPicker(cards, triple, onChange = ::updateSuggestedCards)
            }
            if (shouldAsk) {
                Text("Record the response sequence in seat order. Stop after the first player who showed a card.", style = MaterialTheme.typography.bodySmall)
                visibleAskPlayers.forEach { asked ->
                    val response = responses[asked.id]?.first.orEmpty()
                    Column(Modifier.fillMaxWidth()) {
                        Text(asked.name, fontWeight = FontWeight.SemiBold)
                        val canIdentifyShownCard = localPlayerTakingTurn || asked.isLocal
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("none" to "No", "shown" to "Showed").forEach { (key, label) ->
                                FilterChip(selected = if (key == "none") response == "none" else response in setOf("shown", "shown_unknown"), onClick = {
                                    responses = responses.toMutableMap().also { updated ->
                                        if (key == "none") {
                                            updated[asked.id] = "none" to null
                                        } else {
                                            val shownIndex = orderedAskPlayers.indexOfFirst { it.id == asked.id }
                                            val selectedResponse = if (canIdentifyShownCard) {
                                                responses[asked.id]?.takeIf { it.first in setOf("shown", "shown_unknown") } ?: ("shown_unknown" to null)
                                            } else "shown_unknown" to null
                                            orderedAskPlayers.forEachIndexed { index, player ->
                                                when {
                                                    index < shownIndex -> updated[player.id] = "none" to null
                                                    index == shownIndex -> updated[player.id] = selectedResponse
                                                    else -> updated.remove(player.id)
                                                }
                                            }
                                        }
                                    }
                                }, label = { Text(label) })
                            }
                        }
                        if (canIdentifyShownCard && response in setOf("shown", "shown_unknown")) {
                            Text(
                                if (asked.isLocal) "Choose the card you showed from this suggestion:"
                                else "Choose the card shown to you from this suggestion:",
                                style = MaterialTheme.typography.bodySmall
                            )
                            val selectedId = responses[asked.id]?.second
                            val shownCards = triple.filterNotNull().distinct().mapNotNull { id -> cards.firstOrNull { it.cardId == id } }
                            shownCards.forEach { card ->
                                FilterChip(
                                    selected = response == "shown" && selectedId == card.cardId,
                                    onClick = { responses = responses.toMutableMap().also { it[asked.id] = "shown" to card.cardId } },
                                    label = { Text(card.displayName) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            FilterChip(
                                selected = response == "shown_unknown",
                                onClick = { responses = responses.toMutableMap().also { it[asked.id] = "shown_unknown" to null } },
                                label = { Text("Card unknown") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            if (action in setOf("guess", "move_and_guess")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(accusation, { accusation = it })
                    Text("Make an accusation after this suggestion")
                }
            }
            if (action == "accusation" || accusation) {
                Text(if (action == "accusation") "Accusation" else "Follow-up accusation", style = MaterialTheme.typography.titleMedium)
                TripleCardPicker(cards, if (action == "accusation") triple else accusationTriple, onChange = { if (action == "accusation") triple = it else accusationTriple = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = accusationResult == "correct", onClick = { accusationResult = "correct" }, label = { Text("Correct") })
                    FilterChip(selected = accusationResult == "incorrect", onClick = { accusationResult = "incorrect" }, label = { Text("Incorrect") })
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = {
                val actualTriple = when {
                    action == "accusation" -> triple
                    shouldAsk -> triple
                    else -> emptyList()
                }
                val askError = if (shouldAsk) visibleAskPlayers.firstOrNull { asked ->
                    val response = responses[asked.id]
                    response == null || response.first !in setOf("none", "shown", "shown_unknown") || (response.first == "shown" && response.second == null)
                } else null
                error = when {
                    guesserId.isBlank() -> "Choose who took this turn."
                    action != "move" && actualTriple.size != 3 -> "Choose one card from every category."
                    askError != null -> "Complete the responses through the first player who showed a card."
                    accusation && accusationTriple.any { it == null } -> "Choose the accused suspect, weapon, and location."
                    else -> null
                }
                if (error == null) {
                    val shownCardUnselected = shouldAsk && visibleAskPlayers.any { asked ->
                        (localPlayerTakingTurn || asked.isLocal) && responses[asked.id]?.first == "shown_unknown"
                    }
                    if (shownCardUnselected) confirmUnknownShownCard = true else submitTurn()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (turnNumber == null) "Save Turn" else "Save Changes") }
            Spacer(Modifier.height(18.dp))
        }
    }
    if (confirmUnknownShownCard) {
        AlertDialog(
            onDismissRequest = { confirmUnknownShownCard = false },
            containerColor = Color(0xFFEAF2EC),
            title = { Text("Log without selecting the card?") },
            text = {
                val localWasTheResponder = visibleAskPlayers.any { it.isLocal && responses[it.id]?.first == "shown_unknown" }
                Text(
                    if (localWasTheResponder) "Are you sure you want to log this turn without selecting the card you showed?"
                    else "Are you sure you want to log your turn without selecting the card that was shown to you?"
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmUnknownShownCard = false; submitTurn() }) { Text("Log Turn") }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnknownShownCard = false }) { Text("Go Back") }
            }
        )
    }
}

@Composable
private fun TripleCardPicker(cards: List<GameCardEntity>, selection: List<String?>, onChange: (List<String?>) -> Unit) {
    CardType.entries.forEachIndexed { index, type ->
        var expanded by remember(index) { mutableStateOf(false) }
        val chosen = cards.firstOrNull { it.cardId == selection.getOrNull(index) }
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("${type.label.removeSuffix("s")}: ${chosen?.displayName ?: "Select card"}") }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                cards.filter { it.type == type.key }.forEach { card -> DropdownMenuItem(text = { Text(card.displayName) }, onClick = {
                    onChange(selection.toMutableList().also { while (it.size < 3) it.add(null); it[index] = card.cardId }); expanded = false
                }) }
            }
        }
    }
}

private fun formatTime(value: Long): String = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(value))
