package com.example.ui.screens.decks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwipeAnkiRepository
import com.example.data.local.BulkTagAction
import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.CardType
import com.example.data.local.DeckEntity
import com.example.data.local.FolderEntity
import com.example.data.local.StudyCard
import com.example.data.parser.CardJsonParser
import com.example.domain.srs.Sm2Scheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DeckDetailTab {
    CARDS,
    TESTS,
    EXCLUDED
}

data class DeckDetailUiState(
    val deck: DeckEntity? = null,
    val deckName: String = "",
    val activeTab: DeckDetailTab = DeckDetailTab.CARDS,
    val searchQuery: String = "",
    val flashcards: List<StudyCard> = emptyList(),
    val tests: List<StudyCard> = emptyList(),
    val excludedCards: List<StudyCard> = emptyList(),
    val allCardsForExport: List<StudyCard> = emptyList(),
    val totalActiveCount: Int = 0,
    val newFlashcardsCount: Int = 0,
    val newTestsCount: Int = 0,
    val hardFlashcardsCount: Int = 0,
    val hardTestsCount: Int = 0,
    val isSelectionMode: Boolean = false,
    val selectedCardIds: Set<Long> = emptySet(),
    val editingCard: StudyCard? = null,
    val isCreatingCard: Boolean = false,
    val otherDecks: List<DeckEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList()
) {
    val allCards: List<StudyCard> get() = allCardsForExport
    val newTotalCount: Int get() = newFlashcardsCount + newTestsCount
    val hardTotalCount: Int get() = hardFlashcardsCount + hardTestsCount
}

