package com.example.clue.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.clue.data.AskEntity
import com.example.clue.data.CardDraft
import com.example.clue.data.CellCustomizationEntity
import com.example.clue.data.ClueDatabase
import com.example.clue.data.ClueRepository
import com.example.clue.data.GameEntity
import com.example.clue.data.GameSnapshot
import com.example.clue.data.PlayerDraft
import com.example.clue.data.VersionSummary
import com.example.clue.domain.InferenceEngine
import com.example.clue.domain.InferenceResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppUiState(
    val snapshot: GameSnapshot = GameSnapshot(null),
    val inference: InferenceResult = InferenceResult(emptyMap(), emptyList(), emptySet(), null),
    val busy: Boolean = true,
    val error: String? = null
)

class ClueViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ClueRepository(ClueDatabase.get(application), application)
    private val inferenceEngine = InferenceEngine()
    private val mutableState = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = mutableState.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        runCatching {
            val snapshot = repository.snapshot()
            val inference = if (snapshot.game != null && snapshot.cards.isNotEmpty()) {
                inferenceEngine.rebuild(snapshot.players, snapshot.cards, snapshot.hands, snapshot.actions, snapshot.asks)
            } else InferenceResult(emptyMap(), emptyList(), emptySet(), null)
            mutableState.value = AppUiState(snapshot, inference, false)
        }.onFailure { mutableState.value = mutableState.value.copy(busy = false, error = it.message ?: "Something went wrong.") }
    }

    fun clearError() { mutableState.value = mutableState.value.copy(error = null) }
    private suspend fun perform(action: suspend () -> Unit): Boolean {
        return try { action(); refreshAndWait(); true }
        catch (failure: Throwable) { mutableState.value = mutableState.value.copy(busy = false, error = failure.message ?: "Could not save that change."); false }
    }

    suspend fun startNewGame() = perform { repository.createPendingGame() }
    suspend fun replaceGame() = perform { repository.replaceWithPendingGame() }
    suspend fun saveGameAndPlayers(id: String, name: String, players: List<PlayerDraft>) = perform { repository.savePlayers(id, name, players) }
    suspend fun savePlayerDraft(id: String, name: String, players: List<PlayerDraft>) = perform { repository.updatePlayerDraft(id, name, players) }
    suspend fun setSetupStep(step: String) = perform { repository.setSetupStep(step) }
    suspend fun saveDrafts(gameId: String, prefix: String, values: Map<String, String>) { repository.saveDrafts(gameId, prefix, values) }
    suspend fun clearDrafts(gameId: String, prefix: String) { repository.clearDrafts(gameId, prefix) }
    suspend fun chooseDefault(id: String) = perform { repository.selectDefault(id) }
    suspend fun chooseBlank(id: String, cards: List<CardDraft>) = perform { repository.selectBlank(id, cards) }
    suspend fun chooseVersion(id: String, versionId: String) = perform { repository.selectVersion(id, versionId) }
    suspend fun saveVersion(name: String, cards: List<CardDraft>, existingId: String? = null) = perform { repository.createVersion(name, cards, existingId) }
    suspend fun versionCards(id: String) = repository.versionCards(id)
    suspend fun deleteVersion(id: String) = perform { repository.deleteVersion(id) }
    suspend fun saveHand(gameId: String, playerId: String, ids: Set<String>, ready: Boolean) = perform { repository.saveInitialHand(gameId, playerId, ids, ready) }
    suspend fun recordTurn(gameId: String, guesserId: String, action: String, cards: List<String>?, result: String?, asks: List<AskEntity>) =
        perform { repository.addTurn(gameId, guesserId, action, cards, result, asks) }
    suspend fun recordTurnWithAccusation(gameId: String, guesserId: String, action: String, cards: List<String>, asks: List<AskEntity>, accusationCards: List<String>, result: String) =
        perform { repository.addTurnWithFollowUp(gameId, guesserId, action, cards, asks, accusationCards to result) }
    suspend fun editTurn(gameId: String, turn: Int, guesserId: String, action: String, cards: List<String>?, result: String?, asks: List<AskEntity>, followUp: Pair<List<String>, String>?) =
        perform { repository.editTurn(gameId, turn, guesserId, action, cards, result, asks, followUp) }
    suspend fun deleteTurns(gameId: String, turns: Set<Int>) = perform { repository.deleteTurns(gameId, turns) }
    suspend fun saveNote(gameId: String, playerId: String, cardId: String, text: String, noteId: String? = null) =
        perform { repository.saveNote(gameId, playerId, cardId, text, noteId) }
    suspend fun deleteNote(id: String) = perform { repository.deleteNote(id) }
    suspend fun saveAppearance(customization: CellCustomizationEntity?): Boolean {
        if (customization == null) return false
        return perform { repository.saveCustomization(customization) }
    }
    suspend fun clearAppearance(gameId: String, playerId: String, cardId: String) = perform { repository.removeCustomization(gameId, playerId, cardId) }
    suspend fun acknowledgeAppearance(gameId: String, playerId: String, cardId: String, icon: String?, color: String?, status: String?) =
        perform { repository.saveCustomization(CellCustomizationEntity(gameId, playerId, cardId, icon, color, status)) }
    suspend fun revertAllAppearance(gameId: String) = perform { repository.resetCustomizations(gameId) }

    private suspend fun refreshAndWait() {
        val snapshot = repository.snapshot()
        val inference = if (snapshot.game != null && snapshot.cards.isNotEmpty()) {
            inferenceEngine.rebuild(snapshot.players, snapshot.cards, snapshot.hands, snapshot.actions, snapshot.asks)
        } else InferenceResult(emptyMap(), emptyList(), emptySet(), null)
        mutableState.value = AppUiState(snapshot, inference, false)
    }
}
