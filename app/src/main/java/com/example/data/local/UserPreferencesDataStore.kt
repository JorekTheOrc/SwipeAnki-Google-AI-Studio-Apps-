package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.gamification.AccentPalette
import com.example.domain.gamification.ChestRewardResult
import com.example.domain.gamification.ShopCatalog
import com.example.domain.gamification.ShopItem
import com.example.domain.srs.Sm2Scheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.swipeAnkiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swipeanki_preferences"
)

enum class ThemeMode(val label: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Темная")
}

data class DailyQuestProgress(
    val epochDay: Long = 0L,
    val reviewedToday: Int = 0,
    val bestStreakToday: Int = 0,
    val flawlessSessionsToday: Int = 0,
    val questReviewClaimed: Boolean = false,
    val questStreakClaimed: Boolean = false,
    val questSessionClaimed: Boolean = false
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val gamificationEnabled: Boolean = false,
    val autoTtsEnabled: Boolean = false,
    val dailyGoal: Int = 20,
    val totalXp: Int = 0,
    val coins: Int = 0,
    val bestComboEver: Int = 0,
    val totalTestsCompleted: Int = 0,
    val listeningTestsCompleted: Int = 0,
    val perfectSessionsCompleted: Int = 0,
    val heartsRemaining: Int = Sm2Scheduler.MAX_HEARTS,
    val heartsEpochDay: Long = 0L,
    val streakFreezes: Int = 0,
    val lastStreakFreezeCheckDay: Long = 0L,
    val ownedShopItemIds: Set<String> = setOf("theme_zinc"),
    val accentPaletteId: String = AccentPalette.ZINC.id,
    val chestsOpened: Int = 0,
    val dailyQuests: DailyQuestProgress = DailyQuestProgress(),
    val heatmapCollapsed: Boolean = false,
    val questsCollapsed: Boolean = false
)

class UserPreferencesDataStore(context: Context) {
    private val dataStore = context.applicationContext.swipeAnkiDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GAMIFICATION_ENABLED = booleanPreferencesKey("gamification_enabled")
        val AUTO_TTS_ENABLED = booleanPreferencesKey("auto_tts_enabled")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val TOTAL_XP = intPreferencesKey("total_xp")
        val COINS = intPreferencesKey("coins")
        val BEST_COMBO_EVER = intPreferencesKey("best_combo_ever")
        val TOTAL_TESTS_COMPLETED = intPreferencesKey("total_tests_completed")
        val LISTENING_TESTS_COMPLETED = intPreferencesKey("listening_tests_completed")
        val PERFECT_SESSIONS_COMPLETED = intPreferencesKey("perfect_sessions_completed")

        // Daily persistent hearts (auto-reset on calendar day change)
        val HEARTS_REMAINING = intPreferencesKey("hearts_remaining")
        val HEARTS_EPOCH_DAY = longPreferencesKey("hearts_epoch_day")

        // Shop, cosmetics, streak freeze & chests
        val STREAK_FREEZES = intPreferencesKey("streak_freezes")
        val LAST_STREAK_FREEZE_CHECK_DAY = longPreferencesKey("last_streak_freeze_check_day")
        val OWNED_SHOP_ITEM_IDS = stringSetPreferencesKey("owned_shop_item_ids")
        val ACCENT_PALETTE_ID = stringPreferencesKey("accent_palette_id")
        val CHESTS_OPENED = intPreferencesKey("chests_opened")

        // Daily quests (auto-reset on day change)
        val QUEST_EPOCH_DAY = longPreferencesKey("quest_epoch_day")
        val QUEST_REVIEWED_TODAY = intPreferencesKey("quest_reviewed_today")
        val QUEST_BEST_STREAK_TODAY = intPreferencesKey("quest_best_streak_today")
        val QUEST_FLAWLESS_SESSIONS_TODAY = intPreferencesKey("quest_flawless_sessions_today")
        val QUEST_REVIEW_CLAIMED = booleanPreferencesKey("quest_review_claimed")
        val QUEST_STREAK_CLAIMED = booleanPreferencesKey("quest_streak_claimed")
        val QUEST_SESSION_CLAIMED = booleanPreferencesKey("quest_session_claimed")

