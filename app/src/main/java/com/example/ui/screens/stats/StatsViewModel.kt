package com.example.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwipeAnkiRepository
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.domain.gamification.ChestRewardResult
import com.example.domain.gamification.ShopCatalog
import com.example.domain.gamification.ShopItem
import com.example.domain.srs.AchievementItem
import com.example.domain.srs.GamificationProgress
import com.example.domain.srs.Sm2Scheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StatsTab(val label: String) {
    OVERVIEW("Обзор"),
    SHOP("Магазин"),
    AWARDS("Награды")
}

data class StatsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val activeTab: StatsTab = StatsTab.OVERVIEW,
    val streakDays: Int = 0,
    val accuracyPercent: Int = 0,
    val totalReviews: Int = 0,
    val learnedCards: Int = 0,
    val totalCards: Int = 0,
    val yearlyHeatmap: List<Int> = List(364) { 0 },
    val gamificationProgress: GamificationProgress = Sm2Scheduler.computeLevelProgress(0),
    val achievements: List<AchievementItem> = emptyList(),
    val chestRewardDialog: ChestRewardResult? = null
)

class StatsViewModel(
    private val repository: SwipeAnkiRepository
) : ViewModel() {

    private val activeTabFlow = MutableStateFlow(StatsTab.OVERVIEW)
    private val chestRewardFlow = MutableStateFlow<ChestRewardResult?>(null)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<StatsUiState> = combine(
        repository.preferencesFlow,
        repository.allActivityFlow,
        repository.learnedCardsCountFlow,
        repository.totalCardsCountFlow,
        combine(activeTabFlow, chestRewardFlow) { tab, reward -> tab to reward }
    ) { prefs, activities, learnedCount, totalCount, (tab, chestReward) ->
        val totalReviews = activities.sumOf { it.reviewedCount }
        val totalCorrect = activities.sumOf { it.correctCount }
        val accuracy = if (totalReviews > 0) {
            ((totalCorrect.toFloat() / totalReviews.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else 0
        val today = Sm2Scheduler.currentLocalEpochDay()
        val streak = Sm2Scheduler.calculateStreak(activities, today)
        val levelProgress = Sm2Scheduler.computeLevelProgress(prefs.totalXp)
        val trophiesOwned = ShopCatalog.trophies.count { it.id in prefs.ownedShopItemIds }
        val effectiveTab = if (prefs.gamificationEnabled) tab else StatsTab.OVERVIEW

        StatsUiState(
            preferences = prefs,
            activeTab = effectiveTab,
            streakDays = streak,
            accuracyPercent = accuracy,
            totalReviews = totalReviews,
            learnedCards = learnedCount,
            totalCards = totalCount,
            yearlyHeatmap = Sm2Scheduler.buildHeatmapSeries(activities, days = 364, todayEpochDay = today),
            gamificationProgress = levelProgress,
            achievements = Sm2Scheduler.buildAchievements(
                totalReviews = totalReviews,
                bestComboEver = prefs.bestComboEver,
                streakDays = streak,
                learnedCards = learnedCount,
                totalTestsCompleted = prefs.totalTestsCompleted,
                level = levelProgress.level,
                listeningTestsCompleted = prefs.listeningTestsCompleted,
                perfectSessionsCompleted = prefs.perfectSessionsCompleted,
                trophiesOwned = trophiesOwned,
                chestsOpened = prefs.chestsOpened
            ),
            chestRewardDialog = chestReward
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState()
    )

    fun setTab(tab: StatsTab) {
        activeTabFlow.value = tab
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setGamificationEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setGamificationEnabled(enabled) }
    }

    fun setAutoTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoTtsEnabled(enabled) }
    }

    fun setDailyGoal(goal: Int) {
        viewModelScope.launch { repository.setDailyGoal(goal) }
    }

    fun purchaseItem(item: ShopItem) {
        viewModelScope.launch {
            val ok = repository.purchaseShopItem(item)
            if (ok) {
                val msg = when (item.id) {
                    ShopCatalog.ITEM_HEART_REFILL -> "Сердца восстановлены до 5/5!"
                    ShopCatalog.ITEM_STREAK_FREEZE -> "Заморозка стрика добавлена!"
                    else -> if (item.paletteId != null) {
                        "Тема «${item.title}» применена!"
                    } else {
                        "Получено: «${item.title}»"
                    }
                }
                _messages.tryEmit(msg)
            } else {
                val msg = if (item.id == ShopCatalog.ITEM_HEART_REFILL &&
                    uiState.value.preferences.heartsRemaining >= Sm2Scheduler.MAX_HEARTS
                ) {
                    "У вас уже полный запас сердец (5/5)"
                } else {
                    "Недостаточно монет"
                }
                _messages.tryEmit(msg)
            }
        }
    }

    fun openChest(isRare: Boolean) {
        viewModelScope.launch {
            val reward = repository.openChest(isRare)
            if (reward != null) {
                chestRewardFlow.value = reward
            } else {
                _messages.tryEmit("Недостаточно монет для открытия сундука")
            }
        }
    }

    fun dismissChestReward() {
        chestRewardFlow.value = null
    }

    fun selectAccentPalette(paletteId: String) {
        viewModelScope.launch {
            repository.selectAccentPalette(paletteId)
            _messages.tryEmit("Акцентная палитра обновлена")
        }
    }

    class Factory(private val repository: SwipeAnkiRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(repository) as T
        }
    }
}
