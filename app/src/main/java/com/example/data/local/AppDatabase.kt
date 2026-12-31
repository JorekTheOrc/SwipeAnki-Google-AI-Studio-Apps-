package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FolderEntity::class,
        DeckEntity::class,
        CardEntity::class,
        PromptPresetEntity::class,
        DailyActivityEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun deckDao(): DeckDao
    abstract fun cardDao(): CardDao
    abstract fun promptPresetDao(): PromptPresetDao
    abstract fun activityDao(): ActivityDao

    suspend fun seedIfEmpty() {
        if (deckDao().getDeckCount() == 0) {
            val englishId = deckDao().insertDeck(SeedData.englishDeck())
            cardDao().insertCards(SeedData.englishCards(englishId))

            val spanishId = deckDao().insertDeck(SeedData.spanishDeck())
            cardDao().insertCards(SeedData.spanishCards(spanishId))
        }
        if (promptPresetDao().getPresetCount() == 0) {
            promptPresetDao().insertPresets(SeedData.builtInPresets())
        }
    }

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `folders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)"
                )
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `folderId` INTEGER DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_decks_folderId` ON `decks` (`folderId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `isExcluded` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `wrongCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_isExcluded` ON `cards` (`isExcluded`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `prompt_presets` ADD COLUMN `listeningMcCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `prompt_presets` ADD COLUMN `listeningOrderCount` INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "swipeanki.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
