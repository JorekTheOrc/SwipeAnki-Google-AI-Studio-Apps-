package com.example

import com.example.data.local.CardEntity
import com.example.data.local.CardType
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DailyQuestProgress
import com.example.data.local.StudyFilter
import com.example.domain.prompt.GeneratorMode
import com.example.domain.prompt.PromptBuilder
import com.example.domain.prompt.PromptConfig
import com.example.domain.srs.Sm2Scheduler
import com.example.domain.srs.SwipeQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2SchedulerTest {

    private fun sampleCard(
        reps: Int = 0,
        interval: Int = 0,
        ease: Float = 2.5f,
        lapses: Int = 0
    ) = CardEntity(
        id = 1L,
        deckId = 1L,
        type = "FLASHCARD",
        payloadJson = "{}",
        repetitions = reps,
        intervalDays = interval,
        easeFactor = ease,
        lapses = lapses
    )

    @Test
    fun `good swipe progresses intervals 1 then 6 then scaled by ease`() {
        val now = 1_000_000_000L

        val first = Sm2Scheduler.applySwipe(sampleCard(), SwipeQuality.GOOD, now)
        assertFalse(first.shouldRequeueInSession)
        assertEquals(1, first.updatedCard.repetitions)
        assertEquals(1, first.updatedCard.intervalDays)
        assertEquals(2.55f, first.updatedCard.easeFactor, 0.001f)

        val second = Sm2Scheduler.applySwipe(first.updatedCard, SwipeQuality.GOOD, now)
        assertEquals(2, second.updatedCard.repetitions)
        assertEquals(6, second.updatedCard.intervalDays)

        val third = Sm2Scheduler.applySwipe(second.updatedCard, SwipeQuality.GOOD, now)
        assertEquals(3, third.updatedCard.repetitions)
        assertEquals(16, third.updatedCard.intervalDays)
    }

    @Test
    fun `again swipe resets repetitions, increments lapses, clamps ease, and requeues`() {
        val now = 1_000_000_000L
        val card = sampleCard(reps = 3, interval = 15, ease = 1.4f, lapses = 1)

        val result = Sm2Scheduler.applySwipe(card, SwipeQuality.AGAIN, now)
        assertTrue(result.shouldRequeueInSession)
        assertEquals(0, result.updatedCard.repetitions)
        assertEquals(0, result.updatedCard.intervalDays)
        assertEquals(2, result.updatedCard.lapses)
        assertEquals(1.3f, result.updatedCard.easeFactor, 0.001f)
        assertEquals(now, result.updatedCard.dueAtMillis)
    }

    @Test
    fun `calculates streak accurately across consecutive days`() {
        val today = 20_000L
        val activities = listOf(
            DailyActivityEntity(today - 3, reviewedCount = 5, correctCount = 4),
            DailyActivityEntity(today - 2, reviewedCount = 10, correctCount = 9),
            DailyActivityEntity(today - 1, reviewedCount = 7, correctCount = 6),
            DailyActivityEntity(today, reviewedCount = 3, correctCount = 3)
        )
        assertEquals(4, Sm2Scheduler.calculateStreak(activities, today))
    }

    @Test
    fun `computes xp combo multipliers, coins, quests, and achievements`() {
        assertEquals(10, Sm2Scheduler.computeXpGain(true, 1))
        assertEquals(20, Sm2Scheduler.computeXpGain(true, 3))
        assertEquals(30, Sm2Scheduler.computeXpGain(true, 6))
        assertEquals(2, Sm2Scheduler.computeXpGain(false, 5))

        assertEquals(5, Sm2Scheduler.computeCoinsGain(true, 1))
        assertEquals(10, Sm2Scheduler.computeCoinsGain(true, 3))
        assertEquals(15, Sm2Scheduler.computeCoinsGain(true, 6))
        assertEquals(0, Sm2Scheduler.computeCoinsGain(false, 5))

        val progress = Sm2Scheduler.computeLevelProgress(340)
        assertEquals(3, progress.level)
        assertEquals(40, progress.xpInCurrentLevel)

        val quests = Sm2Scheduler.buildDailyQuests(
            DailyQuestProgress(reviewedToday = 15, bestStreakToday = 4, flawlessSessionsToday = 1)
        )
        assertTrue(quests[0].completed)
        assertFalse(quests[1].completed)
        assertTrue(quests[2].completed)

        val achievements = Sm2Scheduler.buildAchievements(
            totalReviews = 12,
            bestComboEver = 10,
            streakDays = 3,
            learnedCards = 50,
            totalTestsCompleted = 10,
            level = 5,
            listeningTestsCompleted = 15,
            perfectSessionsCompleted = 3,
            trophiesOwned = 3,
            chestsOpened = 3
        )
        assertEquals(12, achievements.size)
        assertTrue(achievements.first { it.id == "first_step" }.unlocked)
        assertTrue(achievements.first { it.id == "sniper" }.unlocked)
        assertFalse(achievements.first { it.id == "sniper_pro" }.unlocked)
        assertFalse(achievements.first { it.id == "fire_week" }.unlocked)
        assertFalse(achievements.first { it.id == "marathon" }.unlocked)
        assertTrue(achievements.first { it.id == "scholar" }.unlocked)
        assertFalse(achievements.first { it.id == "tester" }.unlocked)
        assertTrue(achievements.first { it.id == "listener" }.unlocked)
        assertTrue(achievements.first { it.id == "perfectionist" }.unlocked)
        assertTrue(achievements.first { it.id == "collector" }.unlocked)
        assertTrue(achievements.first { it.id == "lucky" }.unlocked)
        assertTrue(achievements.first { it.id == "veteran" }.unlocked)
    }

    @Test
    fun `study filters and prompt distribution behave accurately`() {
        assertTrue(StudyFilter.FLASHCARDS.matches(CardType.FLASHCARD.name))
        assertFalse(StudyFilter.FLASHCARDS.matches(CardType.CLOZE_MC.name))
        assertFalse(StudyFilter.FLASHCARDS.isTestMode)
        assertTrue(StudyFilter.TESTS_ALL.matches(CardType.CLOZE_MC.name))
        assertFalse(StudyFilter.TESTS_ALL.matches(CardType.FLASHCARD.name))
        assertTrue(StudyFilter.WORD_ORDER.matches(CardType.WORD_ORDER.name))
        assertTrue(StudyFilter.LISTENING_MC.isTestMode)
        assertTrue(StudyFilter.LISTENING_ORDER.isTestMode)
        assertTrue(StudyFilter.LISTENING_MC.isListeningMode)
        assertTrue(StudyFilter.LISTENING_ORDER.isListeningMode)
        assertFalse(StudyFilter.WORD_ORDER.isListeningMode)

        val cfg = PromptConfig(
            mode = GeneratorMode.TESTS,
            selectedTestTypes = setOf(CardType.SWIPE_BOOL, CardType.CLOZE_MC),
            totalCount = 10
        )
        val dist = cfg.distributeCounts()
        assertEquals(5, dist[CardType.SWIPE_BOOL])
        assertEquals(5, dist[CardType.CLOZE_MC])
        assertFalse(dist.containsKey(CardType.FLASHCARD))

        val prompt = PromptBuilder.buildPrompt(cfg)
        assertTrue(prompt.contains("SWIPE_BOOL"))
        assertTrue(prompt.contains("CLOZE_MC"))
        assertFalse(prompt.contains(""""type": "FLASHCARD""""))

        val listeningPrompt = PromptBuilder.buildPrompt(
            PromptConfig(
                mode = GeneratorMode.TESTS,
                selectedTestTypes = setOf(CardType.LISTENING_MC, CardType.LISTENING_ORDER),
                totalCount = 10
            )
        )
        assertTrue(listeningPrompt.contains("LISTENING_MC"))
        assertTrue(listeningPrompt.contains("LISTENING_ORDER"))
    }

    @Test
    fun `detects turkish and auto tts scripts and distributes 50 cards`() {
        assertEquals("tr-TR", PromptBuilder.detectLanguageCode("Турецкий (Türkçe)"))
        assertEquals("auto", PromptBuilder.detectLanguageCode("Автоопределение"))
        assertEquals("pl-PL", PromptBuilder.detectLanguageCode("Польский"))

        assertEquals("tr-TR", com.example.domain.tts.TtsManager.detectLanguageFromText("Teşekkür ederim, günaydın!"))
        assertEquals("ru-RU", com.example.domain.tts.TtsManager.detectLanguageFromText("Привет, как дела?"))
        assertEquals("ja-JP", com.example.domain.tts.TtsManager.detectLanguageFromText("おはようございます"))
        assertEquals("ko-KR", com.example.domain.tts.TtsManager.detectLanguageFromText("안녕하세요"))
        assertEquals("es-ES", com.example.domain.tts.TtsManager.detectLanguageFromText("¿Dónde está el baño?"))
        assertEquals("en-US", com.example.domain.tts.TtsManager.detectLanguageFromText("Good morning!"))

        val largeCfg = PromptConfig(
            mode = GeneratorMode.TESTS,
            selectedTestTypes = setOf(CardType.SWIPE_BOOL, CardType.CLOZE_MC),
            totalCount = 50,
            clozeOptionsCount = 6
        )
        val dist = largeCfg.distributeCounts()
        assertEquals(25, dist[CardType.SWIPE_BOOL])
        assertEquals(25, dist[CardType.CLOZE_MC])
        val largePrompt = PromptBuilder.buildPrompt(largeCfg)
        assertTrue(largePrompt.contains("ровно 6 варианта"))
    }

    @Test
    fun `tracks wrongCount on AGAIN swipe and identifies new vs hard cards`() {
        val now = 1_000_000_000L
        val fresh = sampleCard(reps = 0, interval = 0, lapses = 0)
        assertTrue(Sm2Scheduler.isNewCard(fresh))
        assertFalse(Sm2Scheduler.isHardCard(fresh))
        assertEquals(0, Sm2Scheduler.hardScore(fresh))

        val failedOnce = Sm2Scheduler.applySwipe(fresh, SwipeQuality.AGAIN, now).updatedCard
        assertEquals(1, failedOnce.wrongCount)
        assertEquals(1, failedOnce.lapses)
        assertTrue(Sm2Scheduler.isHardCard(failedOnce))
        assertFalse(Sm2Scheduler.isNewCard(failedOnce))
        assertEquals(3, Sm2Scheduler.hardScore(failedOnce))

        val failedTwice = Sm2Scheduler.applySwipe(failedOnce, SwipeQuality.AGAIN, now).updatedCard
        assertEquals(2, failedTwice.wrongCount)
        assertEquals(2, failedTwice.lapses)
        assertEquals(6, Sm2Scheduler.hardScore(failedTwice))

        assertEquals(com.example.data.local.StudyFocus.NEW_ONLY, com.example.data.local.StudyFocus.fromKey("NEW_ONLY"))
        assertEquals(com.example.data.local.StudyFocus.HARD_ONLY, com.example.data.local.StudyFocus.fromKey("HARD_ONLY"))
        assertEquals(com.example.data.local.StudyFocus.DEFAULT, com.example.data.local.StudyFocus.fromKey("unknown"))
    }
}