        // Collapsible dashboard cards
        val HEATMAP_COLLAPSED = booleanPreferencesKey("heatmap_collapsed")
        val QUESTS_COLLAPSED = booleanPreferencesKey("quests_collapsed")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        val today = Sm2Scheduler.currentLocalEpochDay()
        val storedDay = prefs[Keys.QUEST_EPOCH_DAY] ?: 0L
        val dailyQuests = if (storedDay == today) {
            DailyQuestProgress(
                epochDay = today,
                reviewedToday = prefs[Keys.QUEST_REVIEWED_TODAY] ?: 0,
                bestStreakToday = prefs[Keys.QUEST_BEST_STREAK_TODAY] ?: 0,
                flawlessSessionsToday = prefs[Keys.QUEST_FLAWLESS_SESSIONS_TODAY] ?: 0,
                questReviewClaimed = prefs[Keys.QUEST_REVIEW_CLAIMED] ?: false,
                questStreakClaimed = prefs[Keys.QUEST_STREAK_CLAIMED] ?: false,
                questSessionClaimed = prefs[Keys.QUEST_SESSION_CLAIMED] ?: false
            )
        } else {
            DailyQuestProgress(epochDay = today)
        }

        val storedHeartsDay = prefs[Keys.HEARTS_EPOCH_DAY] ?: 0L
        val heartsRemaining = if (storedHeartsDay == today) {
            (prefs[Keys.HEARTS_REMAINING] ?: Sm2Scheduler.MAX_HEARTS)
                .coerceIn(0, Sm2Scheduler.MAX_HEARTS)
        } else {
            Sm2Scheduler.MAX_HEARTS
        }

        val owned = (prefs[Keys.OWNED_SHOP_ITEM_IDS] ?: emptySet()) + "theme_zinc"
        val paletteId = prefs[Keys.ACCENT_PALETTE_ID] ?: AccentPalette.ZINC.id

