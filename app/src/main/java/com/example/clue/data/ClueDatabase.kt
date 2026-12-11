package com.example.clue.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ClueDao {
    @Query("SELECT * FROM games LIMIT 1") suspend fun game(): GameEntity?
    @Query("SELECT * FROM games LIMIT 1") fun observeGame(): Flow<GameEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGame(game: GameEntity)
    @Query("DELETE FROM games") suspend fun clearGame()
    @Query("DELETE FROM asks WHERE guess_id IN (SELECT id FROM guesses WHERE game_id = :gameId)") suspend fun clearAsks(gameId: String)
    @Query("DELETE FROM guesses WHERE game_id = :gameId") suspend fun clearGuesses(gameId: String)
    @Query("DELETE FROM cell_notes WHERE game_id = :gameId") suspend fun clearNotes(gameId: String)
    @Query("DELETE FROM cell_customizations WHERE game_id = :gameId") suspend fun clearGameCustomizations(gameId: String)
    @Query("DELETE FROM setup_drafts WHERE game_id = :gameId") suspend fun clearSetupDrafts(gameId: String)
    @Query("DELETE FROM player_hands WHERE game_id = :gameId") suspend fun clearGameHands(gameId: String)
    @Query("DELETE FROM game_cards WHERE game_id = :gameId") suspend fun clearGameRoster(gameId: String)
    @Query("DELETE FROM players WHERE game_id = :gameId") suspend fun clearGamePlayers(gameId: String)

    @Query("SELECT * FROM players WHERE game_id = :gameId ORDER BY seat_order") suspend fun players(gameId: String): List<PlayerEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPlayers(players: List<PlayerEntity>)
    @Query("DELETE FROM players WHERE game_id = :gameId") suspend fun clearPlayers(gameId: String)

    @Query("SELECT * FROM cards") suspend fun cards(): List<CardEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putCards(cards: List<CardEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putCard(card: CardEntity)

    @Query("SELECT * FROM saved_variations ORDER BY created_at, name") suspend fun variations(): List<SavedVariationEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putVariation(variation: SavedVariationEntity)
    @Query("DELETE FROM saved_variations WHERE id = :id") suspend fun deleteVariation(id: String)
    @Query("SELECT * FROM variation_cards WHERE variation_id = :id ORDER BY type, card_index") suspend fun variationCards(id: String): List<VariationCardEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putVariationCards(cards: List<VariationCardEntity>)
    @Query("DELETE FROM variation_cards WHERE variation_id = :id") suspend fun clearVariationCards(id: String)

    @Query("SELECT * FROM game_cards WHERE game_id = :gameId ORDER BY type, card_index") suspend fun gameCards(gameId: String): List<GameCardEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGameCards(cards: List<GameCardEntity>)
    @Query("DELETE FROM game_cards WHERE game_id = :gameId") suspend fun clearGameCards(gameId: String)

    @Query("SELECT * FROM player_hands WHERE game_id = :gameId") suspend fun hands(gameId: String): List<PlayerHandEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putHands(rows: List<PlayerHandEntity>)
    @Query("DELETE FROM player_hands WHERE game_id = :gameId AND player_id = :playerId") suspend fun clearHand(gameId: String, playerId: String)

    @Query("SELECT * FROM guesses WHERE game_id = :gameId ORDER BY turn_number, action_index") suspend fun guesses(gameId: String): List<GuessEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGuess(guess: GuessEntity)
    @Query("DELETE FROM asks WHERE guess_id IN (SELECT id FROM guesses WHERE game_id = :gameId AND turn_number = :turnNumber)") suspend fun clearTurnAsks(gameId: String, turnNumber: Int)
    @Query("DELETE FROM guesses WHERE game_id = :gameId AND turn_number = :turnNumber") suspend fun clearTurnGuesses(gameId: String, turnNumber: Int)
    @Query("DELETE FROM cell_notes WHERE game_id = :gameId AND turn_number = :turnNumber") suspend fun clearTurnNotes(gameId: String, turnNumber: Int)
    @Query("SELECT * FROM asks WHERE guess_id IN (SELECT id FROM guesses WHERE game_id = :gameId) ORDER BY guess_id, asked_index") suspend fun asks(gameId: String): List<AskEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putAsks(asks: List<AskEntity>)

    @Query("SELECT * FROM cell_notes WHERE game_id = :gameId ORDER BY turn_number, entered_at, id") suspend fun notes(gameId: String): List<CellNoteEntity>
    @Query("SELECT * FROM cell_notes WHERE game_id = :gameId AND player_id = :playerId AND card_id = :cardId ORDER BY entered_at, id") suspend fun notesForCell(gameId: String, playerId: String, cardId: String): List<CellNoteEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putNote(note: CellNoteEntity)
    @Query("DELETE FROM cell_notes WHERE id = :id") suspend fun deleteNote(id: String)

    @Query("SELECT * FROM cell_customizations WHERE game_id = :gameId") suspend fun customizations(gameId: String): List<CellCustomizationEntity>
    @Query("SELECT * FROM setup_drafts WHERE game_id = :gameId ORDER BY key") suspend fun setupDrafts(gameId: String): List<SetupDraftEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSetupDrafts(rows: List<SetupDraftEntity>)
    @Query("DELETE FROM setup_drafts WHERE game_id = :gameId AND key LIKE :prefix || '%' ") suspend fun clearSetupDrafts(gameId: String, prefix: String)
    @Query("SELECT * FROM cell_customizations WHERE game_id = :gameId AND player_id = :playerId AND card_id = :cardId LIMIT 1") suspend fun customization(gameId: String, playerId: String, cardId: String): CellCustomizationEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putCustomization(row: CellCustomizationEntity)
    @Query("DELETE FROM cell_customizations WHERE game_id = :gameId AND player_id = :playerId AND card_id = :cardId") suspend fun deleteCustomization(gameId: String, playerId: String, cardId: String)
    @Query("DELETE FROM cell_customizations WHERE game_id = :gameId") suspend fun clearCustomizations(gameId: String)

    @Transaction
    suspend fun deleteAllGameData() {
        val gameId = game()?.id ?: return
        clearAsks(gameId)
        clearGuesses(gameId)
        clearNotes(gameId)
        clearGameCustomizations(gameId)
        clearSetupDrafts(gameId)
        clearGameHands(gameId)
        clearGameRoster(gameId)
        clearGamePlayers(gameId)
        clearGame()
    }
}

@Database(
    entities = [
        GameEntity::class, PlayerEntity::class, CardEntity::class,
        SavedVariationEntity::class, VariationCardEntity::class, GameCardEntity::class,
        PlayerHandEntity::class, GuessEntity::class, AskEntity::class,
        CellCustomizationEntity::class, CellNoteEntity::class, SetupDraftEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ClueDatabase : RoomDatabase() {
    abstract fun clueDao(): ClueDao

    companion object {
        @Volatile private var instance: ClueDatabase? = null

        fun get(context: Context): ClueDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, ClueDatabase::class.java, "clue.db")
                .build()
                .also { instance = it }
        }
    }
}
