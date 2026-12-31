package com.example.domain.srs

import com.example.data.local.CardEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DailyQuestProgress
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class SwipeQuality {
    AGAIN,
    GOOD
}

data class Sm2UpdateResult(
    val updatedCard: CardEntity,
    val shouldRequeueInSession: Boolean
)

data class GamificationProgress(
    val level: Int,
    val xpInCurrentLevel: Int,
    val xpForNextLevel: Int,
    val progressFraction: Float
)

data class DailyQuestItem(
    val id: String,
    val title: String,
    val progress: Int,
    val target: Int,
    val rewardXp: Int,
    val completed: Boolean
) {
    val fraction: Float get() = if (target > 0) (progress.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
}

data class AchievementItem(
    val id: String,
    val title: String,
    val condition: String,
    val progressText: String,
    val unlocked: Boolean
)

object Sm2Scheduler {
    private const val DAY_MS = 86_400_000L
    private const val MIN_EASE = 1.3f
    private const val MAX_EASE = 2.8f

    const val XP_PER_LEVEL = 150
    const val BASE_XP_CORRECT = 10
    const val BASE_COINS_CORRECT = 5
    const val MAX_HEARTS = 5

    const val QUEST_REVIEW_TARGET = 15
    const val QUEST_REVIEW_REWARD_XP = 30
    const val QUEST_REVIEW_REWARD_COINS = 20
    const val QUEST_STREAK_TARGET = 5
    const val QUEST_STREAK_REWARD_XP = 25
    const val QUEST_STREAK_REWARD_COINS = 15
    const val QUEST_SESSION_TARGET = 1
    const val QUEST_SESSION_REWARD_XP = 20
    const val QUEST_SESSION_REWARD_COINS = 15

    fun applySwipe(
        card: CardEntity,
        quality: SwipeQuality,
        nowMillis: Long = System.currentTimeMillis()
    ): Sm2UpdateResult {
        return when (quality) {
            SwipeQuality.AGAIN -> {
                val updated = card.copy(
                    repetitions = 0,
                    intervalDays = 0,
                    lapses = card.lapses + 1,
                    wrongCount = card.wrongCount + 1,
                    easeFactor = max(MIN_EASE, card.easeFactor - 0.2f),
                    dueAtMillis = nowMillis
                )
                Sm2UpdateResult(updatedCard = updated, shouldRequeueInSession = true)
            }

            SwipeQuality.GOOD -> {
                val nextInterval = when (card.repetitions) {
                    0 -> 1
                    1 -> 6
                    else -> max(1, (card.intervalDays * card.easeFactor).roundToInt())
                }
                val updated = card.copy(
                    repetitions = card.repetitions + 1,
                    intervalDays = nextInterval,
                    easeFactor = min(MAX_EASE, card.easeFactor + 0.05f),
                    dueAtMillis = nowMillis + nextInterval * DAY_MS
                )
                Sm2UpdateResult(updatedCard = updated, shouldRequeueInSession = false)
            }
        }
    }

    fun isNewCard(card: CardEntity): Boolean =
        !card.isExcluded && card.repetitions == 0 && card.lapses == 0 && card.wrongCount == 0

    fun isHardCard(card: CardEntity): Boolean =
        !card.isExcluded && (card.wrongCount > 0 || card.lapses > 0)

    fun hardScore(card: CardEntity): Int = card.wrongCount * 2 + card.lapses

    fun computeXpGain(isCorrect: Boolean, comboStreak: Int): Int {
        if (!isCorrect) return 2
        val multiplier = computeComboMultiplier(comboStreak)
        return BASE_XP_CORRECT * multiplier
    }

    fun computeCoinsGain(isCorrect: Boolean, comboStreak: Int): Int {
        if (!isCorrect) return 0
        val multiplier = computeComboMultiplier(comboStreak)
        return BASE_COINS_CORRECT * multiplier
    }

    fun computeComboMultiplier(comboStreak: Int): Int = when {
        comboStreak >= 6 -> 3
        comboStreak >= 3 -> 2
        else -> 1
    }

    fun computeLevelProgress(totalXp: Int): GamificationProgress {
        val safeXp = totalXp.coerceAtLeast(0)
        val level = (safeXp / XP_PER_LEVEL) + 1
        val xpInLevel = safeXp % XP_PER_LEVEL
        return GamificationProgress(
            level = level,
            xpInCurrentLevel = xpInLevel,
            xpForNextLevel = XP_PER_LEVEL,
            progressFraction = xpInLevel.toFloat() / XP_PER_LEVEL.toFloat()
        )
    }

    fun buildDailyQuests(progress: DailyQuestProgress): List<DailyQuestItem> = listOf(
        DailyQuestItem(
            id = "quest_reviews",
            title = "Пройти 15 карточек/тестов",
            progress = progress.reviewedToday.coerceAtMost(QUEST_REVIEW_TARGET),
            target = QUEST_REVIEW_TARGET,
            rewardXp = QUEST_REVIEW_REWARD_XP,
            completed = progress.questReviewClaimed || progress.reviewedToday >= QUEST_REVIEW_TARGET
        ),
        DailyQuestItem(
            id = "quest_streak",
            title = "Серия 5 верных ответов подряд",
            progress = progress.bestStreakToday.coerceAtMost(QUEST_STREAK_TARGET),
            target = QUEST_STREAK_TARGET,
            rewardXp = QUEST_STREAK_REWARD_XP,
            completed = progress.questStreakClaimed || progress.bestStreakToday >= QUEST_STREAK_TARGET
        ),
        DailyQuestItem(
            id = "quest_session",
            title = "Сессия без потери всех сердец",
            progress = progress.flawlessSessionsToday.coerceAtMost(QUEST_SESSION_TARGET),
            target = QUEST_SESSION_TARGET,
            rewardXp = QUEST_SESSION_REWARD_XP,
            completed = progress.questSessionClaimed || progress.flawlessSessionsToday >= QUEST_SESSION_TARGET
        )
    )

    fun buildAchievements(
        totalReviews: Int,
        bestComboEver: Int,
        streakDays: Int,
        learnedCards: Int,
        totalTestsCompleted: Int,
        level: Int,
        listeningTestsCompleted: Int = 0,
        perfectSessionsCompleted: Int = 0,
        trophiesOwned: Int = 0,
        chestsOpened: Int = 0
    ): List<AchievementItem> = listOf(
        AchievementItem(
            id = "first_step",
            title = "Первый шаг",
            condition = "10 ответов",
            progressText = "${totalReviews.coerceAtMost(10)}/10",
            unlocked = totalReviews >= 10
        ),
        AchievementItem(
            id = "sniper",
            title = "Снайпер",
            condition = "Комбо 10 подряд",
            progressText = "${bestComboEver.coerceAtMost(10)}/10",
            unlocked = bestComboEver >= 10
        ),
        AchievementItem(
            id = "sniper_pro",
            title = "Безупречная серия",
            condition = "Комбо 20 подряд",
            progressText = "${bestComboEver.coerceAtMost(20)}/20",
            unlocked = bestComboEver >= 20
        ),
        AchievementItem(
            id = "fire_week",
            title = "Огненная неделя",
            condition = "Стрик 7 дней",
            progressText = "${streakDays.coerceAtMost(7)}/7",
            unlocked = streakDays >= 7
        ),
        AchievementItem(
            id = "marathon",
            title = "Марафонец",
            condition = "Стрик 30 дней",
            progressText = "${streakDays.coerceAtMost(30)}/30",
            unlocked = streakDays >= 30
        ),
        AchievementItem(
            id = "scholar",
            title = "Знаток",
            condition = "50 выученных карточек",
            progressText = "${learnedCards.coerceAtMost(50)}/50",
            unlocked = learnedCards >= 50
        ),
        AchievementItem(
            id = "tester",
            title = "Испытатель",
            condition = "Пройдено 30 тестов",
            progressText = "${totalTestsCompleted.coerceAtMost(30)}/30",
            unlocked = totalTestsCompleted >= 30
        ),
        AchievementItem(
            id = "listener",
            title = "Тонкий слух",
            condition = "15 аудио-тестов",
            progressText = "${listeningTestsCompleted.coerceAtMost(15)}/15",
            unlocked = listeningTestsCompleted >= 15
        ),
        AchievementItem(
            id = "perfectionist",
            title = "Перфекционист",
            condition = "3 идеальные сессии",
            progressText = "${perfectSessionsCompleted.coerceAtMost(3)}/3",
            unlocked = perfectSessionsCompleted >= 3
        ),
        AchievementItem(
            id = "collector",
            title = "Коллекционер",
            condition = "3 трофея в коллекции",
            progressText = "${trophiesOwned.coerceAtMost(3)}/3",
            unlocked = trophiesOwned >= 3
        ),
        AchievementItem(
            id = "lucky",
            title = "Искатель подарков",
            condition = "Открыто 3 сундука",
            progressText = "${chestsOpened.coerceAtMost(3)}/3",
            unlocked = chestsOpened >= 3
        ),
        AchievementItem(
            id = "veteran",
            title = "Ветеран",
            condition = "Достигнут 5 уровень",
            progressText = "Lvl ${level.coerceAtMost(5)}/5",
            unlocked = level >= 5
        )
    )

    /**
     * Вычисляет локальный номер дня (совместимо с minSdk 24, без java.time).
     */
    fun currentLocalEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
        val tzOffset = TimeZone.getDefault().getOffset(nowMillis)
        return Math.floorDiv(nowMillis + tzOffset, DAY_MS)
    }

    fun buildHeatmapSeries(
        activities: List<DailyActivityEntity>,
        days: Int,
        todayEpochDay: Long = currentLocalEpochDay()
    ): List<Int> {
        val map = activities.associateBy({ it.dateEpochDay }, { it.reviewedCount })
        val startDay = todayEpochDay - (days - 1)
        return (startDay..todayEpochDay).map { day -> map[day] ?: 0 }
    }

    fun calculateStreak(
        activities: List<DailyActivityEntity>,
        todayEpochDay: Long = currentLocalEpochDay()
    ): Int {
        val activeDays = activities.filter { it.reviewedCount > 0 }.map { it.dateEpochDay }.toSet()
        if (activeDays.isEmpty()) return 0

        var cursor = if (activeDays.contains(todayEpochDay)) {
            todayEpochDay
        } else if (activeDays.contains(todayEpochDay - 1)) {
            todayEpochDay - 1
        } else {
            return 0
        }

        var streak = 0
        while (activeDays.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }

    fun formatIntervalPreview(card: CardEntity): String {
        val nextInterval = when (card.repetitions) {
            0 -> 1
            1 -> 6
            else -> max(1, (card.intervalDays * card.easeFactor).roundToInt())
        }
        return when {
            nextInterval == 1 -> "1 дн."
            nextInterval < 30 -> "$nextInterval дн."
            else -> "${(nextInterval / 30f).roundToInt()} мес."
        }
    }

    @Suppress("unused")
    fun startOfLocalDayMillis(epochDay: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochDay * DAY_MS
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
