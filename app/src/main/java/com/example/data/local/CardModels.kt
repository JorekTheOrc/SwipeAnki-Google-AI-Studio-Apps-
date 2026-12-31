package com.example.data.local

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class CardType(val badgeLabel: String, val displayName: String) {
    @SerialName("FLASHCARD")
    FLASHCARD("FLASHCARD", "Флешкарта"),

    @SerialName("SWIPE_BOOL")
    SWIPE_BOOL("SWIPE BOOL", "Верно / Ошибка"),

    @SerialName("CLOZE_MC")
    CLOZE_MC("CLOZE", "Пропуск"),

    @SerialName("WORD_ORDER")
    WORD_ORDER("WORD ORDER", "Сборка фразы"),

    @SerialName("LISTENING_MC")
    LISTENING_MC("LISTEN MC", "Аудирование (выбор)"),

    @SerialName("LISTENING_ORDER")
    LISTENING_ORDER("LISTEN ORDER", "Аудирование (сборка)");

    val isTest: Boolean get() = this != FLASHCARD
    val isListening: Boolean get() = this == LISTENING_MC || this == LISTENING_ORDER
}

enum class StudyFilter(val label: String, val description: String) {
    FLASHCARDS("Карточки", "Только классические флешкарты со свайпами"),
    TESTS_ALL("Все тесты", "Все виды тестов без классических карточек"),
    SWIPE_BOOL("Верно / Ошибка", "Бинарная проверка предложений свайпом"),
    CLOZE_MC("Пропуски", "Выбор правильного варианта в предложении"),
    WORD_ORDER("Сборка фразы", "Составление предложения из слов"),
    LISTENING_MC("Аудирование (выбор)", "Прослушайте фразу и выберите верный вариант"),
    LISTENING_ORDER("Аудирование (сборка)", "Соберите услышанную фразу из слов с ловушками"),
    MIXED("Микс (Карточки + Тесты)", "Все типы заданий в одной очереди");

    val isTestMode: Boolean get() = this != FLASHCARDS
    val isListeningMode: Boolean get() = this == LISTENING_MC || this == LISTENING_ORDER

    fun matches(typeRaw: String): Boolean {
        val type = runCatching { CardType.valueOf(typeRaw) }.getOrNull() ?: return false
        return when (this) {
            FLASHCARDS -> type == CardType.FLASHCARD
            TESTS_ALL -> type.isTest
            SWIPE_BOOL -> type == CardType.SWIPE_BOOL
            CLOZE_MC -> type == CardType.CLOZE_MC
            WORD_ORDER -> type == CardType.WORD_ORDER
            LISTENING_MC -> type == CardType.LISTENING_MC
            LISTENING_ORDER -> type == CardType.LISTENING_ORDER
            MIXED -> true
        }
    }

    companion object {
        fun fromKey(key: String?): StudyFilter =
            entries.find { it.name == key } ?: MIXED
    }
}

@Serializable
sealed interface CardPayload {
    @Serializable
    data class Flashcard(
        val front: String,
        val frontContext: String = "",
        val back: String
    ) : CardPayload

    @Serializable
    data class SwipeBool(
        val statement: String,
        val isCorrect: Boolean,
        val correction: String = ""
    ) : CardPayload

    @Serializable
    data class ClozeMc(
        val question: String,
        val options: List<String>,
        val correctIndex: Int
    ) : CardPayload

    @Serializable
    data class WordOrder(
        val prompt: String,
        val correctTokens: List<String>,
        val extraTokens: List<String> = emptyList()
    ) : CardPayload

    @Serializable
    data class ListeningMc(
        val speechText: String,
        val options: List<String>,
        val correctIndex: Int,
        val translationHint: String = ""
    ) : CardPayload

    @Serializable
    data class ListeningOrder(
        val speechText: String,
        val correctTokens: List<String>,
        val extraTokens: List<String> = emptyList(),
        val translationHint: String = ""
    ) : CardPayload
}

