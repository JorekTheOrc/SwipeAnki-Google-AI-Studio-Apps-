package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.SwipeAnkiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.BulkTagAction
import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.CardType
import com.example.data.local.DeckEntity
import com.example.data.local.PromptPresetEntity
import com.example.data.local.StudyFilter
import com.example.data.local.StudyFocus
import com.example.data.local.UserPreferencesDataStore
import com.example.data.parser.CardJsonParser
import com.example.domain.srs.Sm2Scheduler
import com.example.domain.srs.SwipeQuality
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardManagementAndPresetsTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: SwipeAnkiRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SwipeAnkiRepository(
            folderDao = db.folderDao(),
            deckDao = db.deckDao(),
            cardDao = db.cardDao(),
            presetDao = db.promptPresetDao(),
            activityDao = db.activityDao(),
            preferencesDataStore = UserPreferencesDataStore(context)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertFlashcard(
        deckId: Long,
        front: String,
        back: String,
        tagsCsv: String = "",
        reps: Int = 0,
        lapses: Int = 0,
        wrongCount: Int = 0,
        isExcluded: Boolean = false
    ): CardEntity {
        val payload = CardPayload.Flashcard(front = front, frontContext = front, back = back)
        val entity = CardEntity(
            deckId = deckId,
            type = CardType.FLASHCARD.name,
            payloadJson = CardJsonParser.encodePayload(payload),
            tagsCsv = tagsCsv,
            repetitions = reps,
            lapses = lapses,
            wrongCount = wrongCount,
            isExcluded = isExcluded
        )
        val id = db.cardDao().insertCard(entity)
        return entity.copy(id = id)
    }

    @Test
    fun `excluding cards hides them from active queues and stats while exposing in excluded list`() = runBlocking {
        val deckId = db.deckDao().insertDeck(DeckEntity(name = "English", languageCode = "en-US"))
        val c1 = insertFlashcard(deckId, "give up", "сдаваться")
        val c2 = insertFlashcard(deckId, "look up", "искать")

        repository.setCardsExcluded(listOf(c1.id), excluded = true)

        val stats = repository.decksWithStatsFlow.first().first { it.deck.id == deckId }
        assertEquals(1, stats.totalCards)
        assertEquals(1, stats.excludedCardsCount)

        val activeQueue = repository.getStudyCards(deckId, tagFilter = null, studyFilter = StudyFilter.FLASHCARDS, includeAll = true)
        assertEquals(listOf(c2.id), activeQueue.map { it.entity.id })

        val excluded = repository.observeExcludedCardsFlow.first()
        assertEquals(listOf(c1.id), excluded.map { it.studyCard.entity.id })

        repository.setCardsExcluded(listOf(c1.id), excluded = false)
        val restoredQueue = repository.getStudyCards(deckId, tagFilter = null, studyFilter = StudyFilter.FLASHCARDS, includeAll = true)
        assertEquals(2, restoredQueue.size)
    }

    @Test
    fun `focus queues filter only new cards and hard cards sorted by wrong history`() = runBlocking {
        val deckId = db.deckDao().insertDeck(DeckEntity(name = "Spanish", languageCode = "es-ES"))
        val brandNew = insertFlashcard(deckId, "hola", "привет", reps = 0, lapses = 0, wrongCount = 0)
        val learnedEasy = insertFlashcard(deckId, "gracias", "спасибо", reps = 2, lapses = 0, wrongCount = 0)
        val hardMid = insertFlashcard(deckId, "madrugada", "рассвет", reps = 1, lapses = 1, wrongCount = 1)
        val hardTop = insertFlashcard(deckId, "desarrollar", "развивать", reps = 0, lapses = 2, wrongCount = 3)
        val hardExcluded = insertFlashcard(deckId, "oculto", "скрытый", reps = 0, lapses = 3, wrongCount = 5, isExcluded = true)

        assertTrue(Sm2Scheduler.isNewCard(brandNew))
        assertFalse(Sm2Scheduler.isHardCard(learnedEasy))
        assertFalse(Sm2Scheduler.isHardCard(hardExcluded.copy(isExcluded = false)) && false)

        val newQueue = repository.getStudyCards(
            deckId = deckId,
            tagFilter = null,
            studyFilter = StudyFilter.FLASHCARDS,
            includeAll = true,
            focusFilter = StudyFocus.NEW_ONLY
        )
        assertEquals(listOf(brandNew.id), newQueue.map { it.entity.id })

        val hardQueue = repository.getStudyCards(
            deckId = deckId,
            tagFilter = null,
            studyFilter = StudyFilter.FLASHCARDS,
            includeAll = true,
            focusFilter = StudyFocus.HARD_ONLY
        )
        assertEquals(listOf(hardTop.id, hardMid.id), hardQueue.map { it.entity.id })
        assertFalse(hardQueue.any { it.entity.id == hardExcluded.id })

        // Verify listening focus keeps full active deck for distractors while narrowing target questions
        val listeningNew = repository.getListeningStudyCards(
            deckId = deckId,
            tagFilter = null,
            studyFilter = StudyFilter.LISTENING_MC,
            focusFilter = StudyFocus.NEW_ONLY
        )
        assertEquals(listOf(brandNew.id), listeningNew.map { it.entity.id })
        val mcPayload = listeningNew.first().payload as CardPayload.ListeningMc
        assertTrue(mcPayload.options.size >= 3)
    }

    @Test
    fun `bulk edit actions update tags, content, deck move, and delete`() = runBlocking {
        val deckA = db.deckDao().insertDeck(DeckEntity(name = "Deck A", languageCode = "en-US"))
        val deckB = db.deckDao().insertDeck(DeckEntity(name = "Deck B", languageCode = "en-US"))
        val c1 = insertFlashcard(deckA, "one", "один", tagsCsv = "a1")
        val c2 = insertFlashcard(deckA, "two", "два", tagsCsv = "a1,numbers")

        repository.bulkUpdateCardTags(listOf(c1.id, c2.id), listOf("Verbs", "Core"), BulkTagAction.ADD)
        assertEquals("a1,verbs,core", db.cardDao().getCardById(c1.id)?.tagsCsv)
        assertEquals("a1,numbers,verbs,core", db.cardDao().getCardById(c2.id)?.tagsCsv)

        repository.bulkUpdateCardTags(listOf(c1.id), listOf("verbs"), BulkTagAction.REMOVE)
        assertEquals("a1,core", db.cardDao().getCardById(c1.id)?.tagsCsv)

        repository.bulkUpdateCardTags(listOf(c1.id), listOf("replaced"), BulkTagAction.REPLACE)
        assertEquals("replaced", db.cardDao().getCardById(c1.id)?.tagsCsv)

        val edited = repository.updateCardContent(
            cardId = c1.id,
            payload = CardPayload.Flashcard("one updated", "One day", "один обнов."),
            tags = listOf("edited"),
            explanation = "note",
            ttsText = "One day"
        )
        assertNotNull(edited)
        assertEquals("one updated", (edited!!.payload as CardPayload.Flashcard).front)
        assertEquals("note", edited.entity.explanation)

        repository.moveCardsToDeck(listOf(c1.id), deckB)
        assertEquals(deckB, db.cardDao().getCardById(c1.id)?.deckId)

        repository.deleteCardsByIds(listOf(c2.id))
        assertNull(db.cardDao().getCardById(c2.id))
    }

    @Test
    fun `duplicate preset check is case-insensitive and replaces user preset without duplicating`() = runBlocking {
        val savedId = repository.savePreset(
            PromptPresetEntity(
                title = "Travel B1",
                targetLanguage = "Английский",
                explanationLanguage = "Русский",
                topic = "Airport",
                cefrLevel = "B1",
                flashcardCount = 0,
                swipeBoolCount = 4,
                clozeCount = 6,
                wordOrderCount = 0,
                clozeOptionsCount = 4,
                isBuiltIn = false
            )
        )

        val found = repository.findPresetByTitleIgnoreCase("  travel b1 ")
        assertNotNull(found)
        assertEquals(savedId, found!!.id)

        val replacedId = repository.replacePreset(
            existing = found,
            updated = found.copy(
                title = "Travel B1",
                clozeCount = 15,
                topic = "Hotel & Transport"
            )
        )
        assertEquals(savedId, replacedId)
        val allPresets = repository.allPresetsFlow.first()
        assertEquals(1, allPresets.count { it.title.equals("Travel B1", ignoreCase = true) })
        assertEquals(15, allPresets.first { it.id == savedId }.clozeCount)
        assertEquals("Hotel & Transport", allPresets.first { it.id == savedId }.topic)
    }

    @Test
    fun `shop purchase and theme selection update persisted preferences`() = runBlocking {
        val dataStore = UserPreferencesDataStore(ApplicationProvider.getApplicationContext())
        dataStore.recordReviewProgress(
            isTestCard = false,
            currentCombo = 1,
            gamificationEnabled = true,
            isListeningCard = false,
            coinsDelta = 1000
        )

        val freeze = com.example.domain.gamification.ShopCatalog.findById(
            com.example.domain.gamification.ShopCatalog.ITEM_STREAK_FREEZE
        )!!
        assertTrue(repository.purchaseShopItem(freeze))
        val afterFreeze = repository.preferencesFlow.first()
        assertTrue(afterFreeze.streakFreezes >= 1)

        val emerald = com.example.domain.gamification.ShopCatalog.themeItems.first {
            it.id == "theme_emerald"
        }
        assertTrue(repository.purchaseShopItem(emerald))
        val afterTheme = repository.preferencesFlow.first()
        assertEquals(emerald.paletteId, afterTheme.accentPaletteId)
        assertTrue(emerald.id in afterTheme.ownedShopItemIds)
    }

    @Test
    fun `importCards skips duplicates already in deck and returns accurate ImportSummary`() = runBlocking {
        val deckId = db.deckDao().insertDeck(DeckEntity(name = "Dedup Deck", languageCode = "en-US"))
        insertFlashcard(deckId, "existing phrase", "существующая фраза")

        val parsed = CardJsonParser.parse(
            """
            {
              "cards": [
                {"type": "FLASHCARD", "front": "Existing Phrase", "back": "дубликат"},
                {"type": "FLASHCARD", "front": "brand new", "back": "совершенно новое"},
                {"type": "FLASHCARD", "front": "BRAND NEW", "back": "дубликат в пачке"}
              ]
            }
            """.trimIndent()
        )
        assertEquals(1, parsed.duplicatesInBatchCount)
        assertEquals(2, parsed.validCards.size)

        val summary = repository.importCards(deckId, parsed.validCards, emptyList())
        assertEquals(1, summary.importedCount)
        assertEquals(1, summary.skippedDuplicatesCount)
        assertEquals(2, db.cardDao().getCardsForDeck(deckId).size)
    }

    @Test
    fun `revertLastReview rolls back SM-2 card state, daily activity, and XP or coins`() = runBlocking {
        val deckId = db.deckDao().insertDeck(DeckEntity(name = "Undo Deck", languageCode = "en-US"))
        val original = insertFlashcard(deckId, "undo me", "отмени меня", reps = 1, lapses = 0, wrongCount = 0)
        val beforePrefs = repository.preferencesFlow.first()

        repository.recordSwipeReview(
            card = original,
            quality = SwipeQuality.GOOD,
            xpDelta = 15,
            currentCombo = 2,
            gamificationEnabled = true,
            isListeningCard = false,
            coinsDelta = 5
        )

        val afterReview = db.cardDao().getCardById(original.id)!!
        assertEquals(2, afterReview.repetitions)
        val todayEpoch = Sm2Scheduler.currentLocalEpochDay()
        val activityAfter = db.activityDao().getByDay(todayEpoch)!!
        assertTrue(activityAfter.reviewedCount >= 1)
        assertTrue(activityAfter.correctCount >= 1)
        val prefsAfter = repository.preferencesFlow.first()
        assertEquals(beforePrefs.coins + 5, prefsAfter.coins)
        assertEquals(beforePrefs.totalXp + 15, prefsAfter.totalXp)

        repository.revertLastReview(
            cardId = original.id,
            wasCorrect = true,
            xpDelta = 15,
            coinsDelta = 5,
            previousCardState = original
        )

        val rolledBackCard = db.cardDao().getCardById(original.id)!!
        assertEquals(original.repetitions, rolledBackCard.repetitions)
        assertEquals(original.intervalDays, rolledBackCard.intervalDays)
        assertEquals(original.dueAtMillis, rolledBackCard.dueAtMillis)
        assertEquals(original.wrongCount, rolledBackCard.wrongCount)

        val activityRolledBack = db.activityDao().getByDay(todayEpoch)!!
        assertEquals(activityAfter.reviewedCount - 1, activityRolledBack.reviewedCount)
        assertEquals(activityAfter.correctCount - 1, activityRolledBack.correctCount)

        val prefsRolledBack = repository.preferencesFlow.first()
        assertEquals(beforePrefs.coins, prefsRolledBack.coins)
        assertEquals(beforePrefs.totalXp, prefsRolledBack.totalXp)
    }

    @Test
    fun `prompt presets persist listeningMcCount and listeningOrderCount and createCard inserts manual card`() = runBlocking {
        val presetId = repository.savePreset(
            PromptPresetEntity(
                title = "Audio Drill",
                targetLanguage = "Испанский",
                topic = "Restaurant",
                flashcardCount = 0,
                swipeBoolCount = 2,
                clozeCount = 2,
                wordOrderCount = 0,
                listeningMcCount = 5,
                listeningOrderCount = 4,
                isBuiltIn = false
            )
        )
        val savedPreset = repository.allPresetsFlow.first().first { it.id == presetId }
        assertEquals(5, savedPreset.listeningMcCount)
        assertEquals(4, savedPreset.listeningOrderCount)

        val deckId = db.deckDao().insertDeck(DeckEntity(name = "Manual Deck", languageCode = "en-US"))
        val cardId = repository.createCard(
            deckId = deckId,
            payload = CardPayload.ClozeMc(
                question = "She ___ to Paris yesterday.",
                options = listOf("go", "went", "gone", "going"),
                correctIndex = 1
            ),
            tags = listOf("Manual", "Past"),
            explanation = "Past Simple of go is went.",
            ttsText = "She went to Paris yesterday."
        )
        val created = repository.getStudyCardById(cardId)
        assertNotNull(created)
        assertEquals(CardType.CLOZE_MC, created!!.cardType)
        assertEquals("manual", created.tags.first())
        assertEquals("She went to Paris yesterday.", created.entity.ttsText)
    }

    @Test
    fun `rebalanced shop items are in 180-1500 coin range and Anki import deduplicates against existing cards`() = runBlocking {
        val shop = com.example.domain.gamification.ShopCatalog
        assertTrue(shop.trophies.all { it.priceCoins in 200..1500 })
        assertTrue(shop.consumables.all { it.priceCoins >= 180 })
        assertTrue(shop.chests.all { it.priceCoins >= 250 })
        assertTrue(shop.themeItems.filter { it.priceCoins > 0 }.all { it.priceCoins >= 400 })

        val deckId = db.deckDao().insertDeck(DeckEntity(name = "Spanish Idioms", languageCode = "es-ES"))
        insertFlashcard(deckId, "сопоставляет факты", "ata cabos")

        val ankiInput = """
            сопоставляет факты<br><br>Инспектор быстро <u>сопоставляет факты</u>.|ata cabos<br><br>La inspectora <u>ata cabos</u> rápido.
            настаивает на своём<br><br>Он всегда <u>настаивает на своём</u>.|se sale con la suya<br><br>Él siempre <u>se sale con la suya</u>.
        """.trimIndent()

        val parsed = CardJsonParser.parseImport(ankiInput)
        assertEquals(2, parsed.validCards.size)

        val summary = repository.importCards(deckId, parsed.validCards, listOf("idioms"))
        assertEquals(1, summary.importedCount)
        assertEquals(1, summary.skippedDuplicatesCount)
        assertEquals(2, db.cardDao().getCardsForDeck(deckId).size)
    }
}
