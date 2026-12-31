package com.example.data.parser

import com.example.data.local.CardPayload
import com.example.data.local.CardType

enum class AnkiDelimiter(
    val label: String,
    val token: String?
) {
    AUTO("Авто", null),
    PIPE("|", "|"),
    TAB("Tab", "\t"),
    SEMICOLON(";", ";"),
    COMMA(",", ","),
    DOUBLE_COLON("::", "::"),
    CUSTOM("Свой", null)
}

enum class ImportFormatKind {
    JSON,
    ANKI
}

object AnkiTextParser {

    private val brRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val blockBreakRegex = Regex("</?(?:p|div|li|tr|h[1-6])[^>]*>", RegexOption.IGNORE_CASE)
    private val soundRegex = Regex("\\[sound:[^\\]]+\\]", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("<[^>]+>")
    private val multiSpaceRegex = Regex("[ \\t\\xA0]+")
    private val cyrillicRegex = Regex("[а-яА-ЯёЁ]")

    fun looksLikeJson(rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return true
        if (trimmed.contains("```json", ignoreCase = true)) return true
        if (trimmed.contains("\"cards\"") && trimmed.contains("{") && trimmed.contains("}")) return true
        return false
    }

    fun parse(
        rawText: String,
        delimiterChoice: AnkiDelimiter = AnkiDelimiter.AUTO,
        customDelimiter: String = "",
        swapSides: Boolean = false
    ): ImportParseResult {
        val normalizedNewlines = rawText
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        if (normalizedNewlines.isBlank()) {
            return ImportParseResult(fatalError = "Поле ввода пусто.")
        }

        val rawLines = normalizedNewlines.lines()
        var headerSeparator: String? = null
        var deckSuggestion = ""
        val deckTags = mutableListOf<String>()
        var tagsColumnOneBased: Int? = null

        val contentLines = mutableListOf<String>()
        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("#")) {
                val lower = trimmed.lowercase()
                when {
                    lower.startsWith("#separator:") -> {
                        val value = trimmed.substringAfter(":").trim()
                        headerSeparator = resolveHeaderSeparator(value)
                    }
                    lower.startsWith("#deck:") -> {
                        deckSuggestion = trimmed.substringAfter(":").trim()
                    }
                    lower.startsWith("#tags:") -> {
                        deckTags += parseTagList(trimmed.substringAfter(":"))
                    }
                    lower.startsWith("#tags column:") -> {
                        tagsColumnOneBased = trimmed.substringAfter(":").trim().toIntOrNull()
                    }
                    lower.startsWith("#html:") ||
                        lower.startsWith("#notetype") ||
                        lower.startsWith("#guid") ||
                        lower.startsWith("#columns") -> {
                        // Recognized Anki export metadata directive — skip
                    }
                    else -> contentLines.add(line)
                }
            } else {
                contentLines.add(line)
            }
        }

        if (contentLines.isEmpty()) {
            return ImportParseResult(
                deckSuggestion = deckSuggestion,
                tags = deckTags.distinct(),
                fatalError = "Не найдены строки с карточками для импорта."
            )
        }

        val resolvedDelimiter = when (delimiterChoice) {
            AnkiDelimiter.CUSTOM -> customDelimiter.takeIf { it.isNotEmpty() }
                ?: return ImportParseResult(fatalError = "Укажите свой разделитель (например, | или ;;).")
            AnkiDelimiter.AUTO -> headerSeparator ?: detectDelimiter(contentLines)
                ?: return ImportParseResult(
                    fatalError = "Не удалось определить разделитель Anki. Выберите его вручную (например, |, Tab или ;)."
                )
            else -> delimiterChoice.token ?: "|"
        }

        val records = splitLogicalRecords(contentLines.joinToString("\n"), resolvedDelimiter)
        val validCards = mutableListOf<ParsedCard>()
        val errors = mutableListOf<CardParseError>()
        val seenKeys = mutableSetOf<String>()
        var duplicatesInBatchCount = 0

