package com.example.ui.screens.study

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwipeAnkiRepository
import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.StudyCard
import com.example.data.local.StudyFilter
import com.example.data.local.StudyFocus
import com.example.data.local.TokenChip
import com.example.domain.srs.Sm2Scheduler
import com.example.domain.srs.SwipeQuality
import com.example.domain.tts.TtsManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StudyPhase {
    LOADING,
    EMPTY,
    ACTIVE,
    FINISHED
}

data class EditingCardTarget(
    val studyCard: StudyCard,
    val isDerivedListeningWarning: Boolean
)

sealed interface StudyEvent {
    data object HeartLost : StudyEvent
    data object ComboReached : StudyEvent
    data object Undone : StudyEvent
    data object CardUpdated : StudyEvent
    data class CardExcluded(val title: String) : StudyEvent
    data class QuestCompleted(val title: String, val rewardXp: Int) : StudyEvent
}

private data class StudyUndoSnapshot(
    val queue: List<StudyCard>,
    val completedCount: Int,
    val againCount: Int,
    val knownCount: Int,
    val correctAttempts: Int,
    val totalAttempts: Int,
    val mistakesInSession: Int,
    val comboStreak: Int,
    val sessionXpEarned: Int,
    val sessionCoinsEarned: Int,
    val heartsRemaining: Int,
    val xpBonusDisabled: Boolean,
    val isFlashcardRevealed: Boolean,
    val lastReviewedCardId: Long?,
    val previousCardEntity: CardEntity,
    val lastReviewWasCorrect: Boolean,
    val lastReviewXpDelta: Int,
    val lastReviewCoinsDelta: Int
)

data class StudyUiState(
    val phase: StudyPhase = StudyPhase.LOADING,
    val deckName: String = "",
    val modeTitle: String = "",
    val languageCode: String = "en-US",
    val focusFilter: StudyFocus = StudyFocus.DEFAULT,
    val queue: List<StudyCard> = emptyList(),
    val initialTotal: Int = 0,
    val completedCount: Int = 0,
    val againCount: Int = 0,
    val knownCount: Int = 0,
    val correctAttempts: Int = 0,
    val totalAttempts: Int = 0,
    val mistakesInSession: Int = 0,
    val cardGenerationKey: Int = 0,
    val canUndo: Boolean = false,
    val editingTarget: EditingCardTarget? = null,
    // Card-specific interactive state
    val isFlashcardRevealed: Boolean = false,
    val swipeBoolAnswered: Boolean = false,
    val swipeBoolUserWasCorrect: Boolean? = null,
    val selectedClozeOptionIndex: Int? = null,
    val selectedListeningMcOptionIndex: Int? = null,
    val wordOrderPool: List<TokenChip> = emptyList(),
    val wordOrderSelected: List<TokenChip> = emptyList(),
    val wordOrderChecked: Boolean = false,
    val wordOrderWasCorrect: Boolean? = null,
    // Audio state
    val isMediaMuted: Boolean = false,
    // Settings & Gamification
    val gamificationEnabled: Boolean = false,
    val isTestSession: Boolean = false,
    val autoTtsEnabled: Boolean = false,
    val comboStreak: Int = 0,
    val sessionXpEarned: Int = 0,
    val sessionCoinsEarned: Int = 0,
    val heartsRemaining: Int = Sm2Scheduler.MAX_HEARTS,
    val xpBonusDisabled: Boolean = false,
    val showOutOfHeartsDialog: Boolean = false
) {
    val currentCard: StudyCard? get() = queue.firstOrNull()
    val nextCard: StudyCard? get() = queue.getOrNull(1)
    val showHeartsUi: Boolean get() = gamificationEnabled && isTestSession

    val isCurrentTestAnswered: Boolean
        get() {
            val card = currentCard ?: return false
            return when (card.payload) {
                is CardPayload.Flashcard -> false
                is CardPayload.SwipeBool -> swipeBoolAnswered
                is CardPayload.ClozeMc -> selectedClozeOptionIndex != null
                is CardPayload.ListeningMc -> selectedListeningMcOptionIndex != null
                is CardPayload.WordOrder -> wordOrderChecked
                is CardPayload.ListeningOrder -> wordOrderChecked
            }
        }

    val currentTestWasCorrect: Boolean
        get() {
            val card = currentCard ?: return false
            return when (val p = card.payload) {
                is CardPayload.Flashcard -> false
                is CardPayload.SwipeBool -> swipeBoolUserWasCorrect == true
                is CardPayload.ClozeMc -> selectedClozeOptionIndex == p.correctIndex
                is CardPayload.ListeningMc -> selectedListeningMcOptionIndex == p.correctIndex
                is CardPayload.WordOrder -> wordOrderWasCorrect == true
                is CardPayload.ListeningOrder -> wordOrderWasCorrect == true
            }
        }

    val canSwipeToRate: Boolean
        get() {
            val card = currentCard ?: return false
            return when (card.payload) {
                is CardPayload.Flashcard -> true
                is CardPayload.SwipeBool -> true
                is CardPayload.ClozeMc -> selectedClozeOptionIndex != null
                is CardPayload.ListeningMc -> selectedListeningMcOptionIndex != null
                is CardPayload.WordOrder -> wordOrderChecked
                is CardPayload.ListeningOrder -> wordOrderChecked
            }
        }

    val progressFraction: Float
        get() = if (initialTotal > 0) (completedCount.toFloat() / initialTotal.toFloat()).coerceIn(0f, 1f) else 0f
    val accuracyPercent: Int
        get() = if (totalAttempts > 0) ((correctAttempts.toFloat() / totalAttempts.toFloat()) * 100f).toInt() else 100
    val comboMultiplier: Int
        get() = Sm2Scheduler.computeComboMultiplier(comboStreak)
}