        UserPreferences(
            themeMode = themeMode,
            gamificationEnabled = prefs[Keys.GAMIFICATION_ENABLED] ?: false,
            autoTtsEnabled = prefs[Keys.AUTO_TTS_ENABLED] ?: false,
            dailyGoal = (prefs[Keys.DAILY_GOAL] ?: 20).coerceIn(5, 200),
            totalXp = (prefs[Keys.TOTAL_XP] ?: 0).coerceAtLeast(0),
            coins = (prefs[Keys.COINS] ?: 0).coerceAtLeast(0),
            bestComboEver = (prefs[Keys.BEST_COMBO_EVER] ?: 0).coerceAtLeast(0),
            totalTestsCompleted = (prefs[Keys.TOTAL_TESTS_COMPLETED] ?: 0).coerceAtLeast(0),
            listeningTestsCompleted = (prefs[Keys.LISTENING_TESTS_COMPLETED] ?: 0).coerceAtLeast(0),
            perfectSessionsCompleted = (prefs[Keys.PERFECT_SESSIONS_COMPLETED] ?: 0).coerceAtLeast(0),
            heartsRemaining = heartsRemaining,
            heartsEpochDay = storedHeartsDay,
            streakFreezes = (prefs[Keys.STREAK_FREEZES] ?: 0).coerceAtLeast(0),
            lastStreakFreezeCheckDay = prefs[Keys.LAST_STREAK_FREEZE_CHECK_DAY] ?: 0L,
            ownedShopItemIds = owned,
            accentPaletteId = paletteId,
            chestsOpened = (prefs[Keys.CHESTS_OPENED] ?: 0).coerceAtLeast(0),
            dailyQuests = dailyQuests,
            heatmapCollapsed = prefs[Keys.HEATMAP_COLLAPSED] ?: false,
            questsCollapsed = prefs[Keys.QUESTS_COLLAPSED] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGamificationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GAMIFICATION_ENABLED] = enabled }
    }

    suspend fun setAutoTtsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_TTS_ENABLED] = enabled }
    }

    suspend fun setDailyGoal(goal: Int) {
        dataStore.edit { it[Keys.DAILY_GOAL] = goal.coerceIn(5, 200) }
    }

    suspend fun setHeatmapCollapsed(collapsed: Boolean) {
        dataStore.edit { it[Keys.HEATMAP_COLLAPSED] = collapsed }
    }

    suspend fun setQuestsCollapsed(collapsed: Boolean) {
        dataStore.edit { it[Keys.QUESTS_COLLAPSED] = collapsed }
    }

    suspend fun addXp(delta: Int) {
        if (delta <= 0) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_XP] ?: 0
            prefs[Keys.TOTAL_XP] = (current + delta).coerceAtLeast(0)
        }
    }

    suspend fun addCoins(delta: Int) {
        if (delta <= 0) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.COINS] ?: 0
            prefs[Keys.COINS] = (current + delta).coerceAtLeast(0)
        }
    }

    /**
     * Списывает одно сердце из суточного запаса. Возвращает остаток.
     * При наступлении нового календарного дня сначала восстанавливает запас до 5/5.
     */
    suspend fun spendHeartIfAvailable(): Int {
        val today = Sm2Scheduler.currentLocalEpochDay()
        var remaining = Sm2Scheduler.MAX_HEARTS
        dataStore.edit { prefs ->
            val current = if (prefs[Keys.HEARTS_EPOCH_DAY] == today) {
                (prefs[Keys.HEARTS_REMAINING] ?: Sm2Scheduler.MAX_HEARTS)
                    .coerceIn(0, Sm2Scheduler.MAX_HEARTS)
            } else {
                Sm2Scheduler.MAX_HEARTS
            }
            remaining = (current - 1).coerceAtLeast(0)
            prefs[Keys.HEARTS_EPOCH_DAY] = today
            prefs[Keys.HEARTS_REMAINING] = remaining
        }
        return remaining
    }

    suspend fun refillHearts() {
        val today = Sm2Scheduler.currentLocalEpochDay()
        dataStore.edit { prefs ->
            prefs[Keys.HEARTS_EPOCH_DAY] = today
            prefs[Keys.HEARTS_REMAINING] = Sm2Scheduler.MAX_HEARTS
        }
    }

    suspend fun selectAccentPalette(paletteId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.ACCENT_PALETTE_ID] = AccentPalette.fromId(paletteId).id
        }
    }

    /**
     * Покупка расходника, трофея или акцентной темы за монеты.
     */
    suspend fun purchaseShopItem(item: ShopItem): Boolean {
        val today = Sm2Scheduler.currentLocalEpochDay()
        var success = false
        dataStore.edit { prefs ->
            val balance = (prefs[Keys.COINS] ?: 0).coerceAtLeast(0)
            val owned = (prefs[Keys.OWNED_SHOP_ITEM_IDS] ?: emptySet()) + "theme_zinc"

            when (item.id) {
                ShopCatalog.ITEM_HEART_REFILL -> {
                    val currentHearts = if (prefs[Keys.HEARTS_EPOCH_DAY] == today) {
                        (prefs[Keys.HEARTS_REMAINING] ?: Sm2Scheduler.MAX_HEARTS)
                    } else {
                        Sm2Scheduler.MAX_HEARTS
                    }
                    if (currentHearts >= Sm2Scheduler.MAX_HEARTS || balance < item.priceCoins) {
                        return@edit
                    }
                    prefs[Keys.COINS] = balance - item.priceCoins
                    prefs[Keys.HEARTS_EPOCH_DAY] = today
                    prefs[Keys.HEARTS_REMAINING] = Sm2Scheduler.MAX_HEARTS
                    success = true
                }

                ShopCatalog.ITEM_STREAK_FREEZE -> {
                    if (balance < item.priceCoins) return@edit
                    prefs[Keys.COINS] = balance - item.priceCoins
                    prefs[Keys.STREAK_FREEZES] = (prefs[Keys.STREAK_FREEZES] ?: 0) + 1
                    success = true
                }

                else -> {
                    if (item.id in owned || balance < item.priceCoins) return@edit
                    prefs[Keys.COINS] = balance - item.priceCoins
                    prefs[Keys.OWNED_SHOP_ITEM_IDS] = owned + item.id
                    if (item.paletteId != null) {
                        prefs[Keys.ACCENT_PALETTE_ID] = item.paletteId
                    }
                    success = true
                }
            }
        }
        return success
    }

    /**
     * Открывает сундук с подарком и начисляет случайные награды.
     */
    suspend fun openChest(isRare: Boolean): ChestRewardResult? {
        val chestItem = ShopCatalog.findById(
            if (isRare) ShopCatalog.ITEM_CHEST_RARE else ShopCatalog.ITEM_CHEST_BASIC
        ) ?: return null
        var reward: ChestRewardResult? = null
        dataStore.edit { prefs ->
            val balance = (prefs[Keys.COINS] ?: 0).coerceAtLeast(0)
            if (balance < chestItem.priceCoins) return@edit
            val owned = (prefs[Keys.OWNED_SHOP_ITEM_IDS] ?: emptySet()) + "theme_zinc"
            val rolled = ShopCatalog.rollChestReward(isRare = isRare, ownedIds = owned)
            prefs[Keys.COINS] = (balance - chestItem.priceCoins + rolled.coinsEarned).coerceAtLeast(0)
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + rolled.xpEarned
            if (rolled.streakFreezesEarned > 0) {
                prefs[Keys.STREAK_FREEZES] = (prefs[Keys.STREAK_FREEZES] ?: 0) + rolled.streakFreezesEarned
            }
            if (rolled.unlockedTrophy != null) {
                prefs[Keys.OWNED_SHOP_ITEM_IDS] = owned + rolled.unlockedTrophy.id
            }
            prefs[Keys.CHESTS_OPENED] = (prefs[Keys.CHESTS_OPENED] ?: 0) + 1
            reward = rolled
        }
        return reward
    }

    /**
     * Проверяет, был ли пропущен вчерашний день при живом стрике позавчера.
     * Если есть заморозка, возвращает true (и списывает 1 штуку).
     */
    suspend fun consumeStreakFreezeIfNeeded(activeEpochDays: Set<Long>): Boolean {
        val today = Sm2Scheduler.currentLocalEpochDay()
        val yesterday = today - 1
        val dayBefore = today - 2
        var consumed = false
        dataStore.edit { prefs ->
            if (prefs[Keys.LAST_STREAK_FREEZE_CHECK_DAY] == today) return@edit
            prefs[Keys.LAST_STREAK_FREEZE_CHECK_DAY] = today

            val missedYesterday = yesterday !in activeEpochDays
            val activeDayBefore = dayBefore in activeEpochDays
            val activeToday = today in activeEpochDays
            val freezes = (prefs[Keys.STREAK_FREEZES] ?: 0).coerceAtLeast(0)
            if (missedYesterday && activeDayBefore && !activeToday && freezes > 0) {
                prefs[Keys.STREAK_FREEZES] = freezes - 1
                consumed = true
            }
        }
        return consumed
    }

    /**
     * Обновляет прогресс ежедневных квестов, монет и статистики достижений после ответа.
     * Возвращает список бонусов за только что выполненные квесты (название -> награда XP).
     */
    suspend fun recordReviewProgress(
        isTestCard: Boolean,
        currentCombo: Int,
        gamificationEnabled: Boolean,
        isListeningCard: Boolean = false,
        coinsDelta: Int = 0
    ): List<Pair<String, Int>> {
        val today = Sm2Scheduler.currentLocalEpochDay()
        val newlyCompletedQuests = mutableListOf<Pair<String, Int>>()

        dataStore.edit { prefs ->
            if (isTestCard) {
                prefs[Keys.TOTAL_TESTS_COMPLETED] = (prefs[Keys.TOTAL_TESTS_COMPLETED] ?: 0) + 1
            }
            if (isListeningCard) {
                prefs[Keys.LISTENING_TESTS_COMPLETED] = (prefs[Keys.LISTENING_TESTS_COMPLETED] ?: 0) + 1
            }
            if (gamificationEnabled && coinsDelta > 0) {
                prefs[Keys.COINS] = (prefs[Keys.COINS] ?: 0) + coinsDelta
            }
            val bestCombo = prefs[Keys.BEST_COMBO_EVER] ?: 0
            if (currentCombo > bestCombo) {
                prefs[Keys.BEST_COMBO_EVER] = currentCombo
            }

            if (prefs[Keys.QUEST_EPOCH_DAY] != today) {
                prefs[Keys.QUEST_EPOCH_DAY] = today
                prefs[Keys.QUEST_REVIEWED_TODAY] = 0
                prefs[Keys.QUEST_BEST_STREAK_TODAY] = 0
                prefs[Keys.QUEST_FLAWLESS_SESSIONS_TODAY] = 0
                prefs[Keys.QUEST_REVIEW_CLAIMED] = false
                prefs[Keys.QUEST_STREAK_CLAIMED] = false
                prefs[Keys.QUEST_SESSION_CLAIMED] = false
            }

            val reviewed = (prefs[Keys.QUEST_REVIEWED_TODAY] ?: 0) + 1
            prefs[Keys.QUEST_REVIEWED_TODAY] = reviewed

            val bestToday = maxOf(prefs[Keys.QUEST_BEST_STREAK_TODAY] ?: 0, currentCombo)
            prefs[Keys.QUEST_BEST_STREAK_TODAY] = bestToday

            if (gamificationEnabled) {
                if (reviewed >= Sm2Scheduler.QUEST_REVIEW_TARGET && prefs[Keys.QUEST_REVIEW_CLAIMED] != true) {
                    prefs[Keys.QUEST_REVIEW_CLAIMED] = true
                    prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + Sm2Scheduler.QUEST_REVIEW_REWARD_XP
                    prefs[Keys.COINS] = (prefs[Keys.COINS] ?: 0) + Sm2Scheduler.QUEST_REVIEW_REWARD_COINS
                    newlyCompletedQuests.add("15 карточек/тестов (+${Sm2Scheduler.QUEST_REVIEW_REWARD_COINS} монет)" to Sm2Scheduler.QUEST_REVIEW_REWARD_XP)
                }
                if (bestToday >= Sm2Scheduler.QUEST_STREAK_TARGET && prefs[Keys.QUEST_STREAK_CLAIMED] != true) {
                    prefs[Keys.QUEST_STREAK_CLAIMED] = true
                    prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + Sm2Scheduler.QUEST_STREAK_REWARD_XP
                    prefs[Keys.COINS] = (prefs[Keys.COINS] ?: 0) + Sm2Scheduler.QUEST_STREAK_REWARD_COINS
                    newlyCompletedQuests.add("Серия 5 подряд (+${Sm2Scheduler.QUEST_STREAK_REWARD_COINS} монет)" to Sm2Scheduler.QUEST_STREAK_REWARD_XP)
                }
            }
        }
        return newlyCompletedQuests
    }

    suspend fun revertReviewRewards(
        xpDelta: Int,
        coinsDelta: Int,
        isTestCard: Boolean = false,
        isListeningCard: Boolean = false
    ) {
        val today = Sm2Scheduler.currentLocalEpochDay()
        dataStore.edit { prefs ->
            if (xpDelta > 0) {
                prefs[Keys.TOTAL_XP] = ((prefs[Keys.TOTAL_XP] ?: 0) - xpDelta).coerceAtLeast(0)
            }
            if (coinsDelta > 0) {
                prefs[Keys.COINS] = ((prefs[Keys.COINS] ?: 0) - coinsDelta).coerceAtLeast(0)
            }
            if (isTestCard) {
                prefs[Keys.TOTAL_TESTS_COMPLETED] = ((prefs[Keys.TOTAL_TESTS_COMPLETED] ?: 0) - 1).coerceAtLeast(0)
            }
            if (isListeningCard) {
                prefs[Keys.LISTENING_TESTS_COMPLETED] = ((prefs[Keys.LISTENING_TESTS_COMPLETED] ?: 0) - 1).coerceAtLeast(0)
            }
            if (prefs[Keys.QUEST_EPOCH_DAY] == today) {
                val reviewed = ((prefs[Keys.QUEST_REVIEWED_TODAY] ?: 0) - 1).coerceAtLeast(0)
                prefs[Keys.QUEST_REVIEWED_TODAY] = reviewed
            }
        }
    }

    suspend fun recordSessionCompleted(
        survivedWithHearts: Boolean,
        gamificationEnabled: Boolean,
        isPerfect: Boolean = false
    ): List<Pair<String, Int>> {
        val today = Sm2Scheduler.currentLocalEpochDay()
        val completed = mutableListOf<Pair<String, Int>>()

        dataStore.edit { prefs ->
            if (isPerfect) {
                prefs[Keys.PERFECT_SESSIONS_COMPLETED] = (prefs[Keys.PERFECT_SESSIONS_COMPLETED] ?: 0) + 1
            }
            if (!survivedWithHearts) return@edit

            if (prefs[Keys.QUEST_EPOCH_DAY] != today) {
                prefs[Keys.QUEST_EPOCH_DAY] = today
                prefs[Keys.QUEST_REVIEWED_TODAY] = 0
                prefs[Keys.QUEST_BEST_STREAK_TODAY] = 0
                prefs[Keys.QUEST_FLAWLESS_SESSIONS_TODAY] = 0
                prefs[Keys.QUEST_REVIEW_CLAIMED] = false
                prefs[Keys.QUEST_STREAK_CLAIMED] = false
                prefs[Keys.QUEST_SESSION_CLAIMED] = false
            }

            val sessions = (prefs[Keys.QUEST_FLAWLESS_SESSIONS_TODAY] ?: 0) + 1
            prefs[Keys.QUEST_FLAWLESS_SESSIONS_TODAY] = sessions

            if (gamificationEnabled && sessions >= 1 && prefs[Keys.QUEST_SESSION_CLAIMED] != true) {
                prefs[Keys.QUEST_SESSION_CLAIMED] = true
                prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + Sm2Scheduler.QUEST_SESSION_REWARD_XP
                prefs[Keys.COINS] = (prefs[Keys.COINS] ?: 0) + Sm2Scheduler.QUEST_SESSION_REWARD_COINS
                completed.add("Сессия с сердцами (+${Sm2Scheduler.QUEST_SESSION_REWARD_COINS} монет)" to Sm2Scheduler.QUEST_SESSION_REWARD_XP)
            }
        }
        return completed
    }
}
