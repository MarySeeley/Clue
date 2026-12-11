package com.example.clue.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey val id: String,
    val name: String = "My Clue Game",
    @ColumnInfo(name = "variation_source") val variationSource: String? = null,
    @ColumnInfo(name = "variation_name") val variationName: String? = null,
    @ColumnInfo(name = "saved_variation_id") val savedVariationId: String? = null,
    val variant: String = "standard",
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "setup_step") val setupStep: String = "players"
)

@Entity(
    tableName = "players",
    indices = [Index(value = ["game_id", "seat_order"], unique = true)]
)
data class PlayerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "game_id") val gameId: String,
    val name: String,
    @ColumnInfo(name = "seat_order") val seatOrder: Int,
    @ColumnInfo(name = "character_name") val characterName: String? = null,
    @ColumnInfo(name = "is_local") val isLocal: Boolean = false
)

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey val id: String,
    val type: String
)

@Entity(
    tableName = "saved_variations",
    indices = [Index(value = ["name"])]
)
data class SavedVariationEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(
    tableName = "variation_cards",
    primaryKeys = ["variation_id", "card_id"],
    indices = [Index(value = ["variation_id", "type", "card_index"], unique = true)]
)
data class VariationCardEntity(
    @ColumnInfo(name = "variation_id") val variationId: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    val type: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "card_index") val cardIndex: Int
)

@Entity(
    tableName = "game_cards",
    primaryKeys = ["game_id", "card_id"],
    indices = [Index(value = ["game_id", "type", "card_index"], unique = true)]
)
data class GameCardEntity(
    @ColumnInfo(name = "game_id") val gameId: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    val type: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "card_index") val cardIndex: Int
)

@Entity(
    tableName = "player_hands",
    primaryKeys = ["game_id", "player_id", "card_id"]
)
data class PlayerHandEntity(
    @ColumnInfo(name = "game_id") val gameId: String,
    @ColumnInfo(name = "player_id") val playerId: String,
    @ColumnInfo(name = "card_id") val cardId: String
)

@Entity(
    tableName = "guesses",
    indices = [
        Index(value = ["game_id", "turn_number", "action_index"], unique = true),
        Index(value = ["game_id", "turn_number"])
    ]
)
data class GuessEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "game_id") val gameId: String,
    @ColumnInfo(name = "turn_number") val turnNumber: Int,
    @ColumnInfo(name = "action_index") val actionIndex: Int,
    @ColumnInfo(name = "guesser_id") val guesserId: String,
    @ColumnInfo(name = "suspect_id") val suspectId: String? = null,
    @ColumnInfo(name = "weapon_id") val weaponId: String? = null,
    @ColumnInfo(name = "room_id") val roomId: String? = null,
    @ColumnInfo(name = "action_type") val actionType: String,
    @ColumnInfo(name = "accusation_result") val accusationResult: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "corrected_at") val correctedAt: Long? = null,
    @ColumnInfo(name = "correction_note") val correctionNote: String? = null
)

@Entity(tableName = "asks", indices = [Index(value = ["guess_id", "asked_index"], unique = true)])
data class AskEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "guess_id") val guessId: String,
    @ColumnInfo(name = "asked_player_id") val askedPlayerId: String,
    @ColumnInfo(name = "asked_index") val askedIndex: Int,
    val response: String,
    @ColumnInfo(name = "shown_card_id") val shownCardId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(
    tableName = "cell_customizations",
    primaryKeys = ["game_id", "player_id", "card_id"]
)
data class CellCustomizationEntity(
    @ColumnInfo(name = "game_id") val gameId: String,
    @ColumnInfo(name = "player_id") val playerId: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    val icon: String? = null,
    @ColumnInfo(name = "background_color") val backgroundColor: String? = null,
    @ColumnInfo(name = "confirmed_prompt_status") val confirmedPromptStatus: String? = null
)

@Entity(
    tableName = "cell_notes",
    indices = [Index(value = ["game_id", "turn_number", "entered_at"])]
)
data class CellNoteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "game_id") val gameId: String,
    @ColumnInfo(name = "player_id") val playerId: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    val text: String,
    @ColumnInfo(name = "turn_number") val turnNumber: Int,
    @ColumnInfo(name = "entered_at") val enteredAt: Long
)

@Entity(tableName = "setup_drafts", primaryKeys = ["game_id", "key"])
data class SetupDraftEntity(
    @ColumnInfo(name = "game_id") val gameId: String,
    val key: String,
    val value: String
)
