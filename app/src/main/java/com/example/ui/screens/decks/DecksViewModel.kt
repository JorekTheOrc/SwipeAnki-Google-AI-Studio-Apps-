package com.example.ui.screens.decks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwipeAnkiRepository
import com.example.data.local.DeckEntity
import com.example.data.local.DeckWithStats
import com.example.data.local.FolderEntity
import com.example.data.local.UserPreferences
import com.example.data.parser.CardJsonParser
import com.example.domain.gamification.ShopCatalog
import com.example.domain.srs.DailyQuestItem
import com.example.domain.srs.GamificationProgress
import com.example.domain.srs.Sm2Scheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FolderFilter {
    data object All : FolderFilter
    data object Unfoldered : FolderFilter
    data class Specific(val folderId: Long) : FolderFilter
}

data class DecksUiState(
    val decks: List<DeckWithStats> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val selectedFolderFilter: FolderFilter = FolderFilter.All,
    val hasUnfolderedDecks: Boolean = false,
    val allTags: List<String> = emptyList(),
    val selectedTag: String? = null,
    val searchQuery: String = "",
    val cardMatchCounts: Map<Long, Int> = emptyMap(),
    val heatmapDays: List<Int> = List(168) { 0 },
    val heatmapCollapsed: Boolean = false,
    val questsCollapsed: Boolean = false,
    val todayReviewed: Int = 0,
    val dailyGoal: Int = 20,
    val streakDays: Int = 0,
    val gamificationEnabled: Boolean = false,
    val gamificationProgress: GamificationProgress = Sm2Scheduler.computeLevelProgress(0),
    val totalXp: Int = 0,
    val coins: Int = 0,
    val streakFreezes: Int = 0,
    val excludedCardsCount: Int = 0,
    val dailyQuests: List<DailyQuestItem> = emptyList(),
    val streakFreezeSavedMessage: Boolean = false,
    val ownedTrophyIds: List<String> = emptyList()
)

