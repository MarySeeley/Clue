package com.example.clue.data

import android.content.Context
import androidx.room.withTransaction
import java.util.UUID

enum class CardType(val key: String, val label: String) {
    SUSPECT("SUSPECT", "Suspects"), WEAPON("WEAPON", "Weapons"), ROOM("ROOM", "Locations");

    companion object { fun from(value: String) = entries.first { it.key == value } }
}

data class CardDraft(val id: String = UUID.randomUUID().toString(), val type: CardType, val name: String)
data class PlayerDraft(val id: String = UUID.randomUUID().toString(), val name: String = "", val character: String? = null, val isLocal: Boolean = false)
data class VersionSummary(val id: String, val name: String, val cards: List<GameCardEntity>)

data class GameSnapshot(
    val game: GameEntity?,
    val players: List<PlayerEntity> = emptyList(),
    val cards: List<GameCardEntity> = emptyList(),
    val hands: List<PlayerHandEntity> = emptyList(),
    val actions: List<GuessEntity> = emptyList(),
    val asks: List<AskEntity> = emptyList(),
    val notes: List<CellNoteEntity> = emptyList(),
    val customizations: List<CellCustomizationEntity> = emptyList(),
    val setupDrafts: List<SetupDraftEntity> = emptyList(),
    val versions: List<SavedVariationEntity> = emptyList()
) {
    val isPending get() = game?.setupStep in setOf("players", "roster", "blank", "version_editor", "hand")
    val isPlayable get() = game?.setupStep in setOf("ready", "completed")
    val isCompleted get() = game?.setupStep == "completed"
}

class ClueRepository(private val db: ClueDatabase, context: Context) {
    private val dao = db.clueDao()
    private val preferences = context.applicationContext.getSharedPreferences("clue_companion", Context.MODE_PRIVATE)

    suspend fun snapshot(): GameSnapshot {
        val game = dao.game()
        val versions = dao.variations()
        if (game == null) {
            preferences.edit().remove("active_game_id").apply()
            return GameSnapshot(null, versions = versions)
        }
        if (preferences.getString("active_game_id", null) != game.id) preferences.edit().putString("active_game_id", game.id).apply()
        return GameSnapshot(
            game = game,
            players = dao.players(game.id), cards = dao.gameCards(game.id), hands = dao.hands(game.id),
            actions = dao.guesses(game.id), asks = dao.asks(game.id), notes = dao.notes(game.id),
            customizations = dao.customizations(game.id), setupDrafts = dao.setupDrafts(game.id), versions = versions
        )
    }

    suspend fun createPendingGame() {
        val gameId = db.withTransaction {
            dao.deleteAllGameData()
            val id = UUID.randomUUID().toString()
            val playerId = UUID.randomUUID().toString()
            dao.putGame(GameEntity(id, startedAt = System.currentTimeMillis(), setupStep = "players"))
            dao.putPlayers(listOf(PlayerEntity(playerId, id, "", 0, isLocal = true)))
            id
        }
        preferences.edit().putString("active_game_id", gameId).apply()
    }

    suspend fun replaceWithPendingGame() {
        val gameId = db.withTransaction {
            dao.deleteAllGameData()
            val id = UUID.randomUUID().toString()
            val playerId = UUID.randomUUID().toString()
            dao.putGame(GameEntity(id, startedAt = System.currentTimeMillis(), setupStep = "players"))
            dao.putPlayers(listOf(PlayerEntity(playerId, id, "", 0, isLocal = true)))
            id
        }
        preferences.edit().putString("active_game_id", gameId).apply()
    }

    suspend fun updateGame(game: GameEntity) = dao.putGame(game)
    suspend fun setSetupStep(step: String) { dao.game()?.let { dao.putGame(it.copy(setupStep = step)) } }
    suspend fun saveDrafts(gameId: String, prefix: String, values: Map<String, String>) = db.withTransaction {
        dao.clearSetupDrafts(gameId, prefix)
        dao.putSetupDrafts(values.map { (key, value) -> SetupDraftEntity(gameId, "$prefix$key", value) })
    }
    suspend fun clearDrafts(gameId: String, prefix: String) = dao.clearSetupDrafts(gameId, prefix)

