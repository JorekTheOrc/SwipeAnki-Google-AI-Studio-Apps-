package com.example.domain.prompt

import com.example.data.local.CardType

enum class GeneratorMode(val label: String) {
    CARDS("Карточки"),
    TESTS("Тесты"),
    MIXED("Микс")
}

data class PromptConfig(
    val mode: GeneratorMode = GeneratorMode.MIXED,
    val selectedTestTypes: Set<CardType> = setOf(
        CardType.SWIPE_BOOL,
        CardType.CLOZE_MC,
        CardType.WORD_ORDER
    ),
    val totalCount: Int = 12,
    val targetLanguage: String = "Английский (English)",
    val explanationLanguage: String = "Русский",
    val topic: String = "Past Perfect vs Past Simple, предлоги for/since",
    val cefrLevel: String = "B1",
    val clozeOptionsCount: Int = 4
) {
    val activeCardTypes: List<CardType>
        get() = when (mode) {
            GeneratorMode.CARDS -> listOf(CardType.FLASHCARD)
            GeneratorMode.TESTS -> selectedTestTypes.filter { it.isTest }.ifEmpty { listOf(CardType.CLOZE_MC) }
            GeneratorMode.MIXED -> {
                val tests = selectedTestTypes.filter { it.isTest }.ifEmpty {
                    listOf(CardType.SWIPE_BOOL, CardType.CLOZE_MC, CardType.WORD_ORDER)
                }
                listOf(CardType.FLASHCARD) + tests
            }
        }

    val includesCloze: Boolean get() = activeCardTypes.contains(CardType.CLOZE_MC)

    fun distributeCounts(): Map<CardType, Int> {
        val types = activeCardTypes
        if (types.isEmpty() || totalCount <= 0) return emptyMap()
        val result = linkedMapOf<CardType, Int>()
        val base = totalCount / types.size
        var remainder = totalCount % types.size
        types.forEach { type ->
            val extra = if (remainder > 0) {
                remainder--
                1
            } else 0
            val count = base + extra
            if (count > 0) result[type] = count
        }
        return result
    }
}

object PromptBuilder {
    val cefrLevels = listOf("A1", "A2", "B1", "B2", "C1", "C2")
    val availableTestTypes = listOf(
        CardType.SWIPE_BOOL,
        CardType.CLOZE_MC,
        CardType.WORD_ORDER,
        CardType.LISTENING_MC,
        CardType.LISTENING_ORDER
    )

    val languageSuggestions = listOf(
        "Автоопределение" to "auto",
        "Английский (English)" to "en-US",
        "Испанский (Español)" to "es-ES",
        "Немецкий (Deutsch)" to "de-DE",
        "Французский (Français)" to "fr-FR",
        "Турецкий (Türkçe)" to "tr-TR",
        "Итальянский (Italiano)" to "it-IT",
        "Португальский (Português)" to "pt-PT",
        "Польский (Polski)" to "pl-PL",
        "Чешский (Čeština)" to "cs-CZ",
        "Японский (日本語)" to "ja-JP",
        "Корейский (한국어)" to "ko-KR",
        "Китайский (中文)" to "zh-CN",
        "Арабский (العربية)" to "ar-SA",
        "Хинди (हिन्दी)" to "hi-IN",
        "Нидерландский (Nederlands)" to "nl-NL",
        "Шведский (Svenska)" to "sv-SE",
        "Украинский (Українська)" to "uk-UA",
        "Русский (Русский)" to "ru-RU",
        "Греческий (Ελληνικά)" to "el-GR",
        "Иврит (עברית)" to "he-IL",
        "Вьетнамский (Tiếng Việt)" to "vi-VN",
        "Тайский (ไทย)" to "th-TH",
        "Индонезийский (Indonesia)" to "id-ID",
        "Финский (Suomi)" to "fi-FI",
        "Норвежский (Norsk)" to "nb-NO",
        "Датский (Dansk)" to "da-DK",
        "Румынский (Română)" to "ro-RO",
        "Венгерский (Magyar)" to "hu-HU",
        "Казахский (Қазақша)" to "kk-KZ"
    )

    fun languageLabelForCode(code: String): String {
        val normalized = code.trim()
        if (normalized.isEmpty() || normalized.equals("auto", ignoreCase = true)) {
            return "Автоопределение"
        }
        return languageSuggestions.find { it.second.equals(normalized, ignoreCase = true) }?.first
            ?: normalized
    }

