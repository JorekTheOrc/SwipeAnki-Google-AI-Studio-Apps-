package com.example.ui.screens.generator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwipeAnkiRepository
import com.example.data.local.CardType
import com.example.data.local.DeckEntity
import com.example.data.local.PromptPresetEntity
import com.example.data.local.parseTagsCsv
import com.example.data.parser.AnkiDelimiter
import com.example.data.parser.CardJsonParser
import com.example.data.parser.ImportParseResult
import com.example.domain.prompt.GeneratorMode
import com.example.domain.prompt.PromptBuilder
import com.example.domain.prompt.PromptConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GeneratorTab(val label: String) {
    CREATE("Создать запрос"),
    IMPORT("Вставить ответ")
}

data class DuplicatePresetPrompt(
    val newTitle: String,
    val existingPreset: PromptPresetEntity
)

data class GeneratorUiState(
    val activeTab: GeneratorTab = GeneratorTab.CREATE,
    val config: PromptConfig = PromptConfig(),
    val presets: List<PromptPresetEntity> = emptyList(),
    val selectedPresetId: Long? = null,
    val decks: List<DeckEntity> = emptyList(),
    val selectedDeckId: Long? = null,
    val createNewDeckFromSuggestion: Boolean = false,
    val rawImportText: String = "",
    val extraImportTags: String = "",
    val ankiDelimiter: AnkiDelimiter = AnkiDelimiter.AUTO,
    val customDelimiter: String = "",
    val swapAnkiSides: Boolean = false,
    val parseResult: ImportParseResult? = null,
    val statusMessage: String? = null,
    val duplicatePresetPrompt: DuplicatePresetPrompt? = null
) {
    val generatedPrompt: String get() = PromptBuilder.buildPrompt(config)
}