class DecksViewModel(
    private val repository: SwipeAnkiRepository
) : ViewModel() {

    private val selectedTagFlow = MutableStateFlow<String?>(null)
    private val selectedFolderFlow = MutableStateFlow<FolderFilter>(FolderFilter.All)
    private val searchQueryFlow = MutableStateFlow("")
    private val streakFreezeNoticeFlow = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            if (repository.checkAndConsumeStreakFreeze()) {
                streakFreezeNoticeFlow.value = true
            }
        }
    }

    val uiState: StateFlow<DecksUiState> = combine(
        repository.decksWithStatsFlow,
        repository.allFoldersFlow,
        repository.allActivityFlow,
        repository.preferencesFlow,
        combine(selectedTagFlow, selectedFolderFlow, searchQueryFlow, streakFreezeNoticeFlow) { tag, folder, query, freeze ->
            FilterParams(tag, folder, query, freeze)
        }
    ) { decks, folders, activity, prefs: UserPreferences, filters ->
        val folderNames = folders.associateBy({ it.id }, { it.name })
        val effectiveFolder = when (filters.folder) {
            is FolderFilter.Specific -> {
                if (folders.any { it.id == filters.folder.folderId }) filters.folder
                else FolderFilter.All
            }
            FolderFilter.Unfoldered -> {
                if (folders.isNotEmpty() && decks.any { it.deck.folderId == null }) filters.folder
                else FolderFilter.All
            }
            FolderFilter.All -> FolderFilter.All
        }

        val folderFilteredDecks = when (effectiveFolder) {
            FolderFilter.All -> decks
            FolderFilter.Unfoldered -> decks.filter { it.deck.folderId == null }
            is FolderFilter.Specific -> decks.filter { it.deck.folderId == effectiveFolder.folderId }
        }

        val allTags = folderFilteredDecks.flatMap { it.tags }.distinct().sorted()
        val effectiveTag = filters.tag?.takeIf { allTags.contains(it) }
        val tagFilteredDecks = if (effectiveTag == null) {
            folderFilteredDecks
        } else {
            folderFilteredDecks.filter { it.tags.contains(effectiveTag) }
        }

        val normalizedQuery = filters.searchQuery.trim().removePrefix("#").lowercase()
        val cardMatchCounts = mutableMapOf<Long, Int>()
        val filteredDecks = if (normalizedQuery.isEmpty()) {
            tagFilteredDecks
        } else {
            tagFilteredDecks.filter { item ->
                val folderName = item.deck.folderId?.let { folderNames[it] }.orEmpty().lowercase()
                val matchedCards = item.cardSearchTexts.count { it.contains(normalizedQuery) }
                if (matchedCards > 0) {
                    cardMatchCounts[item.deck.id] = matchedCards
                }
                item.deck.name.lowercase().contains(normalizedQuery) ||
                    folderName.contains(normalizedQuery) ||
                    item.tags.any { it.lowercase().contains(normalizedQuery) } ||
                    matchedCards > 0
            }
        }

        val todayEpoch = Sm2Scheduler.currentLocalEpochDay()
        val todayReviewed = activity.find { it.dateEpochDay == todayEpoch }?.reviewedCount ?: 0

        DecksUiState(
            decks = filteredDecks,
            folders = folders,
            selectedFolderFilter = effectiveFolder,
            hasUnfolderedDecks = decks.any { it.deck.folderId == null },
            allTags = allTags,
            selectedTag = effectiveTag,
            searchQuery = filters.searchQuery,
            cardMatchCounts = cardMatchCounts,
            heatmapDays = Sm2Scheduler.buildHeatmapSeries(activity, days = 168, todayEpochDay = todayEpoch),
            heatmapCollapsed = prefs.heatmapCollapsed,
            questsCollapsed = prefs.questsCollapsed,
            todayReviewed = todayReviewed,
            dailyGoal = prefs.dailyGoal,
            streakDays = Sm2Scheduler.calculateStreak(activity, todayEpoch),
            gamificationEnabled = prefs.gamificationEnabled,
            gamificationProgress = Sm2Scheduler.computeLevelProgress(prefs.totalXp),
            totalXp = prefs.totalXp,
            coins = prefs.coins,
            streakFreezes = prefs.streakFreezes,
            excludedCardsCount = decks.sumOf { it.excludedCardsCount },
            dailyQuests = Sm2Scheduler.buildDailyQuests(prefs.dailyQuests),
            streakFreezeSavedMessage = filters.streakFreezeSaved,
            ownedTrophyIds = ShopCatalog.trophies
                .filter { it.id in prefs.ownedShopItemIds }
                .map { it.id }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DecksUiState()
    )

    private data class FilterParams(
        val tag: String?,
        val folder: FolderFilter,
        val searchQuery: String,
        val streakFreezeSaved: Boolean
    )

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun dismissStreakFreezeNotice() {
        streakFreezeNoticeFlow.value = false
    }

    fun selectTag(tag: String?) {
        selectedTagFlow.value = if (selectedTagFlow.value == tag) null else tag
    }

    fun selectFolder(filter: FolderFilter) {
        selectedFolderFlow.value = if (selectedFolderFlow.value == filter && filter != FolderFilter.All) {
            FolderFilter.All
        } else {
            filter
        }
    }

    fun toggleHeatmapCollapsed() {
        val current = uiState.value.heatmapCollapsed
        viewModelScope.launch {
            repository.setHeatmapCollapsed(!current)
        }
    }

    fun toggleQuestsCollapsed() {
        val current = uiState.value.questsCollapsed
        viewModelScope.launch {
            repository.setQuestsCollapsed(!current)
        }
    }

    fun createFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = repository.createFolder(trimmed)
            selectedFolderFlow.value = FolderFilter.Specific(id)
        }
    }

    fun renameFolder(folder: FolderEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.renameFolder(folder, trimmed)
        }
    }

    fun deleteFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.deleteFolder(folder)
            if (selectedFolderFlow.value == FolderFilter.Specific(folder.id)) {
                selectedFolderFlow.value = FolderFilter.All
            }
        }
    }

    fun createDeck(
        name: String,
        languageCode: String,
        tags: List<String> = emptyList(),
        folderId: Long? = null
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.createDeck(trimmed, languageCode, tags, folderId)
        }
    }

    fun updateDeck(
        deck: DeckEntity,
        name: String,
        languageCode: String,
        tags: List<String>,
        folderId: Long?
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateDeck(deck, trimmed, languageCode, tags, folderId)
        }
    }

    fun deleteDeck(deck: DeckEntity) {
        viewModelScope.launch {
            repository.deleteDeck(deck)
        }
    }

    fun buildExportFileName(deckName: String): String {
        val safe = deckName
            .ifBlank { "deck" }
            .lowercase()
            .replace(Regex("[^a-zа-яё0-9]+"), "_")
            .trim('_')
            .ifBlank { "deck" }
        return "swipeanki_${safe}.json"
    }

    suspend fun exportDeckJson(deckId: Long): Pair<String, Int>? {
        val deck = repository.getDeckById(deckId) ?: return null
        val cards = repository.observeDeckCards(deckId).first()
        val json = CardJsonParser.exportDeckToJson(deck, cards)
        return json to cards.size
    }

    class Factory(private val repository: SwipeAnkiRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DecksViewModel(repository) as T
        }
    }
}
