package com.example.data

import com.example.data.local.ActivityDao
import com.example.data.local.BulkTagAction
import com.example.data.local.CardDao
import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.CardType
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DeckDao
import com.example.data.local.DeckEntity
import com.example.data.local.DeckWithStats
import com.example.data.local.ExcludedCardItem
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.local.ImportSummary
import com.example.data.local.PromptPresetDao
import com.example.data.local.PromptPresetEntity
import com.example.data.local.StudyCard
import com.example.data.local.StudyFilter
import com.example.data.local.StudyFocus
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.parseTagsCsv
import com.example.data.local.toTagsCsv
import com.example.data.parser.CardJsonParser
import com.example.data.parser.ParsedCard
import com.example.domain.gamification.ChestRewardResult
import com.example.domain.gamification.ShopItem
import com.example.domain.srs.Sm2Scheduler
import com.example.domain.srs.Sm2UpdateResult
import com.example.domain.srs.SwipeQuality
import com.example.domain.study.ListeningTestGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SwipeAnkiRepository(
    private val folderDao: FolderDao,
    private val deckDao: DeckDao,
    private val cardDao: CardDao,
    private val presetDao: PromptPresetDao,
    private val activityDao: ActivityDao,
    private val preferencesDataStore: UserPreferencesDataStore
) {
    val preferencesFlow: Flow<UserPreferences> = preferencesDataStore.preferencesFlow
    val allFoldersFlow: Flow<List<FolderEntity>> = folderDao.observeAllFolders()
    val allDecksFlow: Flow<List<DeckEntity>> = deckDao.observeAllDecks()
    val allPresetsFlow: Flow<List<PromptPresetEntity>> = presetDao.observeAllPresets()
    val allActivityFlow: Flow<List<DailyActivityEntity>> = activityDao.observeAllActivity()
    val learnedCardsCountFlow: Flow<Int> = cardDao.observeLearnedCardsCount()
    val totalCardsCountFlow: Flow<Int> = cardDao.observeTotalCardsCount()
    val excludedCardsCountFlow: Flow<Int> = cardDao.observeExcludedCardsCount()

    val observeExcludedCardsFlow: Flow<List<ExcludedCardItem>> =
        combine(cardDao.observeExcludedCards(), deckDao.observeAllDecks()) { cards, decks ->
            val deckNames = decks.associateBy({ it.id }, { it.name })
            cards.mapNotNull { entity ->
                val payload = CardJsonParser.decodePayload(entity.payloadJson) ?: return@mapNotNull null
                ExcludedCardItem(
                    studyCard = StudyCard(
                        entity = entity,
                        payload = payload,
                        tags = entity.tagsCsv.parseTagsCsv()
                    ),
                    deckName = deckNames[entity.deckId] ?: "Колода"
                )
            }
        }

    val decksWithStatsFlow: Flow<List<DeckWithStats>> =
        combine(deckDao.observeAllDecks(), cardDao.observeAllCards()) { decks, cards ->
            val now = System.currentTimeMillis()
            val cardsByDeck = cards.groupBy { it.deckId }
            decks.map { deck ->
                val allDeckCards = cardsByDeck[deck.id].orEmpty()
                val activeCards = allDeckCards.filterNot { it.isExcluded }
                val flashcards = activeCards.filter { it.type == CardType.FLASHCARD.name }
                val tests = activeCards.filter { it.type != CardType.FLASHCARD.name }
                val combinedTags = (deck.tagsCsv.parseTagsCsv() +
                    activeCards.flatMap { it.tagsCsv.parseTagsCsv() }).distinct()
                val searchTexts = activeCards.map { entity ->
                    val payload = CardJsonParser.decodePayload(entity.payloadJson)
                    buildString {
                        if (payload != null) {
                            val study = StudyCard(entity, payload, entity.tagsCsv.parseTagsCsv())
                            append(study.summaryTitle()).append(' ')
                            append(study.summarySubtitle()).append(' ')
                        }
                        append(entity.explanation).append(' ')
                        append(entity.ttsText).append(' ')
                        append(entity.tagsCsv)
                    }.lowercase()
                }
                DeckWithStats(
                    deck = deck,
                    totalCards = activeCards.size,
                    dueCards = activeCards.count { it.dueAtMillis <= now },
                    newCardsCount = activeCards.count { Sm2Scheduler.isNewCard(it) },
                    lapsedCardsCount = activeCards.count { it.lapses > 0 },
                    hardCardsCount = activeCards.count { Sm2Scheduler.isHardCard(it) },
                    excludedCardsCount = allDeckCards.count { it.isExcluded },
                    flashcardCount = flashcards.size,
                    dueFlashcardCount = flashcards.count { it.dueAtMillis <= now },
                    testCount = tests.size,
                    dueTestCount = tests.count { it.dueAtMillis <= now },
                    swipeBoolCount = activeCards.count { it.type == CardType.SWIPE_BOOL.name },
                    clozeCount = activeCards.count { it.type == CardType.CLOZE_MC.name },
                    wordOrderCount = activeCards.count { it.type == CardType.WORD_ORDER.name },
                    listeningMcCount = activeCards.count { it.type == CardType.LISTENING_MC.name },
                    listeningOrderCount = activeCards.count { it.type == CardType.LISTENING_ORDER.name },
                    tags = combinedTags,
                    cardSearchTexts = searchTexts
                )
            }
        }

    fun observeDeckCards(deckId: Long): Flow<List<StudyCard>> =
        cardDao.observeCardsForDeck(deckId).map { entities ->
            entities.mapNotNull { entity ->
                val payload = CardJsonParser.decodePayload(entity.payloadJson) ?: return@mapNotNull null
                StudyCard(
                    entity = entity,
                    payload = payload,
                    tags = entity.tagsCsv.parseTagsCsv()
                )
            }
        }

    suspend fun getStudyCardById(cardId: Long): StudyCard? {
        val entity = cardDao.getCardById(cardId) ?: return null
        val payload = CardJsonParser.decodePayload(entity.payloadJson) ?: return null
        return StudyCard(entity = entity, payload = payload, tags = entity.tagsCsv.parseTagsCsv())
    }

    suspend fun getDeckById(deckId: Long): DeckEntity? = deckDao.getDeckById(deckId)

    suspend fun createFolder(name: String): Long =
        folderDao.insertFolder(FolderEntity(name = name.trim()))

    suspend fun renameFolder(folder: FolderEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            folderDao.updateFolder(folder.copy(name = trimmed))
        }
    }

    suspend fun deleteFolder(folder: FolderEntity) {
        deckDao.clearFolderFromDecks(folder.id)
        folderDao.deleteFolder(folder)
    }

    suspend fun createDeck(
        name: String,
        languageCode: String,
        tags: List<String> = emptyList(),
        folderId: Long? = null
    ): Long {
        return deckDao.insertDeck(
            DeckEntity(
                name = name.trim(),
                languageCode = languageCode.ifBlank { "auto" },
                tagsCsv = tags.toTagsCsv(),
                folderId = folderId
            )
        )
    }

    suspend fun updateDeck(
        deck: DeckEntity,
        name: String,
        languageCode: String,
        tags: List<String>,
        folderId: Long?
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        deckDao.updateDeck(
            deck.copy(
                name = trimmed,
                languageCode = languageCode.ifBlank { "auto" },
                tagsCsv = tags.toTagsCsv(),
                folderId = folderId
            )
        )
    }

    suspend fun moveDeckToFolder(deckId: Long, folderId: Long?) =
        deckDao.moveDeckToFolder(deckId, folderId)

    suspend fun moveCardToDeck(cardId: Long, targetDeckId: Long) =
        cardDao.moveCardToDeck(cardId, targetDeckId)

    suspend fun deleteDeck(deck: DeckEntity) = deckDao.deleteDeck(deck)

    suspend fun deleteCard(card: CardEntity) = cardDao.deleteCard(card)

    suspend fun deleteCardsByIds(cardIds: List<Long>) {
        if (cardIds.isEmpty()) return
        cardDao.deleteCardsByIds(cardIds)
    }

    suspend fun setCardsExcluded(cardIds: List<Long>, excluded: Boolean) {
        if (cardIds.isEmpty()) return
        cardDao.setCardsExcluded(cardIds, excluded)
    }

    suspend fun moveCardsToDeck(cardIds: List<Long>, targetDeckId: Long) {
        if (cardIds.isEmpty()) return
        cardDao.moveCardsToDeck(cardIds, targetDeckId)
    }

    suspend fun bulkUpdateCardTags(
        cardIds: List<Long>,
        tags: List<String>,
        action: BulkTagAction
    ) {
        if (cardIds.isEmpty()) return
        val normalized = tags.map { it.trim().removePrefix("#").lowercase() }.filter { it.isNotEmpty() }.distinct()
        val entities = cardDao.getCardsByIds(cardIds)
        if (entities.isEmpty()) return
        val updated = entities.map { card ->
            val current = card.tagsCsv.parseTagsCsv()
            val nextTags = when (action) {
                BulkTagAction.ADD -> (current + normalized).distinct()
                BulkTagAction.REPLACE -> normalized
                BulkTagAction.REMOVE -> current.filterNot { it in normalized }
            }
            card.copy(tagsCsv = nextTags.toTagsCsv())
        }
        cardDao.updateCards(updated)
    }

    suspend fun updateCardContent(
        cardId: Long,
        payload: CardPayload,
        tags: List<String>,
        explanation: String,
        ttsText: String
    ): StudyCard? {
        val existing = cardDao.getCardById(cardId) ?: return null
        val updatedType = when (payload) {
            is CardPayload.Flashcard -> CardType.FLASHCARD
            is CardPayload.SwipeBool -> CardType.SWIPE_BOOL
            is CardPayload.ClozeMc -> CardType.CLOZE_MC
            is CardPayload.WordOrder -> CardType.WORD_ORDER
            is CardPayload.ListeningMc -> CardType.LISTENING_MC
            is CardPayload.ListeningOrder -> CardType.LISTENING_ORDER
        }
        val cleanTags = tags.toTagsCsv()
        val updatedEntity = existing.copy(
            type = updatedType.name,
            payloadJson = CardJsonParser.encodePayload(payload),
            tagsCsv = cleanTags,
            explanation = explanation.trim(),
            ttsText = ttsText.trim()
        )
        cardDao.updateCard(updatedEntity)
        return StudyCard(
            entity = updatedEntity,
            payload = payload,
            tags = cleanTags.parseTagsCsv()
        )
    }

    suspend fun createCard(
        deckId: Long,
        payload: CardPayload,
        tags: List<String>,
        explanation: String,
        ttsText: String
    ): Long {
        val cardType = when (payload) {
            is CardPayload.Flashcard -> CardType.FLASHCARD
            is CardPayload.SwipeBool -> CardType.SWIPE_BOOL
            is CardPayload.ClozeMc -> CardType.CLOZE_MC
            is CardPayload.WordOrder -> CardType.WORD_ORDER
            is CardPayload.ListeningMc -> CardType.LISTENING_MC
            is CardPayload.ListeningOrder -> CardType.LISTENING_ORDER
        }
        val cleanTags = tags.toTagsCsv()
        val resolvedTts = ttsText.trim().ifBlank {
            ListeningTestGenerator.extractSpeechText(
                entity = CardEntity(deckId = deckId, type = cardType.name, payloadJson = ""),
                payload = payload
            )
        }
        val entity = CardEntity(
            deckId = deckId,
            type = cardType.name,
            payloadJson = CardJsonParser.encodePayload(payload),
            tagsCsv = cleanTags,
            explanation = explanation.trim(),
            ttsText = resolvedTts,
            dueAtMillis = 0L
        )
        val id = cardDao.insertCard(entity)
        val cleanTagList = cleanTags.parseTagsCsv()
        if (cleanTagList.isNotEmpty()) {
            val deck = deckDao.getDeckById(deckId)
            if (deck != null) {
                val merged = (deck.tagsCsv.parseTagsCsv() + cleanTagList).distinct()
                deckDao.updateDeck(deck.copy(tagsCsv = merged.toTagsCsv()))
            }
        }
        return id
    }

    suspend fun getStudyCards(
        deckId: Long,
        tagFilter: String?,
        studyFilter: StudyFilter = StudyFilter.MIXED,
        includeAll: Boolean = false,
        focusFilter: StudyFocus = StudyFocus.DEFAULT
    ): List<StudyCard> {
        if (studyFilter.isListeningMode) {
            return getListeningStudyCards(deckId, tagFilter, studyFilter, focusFilter)
        }
        val now = System.currentTimeMillis()
        val entities = when (focusFilter) {
            StudyFocus.NEW_ONLY -> cardDao.getCardsForDeck(deckId).filter { Sm2Scheduler.isNewCard(it) }
            StudyFocus.HARD_ONLY -> cardDao.getCardsForDeck(deckId)
                .filter { Sm2Scheduler.isHardCard(it) }
                .sortedWith(
                    compareByDescending<CardEntity> { Sm2Scheduler.hardScore(it) }
                        .thenByDescending { it.wrongCount }
                        .thenByDescending { it.lapses }
                        .thenBy { it.dueAtMillis }
                )
            StudyFocus.DEFAULT -> if (includeAll) {
                cardDao.getCardsForDeck(deckId)
            } else {
                cardDao.getDueCardsForDeck(deckId, now)
            }
        }
        val normalizedTag = tagFilter?.trim()?.removePrefix("#")?.lowercase().orEmpty()
        return entities
            .filter { entity ->
                studyFilter.matches(entity.type) &&
                    (normalizedTag.isEmpty() || entity.tagsCsv.parseTagsCsv().contains(normalizedTag))
            }
            .mapNotNull { entity ->
                val payload = CardJsonParser.decodePayload(entity.payloadJson) ?: return@mapNotNull null
                StudyCard(
                    entity = entity,
                    payload = payload,
                    tags = entity.tagsCsv.parseTagsCsv()
                )
            }
    }

    suspend fun getListeningStudyCards(
        deckId: Long,
        tagFilter: String?,
        studyFilter: StudyFilter,
        focusFilter: StudyFocus = StudyFocus.DEFAULT
    ): List<StudyCard> {
        val normalizedTag = tagFilter?.trim()?.removePrefix("#")?.lowercase().orEmpty()
        val allEntities = cardDao.getCardsForDeck(deckId)
        val poolCards = allEntities
            .filter { entity ->
                normalizedTag.isEmpty() || entity.tagsCsv.parseTagsCsv().contains(normalizedTag)
            }
            .mapNotNull { entity ->
                val payload = CardJsonParser.decodePayload(entity.payloadJson) ?: return@mapNotNull null
                StudyCard(
                    entity = entity,
                    payload = payload,
                    tags = entity.tagsCsv.parseTagsCsv()
                )
            }
        val targetIds: Set<Long>? = when (focusFilter) {
            StudyFocus.DEFAULT -> null
            StudyFocus.NEW_ONLY -> poolCards.filter { Sm2Scheduler.isNewCard(it.entity) }.map { it.entity.id }.toSet()
            StudyFocus.HARD_ONLY -> poolCards.filter { Sm2Scheduler.isHardCard(it.entity) }.map { it.entity.id }.toSet()
        }
        val queue = when (studyFilter) {
            StudyFilter.LISTENING_MC -> ListeningTestGenerator.buildListeningMcQueue(
                allDeckCards = poolCards,
                targetCardIds = targetIds
            )
            StudyFilter.LISTENING_ORDER -> ListeningTestGenerator.buildListeningOrderQueue(
                allDeckCards = poolCards,
                targetCardIds = targetIds
            )
            else -> emptyList()
        }
        return if (focusFilter == StudyFocus.HARD_ONLY) {
            queue.sortedByDescending { Sm2Scheduler.hardScore(it.entity) }
        } else {
            queue
        }
    }

    suspend fun recordSwipeReview(
        card: CardEntity,
        quality: SwipeQuality,
        xpDelta: Int,
        currentCombo: Int,
        gamificationEnabled: Boolean,
        isListeningCard: Boolean = false,
        coinsDelta: Int = 0
    ): Pair<Sm2UpdateResult, List<Pair<String, Int>>> {
        val now = System.currentTimeMillis()
        val result = Sm2Scheduler.applySwipe(card, quality, now)
        cardDao.updateCard(result.updatedCard)

        val todayEpoch = Sm2Scheduler.currentLocalEpochDay(now)
        val existing = activityDao.getByDay(todayEpoch)
        val isCorrect = quality == SwipeQuality.GOOD
        activityDao.upsert(
            DailyActivityEntity(
                dateEpochDay = todayEpoch,
                reviewedCount = (existing?.reviewedCount ?: 0) + 1,
                correctCount = (existing?.correctCount ?: 0) + if (isCorrect) 1 else 0
            )
        )

        if (xpDelta > 0) {
            preferencesDataStore.addXp(xpDelta)
        }
        val isTestCard = isListeningCard || card.type != CardType.FLASHCARD.name
        val completedQuests = preferencesDataStore.recordReviewProgress(
            isTestCard = isTestCard,
            currentCombo = currentCombo,
            gamificationEnabled = gamificationEnabled,
            isListeningCard = isListeningCard,
            coinsDelta = coinsDelta
        )
        return result to completedQuests
    }

    suspend fun revertLastReview(
        cardId: Long,
        wasCorrect: Boolean,
        xpDelta: Int,
        coinsDelta: Int,
        previousCardState: CardEntity? = null
    ) {
        val todayEpoch = Sm2Scheduler.currentLocalEpochDay()
        val existingActivity = activityDao.getByDay(todayEpoch)
        if (existingActivity != null) {
            activityDao.upsert(
                DailyActivityEntity(
                    dateEpochDay = todayEpoch,
                    reviewedCount = (existingActivity.reviewedCount - 1).coerceAtLeast(0),
                    correctCount = (existingActivity.correctCount - if (wasCorrect) 1 else 0).coerceAtLeast(0)
                )
            )
        }

        val currentCard = cardDao.getCardById(cardId)
        val isTestCard = currentCard?.let { it.type != CardType.FLASHCARD.name } ?: false
        val isListeningCard = currentCard?.let {
            it.type == CardType.LISTENING_MC.name || it.type == CardType.LISTENING_ORDER.name
        } ?: false

        if (currentCard != null && previousCardState != null) {
            cardDao.updateCard(
                currentCard.copy(
                    repetitions = previousCardState.repetitions,
                    intervalDays = previousCardState.intervalDays,
                    easeFactor = previousCardState.easeFactor,
                    dueAtMillis = previousCardState.dueAtMillis,
                    lapses = previousCardState.lapses,
                    wrongCount = previousCardState.wrongCount
                )
            )
        }

        preferencesDataStore.revertReviewRewards(
            xpDelta = xpDelta,
            coinsDelta = coinsDelta,
            isTestCard = isTestCard,
            isListeningCard = isListeningCard
        )
    }

    suspend fun recordSessionCompleted(
        survivedWithHearts: Boolean,
        gamificationEnabled: Boolean,
        isPerfect: Boolean = false
    ): List<Pair<String, Int>> {
        return preferencesDataStore.recordSessionCompleted(
            survivedWithHearts = survivedWithHearts,
            gamificationEnabled = gamificationEnabled,
            isPerfect = isPerfect
        )
    }

    suspend fun spendHeartIfAvailable(): Int = preferencesDataStore.spendHeartIfAvailable()

    suspend fun refillHearts() = preferencesDataStore.refillHearts()

    suspend fun purchaseShopItem(item: ShopItem): Boolean =
        preferencesDataStore.purchaseShopItem(item)

    suspend fun openChest(isRare: Boolean): ChestRewardResult? =
        preferencesDataStore.openChest(isRare)

    suspend fun selectAccentPalette(paletteId: String) =
        preferencesDataStore.selectAccentPalette(paletteId)

    /**
     * Если пользователь пропустил вчерашний день при наличии заморозки стрика,
     * автоматически фиксирует вчерашний день как защищённый, чтобы стрик не сгорел.
     */
    suspend fun checkAndConsumeStreakFreeze(): Boolean {
        val activities = activityDao.observeAllActivity().first()
        val activeDays = activities.filter { it.reviewedCount > 0 }.map { it.dateEpochDay }.toSet()
        val consumed = preferencesDataStore.consumeStreakFreezeIfNeeded(activeDays)
        if (consumed) {
            val yesterday = Sm2Scheduler.currentLocalEpochDay() - 1
            val existing = activityDao.getByDay(yesterday)
            if (existing == null || existing.reviewedCount == 0) {
                activityDao.upsert(
                    DailyActivityEntity(
                        dateEpochDay = yesterday,
                        reviewedCount = 1,
                        correctCount = 1
                    )
                )
            }
        }
        return consumed
    }

    suspend fun importCards(
        targetDeckId: Long,
        cards: List<ParsedCard>,
        deckTags: List<String>
    ): ImportSummary {
        if (cards.isEmpty()) return ImportSummary(importedCount = 0, skippedDuplicatesCount = 0)
        val existingEntities = cardDao.getCardsForDeck(targetDeckId)
        val knownKeys = existingEntities.mapNotNull { entity ->
            val payload = CardJsonParser.decodePayload(entity.payloadJson) ?: return@mapNotNull null
            StudyCard(
                entity = entity,
                payload = payload,
                tags = entity.tagsCsv.parseTagsCsv()
            ).deduplicationKey
        }.toMutableSet()

        val uniqueIncoming = mutableListOf<ParsedCard>()
        var skippedDuplicates = 0
        cards.forEach { card ->
            if (knownKeys.add(card.deduplicationKey)) {
                uniqueIncoming.add(card)
            } else {
                skippedDuplicates++
            }
        }

        if (uniqueIncoming.isEmpty()) {
            return ImportSummary(importedCount = 0, skippedDuplicatesCount = skippedDuplicates)
        }

        val entities = uniqueIncoming.map { it.toCardEntity(targetDeckId) }
        cardDao.insertCards(entities)

        val deck = deckDao.getDeckById(targetDeckId)
        if (deck != null) {
            val mergedTags = (deck.tagsCsv.parseTagsCsv() + deckTags +
                uniqueIncoming.flatMap { it.tags }).distinct()
            deckDao.updateDeck(deck.copy(tagsCsv = mergedTags.toTagsCsv()))
        }
        return ImportSummary(
            importedCount = entities.size,
            skippedDuplicatesCount = skippedDuplicates
        )
    }

    suspend fun findPresetByTitleIgnoreCase(title: String): PromptPresetEntity? =
        presetDao.findPresetByTitleIgnoreCase(title)

    suspend fun savePreset(preset: PromptPresetEntity): Long = presetDao.insertPreset(preset)

    suspend fun replacePreset(existing: PromptPresetEntity, updated: PromptPresetEntity): Long {
        if (existing.isBuiltIn) {
            return presetDao.insertPreset(updated.copy(id = 0, isBuiltIn = false))
        }
        val preserved = updated.copy(id = existing.id, isBuiltIn = false)
        presetDao.updatePreset(preserved)
        return existing.id
    }

    suspend fun deletePreset(preset: PromptPresetEntity) {
        if (!preset.isBuiltIn) {
            presetDao.deletePreset(preset)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferencesDataStore.setThemeMode(mode)

    suspend fun setGamificationEnabled(enabled: Boolean) =
        preferencesDataStore.setGamificationEnabled(enabled)

    suspend fun setAutoTtsEnabled(enabled: Boolean) =
        preferencesDataStore.setAutoTtsEnabled(enabled)

    suspend fun setDailyGoal(goal: Int) = preferencesDataStore.setDailyGoal(goal)

    suspend fun setHeatmapCollapsed(collapsed: Boolean) =
        preferencesDataStore.setHeatmapCollapsed(collapsed)

    suspend fun setQuestsCollapsed(collapsed: Boolean) =
        preferencesDataStore.setQuestsCollapsed(collapsed)
}
