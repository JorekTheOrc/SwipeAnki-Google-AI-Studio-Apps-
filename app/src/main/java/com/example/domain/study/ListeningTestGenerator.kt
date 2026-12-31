package com.example.domain.study

import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.CardType
import com.example.data.local.StudyCard
import kotlin.math.abs
import kotlin.random.Random

/**
 * Генерирует задания аудирования (LISTENING_MC и LISTENING_ORDER) как из специальных карточек,
 * так и динамически на лету из уже существующих карточек колоды с правдоподобными дистракторами
 * и искажёнными словоформами.
 */
object ListeningTestGenerator {

    private val commonFunctionWordGroups: List<List<String>> = listOf(
        // English
        listOf("is", "are", "was", "were", "am", "be", "been"),
        listOf("do", "does", "did", "done"),
        listOf("have", "has", "had"),
        listOf("for", "since", "ago", "during", "in", "at", "on", "to"),
        listOf("a", "an", "the"),
        listOf("will", "would", "can", "could", "should"),
        listOf("don't", "doesn't", "didn't", "won't"),
        // Spanish
        listOf("es", "está", "son", "están", "era", "fue"),
        listOf("el", "la", "los", "las", "un", "una"),
        listOf("por", "para", "de", "en", "a", "con"),
        // German
        listOf("der", "die", "das", "den", "dem", "ein", "eine"),
        listOf("ist", "sind", "war", "hat", "haben", "wird"),
        // Turkish
        listOf("bir", "ve", "ile", "için", "de", "da")
    )

    fun extractSpeechText(entity: CardEntity, payload: CardPayload): String {
        val explicit = entity.ttsText.trim()
        if (explicit.isNotEmpty()) return explicit
        return when (payload) {
            is CardPayload.Flashcard -> payload.frontContext.ifBlank { payload.front }
            is CardPayload.SwipeBool -> if (payload.isCorrect) payload.statement else payload.correction.ifBlank { payload.statement }
            is CardPayload.ClozeMc -> payload.question.replace("___", payload.options.getOrElse(payload.correctIndex) { "" })
            is CardPayload.WordOrder -> payload.correctTokens.joinToString(" ")
            is CardPayload.ListeningMc -> payload.speechText
            is CardPayload.ListeningOrder -> payload.speechText
        }.trim()
    }

    fun extractHint(payload: CardPayload): String = when (payload) {
        is CardPayload.Flashcard -> payload.back
        is CardPayload.WordOrder -> payload.prompt
        is CardPayload.ListeningMc -> payload.translationHint
        is CardPayload.ListeningOrder -> payload.translationHint
        is CardPayload.SwipeBool -> if (!payload.isCorrect && payload.correction.isNotBlank()) payload.correction else ""
        is CardPayload.ClozeMc -> ""
    }

