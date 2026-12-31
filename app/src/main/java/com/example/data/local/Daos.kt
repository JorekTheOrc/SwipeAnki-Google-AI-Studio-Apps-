package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY createdAtMillis DESC, id DESC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Delete
    suspend fun deleteFolder(folder: FolderEntity)
}

@Dao
interface DeckDao {
    @Query("SELECT * FROM decks ORDER BY createdAtMillis DESC, id DESC")
    fun observeAllDecks(): Flow<List<DeckEntity>>

    @Query("UPDATE decks SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromDecks(folderId: Long)

    @Query("UPDATE decks SET folderId = :folderId WHERE id = :deckId")
    suspend fun moveDeckToFolder(deckId: Long, folderId: Long?)

    @Query("SELECT * FROM decks WHERE id = :deckId LIMIT 1")
    suspend fun getDeckById(deckId: Long): DeckEntity?

    @Query("SELECT COUNT(*) FROM decks")
    suspend fun getDeckCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: DeckEntity): Long

    @Update
    suspend fun updateDeck(deck: DeckEntity)

    @Delete
    suspend fun deleteDeck(deck: DeckEntity)
}

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY createdAtMillis ASC")
    fun observeAllCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE isExcluded = 1 ORDER BY createdAtMillis DESC, id DESC")
    fun observeExcludedCards(): Flow<List<CardEntity>>

    @Query("SELECT COUNT(*) FROM cards WHERE isExcluded = 1")
    fun observeExcludedCardsCount(): Flow<Int>

    @Query("SELECT * FROM cards WHERE deckId = :deckId ORDER BY createdAtMillis ASC, id ASC")
    fun observeCardsForDeck(deckId: Long): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE id = :cardId LIMIT 1")
    suspend fun getCardById(cardId: Long): CardEntity?

    @Query("SELECT * FROM cards WHERE id IN (:cardIds)")
    suspend fun getCardsByIds(cardIds: List<Long>): List<CardEntity>

    @Query("SELECT * FROM cards WHERE deckId = :deckId AND isExcluded = 0 ORDER BY dueAtMillis ASC, id ASC")
    suspend fun getCardsForDeck(deckId: Long): List<CardEntity>

    @Query("SELECT * FROM cards WHERE deckId = :deckId AND isExcluded = 0 AND dueAtMillis <= :nowMillis ORDER BY dueAtMillis ASC, id ASC")
    suspend fun getDueCardsForDeck(deckId: Long, nowMillis: Long): List<CardEntity>

    @Query("SELECT COUNT(*) FROM cards WHERE isExcluded = 0 AND repetitions >= 1")
    fun observeLearnedCardsCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cards WHERE isExcluded = 0")
    fun observeTotalCardsCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: CardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<CardEntity>)

    @Update
    suspend fun updateCard(card: CardEntity)

    @Update
    suspend fun updateCards(cards: List<CardEntity>)

    @Query("UPDATE cards SET isExcluded = :excluded WHERE id IN (:cardIds)")
    suspend fun setCardsExcluded(cardIds: List<Long>, excluded: Boolean)

    @Query("UPDATE cards SET deckId = :targetDeckId WHERE id = :cardId")
    suspend fun moveCardToDeck(cardId: Long, targetDeckId: Long)

    @Query("UPDATE cards SET deckId = :targetDeckId WHERE id IN (:cardIds)")
    suspend fun moveCardsToDeck(cardIds: List<Long>, targetDeckId: Long)

    @Query("DELETE FROM cards WHERE id IN (:cardIds)")
    suspend fun deleteCardsByIds(cardIds: List<Long>)

    @Delete
    suspend fun deleteCard(card: CardEntity)
}

@Dao
interface PromptPresetDao {
    @Query("SELECT * FROM prompt_presets ORDER BY isBuiltIn ASC, id DESC")
    fun observeAllPresets(): Flow<List<PromptPresetEntity>>

    @Query("SELECT * FROM prompt_presets WHERE LOWER(TRIM(title)) = LOWER(TRIM(:title)) ORDER BY isBuiltIn ASC, id DESC LIMIT 1")
    suspend fun findPresetByTitleIgnoreCase(title: String): PromptPresetEntity?

    @Query("SELECT COUNT(*) FROM prompt_presets")
    suspend fun getPresetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: PromptPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<PromptPresetEntity>)

    @Update
    suspend fun updatePreset(preset: PromptPresetEntity)

    @Delete
    suspend fun deletePreset(preset: PromptPresetEntity)
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM daily_activity ORDER BY dateEpochDay ASC")
    fun observeAllActivity(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity WHERE dateEpochDay = :epochDay LIMIT 1")
    suspend fun getByDay(epochDay: Long): DailyActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(activity: DailyActivityEntity)
}
