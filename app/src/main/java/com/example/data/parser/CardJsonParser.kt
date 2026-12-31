package com.example.data.parser

import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.CardType
import com.example.data.local.DeckEntity
import com.example.data.local.StudyCard
import com.example.data.local.parseTagsCsv
import com.example.data.local.toTagsCsv
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class ParsedCard(
    val type: CardType,
    val payload: CardPayload,
    val explanation: String,
    val ttsText: String,
    val tags: List<String>,
    val isExcluded: Boolean = false
) {
    fun toCardEntity(deckId: Long): CardEntity = CardEntity(
        deckId = deckId,
        type = type.name,
        payloadJson = CardJsonParser.encodePayload(payload),
        tagsCsv = tags.toTagsCsv(),
        explanation = explanation,
        ttsText = ttsText,
        dueAtMillis = 0L,
        isExcluded = isExcluded
    )

    fun previewTitle(): String = when (payload) {
        is CardPayload.Flashcard -> payload.front
        is CardPayload.SwipeBool -> payload.statement
        is CardPayload.ClozeMc -> payload.question
        is CardPayload.WordOrder -> payload.prompt
        is CardPayload.ListeningMc -> payload.speechText
        is CardPayload.ListeningOrder -> payload.speechText
    }

    fun previewSubtitle(): String = when (payload) {
        is CardPayload.Flashcard -> payload.back
        is CardPayload.SwipeBool -> if (payload.isCorrect) "Верно" else "Ошибка → ${payload.correction}"
        is CardPayload.ClozeMc -> payload.options.getOrElse(payload.correctIndex) { "" }
        is CardPayload.WordOrder -> payload.correctTokens.joinToString(" ")
        is CardPayload.ListeningMc -> payload.translationHint.ifBlank { payload.options.getOrElse(payload.correctIndex) { "" } }
        is CardPayload.ListeningOrder -> payload.translationHint.ifBlank { payload.correctTokens.joinToString(" ") }
    }

    val deduplicationKey: String
        get() = "${type.name}:${previewTitle().trim().lowercase()}"
}

data class CardParseError(
    val index: Int,
    val reason: String
)

data class ImportParseResult(
    val deckSuggestion: String = "",
    val tags: List<String> = emptyList(),
    val validCards: List<ParsedCard> = emptyList(),
    val errors: List<CardParseError> = emptyList(),
    val duplicatesInBatchCount: Int = 0,
    val fatalError: String? = null,
    val detectedDelimiter: String? = null,
    val detectedFormat: ImportFormatKind = ImportFormatKind.JSON
) {
    val hasValidCards: Boolean get() = validCards.isNotEmpty()
}

object CardJsonParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    private val markdownJsonRegex = Regex(
        pattern = "```(?:json|JSON)?\\s*([\\s\\S]*?)\\s*```",
        option = RegexOption.MULTILINE
    )

    fun encodePayload(payload: CardPayload): String =
        json.encodeToString(CardPayload.serializer(), payload)

    fun decodePayload(jsonString: String): CardPayload? =
        runCatching { json.decodeFromString(CardPayload.serializer(), jsonString) }.getOrNull()

    fun exportDeckToJson(deck: DeckEntity, cards: List<StudyCard>): String {
        val root = buildJsonObject {
            put("deckSuggestion", deck.name)
            put("languageCode", deck.languageCode)
            put("tags", buildJsonArray {
                deck.tagsCsv.parseTagsCsv().forEach { tag -> add(JsonPrimitive(tag)) }
            })
            put("cards", buildJsonArray {
                cards.forEach { studyCard ->
                    val cardObj = buildJsonObject {
                        put("type", studyCard.cardType.name)
                        when (val p = studyCard.payload) {
                            is CardPayload.Flashcard -> {
                                put("front", p.front)
                                put("frontContext", p.frontContext)
                                put("back", p.back)
                            }
                            is CardPayload.SwipeBool -> {
                                put("statement", p.statement)
                                put("isCorrect", p.isCorrect)
                                if (p.correction.isNotBlank()) {
                                    put("correction", p.correction)
                                }
                            }
                            is CardPayload.ClozeMc -> {
                                put("question", p.question)
                                put("options", buildJsonArray {
                                    p.options.forEach { add(JsonPrimitive(it)) }
                                })
                                put("correctIndex", p.correctIndex)
                            }
                            is CardPayload.WordOrder -> {
                                put("prompt", p.prompt)
                                put("correctTokens", buildJsonArray {
                                    p.correctTokens.forEach { add(JsonPrimitive(it)) }
                                })
                                put("extraTokens", buildJsonArray {
                                    p.extraTokens.forEach { add(JsonPrimitive(it)) }
                                })
                            }
                            is CardPayload.ListeningMc -> {
                                put("speechText", p.speechText)
                                put("options", buildJsonArray {
                                    p.options.forEach { add(JsonPrimitive(it)) }
                                })
                                put("correctIndex", p.correctIndex)
                                if (p.translationHint.isNotBlank()) {
                                    put("translationHint", p.translationHint)
                                }
                            }
                            is CardPayload.ListeningOrder -> {
                                put("speechText", p.speechText)
                                put("correctTokens", buildJsonArray {
                                    p.correctTokens.forEach { add(JsonPrimitive(it)) }
                                })
                                put("extraTokens", buildJsonArray {
                                    p.extraTokens.forEach { add(JsonPrimitive(it)) }
                                })
                                if (p.translationHint.isNotBlank()) {
                                    put("translationHint", p.translationHint)
                                }
                            }
                        }
                        if (studyCard.tags.isNotEmpty()) {
                            put("tags", buildJsonArray {
                                studyCard.tags.forEach { add(JsonPrimitive(it)) }
                            })
                        }
                        if (studyCard.entity.isExcluded) {
                            put("isExcluded", true)
                        }
                        put("explanation", studyCard.entity.explanation)
                        put("ttsText", studyCard.entity.ttsText)
                    }
                    add(cardObj)
                }
            })
        }
        return prettyJson.encodeToString(JsonElement.serializer(), root)
    }

    fun parseImport(
        rawText: String,
        ankiDelimiter: AnkiDelimiter = AnkiDelimiter.AUTO,
        customDelimiter: String = "",
        swapAnkiSides: Boolean = false
    ): ImportParseResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ImportParseResult(fatalError = "Поле ввода пусто.")
        }
        val forceAnki = ankiDelimiter != AnkiDelimiter.AUTO
        return if (!forceAnki && AnkiTextParser.looksLikeJson(trimmed)) {
            parse(trimmed)
        } else {
            AnkiTextParser.parse(
                rawText = trimmed,
                delimiterChoice = ankiDelimiter,
                customDelimiter = customDelimiter,
                swapSides = swapAnkiSides
            )
        }
    }

    fun parse(rawText: String): ImportParseResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ImportParseResult(fatalError = "Поле ввода пусто.")
        }

        val extractedJson = extractJsonBlock(trimmed)
            ?: return ImportParseResult(fatalError = "Не найден JSON-блок с карточками.")

        val rootObject = runCatching { json.parseToJsonElement(extractedJson).jsonObject }
            .getOrElse { error ->
                return ImportParseResult(
                    fatalError = "Ошибка синтаксиса JSON: ${error.message ?: "неверный формат"}"
                )
            }

        val deckSuggestion = rootObject.stringOrNull("deckSuggestion").orEmpty().trim()
        val deckTags = rootObject.stringList("tags")

        val cardsElement = rootObject["cards"]
            ?: return ImportParseResult(
                deckSuggestion = deckSuggestion,
                tags = deckTags,
                fatalError = "В JSON отсутствует обязательный массив 'cards'."
            )

        val cardsArray = runCatching { cardsElement.jsonArray }
            .getOrElse {
                return ImportParseResult(
                    deckSuggestion = deckSuggestion,
                    tags = deckTags,
                    fatalError = "Поле 'cards' должно быть массивом."
                )
            }

        val validCards = mutableListOf<ParsedCard>()
        val errors = mutableListOf<CardParseError>()
        val seenKeys = mutableSetOf<String>()
        var duplicatesInBatchCount = 0

        cardsArray.forEachIndexed { index, element ->
            val result = runCatching { parseSingleCard(element, deckTags) }
            result.onSuccess { card ->
                if (seenKeys.add(card.deduplicationKey)) {
                    validCards.add(card)
                } else {
                    duplicatesInBatchCount++
                }
            }
            result.onFailure { throwable ->
                errors.add(
                    CardParseError(
                        index = index + 1,
                        reason = throwable.message ?: "Некорректная структура карточки"
                    )
                )
            }
        }

        return ImportParseResult(
            deckSuggestion = deckSuggestion,
            tags = deckTags,
            validCards = validCards,
            errors = errors,
            duplicatesInBatchCount = duplicatesInBatchCount
        )
    }

    internal fun extractJsonBlock(text: String): String? {
        val fenceMatch = markdownJsonRegex.find(text)
        if (fenceMatch != null) {
            val candidate = fenceMatch.groupValues[1].trim()
            if (candidate.startsWith("{") && candidate.endsWith("}")) {
                return candidate
            }
            val nested = findBalancedJsonObject(candidate)
            if (nested != null) return nested
        }
        return findBalancedJsonObject(text)
    }

    private fun findBalancedJsonObject(text: String): String? {
        val start = text.indexOf('{')
        if (start == -1) return null
        var depth = 0
        var inString = false
        var escaped = false

        for (i in start until text.length) {
            val ch = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                when (ch) {
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return text.substring(start, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    private fun parseSingleCard(element: JsonElement, fallbackTags: List<String>): ParsedCard {
        val obj = element.jsonObject
        val typeRaw = obj.stringOrNull("type")?.trim()?.uppercase()
            ?: error("Отсутствует поле 'type'")

        val cardType = runCatching { CardType.valueOf(typeRaw) }
            .getOrElse { error("Неизвестный тип карточки: '$typeRaw'") }

        val explanation = obj.stringOrNull("explanation").orEmpty().trim()
        val cardTags = obj.stringList("tags").ifEmpty { fallbackTags }

        val payload: CardPayload
        val defaultTts: String

        when (cardType) {
            CardType.FLASHCARD -> {
                val front = obj.requireNonBlank("front")
                val back = obj.requireNonBlank("back")
                val context = obj.stringOrNull("frontContext").orEmpty().trim()
                payload = CardPayload.Flashcard(
                    front = front,
                    frontContext = context,
                    back = back
                )
                defaultTts = context.ifBlank { front }
            }

            CardType.SWIPE_BOOL -> {
                val statement = obj.requireNonBlank("statement")
                val isCorrect = (obj["isCorrect"] as? JsonPrimitive)?.booleanOrNull
                    ?: error("Поле 'isCorrect' должно быть boolean (true/false)")
                val correction = obj.stringOrNull("correction").orEmpty().trim()
                if (!isCorrect && correction.isEmpty()) {
                    error("Для ошибочного утверждения требуется поле 'correction'")
                }
                payload = CardPayload.SwipeBool(
                    statement = statement,
                    isCorrect = isCorrect,
                    correction = correction
                )
                defaultTts = if (isCorrect) statement else correction
            }

            CardType.CLOZE_MC -> {
                val question = obj.requireNonBlank("question")
                val options = obj.stringList("options")
                if (options.size < 2) {
                    error("Поле 'options' должно содержать минимум 2 варианта")
                }
                val correctIndex = (obj["correctIndex"] as? JsonPrimitive)?.intOrNull
                    ?: error("Отсутствует корректный 'correctIndex'")
                if (correctIndex !in options.indices) {
                    error("'correctIndex' ($correctIndex) вне диапазона вариантов (0..${options.lastIndex})")
                }
                payload = CardPayload.ClozeMc(
                    question = question,
                    options = options,
                    correctIndex = correctIndex
                )
                defaultTts = question.replace("___", options[correctIndex])
            }

            CardType.WORD_ORDER -> {
                val prompt = obj.requireNonBlank("prompt")
                val correctTokens = obj.stringList("correctTokens")
                if (correctTokens.size < 2) {
                    error("Поле 'correctTokens' должно содержать минимум 2 слова")
                }
                val extraTokens = obj.stringList("extraTokens")
                payload = CardPayload.WordOrder(
                    prompt = prompt,
                    correctTokens = correctTokens,
                    extraTokens = extraTokens
                )
                defaultTts = correctTokens.joinToString(" ")
            }

            CardType.LISTENING_MC -> {
                val speechText = obj.stringOrNull("speechText")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: obj.requireNonBlank("ttsText")
                val options = obj.stringList("options")
                if (options.size < 2) {
                    error("Поле 'options' должно содержать минимум 2 варианта")
                }
                val correctIndex = (obj["correctIndex"] as? JsonPrimitive)?.intOrNull
                    ?: error("Отсутствует корректный 'correctIndex'")
                if (correctIndex !in options.indices) {
                    error("'correctIndex' ($correctIndex) вне диапазона вариантов (0..${options.lastIndex})")
                }
                val hint = obj.stringOrNull("translationHint").orEmpty().trim()
                payload = CardPayload.ListeningMc(
                    speechText = speechText,
                    options = options,
                    correctIndex = correctIndex,
                    translationHint = hint
                )
                defaultTts = speechText
            }

            CardType.LISTENING_ORDER -> {
                val correctTokens = obj.stringList("correctTokens")
                if (correctTokens.size < 2) {
                    error("Поле 'correctTokens' должно содержать минимум 2 слова")
                }
                val speechText = obj.stringOrNull("speechText")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: correctTokens.joinToString(" ")
                val extraTokens = obj.stringList("extraTokens")
                val hint = obj.stringOrNull("translationHint").orEmpty().trim()
                payload = CardPayload.ListeningOrder(
                    speechText = speechText,
                    correctTokens = correctTokens,
                    extraTokens = extraTokens,
                    translationHint = hint
                )
                defaultTts = speechText
            }
        }

        val ttsText = obj.stringOrNull("ttsText")?.trim().takeUnless { it.isNullOrEmpty() } ?: defaultTts
        val isExcluded = (obj["isExcluded"] as? JsonPrimitive)?.booleanOrNull ?: false

        return ParsedCard(
            type = cardType,
            payload = payload,
            explanation = explanation,
            ttsText = ttsText,
            tags = cardTags,
            isExcluded = isExcluded
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val el = this[key] ?: return null
        if (el !is JsonPrimitive) return null
        if (!el.isString && el.content == "null") return null
        return el.content
    }

    private fun JsonObject.requireNonBlank(key: String): String {
        val value = stringOrNull(key)?.trim()
        if (value.isNullOrEmpty()) {
            error("Пустое или отсутствующее поле '$key'")
        }
        return value
    }

    private fun JsonObject.stringList(key: String): List<String> {
        val array = this[key] as? JsonArray ?: return emptyList()
        return array.mapNotNull { item ->
            (item as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        }
    }
}