    fun tokenize(text: String): List<String> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return emptyList()
        return Regex("""[\p{L}\p{N}'’-]+|[.,!?;:¿¡]""")
            .findAll(cleaned)
            .map { it.value }
            .toList()
    }

    fun buildListeningMcQueue(
        allDeckCards: List<StudyCard>,
        preferredOptionsCount: Int = 4,
        random: Random = Random.Default,
        targetCardIds: Set<Long>? = null
    ): List<StudyCard> {
        if (allDeckCards.isEmpty()) return emptyList()
        val existingDedicated = allDeckCards.filter {
            it.payload is CardPayload.ListeningMc && (targetCardIds == null || it.entity.id in targetCardIds)
        }
        val dedicatedIds = allDeckCards.filter { it.payload is CardPayload.ListeningMc }.map { it.entity.id }.toSet()

        val allSpeeches = allDeckCards
            .map { it to extractSpeechText(it.entity, it.payload) }
            .filter { it.second.isNotBlank() }

        val generated = allSpeeches
            .filterNot { (card, _) -> card.entity.id in dedicatedIds }
            .filter { (card, _) -> targetCardIds == null || card.entity.id in targetCardIds }
            .mapNotNull { (card, speech) ->
                val targetOptions = preferredOptionsCount.coerceIn(3, 4)
                val otherPhrases = allSpeeches
                    .map { it.second }
                    .filter { !it.equals(speech, ignoreCase = true) }
                    .distinct()
                    .sortedBy { abs(it.length - speech.length) }

                val distractors = mutableListOf<String>()
                otherPhrases.take(8).shuffled(random).forEach { phrase ->
                    if (distractors.size < targetOptions - 1) distractors.add(phrase)
                }

                // If deck is tiny, mutate words slightly in the same language (never mix English!)
                if (distractors.size < targetOptions - 1) {
                    val mutated = buildMutatedPhraseDistractors(speech)
                    mutated.forEach { m ->
                        if (distractors.size < targetOptions - 1 &&
                            !m.equals(speech, ignoreCase = true) &&
                            distractors.none { it.equals(m, ignoreCase = true) }
                        ) {
                            distractors.add(m)
                        }
                    }
                }

                // If still short (e.g., 1-word or tiny deck), allow as few as 2 options on the same language;
                // skip only if no alternative can be formed at all.
                if (distractors.isEmpty()) {
                    return@mapNotNull null
                }

                val options = (distractors + speech).shuffled(random)
                val correctIndex = options.indexOfFirst { it == speech }.coerceAtLeast(0)
                val payload = CardPayload.ListeningMc(
                    speechText = speech,
                    options = options,
                    correctIndex = correctIndex,
                    translationHint = extractHint(card.payload)
                )
                card.copy(payload = payload)
            }

        return existingDedicated + generated
    }

    fun buildListeningOrderQueue(
        allDeckCards: List<StudyCard>,
        random: Random = Random.Default,
        targetCardIds: Set<Long>? = null
    ): List<StudyCard> {
        if (allDeckCards.isEmpty()) return emptyList()
        val existingDedicated = allDeckCards.filter {
            it.payload is CardPayload.ListeningOrder && (targetCardIds == null || it.entity.id in targetCardIds)
        }
        val dedicatedIds = allDeckCards.filter { it.payload is CardPayload.ListeningOrder }.map { it.entity.id }.toSet()

        val allTokensPool = allDeckCards
            .flatMap { card -> tokenize(extractSpeechText(card.entity, card.payload)) }
            .filter { token -> token.any { it.isLetter() } }
            .distinct()

        val generated = allDeckCards
            .filterNot { it.entity.id in dedicatedIds }
            .filter { card -> targetCardIds == null || card.entity.id in targetCardIds }
            .mapNotNull { card ->
                val speech = extractSpeechText(card.entity, card.payload)
                val existingWordOrder = card.payload as? CardPayload.WordOrder
                val correctTokens = existingWordOrder?.correctTokens ?: tokenize(speech)
                if (correctTokens.size < 2) return@mapNotNull null

                val correctLower = correctTokens.map { it.lowercase() }.toSet()
                val extras = mutableListOf<String>()

                // Keep any pre-authored extraTokens first
                existingWordOrder?.extraTokens.orEmpty().forEach { extra ->
                    if (extra.isNotBlank() && extras.none { it.equals(extra, ignoreCase = true) }) {
                        extras.add(extra)
                    }
                }

                // Add deliberate wrong-form mutations for tokens in the sentence
                val targetExtrasCount = (correctTokens.size / 2).coerceIn(4, 7)
                generateWrongWordForms(correctTokens, random).forEach { wrongForm ->
                    if (extras.size < targetExtrasCount &&
                        wrongForm.lowercase() !in correctLower &&
                        extras.none { it.equals(wrongForm, ignoreCase = true) }
                    ) {
                        extras.add(wrongForm)
                    }
                }

                // Top up with neighboring words from the same deck
                allTokensPool.shuffled(random).forEach { token ->
                    if (extras.size < targetExtrasCount &&
                        token.lowercase() !in correctLower &&
                        extras.none { it.equals(token, ignoreCase = true) }
                    ) {
                        extras.add(token)
                    }
                }

                val payload = CardPayload.ListeningOrder(
                    speechText = speech,
                    correctTokens = correctTokens,
                    extraTokens = extras,
                    translationHint = extractHint(card.payload)
                )
                card.copy(payload = payload)
            }

        return existingDedicated + generated
    }

    internal fun generateWrongWordForms(correctTokens: List<String>, random: Random = Random.Default): List<String> {
        val candidates = mutableListOf<String>()
        for (token in correctTokens) {
            val lower = token.lowercase()
            // Confusable function words
            val group = commonFunctionWordGroups.find { lower in it }
            if (group != null) {
                group.filter { it != lower }.shuffled(random).take(2).forEach { alt ->
                    candidates.add(matchCase(token, alt))
                }
                continue
            }
            // Morphological distractors for Latin-script verbs/nouns
            if (token.length >= 4 && token.all { it.isLetter() && it.code < 128 }) {
                when {
                    lower.endsWith("ing") && lower.length > 5 -> {
                        val base = lower.removeSuffix("ing")
                        candidates.add(matchCase(token, "${base}ed"))
                        candidates.add(matchCase(token, "${base}s"))
                    }
                    lower.endsWith("ed") && lower.length > 4 -> {
                        val base = lower.removeSuffix("ed")
                        candidates.add(matchCase(token, "${base}ing"))
                        candidates.add(matchCase(token, base))
                    }
                    lower.endsWith("es") && lower.length > 4 -> {
                        candidates.add(matchCase(token, lower.removeSuffix("es")))
                    }
                    lower.endsWith("s") && lower.length > 4 -> {
                        candidates.add(matchCase(token, lower.removeSuffix("s")))
                        candidates.add(matchCase(token, "${lower.removeSuffix("s")}ed"))
                    }
                    else -> {
                        candidates.add(matchCase(token, "${lower}s"))
                        candidates.add(matchCase(token, "${lower}ed"))
                    }
                }
            }
        }
        return candidates.distinct().shuffled(random)
    }

    private fun buildMutatedPhraseDistractors(speech: String): List<String> {
        val tokens = tokenize(speech)
        if (tokens.size < 2) return emptyList()
        val results = mutableListOf<String>()
        val wrongForms = generateWrongWordForms(tokens)
        wrongForms.take(3).forEach { wrong ->
            val targetIdx = tokens.indexOfFirst { token ->
                val lower = token.lowercase()
                commonFunctionWordGroups.any { lower in it && wrong.lowercase() in it } ||
                    (token.length >= 4 && wrong.lowercase().startsWith(lower.take(3)))
            }.takeIf { it >= 0 } ?: 0
            val copy = tokens.toMutableList()
            copy[targetIdx] = wrong
            results.add(copy.joinToString(" ").replace(" ?", "?").replace(" !", "!").replace(" .", "."))
        }
        if (results.isEmpty()) {
            val wordIndices = tokens.indices.filter { idx -> tokens[idx].any(Char::isLetter) }
            if (wordIndices.size >= 2) {
                for (i in 0 until wordIndices.lastIndex) {
                    val idxA = wordIndices[i]
                    val idxB = wordIndices[i + 1]
                    if (!tokens[idxA].equals(tokens[idxB], ignoreCase = true)) {
                        val copy = tokens.toMutableList()
                        val tmp = copy[idxA]
                        copy[idxA] = copy[idxB]
                        copy[idxB] = tmp
                        val candidate = copy.joinToString(" ")
                            .replace(" ?", "?")
                            .replace(" !", "!")
                            .replace(" .", ".")
                        if (!candidate.equals(speech, ignoreCase = true) && candidate !in results) {
                            results.add(candidate)
                        }
                    }
                    if (results.size >= 2) break
                }
            }
        }
        return results
    }

    private fun matchCase(original: String, replacement: String): String {
        if (original.isEmpty() || replacement.isEmpty()) return replacement
        return if (original[0].isUpperCase()) {
            replacement.replaceFirstChar { it.uppercase() }
        } else {
            replacement
        }
    }
}
