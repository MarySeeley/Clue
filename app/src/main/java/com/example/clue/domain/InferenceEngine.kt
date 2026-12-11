package com.example.clue.domain

import com.example.clue.data.AskEntity
import com.example.clue.data.GameCardEntity
import com.example.clue.data.GuessEntity
import com.example.clue.data.PlayerEntity
import com.example.clue.data.PlayerHandEntity

enum class CandidateStatus { POSSIBLE, KNOWN, EXCLUDED }
data class CellKey(val playerId: String, val cardId: String)
data class EvidenceRef(val kind: String, val turnNumber: Int? = null, val actionId: String? = null)
data class Candidate(val status: CandidateStatus, val evidence: List<EvidenceRef> = emptyList(), val hasConstraint: Boolean = false)
data class ConstraintState(val playerId: String, val actionId: String, val turnNumber: Int, val originalCards: Set<String>, val remainingCards: Set<String>)
data class InferenceResult(
    val cells: Map<CellKey, Candidate>,
    val constraints: List<ConstraintState>,
    val solutionCards: Set<String>,
    val solutionTriple: List<String>?
)

class InferenceEngine {
    fun rebuild(players: List<PlayerEntity>, cards: List<GameCardEntity>, hands: List<PlayerHandEntity>, actions: List<GuessEntity>, asks: List<AskEntity>): InferenceResult {
        val states = mutableMapOf<CellKey, Candidate>()
        players.forEach { p -> cards.forEach { c -> states[CellKey(p.id, c.cardId)] = Candidate(CandidateStatus.POSSIBLE) } }
        val constraints = mutableListOf<ConstraintState>()
        val asksByAction = asks.groupBy { it.guessId }

        fun mark(key: CellKey, status: CandidateStatus, evidence: EvidenceRef): Boolean {
            val old = states[key] ?: return false
            if (old.status == status) {
                if (evidence !in old.evidence) states[key] = old.copy(evidence = old.evidence + evidence)
                return false
            }
            if (old.status != CandidateStatus.POSSIBLE) return false
            states[key] = Candidate(status, old.evidence + evidence)
            return true
        }

        fun settle(turnNumber: Int, actionId: String): Boolean {
            var any = false
            var changed: Boolean
            do {
                changed = false
                states.filterValues { it.status == CandidateStatus.KNOWN }.keys.toList().forEach { known ->
                    players.filter { it.id != known.playerId }.forEach { other ->
                        changed = mark(CellKey(other.id, known.cardId), CandidateStatus.EXCLUDED, EvidenceRef("KNOWN_ELSEWHERE", turnNumber, actionId)) || changed
                    }
                }
                constraints.indices.forEach { index ->
                    val c = constraints[index]
                    val remaining = c.originalCards.filterTo(linkedSetOf()) { card -> states[CellKey(c.playerId, card)]?.status != CandidateStatus.EXCLUDED }
                    constraints[index] = c.copy(remainingCards = remaining)
                    if (remaining.size == 1) {
                        changed = mark(CellKey(c.playerId, remaining.first()), CandidateStatus.KNOWN, EvidenceRef("CONSTRAINT", c.turnNumber, c.actionId)) || changed
                    }
                }
                cards.forEach { card ->
                    val possible = players.filter { states[CellKey(it.id, card.cardId)]?.status == CandidateStatus.POSSIBLE }
                    // One possible player is not enough to confirm ownership; the card may still be in the envelope.
                    val envelopeCardKnownForType = cards.any { envelopeCard ->
                        envelopeCard.type == card.type && envelopeCard.cardId != card.cardId &&
                            players.all { states[CellKey(it.id, envelopeCard.cardId)]?.status == CandidateStatus.EXCLUDED }
                    }
                    if (possible.size == 1 && envelopeCardKnownForType) {
                        changed = mark(CellKey(possible.single().id, card.cardId), CandidateStatus.KNOWN, EvidenceRef("ONLY_REMAINING_PLAYER", turnNumber, actionId)) || changed
                    }
                }
                any = any || changed
            } while (changed)
            return any
        }

        hands.forEach { hand -> mark(CellKey(hand.playerId, hand.cardId), CandidateStatus.KNOWN, EvidenceRef("INITIAL")) }
        val localPlayer = players.firstOrNull { it.isLocal }
        val localHand = hands.filter { it.playerId == localPlayer?.id }.map { it.cardId }.toSet()
        if (localPlayer != null && localHand.isNotEmpty()) {
            cards.filter { it.cardId !in localHand }.forEach { card ->
                mark(CellKey(localPlayer.id, card.cardId), CandidateStatus.EXCLUDED, EvidenceRef("INITIAL_NOT_IN_HAND"))
            }
        }
        settle(0, "initial")
        actions.sortedWith(compareBy<GuessEntity> { it.turnNumber }.thenBy { it.actionIndex }).forEach { action ->
            val triple = listOfNotNull(action.suspectId, action.weaponId, action.roomId)
            if (triple.size == 3) asksByAction[action.id].orEmpty().forEach { ask ->
                val source = EvidenceRef("TURN", action.turnNumber, action.id)
                when (ask.response) {
                    "shown" -> ask.shownCardId?.let { mark(CellKey(ask.askedPlayerId, it), CandidateStatus.KNOWN, source) }
                    "none" -> triple.forEach { mark(CellKey(ask.askedPlayerId, it), CandidateStatus.EXCLUDED, source) }
                    "shown_unknown" -> constraints += ConstraintState(ask.askedPlayerId, action.id, action.turnNumber, triple.toSet(), triple.toSet())
                }
                settle(action.turnNumber, action.id)
            }
        }

        val solution = cards.filter { card -> players.all { states[CellKey(it.id, card.cardId)]?.status == CandidateStatus.EXCLUDED } }.map { it.cardId }.toSet()
        val byType = cards.groupBy { it.type }
        val triple = listOf("SUSPECT", "WEAPON", "ROOM").map { type -> byType[type].orEmpty().singleOrNull { it.cardId in solution }?.cardId }
            .takeIf { it.size == 3 && it.all { cardId -> cardId != null } }?.filterNotNull()
        val enriched = states.mapValues { (key, value) ->
            value.copy(hasConstraint = constraints.any { it.playerId == key.playerId && key.cardId in it.remainingCards })
        }
        return InferenceResult(enriched, constraints, solution, triple)
    }
}
