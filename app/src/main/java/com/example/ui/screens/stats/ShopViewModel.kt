package com.example.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwipeAnkiRepository
import com.example.data.local.UserPreferences
import com.example.domain.gamification.ChestRewardResult
import com.example.domain.gamification.ShopCatalog
import com.example.domain.gamification.ShopItem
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

data class ShopUiState(
    val preferences: UserPreferences = UserPreferences(),
    val chestRewardDialog: ChestRewardResult? = null
)

class ShopViewModel(
    private val repository: SwipeAnkiRepository
) : ViewModel() {

    private val chestRewardFlow = MutableStateFlow<ChestRewardResult?>(null)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<ShopUiState> = combine(
        repository.preferencesFlow,
        chestRewardFlow
    ) { prefs, reward ->
        ShopUiState(
            preferences = prefs,
            chestRewardDialog = reward
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShopUiState()
    )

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
            return ShopViewModel(repository) as T
        }
    }
}