class StudyViewModel(
    private val repository: SwipeAnkiRepository,
    appContext: Context,
    private val deckId: Long,
    private val tagFilter: String?,
    private val studyFilter: StudyFilter,
    private val practiceAll: Boolean,
    private val focusFilter: StudyFocus = StudyFocus.DEFAULT
) : ViewModel() {

    private val ttsManager = TtsManager(appContext)
    private val _uiState = MutableStateFlow(StudyUiState(focusFilter = focusFilter))
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StudyEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StudyEvent> = _events.asSharedFlow()

    private val undoStack = ArrayDeque<StudyUndoSnapshot>()
    private var lastAutoSpokenKey: Int = -1
    private var lastExcludedCard: StudyCard? = null
    private var lastReviewJob: Job? = null

    init {
        loadSession()
        viewModelScope.launch {
            ttsManager.isReady.collect { ready ->
                if (ready) {
                    val s = _uiState.value
                    val isListening = s.currentCard?.cardType?.isListening == true
                    if (s.phase == StudyPhase.ACTIVE && isListening && lastAutoSpokenKey != s.cardGenerationKey) {
                        lastAutoSpokenKey = s.cardGenerationKey
                        speakCurrentCard(slow = false)
                    }
                }
            }
        }
    }

    private fun loadSession() {
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            val deck = repository.getDeckById(deckId)
            val cards = repository.getStudyCards(
                deckId = deckId,
                tagFilter = tagFilter,
                studyFilter = studyFilter,
                includeAll = practiceAll,
                focusFilter = focusFilter
            )
            undoStack.clear()
            lastAutoSpokenKey = -1
            lastExcludedCard = null
            val firstCard = cards.firstOrNull()
            val initialPool = buildWordOrderPool(firstCard?.payload)
            val isTestMode = studyFilter.isTestMode
            val muted = ttsManager.isMediaVolumeMuted()
            val hearts = prefs.heartsRemaining.coerceIn(0, Sm2Scheduler.MAX_HEARTS)
            val outOfHeartsAtStart = prefs.gamificationEnabled && isTestMode && hearts == 0 && cards.isNotEmpty()
            val modeLabel = if (focusFilter == StudyFocus.DEFAULT) {
                studyFilter.label
            } else {
                "${studyFilter.label} • ${focusFilter.label}"
            }

            _uiState.value = StudyUiState(
                phase = if (cards.isEmpty()) StudyPhase.EMPTY else StudyPhase.ACTIVE,
                deckName = deck?.name ?: "Обучение",
                modeTitle = modeLabel,
                languageCode = deck?.languageCode ?: "en-US",
                focusFilter = focusFilter,
                queue = cards,
                initialTotal = cards.size,
                completedCount = 0,
                againCount = 0,
                knownCount = 0,
                canUndo = false,
                wordOrderPool = initialPool,
                isMediaMuted = muted,
                gamificationEnabled = prefs.gamificationEnabled,
                isTestSession = isTestMode,
                autoTtsEnabled = prefs.autoTtsEnabled,
                heartsRemaining = hearts,
                showOutOfHeartsDialog = outOfHeartsAtStart
            )

            if (firstCard?.cardType?.isListening == true && ttsManager.isReady.value && !muted) {
                lastAutoSpokenKey = 0
                speakCurrentCard(slow = false)
            }
        }
    }

    fun refreshMuteStatus() {
        _uiState.update { it.copy(isMediaMuted = ttsManager.isMediaVolumeMuted()) }
    }

    fun openVolumePanel() {
        ttsManager.showVolumePanel()
        refreshMuteStatus()
    }

    fun speakCurrentCard(slow: Boolean = false) {
        val state = _uiState.value
        val card = state.currentCard ?: return
        val muted = ttsManager.isMediaVolumeMuted()
        _uiState.update { it.copy(isMediaMuted = muted) }
        val textToSpeak = when (val p = card.payload) {
            is CardPayload.ListeningMc -> p.speechText
            is CardPayload.ListeningOrder -> p.speechText
            else -> card.entity.ttsText.ifBlank { fallbackSpeechText(card.payload) }
        }
        val rate = if (slow) 0.72f else 1.0f
        ttsManager.speak(textToSpeak, state.languageCode, speechRate = rate)
    }

    fun openEditCurrentCard() {
        val current = _uiState.value.currentCard ?: return
        val isDerived = current.cardType.isListening && current.entity.type != current.cardType.name
        if (!isDerived) {
            _uiState.update {
                it.copy(editingTarget = EditingCardTarget(current, isDerivedListeningWarning = false))
            }
            return
        }
        viewModelScope.launch {
            val realCard = repository.getStudyCardById(current.entity.id) ?: current
            _uiState.update {
                it.copy(editingTarget = EditingCardTarget(realCard, isDerivedListeningWarning = true))
            }
        }
    }

    fun dismissEditCard() {
        _uiState.update { it.copy(editingTarget = null) }
    }

    fun saveEditedCard(
        payload: CardPayload,
        tags: List<String>,
        explanation: String,
        ttsText: String
    ) {
        val target = _uiState.value.editingTarget ?: return
        viewModelScope.launch {
            val saved = repository.updateCardContent(
                cardId = target.studyCard.entity.id,
                payload = payload,
                tags = tags,
                explanation = explanation,
                ttsText = ttsText
            ) ?: run {
                _uiState.update { it.copy(editingTarget = null) }
                return@launch
            }

            val updatedForQueue = if (target.isDerivedListeningWarning && studyFilter.isListeningMode) {
                repository.getListeningStudyCards(deckId, tagFilter, studyFilter, focusFilter)
                    .find { it.entity.id == saved.entity.id } ?: saved
            } else {
                saved
            }

            _uiState.update { state ->
                val newQueue = state.queue.map { item ->
                    if (item.entity.id == saved.entity.id) updatedForQueue else item
                }
                val firstCard = newQueue.firstOrNull()
                val resetInteractive = firstCard?.entity?.id == saved.entity.id &&
                    firstCard.payload !is CardPayload.Flashcard
                state.copy(
                    queue = newQueue,
                    editingTarget = null,
                    swipeBoolAnswered = if (resetInteractive) false else state.swipeBoolAnswered,
                    swipeBoolUserWasCorrect = if (resetInteractive) null else state.swipeBoolUserWasCorrect,
                    selectedClozeOptionIndex = if (resetInteractive) null else state.selectedClozeOptionIndex,
                    selectedListeningMcOptionIndex = if (resetInteractive) null else state.selectedListeningMcOptionIndex,
                    wordOrderPool = if (resetInteractive) buildWordOrderPool(firstCard?.payload) else state.wordOrderPool,
                    wordOrderSelected = if (resetInteractive) emptyList() else state.wordOrderSelected,
                    wordOrderChecked = if (resetInteractive) false else state.wordOrderChecked,
                    wordOrderWasCorrect = if (resetInteractive) null else state.wordOrderWasCorrect
                )
            }
            _events.tryEmit(StudyEvent.CardUpdated)
        }
    }

    fun excludeCurrentCard() {
        val state = _uiState.value
        val card = state.currentCard ?: return
        lastExcludedCard = card
        val nextQueue = state.queue.filterNot { it.entity.id == card.entity.id }
        val nextPhase = if (nextQueue.isEmpty()) StudyPhase.FINISHED else StudyPhase.ACTIVE
        val nextKey = state.cardGenerationKey + 1
        val nextCard = nextQueue.firstOrNull()

        _uiState.update {
            it.copy(
                phase = nextPhase,
                queue = nextQueue,
                initialTotal = (it.initialTotal - 1).coerceAtLeast(it.completedCount),
                cardGenerationKey = nextKey,
                editingTarget = null,
                isFlashcardRevealed = false,
                swipeBoolAnswered = false,
                swipeBoolUserWasCorrect = null,
                selectedClozeOptionIndex = null,
                selectedListeningMcOptionIndex = null,
                wordOrderPool = buildWordOrderPool(nextCard?.payload),
                wordOrderSelected = emptyList(),
                wordOrderChecked = false,
                wordOrderWasCorrect = null,
                showOutOfHeartsDialog = it.showOutOfHeartsDialog && nextPhase == StudyPhase.ACTIVE
            )
        }

        if (nextPhase == StudyPhase.ACTIVE) {
            maybeAutoSpeakListeningCard(nextCard, nextKey)
        }

        viewModelScope.launch {
            repository.setCardsExcluded(listOf(card.entity.id), excluded = true)
        }
        _events.tryEmit(StudyEvent.CardExcluded(card.summaryTitle()))
    }

    fun undoLastExclude() {
        val restored = lastExcludedCard ?: return
        lastExcludedCard = null
        val state = _uiState.value
        val nextQueue = listOf(restored) + state.queue.filterNot { it.entity.id == restored.entity.id }
        val nextKey = state.cardGenerationKey + 1

        _uiState.update {
            it.copy(
                phase = StudyPhase.ACTIVE,
                queue = nextQueue,
                initialTotal = it.initialTotal + 1,
                cardGenerationKey = nextKey,
                isFlashcardRevealed = false,
                swipeBoolAnswered = false,
                swipeBoolUserWasCorrect = null,
                selectedClozeOptionIndex = null,
                selectedListeningMcOptionIndex = null,
                wordOrderPool = buildWordOrderPool(restored.payload),
                wordOrderSelected = emptyList(),
                wordOrderChecked = false,
                wordOrderWasCorrect = null
            )
        }

        viewModelScope.launch {
            repository.setCardsExcluded(listOf(restored.entity.id), excluded = false)
        }
        maybeAutoSpeakListeningCard(restored, nextKey)
    }

    private fun maybeAutoSpeak() {
        if (_uiState.value.autoTtsEnabled) {
            speakCurrentCard(slow = false)
        }
    }

    private fun maybeAutoSpeakListeningCard(card: StudyCard?, generationKey: Int) {
        if (card?.cardType?.isListening == true && lastAutoSpokenKey != generationKey) {
            val muted = ttsManager.isMediaVolumeMuted()
            _uiState.update { it.copy(isMediaMuted = muted) }
            if (ttsManager.isReady.value) {
                lastAutoSpokenKey = generationKey
                if (!muted) {
                    speakCurrentCard(slow = false)
                }
            }
        }
    }

    fun toggleFlashcardFlip() {
        val state = _uiState.value
        if (state.currentCard?.payload !is CardPayload.Flashcard) return
        val nextRevealed = !state.isFlashcardRevealed
        _uiState.update { it.copy(isFlashcardRevealed = nextRevealed) }
        if (nextRevealed) maybeAutoSpeak()
    }

    fun selectClozeOption(index: Int) {
        val state = _uiState.value
        val payload = state.currentCard?.payload as? CardPayload.ClozeMc ?: return
        if (state.selectedClozeOptionIndex != null) return
        if (index !in payload.options.indices) return
        val isWrong = index != payload.correctIndex
        _uiState.update { it.copy(selectedClozeOptionIndex = index) }
        if (isWrong && state.showHeartsUi) {
            applyHeartLoss()
        }
        maybeAutoSpeak()
    }

    fun selectListeningMcOption(index: Int) {
        val state = _uiState.value
        val payload = state.currentCard?.payload as? CardPayload.ListeningMc ?: return
        if (state.selectedListeningMcOptionIndex != null) return
        if (index !in payload.options.indices) return
        val isWrong = index != payload.correctIndex
        _uiState.update { it.copy(selectedListeningMcOptionIndex = index) }
        if (isWrong && state.showHeartsUi) {
            applyHeartLoss()
        }
    }

    fun toggleWordOrderTokenFromPool(chip: TokenChip) {
        val state = _uiState.value
        if (state.wordOrderChecked) return
        if (state.wordOrderSelected.any { it.id == chip.id }) return
        _uiState.update {
            it.copy(
                wordOrderPool = it.wordOrderPool.filterNot { item -> item.id == chip.id },
                wordOrderSelected = it.wordOrderSelected + chip
            )
        }
    }

    fun returnWordOrderTokenToPool(chip: TokenChip) {
        val state = _uiState.value
        if (state.wordOrderChecked) return
        if (state.wordOrderPool.any { it.id == chip.id }) return
        _uiState.update {
            it.copy(
                wordOrderSelected = it.wordOrderSelected.filterNot { item -> item.id == chip.id },
                wordOrderPool = it.wordOrderPool + chip
            )
        }
    }

    fun clearWordOrderSelection() {
        val state = _uiState.value
        if (state.wordOrderChecked) return
        _uiState.update {
            it.copy(
                wordOrderPool = it.wordOrderPool + it.wordOrderSelected,
                wordOrderSelected = emptyList()
            )
        }
    }

    fun checkWordOrder() {
        val state = _uiState.value
        val correctTokens = when (val p = state.currentCard?.payload) {
            is CardPayload.WordOrder -> p.correctTokens
            is CardPayload.ListeningOrder -> p.correctTokens
            else -> return
        }
        if (state.wordOrderChecked || state.wordOrderSelected.isEmpty()) return
        val userTokens = state.wordOrderSelected.map { it.text }
        val isCorrect = userTokens == correctTokens
        _uiState.update {
            it.copy(
                wordOrderChecked = true,
                wordOrderWasCorrect = isCorrect
            )
        }
        if (!isCorrect && state.showHeartsUi) {
            applyHeartLoss()
        }
        if (state.currentCard?.payload is CardPayload.WordOrder) {
            maybeAutoSpeak()
        }
    }

    fun onCardSwiped(isRightSwipe: Boolean) {
        val state = _uiState.value
        val card = state.currentCard ?: return

        if (card.payload is CardPayload.SwipeBool && !state.swipeBoolAnswered) {
            val userWasCorrect = isRightSwipe == card.payload.isCorrect
            _uiState.update {
                it.copy(
                    swipeBoolAnswered = true,
                    swipeBoolUserWasCorrect = userWasCorrect
                )
            }
            if (!userWasCorrect && state.showHeartsUi) {
                applyHeartLoss()
            }
            maybeAutoSpeak()
            return
        }

        // For ALL test cards already answered, automatically commit the actual answer result
        // (never allow manual swipe direction to override correctness!)
        val quality = if (card.payload !is CardPayload.Flashcard && state.isCurrentTestAnswered) {
            if (state.currentTestWasCorrect) SwipeQuality.GOOD else SwipeQuality.AGAIN
        } else {
            if (isRightSwipe) SwipeQuality.GOOD else SwipeQuality.AGAIN
        }

        // Hearts are strictly test-only — NEVER deducted on FLASHCARD mode!
        commitReviewAndAdvance(card, quality)
    }

    fun advanceAfterTest() {
        val state = _uiState.value
        val card = state.currentCard ?: return
        if (card.payload is CardPayload.Flashcard || !state.isCurrentTestAnswered) return
        val quality = if (state.currentTestWasCorrect) SwipeQuality.GOOD else SwipeQuality.AGAIN
        commitReviewAndAdvance(card, quality)
    }

    fun undoLastSwipe() {
        val snapshot = undoStack.removeLastOrNull() ?: return
        val firstCard = snapshot.queue.firstOrNull()
        val keepHearts = if (_uiState.value.isTestSession) _uiState.value.heartsRemaining else snapshot.heartsRemaining
        val nextKey = _uiState.value.cardGenerationKey + 1
        _uiState.update {
            it.copy(
                phase = StudyPhase.ACTIVE,
                queue = snapshot.queue,
                completedCount = snapshot.completedCount,
                againCount = snapshot.againCount,
                knownCount = snapshot.knownCount,
                correctAttempts = snapshot.correctAttempts,
                totalAttempts = snapshot.totalAttempts,
                mistakesInSession = snapshot.mistakesInSession,
                comboStreak = snapshot.comboStreak,
                sessionXpEarned = snapshot.sessionXpEarned,
                sessionCoinsEarned = snapshot.sessionCoinsEarned,
                heartsRemaining = keepHearts,
                xpBonusDisabled = snapshot.xpBonusDisabled,
                showOutOfHeartsDialog = false,
                cardGenerationKey = nextKey,
                canUndo = undoStack.isNotEmpty(),
                isFlashcardRevealed = snapshot.isFlashcardRevealed,
                swipeBoolAnswered = false,
                swipeBoolUserWasCorrect = null,
                selectedClozeOptionIndex = null,
                selectedListeningMcOptionIndex = null,
                wordOrderPool = buildWordOrderPool(firstCard?.payload),
                wordOrderSelected = emptyList(),
                wordOrderChecked = false,
                wordOrderWasCorrect = null
            )
        }
        val pendingReviewJob = lastReviewJob
        lastReviewJob = null
        val reviewedCardId = snapshot.lastReviewedCardId
        if (reviewedCardId != null) {
            viewModelScope.launch {
                pendingReviewJob?.join()
                repository.revertLastReview(
                    cardId = reviewedCardId,
                    wasCorrect = snapshot.lastReviewWasCorrect,
                    xpDelta = snapshot.lastReviewXpDelta,
                    coinsDelta = snapshot.lastReviewCoinsDelta,
                    previousCardState = snapshot.previousCardEntity
                )
            }
        }
        _events.tryEmit(StudyEvent.Undone)
        maybeAutoSpeakListeningCard(firstCard, nextKey)
    }

    fun continueWithoutXpBonus() {
        _uiState.update {
            it.copy(
                showOutOfHeartsDialog = false,
                xpBonusDisabled = true
            )
        }
    }

    fun dismissOutOfHeartsAndFinish() {
        _uiState.update {
            it.copy(
                showOutOfHeartsDialog = false,
                phase = StudyPhase.FINISHED
            )
        }
    }

    private fun applyHeartLoss() {
        val state = _uiState.value
        if (!state.showHeartsUi || state.xpBonusDisabled) return
        val optimistic = (state.heartsRemaining - 1).coerceAtLeast(0)
        _uiState.update {
            it.copy(
                heartsRemaining = optimistic,
                showOutOfHeartsDialog = optimistic == 0
            )
        }
        _events.tryEmit(StudyEvent.HeartLost)
        viewModelScope.launch {
            val persisted = repository.spendHeartIfAvailable()
            _uiState.update {
                it.copy(
                    heartsRemaining = persisted,
                    showOutOfHeartsDialog = persisted == 0 && !it.xpBonusDisabled
                )
            }
        }
    }

    private fun commitReviewAndAdvance(card: StudyCard, quality: SwipeQuality) {
        val state = _uiState.value
        val isCorrect = quality == SwipeQuality.GOOD
        val prevComboMult = Sm2Scheduler.computeComboMultiplier(state.comboStreak)
        val nextCombo = if (isCorrect) state.comboStreak + 1 else 0
        val nextComboMult = Sm2Scheduler.computeComboMultiplier(nextCombo)

        if (state.gamificationEnabled && nextComboMult > prevComboMult && nextComboMult >= 2) {
            _events.tryEmit(StudyEvent.ComboReached)
        }

        val awardRewards = state.gamificationEnabled && !state.xpBonusDisabled
        val xpGain = if (awardRewards) Sm2Scheduler.computeXpGain(isCorrect, nextCombo) else 0
        val coinsGain = if (awardRewards) Sm2Scheduler.computeCoinsGain(isCorrect, nextCombo) else 0

        undoStack.addLast(
            StudyUndoSnapshot(
                queue = state.queue,
                completedCount = state.completedCount,
                againCount = state.againCount,
                knownCount = state.knownCount,
                correctAttempts = state.correctAttempts,
                totalAttempts = state.totalAttempts,
                mistakesInSession = state.mistakesInSession,
                comboStreak = state.comboStreak,
                sessionXpEarned = state.sessionXpEarned,
                sessionCoinsEarned = state.sessionCoinsEarned,
                heartsRemaining = state.heartsRemaining,
                xpBonusDisabled = state.xpBonusDisabled,
                isFlashcardRevealed = state.isFlashcardRevealed,
                lastReviewedCardId = card.entity.id,
                previousCardEntity = card.entity,
                lastReviewWasCorrect = isCorrect,
                lastReviewXpDelta = xpGain,
                lastReviewCoinsDelta = coinsGain
            )
        )
        if (undoStack.size > 30) {
            undoStack.removeFirst()
        }

        val remainingWithoutFirst = state.queue.drop(1)
        val nextQueue = if (isCorrect) remainingWithoutFirst else remainingWithoutFirst + card
        val nextCompleted = if (isCorrect) state.completedCount + 1 else state.completedCount
        val nextMistakes = state.mistakesInSession + if (!isCorrect) 1 else 0
        val nextTotalAttempts = state.totalAttempts + 1
        val nextCard = nextQueue.firstOrNull()
        val nextPhase = if (nextQueue.isEmpty()) StudyPhase.FINISHED else StudyPhase.ACTIVE
        val nextGenKey = state.cardGenerationKey + 1

        _uiState.update {
            it.copy(
                phase = nextPhase,
                queue = nextQueue,
                completedCount = nextCompleted,
                againCount = it.againCount + if (!isCorrect) 1 else 0,
                knownCount = it.knownCount + if (isCorrect) 1 else 0,
                correctAttempts = it.correctAttempts + if (isCorrect) 1 else 0,
                totalAttempts = nextTotalAttempts,
                mistakesInSession = nextMistakes,
                cardGenerationKey = nextGenKey,
                canUndo = undoStack.isNotEmpty(),
                isFlashcardRevealed = false,
                swipeBoolAnswered = false,
                swipeBoolUserWasCorrect = null,
                selectedClozeOptionIndex = null,
                selectedListeningMcOptionIndex = null,
                wordOrderPool = buildWordOrderPool(nextCard?.payload),
                wordOrderSelected = emptyList(),
                wordOrderChecked = false,
                wordOrderWasCorrect = null,
                comboStreak = nextCombo,
                sessionXpEarned = it.sessionXpEarned + xpGain,
                sessionCoinsEarned = it.sessionCoinsEarned + coinsGain,
                showOutOfHeartsDialog = it.showOutOfHeartsDialog && nextPhase == StudyPhase.ACTIVE
            )
        }

        if (nextPhase == StudyPhase.ACTIVE) {
            maybeAutoSpeakListeningCard(nextCard, nextGenKey)
        }

        lastReviewJob = viewModelScope.launch {
            val (_, completedQuests) = repository.recordSwipeReview(
                card = card.entity,
                quality = quality,
                xpDelta = xpGain,
                currentCombo = nextCombo,
                gamificationEnabled = awardRewards,
                isListeningCard = card.cardType.isListening,
                coinsDelta = coinsGain
            )
            completedQuests.forEach { (title, reward) ->
                _events.tryEmit(StudyEvent.QuestCompleted(title, reward))
            }

            if (nextPhase == StudyPhase.FINISHED) {
                val survived = state.isTestSession && !state.xpBonusDisabled && state.heartsRemaining > 0
                val isPerfect = nextMistakes == 0 && nextTotalAttempts > 0
                val sessionQuests = repository.recordSessionCompleted(
                    survivedWithHearts = survived,
                    gamificationEnabled = awardRewards,
                    isPerfect = isPerfect
                )
                sessionQuests.forEach { (title, reward) ->
                    _events.tryEmit(StudyEvent.QuestCompleted(title, reward))
                }
            }
        }
    }

    private fun buildWordOrderPool(payload: CardPayload?): List<TokenChip> {
        val combined = when (payload) {
            is CardPayload.WordOrder -> payload.correctTokens + payload.extraTokens
            is CardPayload.ListeningOrder -> payload.correctTokens + payload.extraTokens
            else -> return emptyList()
        }
        return combined.mapIndexed { index, token ->
            TokenChip(id = index, text = token)
        }.shuffled()
    }

    private fun fallbackSpeechText(payload: CardPayload): String = when (payload) {
        is CardPayload.Flashcard -> payload.frontContext.ifBlank { payload.front }
        is CardPayload.SwipeBool -> if (payload.isCorrect) payload.statement else payload.correction
        is CardPayload.ClozeMc -> payload.question.replace("___", payload.options.getOrElse(payload.correctIndex) { "" })
        is CardPayload.WordOrder -> payload.correctTokens.joinToString(" ")
        is CardPayload.ListeningMc -> payload.speechText
        is CardPayload.ListeningOrder -> payload.speechText
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
    }

    class Factory(
        private val repository: SwipeAnkiRepository,
        private val appContext: Context,
        private val deckId: Long,
        private val tagFilter: String?,
        private val studyFilter: StudyFilter,
        private val practiceAll: Boolean,
        private val focusFilter: StudyFocus = StudyFocus.DEFAULT
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudyViewModel(repository, appContext, deckId, tagFilter, studyFilter, practiceAll, focusFilter) as T
        }
    }
}