    suspend fun savePlayers(gameId: String, gameName: String, players: List<PlayerDraft>) = db.withTransaction {
        val old = dao.game() ?: return@withTransaction
        dao.putGame(old.copy(name = gameName.trim(), setupStep = "roster"))
        dao.clearPlayers(gameId)
        dao.putPlayers(players.mapIndexed { index, p ->
            PlayerEntity(p.id, gameId, p.name.trim(), index, p.character?.takeIf { it.isNotBlank() }, p.isLocal)
        })
    }

    suspend fun updatePlayerDraft(gameId: String, gameName: String, players: List<PlayerDraft>) = db.withTransaction {
        val game = dao.game() ?: return@withTransaction
        dao.putGame(game.copy(name = gameName))
        dao.clearPlayers(gameId)
        dao.putPlayers(players.mapIndexed { index, p -> PlayerEntity(p.id, gameId, p.name, index, p.character, p.isLocal) })
    }

    suspend fun defaultRoster() = defaultCards.mapIndexed { index, d ->
        GameCardEntity("pending", d.id, d.type.key, d.name, index)
    }

    suspend fun selectDefault(gameId: String) = saveRoster(gameId, defaultCards.map { CardDraft(it.id, it.type, it.name) }, "DEFAULT", "Default", null, "hand")

    suspend fun selectBlank(gameId: String, cards: List<CardDraft>) = saveRoster(
        gameId, cards, "BLANK", "Blank", null, "hand"
    )

    suspend fun selectVersion(gameId: String, versionId: String) {
        val version = dao.variations().firstOrNull { it.id == versionId } ?: return
        val cards = dao.variationCards(versionId)
        db.withTransaction {
            dao.putCards(cards.map { CardEntity(it.cardId, it.type) })
            dao.clearGameCards(gameId)
            dao.putGameCards(cards.map { GameCardEntity(gameId, it.cardId, it.type, it.displayName, it.cardIndex) })
            val game = dao.game() ?: return@withTransaction
            dao.putGame(game.copy(variationSource = "SAVED", variationName = version.name, savedVariationId = version.id, setupStep = "hand"))
        }
    }

    suspend fun saveRoster(gameId: String, drafts: List<CardDraft>, source: String, name: String, variationId: String?, nextStep: String) = db.withTransaction {
        val unique = drafts.groupBy { it.type }.values.flatten()
        dao.putCards(unique.map { CardEntity(it.id, it.type.key) })
        dao.clearGameCards(gameId)
        dao.putGameCards(unique.mapIndexed { index, card -> GameCardEntity(gameId, card.id, card.type.key, card.name.trim(), index) })
        val game = dao.game() ?: return@withTransaction
        dao.putGame(game.copy(variationSource = source, variationName = name, savedVariationId = variationId, setupStep = nextStep))
        dao.clearSetupDrafts(gameId, "blank:")
    }

    suspend fun createVersion(name: String, drafts: List<CardDraft>, existingId: String? = null): String {
        val id = existingId ?: UUID.randomUUID().toString()
        db.withTransaction {
            dao.putVariation(SavedVariationEntity(id, name.trim(), System.currentTimeMillis()))
            dao.clearVariationCards(id)
            dao.putCards(drafts.map { CardEntity(it.id, it.type.key) })
            dao.putVariationCards(drafts.mapIndexed { index, card -> VariationCardEntity(id, card.id, card.type.key, card.name.trim(), index) })
        }
        return id
    }

    suspend fun versionCards(id: String) = dao.variationCards(id).map { CardDraft(it.cardId, CardType.from(it.type), it.displayName) }
    suspend fun deleteVersion(id: String) = db.withTransaction {
        dao.clearVariationCards(id)
        dao.deleteVariation(id)
        val game = dao.game()
        if (game?.savedVariationId == id) dao.putGame(game.copy(savedVariationId = null))
    }

