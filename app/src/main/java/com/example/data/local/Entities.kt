package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "decks",
    indices = [Index("folderId")]
)
data class DeckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val languageCode: String = "en-US",
    val tagsCsv: String = "",
    val folderId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cards",
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId"), Index("dueAtMillis"), Index("isExcluded")]
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val type: String,
    val payloadJson: String,
    val tagsCsv: String = "",
    val explanation: String = "",
    val ttsText: String = "",
    val easeFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val dueAtMillis: Long = 0L,
    val lapses: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isExcluded: Boolean = false,
    val wrongCount: Int = 0
)

@Entity(tableName = "prompt_presets")
data class PromptPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetLanguage: String,
    val explanationLanguage: String = "Русский",
    val topic: String,
    val cefrLevel: String = "B1",
    val flashcardCount: Int = 4,
    val swipeBoolCount: Int = 4,
    val clozeCount: Int = 4,
    val wordOrderCount: Int = 3,
    val listeningMcCount: Int = 0,
    val listeningOrderCount: Int = 0,
    val clozeOptionsCount: Int = 4,
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey val dateEpochDay: Long,
    val reviewedCount: Int = 0,
    val correctCount: Int = 0
)