        records.forEachIndexed { index, record ->
            val fields = splitFields(record, resolvedDelimiter)
            if (fields.size < 2) {
                errors.add(
                    CardParseError(
                        index = index + 1,
                        reason = "В строке нет разделителя «${displayDelimiter(resolvedDelimiter)}» или меньше двух полей"
                    )
                )
                return@forEachIndexed
            }

            val firstIdx = if (swapSides) 1 else 0
            val secondIdx = if (swapSides) 0 else 1

            val frontLines = extractCleanLines(fields[firstIdx])
            val backLines = extractCleanLines(fields[secondIdx])

            if (frontLines.isEmpty() || backLines.isEmpty()) {
                errors.add(
                    CardParseError(
                        index = index + 1,
                        reason = "Лицевая или обратная сторона карточки пуста"
                    )
                )
                return@forEachIndexed
            }

            val front = frontLines.first()
            val frontContext = frontLines.drop(1).joinToString("\n")
            val back = backLines.first()
            val backExtra = backLines.drop(1).joinToString("\n")

            val cardTags = mutableListOf<String>()
            val extraNotes = mutableListOf<String>()
            if (backExtra.isNotBlank()) {
                extraNotes.add(backExtra)
            }

            val explicitTagsCol = tagsColumnOneBased?.minus(1)
            for (colIdx in 2 until fields.size) {
                val rawField = fields[colIdx]
                val cleanText = extractCleanLines(rawField).joinToString(" ")
                if (cleanText.isBlank()) continue
                if (explicitTagsCol != null && colIdx == explicitTagsCol) {
                    cardTags += parseTagList(cleanText)
                } else if (explicitTagsCol == null && colIdx == fields.lastIndex && looksLikeTagField(cleanText)) {
                    cardTags += parseTagList(cleanText)
                } else {
                    extraNotes.add(cleanText)
                }
            }

            val explanation = extraNotes.joinToString("\n\n")
            val ttsText = chooseTtsText(front = front, back = back)

            val parsed = ParsedCard(
                type = CardType.FLASHCARD,
                payload = CardPayload.Flashcard(
                    front = front,
                    frontContext = frontContext,
                    back = back
                ),
                explanation = explanation,
                ttsText = ttsText,
                tags = (deckTags + cardTags).distinct()
            )

            if (seenKeys.add(parsed.deduplicationKey)) {
                validCards.add(parsed)
            } else {
                duplicatesInBatchCount++
            }
        }