    suspend fun saveInitialHand(gameId: String, playerId: String, cardIds: Set<String>, ready: Boolean) = db.withTransaction {
        dao.clearHand(gameId, playerId)
        dao.putHands(cardIds.map { PlayerHandEntity(gameId, playerId, it) })
        dao.game()?.let { dao.putGame(it.copy(setupStep = if (ready) "ready" else "hand")) }
        dao.clearSetupDrafts(gameId, "hand:")
    }

    suspend fun addTurn(gameId: String, guesserId: String, actionType: String, triple: List<String>?, accusationResult: String?, responses: List<AskEntity>) = db.withTransaction {
        val turnNumber = (dao.guesses(gameId).maxOfOrNull { it.turnNumber } ?: 0) + 1
        val now = System.currentTimeMillis()
        val actionId = UUID.randomUUID().toString()
        dao.putGuess(GuessEntity(
            id = actionId, gameId = gameId, turnNumber = turnNumber, actionIndex = 0, guesserId = guesserId,
            suspectId = triple?.getOrNull(0), weaponId = triple?.getOrNull(1), roomId = triple?.getOrNull(2),
            actionType = actionType, accusationResult = accusationResult, createdAt = now
        ))
        dao.putAsks(responses.mapIndexed { index, ask -> ask.copy(id = UUID.randomUUID().toString(), guessId = actionId, askedIndex = index, createdAt = now) })
        dao.game()?.let { game ->
            if (accusationResult == "correct") dao.putGame(game.copy(setupStep = "completed"))
        }
    }

    suspend fun addTurnWithFollowUp(gameId: String, guesserId: String, actionType: String, triple: List<String>?, responses: List<AskEntity>, accusation: Pair<List<String>, String>?) = db.withTransaction {
        val turnNumber = (dao.guesses(gameId).maxOfOrNull { it.turnNumber } ?: 0) + 1
        val now = System.currentTimeMillis()
        val actionId = UUID.randomUUID().toString()
        dao.putGuess(GuessEntity(
            id = actionId, gameId = gameId, turnNumber = turnNumber, actionIndex = 0, guesserId = guesserId,
            suspectId = triple?.getOrNull(0), weaponId = triple?.getOrNull(1), roomId = triple?.getOrNull(2),
            actionType = actionType, createdAt = now
        ))
        dao.putAsks(responses.mapIndexed { index, ask -> ask.copy(id = UUID.randomUUID().toString(), guessId = actionId, askedIndex = index, createdAt = now) })
        accusation?.let { (cards, result) ->
            val id = UUID.randomUUID().toString()
            dao.putGuess(GuessEntity(id, gameId, turnNumber, 1, guesserId, cards[0], cards[1], cards[2], "accusation", result, now))
            if (result == "correct") dao.game()?.let { dao.putGame(it.copy(setupStep = "completed")) }
        }
        if (actionType == "accusation" && accusation == null) Unit
    }

    suspend fun addFollowUpAccusation(gameId: String, turnNumber: Int, guesserId: String, triple: List<String>, result: String) {
        val actionId = UUID.randomUUID().toString()
        dao.putGuess(GuessEntity(actionId, gameId, turnNumber, 1, guesserId, triple[0], triple[1], triple[2], "accusation", result, System.currentTimeMillis()))
        if (result == "correct") dao.game()?.let { dao.putGame(it.copy(setupStep = "completed")) }
    }

    suspend fun editTurn(gameId: String, turnNumber: Int, guesserId: String, actionType: String, triple: List<String>?, result: String?, responses: List<AskEntity>, followUp: Pair<List<String>, String>?) = db.withTransaction {
        val now = System.currentTimeMillis()
        dao.clearTurnAsks(gameId, turnNumber)
        dao.clearTurnGuesses(gameId, turnNumber)
        val actionId = UUID.randomUUID().toString()
        dao.putGuess(GuessEntity(
            id = actionId, gameId = gameId, turnNumber = turnNumber, actionIndex = 0, guesserId = guesserId,
            suspectId = triple?.getOrNull(0), weaponId = triple?.getOrNull(1), roomId = triple?.getOrNull(2),
            actionType = actionType, accusationResult = result, createdAt = now, correctedAt = now
        ))
        if (actionType in setOf("guess", "move_and_guess")) {
            dao.putAsks(responses.mapIndexed { index, ask -> ask.copy(id = UUID.randomUUID().toString(), guessId = actionId, askedIndex = index, createdAt = now) })
        }
        followUp?.let { (cards, accusationResult) ->
            dao.putGuess(GuessEntity(UUID.randomUUID().toString(), gameId, turnNumber, 1, guesserId, cards[0], cards[1], cards[2], "accusation", accusationResult, now, now))
        }
        val all = dao.guesses(gameId)
        val status = if (all.any { it.accusationResult == "correct" }) "completed" else "ready"
        dao.game()?.let { dao.putGame(it.copy(setupStep = status)) }
    }