data class TokenChip(
    val id: Int,
    val text: String
)

data class StudyCard(
    val entity: CardEntity,
    val payload: CardPayload,
    val tags: List<String>
) {
    val cardType: CardType
        get() = when (payload) {
            is CardPayload.Flashcard -> CardType.FLASHCARD
            is CardPayload.SwipeBool -> CardType.SWIPE_BOOL
            is CardPayload.ClozeMc -> CardType.CLOZE_MC
            is CardPayload.WordOrder -> CardType.WORD_ORDER
            is CardPayload.ListeningMc -> CardType.LISTENING_MC
            is CardPayload.ListeningOrder -> CardType.LISTENING_ORDER
        }

    fun summaryTitle(): String = when (val p = payload) {
        is CardPayload.Flashcard -> p.front
        is CardPayload.SwipeBool -> p.statement
        is CardPayload.ClozeMc -> p.question
        is CardPayload.WordOrder -> p.prompt
        is CardPayload.ListeningMc -> p.speechText
        is CardPayload.ListeningOrder -> p.speechText
    }

    fun summarySubtitle(): String = when (val p = payload) {
        is CardPayload.Flashcard -> p.back
        is CardPayload.SwipeBool -> if (p.isCorrect) "Верно" else "Ошибка → ${p.correction}"
        is CardPayload.ClozeMc -> p.options.getOrElse(p.correctIndex) { "" }
        is CardPayload.WordOrder -> p.correctTokens.joinToString(" ")
        is CardPayload.ListeningMc -> p.translationHint.ifBlank { p.options.getOrElse(p.correctIndex) { "" } }
        is CardPayload.ListeningOrder -> p.translationHint.ifBlank { p.correctTokens.joinToString(" ") }
    }

    val deduplicationKey: String
        get() = "${cardType.name}:${summaryTitle().trim().lowercase()}"

    fun matchesQuery(query: String): Boolean {
        val q = query.trim().removePrefix("#").lowercase()
        if (q.isEmpty()) return true
        return summaryTitle().lowercase().contains(q) ||
            summarySubtitle().lowercase().contains(q) ||
            entity.explanation.lowercase().contains(q) ||
            entity.ttsText.lowercase().contains(q) ||
            tags.any { it.lowercase().contains(q) }
    }
}

enum class StudyFocus(val label: String) {
    DEFAULT("По расписанию"),
    NEW_ONLY("Только новые"),
    HARD_ONLY("Часто забываемые");

    companion object {
        fun fromKey(key: String?): StudyFocus =
            entries.find { it.name == key } ?: DEFAULT
    }
}

enum class BulkTagAction(val label: String) {
    ADD("Добавить"),
    REPLACE("Заменить"),
    REMOVE("Убрать")
}

data class ExcludedCardItem(
    val studyCard: StudyCard,
    val deckName: String
)

data class ImportSummary(
    val importedCount: Int,
    val skippedDuplicatesCount: Int
)

data class DeckWithStats(
    val deck: DeckEntity,
    val totalCards: Int,
    val dueCards: Int,
    val newCardsCount: Int = 0,
    val lapsedCardsCount: Int = 0,
    val hardCardsCount: Int = 0,
    val excludedCardsCount: Int = 0,
    val flashcardCount: Int,
    val dueFlashcardCount: Int,
    val testCount: Int,
    val dueTestCount: Int,
    val swipeBoolCount: Int,
    val clozeCount: Int,
    val wordOrderCount: Int,
    val listeningMcCount: Int = 0,
    val listeningOrderCount: Int = 0,
    val tags: List<String>,
    val cardSearchTexts: List<String> = emptyList()
)

fun String.parseTagsCsv(): List<String> =
    split(",")
        .map { it.trim().removePrefix("#").lowercase() }
        .filter { it.isNotEmpty() }
        .distinct()

fun List<String>.toTagsCsv(): String =
    map { it.trim().removePrefix("#").lowercase() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(",")