        return ImportParseResult(
            deckSuggestion = deckSuggestion,
            tags = deckTags.distinct(),
            validCards = validCards,
            errors = errors,
            duplicatesInBatchCount = duplicatesInBatchCount,
            detectedDelimiter = displayDelimiter(resolvedDelimiter),
            detectedFormat = ImportFormatKind.ANKI
        )
    }

    internal fun extractCleanLines(rawField: String): List<String> {
        val withBreaks = rawField
            .replace(soundRegex, " ")
            .replace(brRegex, "\n")
            .replace(blockBreakRegex, "\n")
        val strippedTags = withBreaks.replace(htmlTagRegex, "")
        val unescaped = strippedTags
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")

        return unescaped
            .lines()
            .map { line -> line.replace(multiSpaceRegex, " ").trim() }
            .filter { it.isNotEmpty() }
    }

    internal fun detectDelimiter(lines: List<String>): String? {
        val sample = lines.take(25)
        val candidates = listOf("\t", "|", "::", ";", ",")
        var bestDelimiter: String? = null
        var bestScore = -1.0

        candidates.forEachIndexed { priorityIdx, delimiter ->
            val counts = sample.map { splitFields(it, delimiter).size }
            val multiColumnLines = counts.count { it >= 2 }
            if (multiColumnLines == 0) return@forEachIndexed

            val coverage = multiColumnLines.toDouble() / sample.size
            if (coverage < 0.5 && sample.size > 1) return@forEachIndexed

            val consistency = counts.filter { it >= 2 }
                .groupingBy { it }
                .eachCount()
                .values
                .maxOrNull()
                ?.toDouble()
                ?.div(sample.size) ?: 0.0

            // Prefer explicit structural delimiters (\t, |, ::, ;) over comma which often appears inside sentences
            val priorityBonus = if (delimiter == ",") 0.0 else (candidates.size - priorityIdx) * 0.15
            val score = coverage * 2.0 + consistency + priorityBonus
            if (score > bestScore) {
                bestScore = score
                bestDelimiter = delimiter
            }
        }
        return bestDelimiter
    }

    private fun resolveHeaderSeparator(raw: String): String? = when (raw.lowercase()) {
        "tab", "\\t" -> "\t"
        "pipe" -> "|"
        "semicolon" -> ";"
        "comma" -> ","
        "colon" -> ":"
        "space" -> " "
        else -> raw.takeIf { it.isNotEmpty() }
    }

    private fun displayDelimiter(delimiter: String): String = when (delimiter) {
        "\t" -> "Tab"
        " " -> "Пробел"
        else -> delimiter
    }

    private fun splitLogicalRecords(text: String, delimiter: String): List<String> {
        // Multi-character delimiters (e.g. "::") and pipe-delimited exports are typically 1 record per line,
        // while single-char CSV delimiters (comma/semicolon/tab) may contain quoted newlines.
        val supportsQuotedMultiline = delimiter.length == 1 && delimiter != "|"
        if (!supportsQuotedMultiline) {
            return text.lines().filter { it.isNotBlank() }
        }

        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                    current.append("\"\"")
                    i += 2
                    continue
                } else {
                    inQuotes = !inQuotes
                    current.append(ch)
                }
            } else if (ch == '\n' && !inQuotes) {
                val record = current.toString()
                if (record.isNotBlank()) {
                    records.add(record)
                }
                current.setLength(0)
            } else {
                current.append(ch)
            }
            i++
        }
        val tail = current.toString()
        if (tail.isNotBlank()) {
            records.add(tail)
        }
        return records
    }

    internal fun splitFields(record: String, delimiter: String): List<String> {
        if (delimiter.length > 1) {
            return record.split(delimiter).map { it.trim() }
        }

        val delimChar = delimiter[0]
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var atFieldStart = true
        var i = 0

        while (i < record.length) {
            val ch = record[i]
            when {
                ch == '"' && (atFieldStart || inQuotes) -> {
                    if (inQuotes && i + 1 < record.length && record[i + 1] == '"') {
                        current.append('"')
                        i += 2
                        atFieldStart = false
                        continue
                    } else {
                        inQuotes = !inQuotes
                    }
                    atFieldStart = false
                }
                ch == delimChar && !inQuotes -> {
                    fields.add(current.toString().trim())
                    current.setLength(0)
                    atFieldStart = true
                }
                else -> {
                    current.append(ch)
                    atFieldStart = false
                }
            }
            i++
        }
        fields.add(current.toString().trim())
        return fields
    }

    private fun parseTagList(raw: String): List<String> =
        raw.split(Regex("[,;\\s]+"))
            .map { it.trim().removePrefix("#").lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun looksLikeTagField(text: String): Boolean {
        if (text.length > 64) return false
        if (text.any { it == '.' || it == '!' || it == '?' }) return false
        val tokens = text.trim().split(Regex("\\s+"))
        return tokens.isNotEmpty() && tokens.size <= 6 && tokens.all { token ->
            token.length <= 24 && !token.contains("___")
        }
    }

    private fun chooseTtsText(front: String, back: String): String {
        val frontHasCyrillic = cyrillicRegex.containsMatchIn(front)
        val backHasCyrillic = cyrillicRegex.containsMatchIn(back)
        return when {
            frontHasCyrillic && !backHasCyrillic -> back
            !frontHasCyrillic && backHasCyrillic -> front
            else -> front
        }
    }
}