    fun detectLanguageCode(targetLanguage: String): String {
        val lower = targetLanguage.lowercase()
        return when {
            "авто" in lower || "auto" in lower -> "auto"
            "испан" in lower || "span" in lower || "españ" in lower -> "es-ES"
            "немец" in lower || "germ" in lower || "deutsch" in lower -> "de-DE"
            "франц" in lower || "fren" in lower || "franç" in lower -> "fr-FR"
            "турец" in lower || "turk" in lower || "türk" in lower -> "tr-TR"
            "итал" in lower || "ital" in lower -> "it-IT"
            "португ" in lower || "portug" in lower -> "pt-PT"
            "польск" in lower || "polish" in lower || "polsk" in lower -> "pl-PL"
            "чешск" in lower || "czech" in lower || "češt" in lower -> "cs-CZ"
            "япон" in lower || "japan" in lower -> "ja-JP"
            "корей" in lower || "korean" in lower -> "ko-KR"
            "китай" in lower || "chin" in lower || "mandarin" in lower -> "zh-CN"
            "араб" in lower || "arab" in lower -> "ar-SA"
            "хинди" in lower || "hindi" in lower -> "hi-IN"
            "нидерл" in lower || "голланд" in lower || "dutch" in lower -> "nl-NL"
            "швед" in lower || "swed" in lower -> "sv-SE"
            "украин" in lower || "ukrain" in lower -> "uk-UA"
            "русск" in lower || "russian" in lower -> "ru-RU"
            "греч" in lower || "greek" in lower -> "el-GR"
            "иврит" in lower || "hebrew" in lower -> "he-IL"
            "вьетнам" in lower || "vietnam" in lower -> "vi-VN"
            "тайск" in lower || "thai" in lower -> "th-TH"
            "индонез" in lower || "indones" in lower -> "id-ID"
            "финск" in lower || "finnish" in lower -> "fi-FI"
            "норвеж" in lower || "norweg" in lower -> "nb-NO"
            "датск" in lower || "danish" in lower -> "da-DK"
            "румын" in lower || "roman" in lower -> "ro-RO"
            "венгер" in lower || "hungar" in lower -> "hu-HU"
            "казах" in lower || "kazakh" in lower -> "kk-KZ"
            else -> "en-US"
        }
    }