class GeneratorViewModel(
    private val repository: SwipeAnkiRepository,
    initialDeckId: Long? = null
) : ViewModel() {

    private data class DraftState(
        val activeTab: GeneratorTab = GeneratorTab.CREATE,
        val config: PromptConfig = PromptConfig(),
        val selectedPresetId: Long? = null,
        val selectedDeckId: Long? = null,
        val createNewDeckFromSuggestion: Boolean = false,
        val rawImportText: String = "",
        val extraImportTags: String = "",
        val ankiDelimiter: AnkiDelimiter = AnkiDelimiter.AUTO,
        val customDelimiter: String = "",
        val swapAnkiSides: Boolean = false,
        val parseResult: ImportParseResult? = null,
        val statusMessage: String? = null,
        val duplicatePresetPrompt: DuplicatePresetPrompt? = null
    )

    private val draftFlow = MutableStateFlow(DraftState(selectedDeckId = initialDeckId))

    val uiState: StateFlow<GeneratorUiState> = combine(
        draftFlow,
        repository.allPresetsFlow,
        repository.allDecksFlow
    ) { draft, presets, decks ->
        val validDeckId = draft.selectedDeckId?.takeIf { id -> decks.any { it.id == id } }
            ?: decks.firstOrNull()?.id

        GeneratorUiState(
            activeTab = draft.activeTab,
            config = draft.config,
            presets = presets,
            selectedPresetId = draft.selectedPresetId,
            decks = decks,
            selectedDeckId = validDeckId,
            createNewDeckFromSuggestion = draft.createNewDeckFromSuggestion,
            rawImportText = draft.rawImportText,
            extraImportTags = draft.extraImportTags,
            ankiDelimiter = draft.ankiDelimiter,
            customDelimiter = draft.customDelimiter,
            swapAnkiSides = draft.swapAnkiSides,
            parseResult = draft.parseResult,
            statusMessage = draft.statusMessage,
            duplicatePresetPrompt = draft.duplicatePresetPrompt
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GeneratorUiState()
    )

    fun setTab(tab: GeneratorTab) {
        draftFlow.update { it.copy(activeTab = tab) }
    }

    fun selectDeckForImport(deckId: Long) {
        draftFlow.update { it.copy(selectedDeckId = deckId, createNewDeckFromSuggestion = false) }
    }

    fun toggleCreateNewDeck(enabled: Boolean) {
        draftFlow.update { it.copy(createNewDeckFromSuggestion = enabled) }
    }

    fun updateConfig(transform: (PromptConfig) -> PromptConfig) {
        draftFlow.update { it.copy(config = transform(it.config), selectedPresetId = null) }
    }

    fun toggleTestType(type: CardType) {
        if (!type.isTest) return
        draftFlow.update { draft ->
            val current = draft.config.selectedTestTypes
            val updated = if (current.contains(type)) {
                if (current.size > 1) current - type else current
            } else {
                current + type
            }
            draft.copy(
                config = draft.config.copy(selectedTestTypes = updated),
                selectedPresetId = null
            )
        }
    }

    fun applyPreset(preset: PromptPresetEntity) {
        val selectedTests = buildSet {
            if (preset.swipeBoolCount > 0) add(CardType.SWIPE_BOOL)
            if (preset.clozeCount > 0) add(CardType.CLOZE_MC)
            if (preset.wordOrderCount > 0) add(CardType.WORD_ORDER)
            if (preset.listeningMcCount > 0) add(CardType.LISTENING_MC)
            if (preset.listeningOrderCount > 0) add(CardType.LISTENING_ORDER)
        }.ifEmpty { setOf(CardType.SWIPE_BOOL, CardType.CLOZE_MC, CardType.WORD_ORDER) }

        val testsTotal = preset.swipeBoolCount +
            preset.clozeCount +
            preset.wordOrderCount +
            preset.listeningMcCount +
            preset.listeningOrderCount

        val mode = when {
            preset.flashcardCount > 0 && testsTotal > 0 -> GeneratorMode.MIXED
            preset.flashcardCount > 0 -> GeneratorMode.CARDS
            else -> GeneratorMode.TESTS
        }
        val total = (preset.flashcardCount + testsTotal).coerceIn(2, 100)

        draftFlow.update {
            it.copy(
                selectedPresetId = preset.id,
                config = PromptConfig(
                    mode = mode,
                    selectedTestTypes = selectedTests,
                    totalCount = total,
                    targetLanguage = preset.targetLanguage,
                    explanationLanguage = preset.explanationLanguage,
                    topic = preset.topic,
                    cefrLevel = preset.cefrLevel,
                    clozeOptionsCount = preset.clozeOptionsCount
                )
            )
        }
    }

    private fun buildPresetEntity(title: String): PromptPresetEntity {
        val cfg = draftFlow.value.config
        val dist = cfg.distributeCounts()
        return PromptPresetEntity(
            title = title,
            targetLanguage = cfg.targetLanguage,
            explanationLanguage = cfg.explanationLanguage,
            topic = cfg.topic,
            cefrLevel = cfg.cefrLevel,
            flashcardCount = dist[CardType.FLASHCARD] ?: 0,
            swipeBoolCount = dist[CardType.SWIPE_BOOL] ?: 0,
            clozeCount = dist[CardType.CLOZE_MC] ?: 0,
            wordOrderCount = dist[CardType.WORD_ORDER] ?: 0,
            listeningMcCount = dist[CardType.LISTENING_MC] ?: 0,
            listeningOrderCount = dist[CardType.LISTENING_ORDER] ?: 0,
            clozeOptionsCount = cfg.clozeOptionsCount,
            isBuiltIn = false
        )
    }

    fun saveCurrentAsPreset(title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val existing = repository.findPresetByTitleIgnoreCase(cleanTitle)
            if (existing != null) {
                draftFlow.update {
                    it.copy(duplicatePresetPrompt = DuplicatePresetPrompt(cleanTitle, existing))
                }
            } else {
                val id = repository.savePreset(buildPresetEntity(cleanTitle))
                draftFlow.update {
                    it.copy(selectedPresetId = id, statusMessage = "Пресет «$cleanTitle» сохранен")
                }
            }
        }
    }

    fun resolveDuplicatePreset(replaceExisting: Boolean) {
        val prompt = draftFlow.value.duplicatePresetPrompt ?: return
        viewModelScope.launch {
            val entity = buildPresetEntity(prompt.newTitle)
            if (replaceExisting && !prompt.existingPreset.isBuiltIn) {
                val id = repository.replacePreset(prompt.existingPreset, entity)
                draftFlow.update {
                    it.copy(
                        selectedPresetId = id,
                        duplicatePresetPrompt = null,
                        statusMessage = "Пресет «${prompt.newTitle}» обновлён"
                    )
                }
            } else {
                val id = repository.savePreset(entity)
                draftFlow.update {
                    it.copy(
                        selectedPresetId = id,
                        duplicatePresetPrompt = null,
                        statusMessage = "Пресет «${prompt.newTitle}» сохранён как новый"
                    )
                }
            }
        }
    }

    fun dismissDuplicatePresetPrompt() {
        draftFlow.update { it.copy(duplicatePresetPrompt = null) }
    }

    fun deletePreset(preset: PromptPresetEntity) {
        if (preset.isBuiltIn) return
        viewModelScope.launch {
            repository.deletePreset(preset)
            draftFlow.update {
                it.copy(
                    selectedPresetId = if (it.selectedPresetId == preset.id) null else it.selectedPresetId,
                    statusMessage = "Пресет удален"
                )
            }
        }
    }

    private fun reparseDraft(draft: DraftState): ImportParseResult? {
        if (draft.rawImportText.isBlank()) return null
        return CardJsonParser.parseImport(
            rawText = draft.rawImportText,
            ankiDelimiter = draft.ankiDelimiter,
            customDelimiter = draft.customDelimiter,
            swapAnkiSides = draft.swapAnkiSides
        )
    }

    fun updateImportText(text: String) {
        draftFlow.update { current ->
            val updated = current.copy(rawImportText = text)
            updated.copy(parseResult = reparseDraft(updated))
        }
    }

    fun updateAnkiDelimiter(delimiter: AnkiDelimiter) {
        draftFlow.update { current ->
            val updated = current.copy(ankiDelimiter = delimiter)
            updated.copy(parseResult = reparseDraft(updated))
        }
    }

    fun updateCustomDelimiter(delimiter: String) {
        draftFlow.update { current ->
            val updated = current.copy(customDelimiter = delimiter)
            updated.copy(parseResult = reparseDraft(updated))
        }
    }

    fun toggleSwapAnkiSides() {
        draftFlow.update { current ->
            val updated = current.copy(swapAnkiSides = !current.swapAnkiSides)
            updated.copy(parseResult = reparseDraft(updated))
        }
    }

    fun updateExtraImportTags(tagsText: String) {
        draftFlow.update { it.copy(extraImportTags = tagsText) }
    }

    fun importParsedCards(onImported: (count: Int) -> Unit) {
        val snapshot = uiState.value
        val result = snapshot.parseResult ?: return
        if (!result.hasValidCards) return
        val mergedDeckTags = (result.tags + snapshot.extraImportTags.parseTagsCsv()).distinct()

        viewModelScope.launch {
            val targetDeckId = if (snapshot.createNewDeckFromSuggestion || snapshot.selectedDeckId == null) {
                val deckName = result.deckSuggestion.ifBlank {
                    "${snapshot.config.targetLanguage.substringBefore(" (")} ${snapshot.config.cefrLevel}"
                }
                val langCode = PromptBuilder.detectLanguageCode(snapshot.config.targetLanguage)
                repository.createDeck(deckName, langCode, mergedDeckTags)
            } else {
                snapshot.selectedDeckId
            }

            val summary = repository.importCards(
                targetDeckId = targetDeckId,
                cards = result.validCards,
                deckTags = mergedDeckTags
            )
            val totalSkippedDuplicates = result.duplicatesInBatchCount + summary.skippedDuplicatesCount

            draftFlow.update {
                it.copy(
                    rawImportText = "",
                    extraImportTags = "",
                    parseResult = null,
                    createNewDeckFromSuggestion = false,
                    selectedDeckId = targetDeckId,
                    statusMessage = "Готово к импорту: ${summary.importedCount} • Дубликатов пропущено: $totalSkippedDuplicates"
                )
            }
            onImported(summary.importedCount)
        }
    }

    fun clearStatusMessage() {
        draftFlow.update { it.copy(statusMessage = null) }
    }

    fun showMessage(message: String) {
        draftFlow.update { it.copy(statusMessage = message) }
    }

    class Factory(
        private val repository: SwipeAnkiRepository,
        private val initialDeckId: Long?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GeneratorViewModel(repository, initialDeckId) as T
        }
    }
}