    suspend fun deleteTurns(gameId: String, turnNumbers: Set<Int>) = db.withTransaction {
        turnNumbers.forEach { turnNumber ->
            dao.clearTurnAsks(gameId, turnNumber)
            dao.clearTurnGuesses(gameId, turnNumber)
            dao.clearTurnNotes(gameId, turnNumber)
        }
        val setupStep = if (dao.guesses(gameId).any { it.accusationResult == "correct" }) "completed" else "ready"
        dao.game()?.let { dao.putGame(it.copy(setupStep = setupStep)) }
    }

    suspend fun saveNote(gameId: String, playerId: String, cardId: String, text: String, id: String? = null): String {
        val now = System.currentTimeMillis()
        val existing = id?.let { dao.notes(gameId).firstOrNull { note -> note.id == it } }
        val currentTurn = dao.guesses(gameId).maxOfOrNull { it.turnNumber } ?: 0
        val noteId = existing?.id ?: UUID.randomUUID().toString()
        require(text.length <= 1000) { "Notes can be at most 1,000 characters." }
        dao.putNote(CellNoteEntity(noteId, gameId, playerId, cardId, text, existing?.turnNumber ?: currentTurn, existing?.enteredAt ?: now))
        return noteId
    }

    suspend fun deleteNote(id: String) = dao.deleteNote(id)
    suspend fun saveCustomization(row: CellCustomizationEntity) = dao.putCustomization(row)
    suspend fun removeCustomization(gameId: String, playerId: String, cardId: String) = dao.deleteCustomization(gameId, playerId, cardId)
    suspend fun resetCustomizations(gameId: String) = dao.clearCustomizations(gameId)

    private data class DefaultCard(val id: String, val type: CardType, val name: String)
    private val defaultCards = listOf(
        DefaultCard("default_scarlett", CardType.SUSPECT, "Miss Scarlett"),
        DefaultCard("default_mustard", CardType.SUSPECT, "Colonel Mustard"),
        DefaultCard("default_white", CardType.SUSPECT, "Mrs. White"),
        DefaultCard("default_green", CardType.SUSPECT, "Mr. Green"),
        DefaultCard("default_peacock", CardType.SUSPECT, "Mrs. Peacock"),
        DefaultCard("default_plum", CardType.SUSPECT, "Professor Plum"),
        DefaultCard("default_rope", CardType.WEAPON, "Rope"),
        DefaultCard("default_candlestick", CardType.WEAPON, "Candlestick"),
        DefaultCard("default_knife", CardType.WEAPON, "Knife"),
        DefaultCard("default_revolver", CardType.WEAPON, "Revolver"),
        DefaultCard("default_wrench", CardType.WEAPON, "Wrench"),
        DefaultCard("default_lead_pipe", CardType.WEAPON, "Lead Pipe"),
        DefaultCard("default_kitchen", CardType.ROOM, "Kitchen"),
        DefaultCard("default_ballroom", CardType.ROOM, "Ballroom"),
        DefaultCard("default_conservatory", CardType.ROOM, "Conservatory"),
        DefaultCard("default_dining_room", CardType.ROOM, "Dining Room"),
        DefaultCard("default_billiard_room", CardType.ROOM, "Billiard Room"),
        DefaultCard("default_library", CardType.ROOM, "Library"),
        DefaultCard("default_lounge", CardType.ROOM, "Lounge"),
        DefaultCard("default_hall", CardType.ROOM, "Hall"),
        DefaultCard("default_study", CardType.ROOM, "Study")
    )
}