    fun buildPrompt(config: PromptConfig): String {
        val distribution = config.distributeCounts()
        val exampleSnippets = buildExampleCardsJson(distribution.keys.toList(), config.clozeOptionsCount)

        return buildString {
            appendLine("Ты — опытный преподаватель иностранных языков и методист интервального обучения.")
            appendLine("Составь учебный набор для приложения SwipeAnki.")
            appendLine()
            appendLine("ПАРАМЕТРЫ:")
            appendLine("- Режим: ${config.mode.label}")
            appendLine("- Изучаемый язык: ${config.targetLanguage}")
            appendLine("- Язык пояснений и переводов: ${config.explanationLanguage}")
            appendLine("- Тема: ${config.topic.ifBlank { "Повседневная лексика и грамматика" }}")
            appendLine("- Уровень CEFR: ${config.cefrLevel}")
            appendLine("- Всего элементов в массиве cards: ${config.totalCount}")
            appendLine("- Распределение по типам (генерируй ТОЛЬКО указанные типы):")
            distribution.forEach { (type, count) ->
                val desc = when (type) {
                    CardType.FLASHCARD -> "FLASHCARD (флешкарта в контексте)"
                    CardType.SWIPE_BOOL -> "SWIPE_BOOL (верно или есть ошибка)"
                    CardType.CLOZE_MC -> "CLOZE_MC (пропуск, ровно ${config.clozeOptionsCount} варианта)"
                    CardType.WORD_ORDER -> "WORD_ORDER (сборка предложения с лишними словами)"
                    CardType.LISTENING_MC -> "LISTENING_MC (аудирование: озвучивается speechText, выбор из 3–4 фраз)"
                    CardType.LISTENING_ORDER -> "LISTENING_ORDER (аудирование: сборка услышанной фразы из слов с ловушками)"
                }
                appendLine("  • $desc: $count")
            }
            appendLine()
            appendLine("ПЕДАГОГИЧЕСКИЕ ТРЕБОВАНИЯ:")
            appendLine("1. Всегда давай живой контекст вместо сухих изолированных слов.")
            if (distribution.containsKey(CardType.CLOZE_MC) || distribution.containsKey(CardType.SWIPE_BOOL)) {
                appendLine("2. Используй «умные» ловушки на основе типичных ошибок русскоязычных учеников (калька с русского, предлоги, времена, порядок слов).")
            }
            if (distribution.containsKey(CardType.SWIPE_BOOL)) {
                appendLine("3. В SWIPE_BOOL примерно половина утверждений верна (isCorrect: true), половина — с одной четкой ошибкой (isCorrect: false) и обязательным полем correction.")
            }
            if (distribution.containsKey(CardType.WORD_ORDER)) {
                appendLine("4. В WORD_ORDER обязательно добавь 1–2 правдоподобных лишних слова в extraTokens.")
            }
            if (distribution.containsKey(CardType.LISTENING_MC)) {
                appendLine("5. В LISTENING_MC добавь 2–3 похожих по длине/звучанию неверных варианта в options (с типичными грамматическими ошибками).")
            }
            if (distribution.containsKey(CardType.LISTENING_ORDER)) {
                appendLine("6. В LISTENING_ORDER обязательно добавь 4–6 лишних слов в extraTokens, включая ошибочные словоформы (например: goes/went/going, for/since, is/are).")
            }
            appendLine("• Пояснения (explanation) пиши кратко, ясно и на языке: ${config.explanationLanguage}.")
            appendLine()
            appendLine("ФОРМАТ ОТВЕТА (СТРОГО):")
            appendLine("Верни ТОЛЬКО валидный JSON внутри одного Markdown-блока ```json ... ``` без комментариев внутри JSON.")
            appendLine("Схема и пример элементов:")
            appendLine("```json")
            appendLine("{")
            appendLine("  \"deckSuggestion\": \"${config.targetLanguage.substringBefore(" (")} ${config.cefrLevel}\",")
            appendLine("  \"tags\": [\"${config.cefrLevel.lowercase()}\", \"grammar\"],")
            appendLine("  \"cards\": [")
            appendLine(exampleSnippets)
            appendLine("  ]")
            appendLine("}")
            appendLine("```")
        }
    }

    private fun buildExampleCardsJson(types: List<CardType>, clozeOptionsCount: Int): String {
        val samplePool = listOf("said", "told", "spoke", "talked", "asked", "mentioned")
        val sampleOptions = samplePool.take(clozeOptionsCount.coerceIn(2, 6))
            .joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
        return types.map { type ->
            when (type) {
                CardType.FLASHCARD -> """
                    |    {
                    |      "type": "FLASHCARD",
                    |      "front": "look forward to",
                    |      "frontContext": "I look forward to hearing from you.",
                    |      "back": "с нетерпением ждать чего-либо",
                    |      "explanation": "После 'to' здесь всегда идет герундий (глагол с -ing).",
                    |      "ttsText": "I look forward to hearing from you."
                    |    }""".trimMargin()

                CardType.SWIPE_BOOL -> """
                    |    {
                    |      "type": "SWIPE_BOOL",
                    |      "statement": "She has been living here since five years.",
                    |      "isCorrect": false,
                    |      "correction": "She has been living here for five years.",
                    |      "explanation": "С периодом времени используется 'for', а 'since' — с точкой отсчета.",
                    |      "ttsText": "She has been living here for five years."
                    |    }""".trimMargin()

                CardType.CLOZE_MC -> """
                    |    {
                    |      "type": "CLOZE_MC",
                    |      "question": "He ___ me that he would be late.",
                    |      "options": $sampleOptions,
                    |      "correctIndex": 1,
                    |      "explanation": "После 'tell' сразу идет адресат (told me), после 'say' нужен предлог 'to'.",
                    |      "ttsText": "He told me that he would be late."
                    |    }""".trimMargin()

                CardType.WORD_ORDER -> """
                    |    {
                    |      "type": "WORD_ORDER",
                    |      "prompt": "Спросите вежливо, где находится ближайшая станция",
                    |      "correctTokens": ["Could", "you", "tell", "me", "where", "the", "nearest", "station", "is", "?"],
                    |      "extraTokens": ["do", "is"],
                    |      "explanation": "В косвенных вопросах используется прямой порядок слов.",
                    |      "ttsText": "Could you tell me where the nearest station is?"
                    |    }""".trimMargin()

                CardType.LISTENING_MC -> """
                    |    {
                    |      "type": "LISTENING_MC",
                    |      "speechText": "I have lived here for five years.",
                    |      "options": [
                    |        "I have lived here for five years.",
                    |        "I have lived here since five years.",
                    |        "I am living here for five years.",
                    |        "I lived here since five years."
                    |      ],
                    |      "correctIndex": 0,
                    |      "translationHint": "Я живу здесь уже пять лет.",
                    |      "explanation": "Для длительности действия используется Present Perfect + for.",
                    |      "ttsText": "I have lived here for five years."
                    |    }""".trimMargin()

                CardType.LISTENING_ORDER -> """
                    |    {
                    |      "type": "LISTENING_ORDER",
                    |      "speechText": "She has been waiting for you.",
                    |      "correctTokens": ["She", "has", "been", "waiting", "for", "you", "."],
                    |      "extraTokens": ["have", "waited", "since", "waits", "is"],
                    |      "translationHint": "Она ждёт тебя.",
                    |      "explanation": "В Present Perfect Continuous с she нужно has been + V-ing и предлог for.",
                    |      "ttsText": "She has been waiting for you."
                    |    }""".trimMargin()
            }
        }.joinToString(",\n")
    }
}
