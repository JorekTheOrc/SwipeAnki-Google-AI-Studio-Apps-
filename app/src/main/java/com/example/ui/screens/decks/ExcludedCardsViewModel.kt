package com.example.ui.screens.decks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwipeAnkiRepository
import com.example.data.local.BulkTagAction
import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.DeckEntity
import com.example.data.local.ExcludedCardItem
import com.example.data.local.FolderEntity
import com.example.data.local.StudyCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExcludedCardsUiState(
    val items: List<ExcludedCardItem> = emptyList(),
    val decksWithExcluded: List<DeckEntity> = emptyList(),
    val allDecks: List<DeckEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val selectedDeckId: Long? = null,
    val searchQuery: String = "",
    val isSelectionMode: Boolean = false,
    val selectedCardIds: Set<Long> = emptySet(),
    val editingCard: StudyCard? = null
)

class ExcludedCardsViewModel(
    private val repository: SwipeAnkiRepository
) : ViewModel() {

    private data class LocalState(
        val selectedDeckId: Long? = null,
        val searchQuery: String = "",
        val isSelectionMode: Boolean = false,
        val selectedCardIds: Set<Long> = emptySet(),
        val editingCard: StudyCard? = null
    )

    private val localFlow = MutableStateFlow(LocalState())

    val uiState: StateFlow<ExcludedCardsUiState> = combine(
        repository.observeExcludedCardsFlow,
        repository.allDecksFlow,
        repository.allFoldersFlow,
        localFlow
    ) { allExcluded, allDecks, folders, local ->
        val deckIdsWithExcluded = allExcluded.map { it.studyCard.entity.deckId }.toSet()
        val decksWithExcluded = allDecks.filter { it.id in deckIdsWithExcluded }
        val effectiveDeckFilter = local.selectedDeckId?.takeIf { it in deckIdsWithExcluded }

        val deckFiltered = if (effectiveDeckFilter == null) {
            allExcluded
        } else {
            allExcluded.filter { it.studyCard.entity.deckId == effectiveDeckFilter }
        }

        val query = local.searchQuery.trim().lowercase()
        val filtered = if (query.isEmpty()) {
            deckFiltered
        } else {
            deckFiltered.filter { item ->
                item.studyCard.matchesQuery(query) || item.deckName.lowercase().contains(query)
            }
        }

        val validIds = allExcluded.map { it.studyCard.entity.id }.toSet()
        ExcludedCardsUiState(
            items = filtered,
            decksWithExcluded = decksWithExcluded,
            allDecks = allDecks,
            folders = folders,
            selectedDeckId = effectiveDeckFilter,
            searchQuery = local.searchQuery,
            isSelectionMode = local.isSelectionMode,
            selectedCardIds = local.selectedCardIds.intersect(validIds),
            editingCard = local.editingCard
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExcludedCardsUiState()
    )

    fun setSearchQuery(query: String) {
        localFlow.update { it.copy(searchQuery = query) }
    }

    fun selectDeckFilter(deckId: Long?) {
        localFlow.update {
            it.copy(
                selectedDeckId = if (it.selectedDeckId == deckId) null else deckId
            )
        }
    }

    fun enterSelectionMode(initialCardId: Long? = null) {
        localFlow.update {
            val initial = if (initialCardId != null) setOf(initialCardId) else it.selectedCardIds
            it.copy(isSelectionMode = true, selectedCardIds = initial)
        }
    }

    fun exitSelectionMode() {
        localFlow.update { it.copy(isSelectionMode = false, selectedCardIds = emptySet()) }
    }

    fun toggleCardSelection(cardId: Long) {
        localFlow.update { state ->
            val next = if (cardId in state.selectedCardIds) {
                state.selectedCardIds - cardId
            } else {
                state.selectedCardIds + cardId
            }
            state.copy(selectedCardIds = next)
        }
    }

    fun selectAllVisible(visibleIds: List<Long>) {
        localFlow.update { state ->
            val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedCardIds }
            state.copy(selectedCardIds = if (allSelected) emptySet() else visibleIds.toSet())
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

    fun setCardExcluded(cardId: Long, excluded: Boolean) {
        viewModelScope.launch {
            repository.setCardsExcluded(listOf(cardId), excluded)
        }
    }

    fun moveCardToDeck(card: CardEntity, targetDeckId: Long) {
        viewModelScope.launch {
            repository.moveCardToDeck(card.id, targetDeckId)
        }
    }

    fun deleteCard(card: CardEntity) {
        viewModelScope.launch {
            repository.deleteCard(card)
        }
    }

    fun bulkRestoreSelected() {
        val ids = uiState.value.selectedCardIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setCardsExcluded(ids, excluded = false)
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

    class Factory(private val repository: SwipeAnkiRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExcludedCardsViewModel(repository) as T
        }
    }
}
