package com.example.clue.domain

import com.example.clue.data.AskEntity
import com.example.clue.data.GameCardEntity
import com.example.clue.data.GuessEntity
import com.example.clue.data.PlayerEntity
import com.example.clue.data.PlayerHandEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InferenceEngineTest {
    private val players = listOf(
        PlayerEntity("p0", "g", "Local", 0, isLocal = true),
        PlayerEntity("p1", "g", "Other", 1)
    )
    private val cards = listOf(
        card("s0", "SUSPECT"), card("s1", "SUSPECT"),
        card("w0", "WEAPON"), card("w1", "WEAPON"),
        card("r0", "ROOM"), card("r1", "ROOM")
    )

    @Test fun recordedShownCardConfirmsItsHolder() {
        val result = rebuild(listOf(action()), listOf(ask("p1", "shown", "w0")))

        assertStatus(result, "p1", "w0", CandidateStatus.KNOWN)
        assertStatus(result, "p0", "w0", CandidateStatus.EXCLUDED)
    }

    @Test fun noneExcludesEverySuggestedCardForResponder() {
        val result = rebuild(listOf(action()), listOf(ask("p1", "none")))

        listOf("s0", "w0", "r0").forEach { assertStatus(result, "p1", it, CandidateStatus.EXCLUDED) }
        assertStatus(result, "p1", "s1", CandidateStatus.POSSIBLE)
    }

    @Test fun unknownShowNarrowsToCardsResponderCouldHold() {
        val first = rebuild(listOf(action()), listOf(ask("p1", "shown_unknown")))
        assertTrue(first.constraints.single().remainingCards.containsAll(listOf("s0", "w0", "r0")))
        assertEquals(CandidateStatus.POSSIBLE, first.cells.getValue(CellKey("p1", "s0")).status)

        val result = rebuild(listOf(action(), action("exclude-alternatives", "s1", "w0", "r0")), listOf(
            ask("p1", "shown_unknown"), ask("p1", "none", actionId = "exclude-alternatives")
        ))
        // The two later no-responses exclude the other suggested cards, leaving only s0 in the first constraint.
        assertStatus(result, "p1", "s0", CandidateStatus.KNOWN)
    }

    @Test fun completeStartingHandExcludesUnselectedCardsFromLocalPlayer() {
        val result = rebuild(hands = listOf(PlayerHandEntity("g", "p0", "s0")))

        assertStatus(result, "p0", "s0", CandidateStatus.KNOWN)
        assertStatus(result, "p0", "s1", CandidateStatus.EXCLUDED)
        assertStatus(result, "p1", "s1", CandidateStatus.POSSIBLE)
    }

    @Test fun oneRemainingPlayerIsNotConfirmedWhileCardCouldBeInEnvelope() {
        val threePlayers = players + PlayerEntity("p2", "g", "Third", 2)
        val threeSuspects = cards + card("s2", "SUSPECT")
        val result = InferenceEngine().rebuild(
            threePlayers, threeSuspects,
            listOf(PlayerHandEntity("g", "p0", "s2")),
            listOf(action()), listOf(ask("p1", "none"))
        )

        assertStatus(result, "p0", "s0", CandidateStatus.EXCLUDED)
        assertStatus(result, "p1", "s0", CandidateStatus.EXCLUDED)
        assertStatus(result, "p2", "s0", CandidateStatus.POSSIBLE)
        assertTrue("s0 could still be the envelope suspect", "s0" !in result.solutionCards)
        assertStatus(result, "p1", "s1", CandidateStatus.POSSIBLE)
    }

    @Test fun aKnownEnvelopeCardAllowsTheOnlyRemainingPlayerToBeConfirmed() {
        val threePlayers = players + PlayerEntity("p2", "g", "Third", 2)
        val threeSuspects = cards + card("s2", "SUSPECT")
        val result = InferenceEngine().rebuild(
            threePlayers, threeSuspects,
            listOf(PlayerHandEntity("g", "p0", "s2")),
            listOf(action(), action("exclude-p2", "s1", "w0", "r0")),
            listOf(ask("p1", "none"), ask("p2", "none"), ask("p2", "none", actionId = "exclude-p2"))
        )

        assertTrue("s0 is now known to be in the envelope", "s0" in result.solutionCards)
        assertStatus(result, "p1", "s1", CandidateStatus.KNOWN)
    }

    @Test fun exhaustivePossibleDealsContainEveryClaimedInference() {
        val tinyPlayers = players
        val tinyCards = cards
        val legalDeals = enumerateDeals(tinyPlayers, tinyCards)
        assertEquals(64, legalDeals.size)

        legalDeals.forEach { deal ->
            val localHand = tinyCards.filter { deal[it.cardId] == "p0" }.map { PlayerHandEntity("g", "p0", it.cardId) }
            val suggested = listOf("s0", "w0", "r0")
            val ownedByOther = suggested.filter { deal[it] == "p1" }
            val action = action()
            val observations = mutableListOf(ask("p1", if (ownedByOther.isEmpty()) "none" else "shown_unknown"))
            if (ownedByOther.isNotEmpty()) {
                // Also exercise exact-card evidence on every world where the responder owns a suggested card.
                observations += ask("p1", "shown", ownedByOther.first(), "exact")
            }
            val actions = if (observations.size > 1) listOf(action, action("exact")) else listOf(action)
            val result = InferenceEngine().rebuild(tinyPlayers, tinyCards, localHand, actions, observations)
            val remainingDeals = legalDeals.filter { candidate -> satisfies(candidate, tinyPlayers, tinyCards, localHand, actions, observations) }
            assertTrue("observations generated from a legal deal must leave at least one model", remainingDeals.isNotEmpty())

            result.cells.forEach { (key, candidate) ->
                when (candidate.status) {
                    CandidateStatus.KNOWN -> assertTrue("false KNOWN claim: ${key.playerId} has ${key.cardId}", remainingDeals.all { it[key.cardId] == key.playerId })
                    CandidateStatus.EXCLUDED -> assertTrue("false EXCLUDED claim: ${key.playerId} has ${key.cardId}", remainingDeals.none { it[key.cardId] == key.playerId })
                    CandidateStatus.POSSIBLE -> Unit
                }
            }
            result.solutionCards.forEach { cardId ->
                assertTrue("false envelope claim: $cardId", remainingDeals.all { it[cardId] == ENVELOPE })
            }
        }
    }

    private fun rebuild(
        actions: List<GuessEntity> = emptyList(),
        asks: List<AskEntity> = emptyList(),
        extraActions: List<GuessEntity> = emptyList(),
        extraAsks: List<AskEntity> = emptyList(),
        hands: List<PlayerHandEntity> = emptyList()
    ) = InferenceEngine().rebuild(players, cards, hands, actions + extraActions, asks + extraAsks)

    private fun assertStatus(result: InferenceResult, playerId: String, cardId: String, expected: CandidateStatus) {
        assertEquals("$playerId / $cardId", expected, result.cells.getValue(CellKey(playerId, cardId)).status)
    }

    private fun card(id: String, type: String) = GameCardEntity("g", id, type, id, id.last().digitToInt())
    private fun action(id: String = "turn-1", suspect: String = "s0", weapon: String = "w0", room: String = "r0") =
        GuessEntity(id, "g", 1, 0, "p0", suspect, weapon, room, "guess", createdAt = 1L)
    private fun ask(player: String, response: String, shownCard: String? = null, actionId: String = "turn-1") =
        AskEntity("ask-$actionId-$player-$response-$shownCard", actionId, player, 0, response, shownCard, 1L)

    private fun enumerateDeals(players: List<PlayerEntity>, cards: List<GameCardEntity>): List<Map<String, String>> {
        val output = mutableListOf<Map<String, String>>()
        fun visit(index: Int, assignment: MutableMap<String, String>) {
            if (index == cards.size) {
                if (cards.groupBy { it.type }.values.all { group -> group.count { assignment[it.cardId] == ENVELOPE } == 1 }) {
                    output += assignment.toMap()
                }
                return
            }
            val card = cards[index]
            (players.map { it.id } + ENVELOPE).forEach { owner ->
                assignment[card.cardId] = owner
                visit(index + 1, assignment)
            }
            assignment.remove(card.cardId)
        }
        visit(0, mutableMapOf())
        return output
    }

    /** This deliberately checks raw recorded facts only; it does not call or mirror engine deductions. */
    private fun satisfies(
        deal: Map<String, String>, players: List<PlayerEntity>, cards: List<GameCardEntity>,
        hands: List<PlayerHandEntity>, actions: List<GuessEntity>, asks: List<AskEntity>
    ): Boolean {
        hands.forEach { if (deal[it.cardId] != it.playerId) return false }
        val local = players.firstOrNull { it.isLocal }
        val localHand = hands.filter { it.playerId == local?.id }.map { it.cardId }.toSet()
        if (local != null && localHand.isNotEmpty() && cards.any { it.cardId !in localHand && deal[it.cardId] == local.id }) return false
        val byAction = actions.associateBy { it.id }
        asks.forEach { ask ->
            val action = byAction[ask.guessId] ?: return false
            val triple = listOfNotNull(action.suspectId, action.weaponId, action.roomId)
            if (triple.size != 3) return false
            when (ask.response) {
                "shown" -> if (ask.shownCardId !in triple || deal[ask.shownCardId] != ask.askedPlayerId) return false
                "none" -> if (triple.any { deal[it] == ask.askedPlayerId }) return false
                "shown_unknown" -> if (triple.none { deal[it] == ask.askedPlayerId }) return false
            }
        }
        return true
    }

    private companion object { const val ENVELOPE = "envelope" }
}