class DeckDetailViewModel(
    private val repository: SwipeAnkiRepository,
    private val deckId: Long
) : ViewModel() {

    private data class LocalUiState(
        val activeTab: DeckDetailTab = DeckDetailTab.CARDS,
        val searchQuery: String = "",
        val isSelectionMode: Boolean = false,
        val selectedCardIds: Set<Long> = emptySet(),
        val editingCard: StudyCard? = null,
        val isCreatingCard: Boolean = false
    )

    private val localFlow = MutableStateFlow(LocalUiState())

    val uiState: StateFlow<DeckDetailUiState> = combine(
        repository.allDecksFlow,
        repository.allFoldersFlow,
        localFlow,
        repository.observeDeckCards(deckId)
    ) { allDecks, folders, local, allCards ->
        val currentDeck = allDecks.find { it.id == deckId }
        val activeAll = allCards.filterNot { it.entity.isExcluded }
        val excludedAll = allCards.filter { it.entity.isExcluded }

        val query = local.searchQuery
        val filteredActive = if (query.isBlank()) activeAll else activeAll.filter { it.matchesQuery(query) }
        val filteredExcluded = if (query.isBlank()) excludedAll else excludedAll.filter { it.matchesQuery(query) }

        val validIds = allCards.map { it.entity.id }.toSet()
        val sanitizedSelection = local.selectedCardIds.intersect(validIds)

        DeckDetailUiState(
            deck = currentDeck,
            deckName = currentDeck?.name ?: "Колода",
            activeTab = local.activeTab,
            searchQuery = query,
            flashcards = filteredActive.filter { it.cardType == CardType.FLASHCARD },
            tests = filteredActive.filter { it.cardType.isTest },
            excludedCards = filteredExcluded,
            allCardsForExport = allCards,
            totalActiveCount = activeAll.size,
            newFlashcardsCount = activeAll.count { it.cardType == CardType.FLASHCARD && Sm2Scheduler.isNewCard(it.entity) },
            newTestsCount = activeAll.count { it.cardType.isTest && Sm2Scheduler.isNewCard(it.entity) },
            hardFlashcardsCount = activeAll.count { it.cardType == CardType.FLASHCARD && Sm2Scheduler.isHardCard(it.entity) },
            hardTestsCount = activeAll.count { it.cardType.isTest && Sm2Scheduler.isHardCard(it.entity) },
            isSelectionMode = local.isSelectionMode,
            selectedCardIds = sanitizedSelection,
            editingCard = local.editingCard,
            isCreatingCard = local.isCreatingCard,
            otherDecks = allDecks.filter { it.id != deckId },
            folders = folders
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DeckDetailUiState()
    )

    fun setTab(tab: DeckDetailTab) {
        localFlow.update {
            it.copy(
                activeTab = tab,
                isSelectionMode = false,
                selectedCardIds = emptySet()
            )
        }
    }

    fun setSearchQuery(query: String) {
        localFlow.update { it.copy(searchQuery = query) }
    }

    fun enterSelectionMode(initialCardId: Long? = null) {
        localFlow.update {
            val nextSelection = if (initialCardId != null) setOf(initialCardId) else it.selectedCardIds
            it.copy(isSelectionMode = true, selectedCardIds = nextSelection)
        }
    }

    fun exitSelectionMode() {
        localFlow.update {
            it.copy(isSelectionMode = false, selectedCardIds = emptySet())
        }
    }

    fun toggleCardSelection(cardId: Long) {
        localFlow.update { state ->
            val updated = if (cardId in state.selectedCardIds) {
                state.selectedCardIds - cardId
            } else {
                state.selectedCardIds + cardId
            }
            state.copy(selectedCardIds = updated)
        }
    }

    fun selectAllVisible(visibleIds: List<Long>) {
        localFlow.update { state ->
            val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedCardIds }
            state.copy(
                selectedCardIds = if (allSelected) emptySet() else visibleIds.toSet()
            )
        }
    }

    fun openEditCard(card: StudyCard) {
        localFlow.update { it.copy(editingCard = card) }
    }

    fun dismissEditCard() {
        localFlow.update { it.copy(editingCard = null) }
    }

    fun saveEditedCard(
        payload: CardPayload,
        tags: List<String>,
        explanation: String,
        ttsText: String
    ) {
        val target = localFlow.value.editingCard ?: return
        viewModelScope.launch {
            repository.updateCardContent(
                cardId = target.entity.id,
                payload = payload,
                tags = tags,
                explanation = explanation,
                ttsText = ttsText
            )
            localFlow.update { it.copy(editingCard = null) }
        }
    }

    fun openCreateCard() {
        localFlow.update { it.copy(isCreatingCard = true, editingCard = null) }
    }

    fun dismissCreateCard() {
        localFlow.update { it.copy(isCreatingCard = false) }
    }

    fun createCard(
        payload: CardPayload,
        tags: List<String>,
        explanation: String,
        ttsText: String
    ) {
        viewModelScope.launch {
            repository.createCard(
                deckId = deckId,
                payload = payload,
                tags = tags,
                explanation = explanation,
                ttsText = ttsText
            )
            localFlow.update { it.copy(isCreatingCard = false) }
        }
    }

    fun setCardExcluded(cardId: Long, excluded: Boolean) {
        viewModelScope.launch {
            repository.setCardsExcluded(listOf(cardId), excluded)
        }
    }

    fun bulkSetExcluded(excluded: Boolean) {
        val ids = uiState.value.selectedCardIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setCardsExcluded(ids, excluded)
            exitSelectionMode()
        }
    }

    fun bulkUpdateTags(tags: List<String>, action: BulkTagAction) {
        val ids = uiState.value.selectedCardIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.bulkUpdateCardTags(ids, tags, action)
            exitSelectionMode()
        }
    }

    fun bulkMoveToDeck(targetDeckId: Long) {
        val ids = uiState.value.selectedCardIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.moveCardsToDeck(ids, targetDeckId)
            exitSelectionMode()
        }
    }

    fun bulkDeleteSelected() {
        val ids = uiState.value.selectedCardIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteCardsByIds(ids)
            exitSelectionMode()
        }
    }

    fun deleteCard(card: CardEntity) {
        viewModelScope.launch {
            repository.deleteCard(card)
        }
    }

    fun moveCardToDeck(card: CardEntity, targetDeckId: Long) {
        viewModelScope.launch {
            repository.moveCardToDeck(card.id, targetDeckId)
        }
    }

    fun updateDeck(
        deck: DeckEntity,
        name: String,
        languageCode: String,
        tags: List<String>,
        folderId: Long?
    ) {
        viewModelScope.launch {
            repository.updateDeck(deck, name, languageCode, tags, folderId)
        }
    }

    fun buildExportFileName(): String {
        val rawName = uiState.value.deckName.ifBlank { "deck" }
        val safe = rawName
            .lowercase()
            .replace(Regex("[^a-zа-яё0-9]+"), "_")
            .trim('_')
            .ifBlank { "deck" }
        return "swipeanki_${safe}.json"
    }

    fun buildExportJson(): String? {
        val state = uiState.value
        val deck = state.deck ?: return null
        return CardJsonParser.exportDeckToJson(deck, state.allCardsForExport)
    }

    class Factory(
        private val repository: SwipeAnkiRepository,
        private val deckId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DeckDetailViewModel(repository, deckId) as T
        }
    }
}
