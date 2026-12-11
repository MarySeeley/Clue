package com.example.clue.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clue.domain.CandidateStatus
import com.example.clue.domain.CellKey
import com.example.clue.domain.InferenceEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClueRepositoryInferenceTest {
    private lateinit var database: ClueDatabase
    private lateinit var repository: ClueRepository
    private val gameId = "test-game"

    @Before fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ClueDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ClueRepository(database, context)
        val dao = database.clueDao()
        dao.putGame(GameEntity(gameId, startedAt = 1L, setupStep = "ready"))
        dao.putPlayers(listOf(
            PlayerEntity("p0", gameId, "Local", 0, isLocal = true),
            PlayerEntity("p1", gameId, "Other", 1)
        ))
        val cards = listOf(
            GameCardEntity(gameId, "s0", "SUSPECT", "Suspect 0", 0),
            GameCardEntity(gameId, "s1", "SUSPECT", "Suspect 1", 1),
            GameCardEntity(gameId, "w0", "WEAPON", "Weapon 0", 0),
            GameCardEntity(gameId, "w1", "WEAPON", "Weapon 1", 1),
            GameCardEntity(gameId, "r0", "ROOM", "Room 0", 0),
            GameCardEntity(gameId, "r1", "ROOM", "Room 1", 1)
        )
        dao.putCards(cards.map { CardEntity(it.cardId, it.type) })
        dao.putGameCards(cards)
    }

    @After fun close() { if (::database.isInitialized) database.close() }

    @Test fun savingEditingAndDeletingTurnRebuildsInferenceFromPersistedSnapshot() = runBlocking {
        repository.addTurn(
            gameId, "p0", "guess", listOf("s0", "w0", "r0"), null,
            listOf(AskEntity("temp", "temp", "p1", 0, "shown", "w0", 1L))
        )
        val saved = repository.snapshot()
        assertEquals(1, saved.actions.size)
        assertEquals("w0", saved.asks.single().shownCardId)
        assertStatus(saved, "p1", "w0", CandidateStatus.KNOWN)

        repository.editTurn(
            gameId, 1, "p0", "guess", listOf("s1", "w1", "r1"), null,
            listOf(AskEntity("temp-edit", "temp-edit", "p1", 0, "none", null, 1L)), null
        )
        val edited = repository.snapshot()
        assertEquals(listOf("s1", "w1", "r1"), listOf(edited.actions.single().suspectId, edited.actions.single().weaponId, edited.actions.single().roomId))
        assertEquals("none", edited.asks.single().response)
        assertStatus(edited, "p1", "w0", CandidateStatus.POSSIBLE)
        assertStatus(edited, "p1", "s1", CandidateStatus.EXCLUDED)

        repository.deleteTurns(gameId, setOf(1))
        val deleted = repository.snapshot()
        assertTrue(deleted.actions.isEmpty())
        assertTrue(deleted.asks.isEmpty())
        assertStatus(deleted, "p1", "s1", CandidateStatus.POSSIBLE)
        assertStatus(deleted, "p1", "w0", CandidateStatus.POSSIBLE)
    }

    private fun assertStatus(snapshot: GameSnapshot, playerId: String, cardId: String, expected: CandidateStatus) {
        val result = InferenceEngine().rebuild(snapshot.players, snapshot.cards, snapshot.hands, snapshot.actions, snapshot.asks)
        assertEquals("$playerId / $cardId", expected, result.cells.getValue(CellKey(playerId, cardId)).status)
    }
}
