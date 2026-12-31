package com.example

import com.example.data.local.CardPayload
import com.example.data.local.CardType
import com.example.data.parser.CardJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardJsonParserTest {

    @Test
    fun `parses all four card types inside markdown json fence with surrounding chatter`() {
        val raw = """
            Отлично! Вот ваш набор карточек для уровня B1:

            ```json
            {
              "deckSuggestion": "English B1",
              "tags": ["grammar", "past_tenses"],
              "cards": [
                {
                  "type": "FLASHCARD",
                  "front": "look forward to",
                  "frontContext": "I look forward to hearing from you.",
                  "back": "с нетерпением ждать чего-либо",
                  "explanation": "После 'to' идет герундий.",
                  "ttsText": "I look forward to hearing from you."
                },
                {
                  "type": "SWIPE_BOOL",
                  "statement": "She has been living here since five years.",
                  "isCorrect": false,
                  "correction": "She has been living here for five years.",
                  "explanation": "С периодом используется for.",
                  "ttsText": "She has been living here for five years."
                },
                {
                  "type": "CLOZE_MC",
                  "question": "He ___ me that he would be late.",
                  "options": ["said", "told", "spoke", "talked"],
                  "correctIndex": 1,
                  "explanation": "После tell сразу идет адресат.",
                  "ttsText": "He told me that he would be late."
                },
                {
                  "type": "WORD_ORDER",
                  "prompt": "Спросите вежливо, где станция",
                  "correctTokens": ["Where", "is", "the", "station", "?"],
                  "extraTokens": ["are", "the"],
                  "explanation": "Единственное число — is.",
                  "ttsText": "Where is the station?"
                }
              ]
            }
            ```

            Удачи в изучении!
        """.trimIndent()

        val result = CardJsonParser.parse(raw)

        assertNull(result.fatalError)
        assertEquals("English B1", result.deckSuggestion)
        assertEquals(listOf("grammar", "past_tenses"), result.tags)
        assertEquals(4, result.validCards.size)
        assertEquals(0, result.errors.size)

        assertEquals(CardType.FLASHCARD, result.validCards[0].type)
        assertEquals(CardType.SWIPE_BOOL, result.validCards[1].type)
        assertEquals(CardType.CLOZE_MC, result.validCards[2].type)
        assertEquals(CardType.WORD_ORDER, result.validCards[3].type)

        val wordOrder = result.validCards[3].payload as CardPayload.WordOrder
        assertEquals(listOf("Where", "is", "the", "station", "?"), wordOrder.correctTokens)
        assertEquals(listOf("are", "the"), wordOrder.extraTokens)
    }

    @Test
    fun `skips broken card and keeps valid cards with error report`() {
        val raw = """
            {
              "deckSuggestion": "Test",
              "cards": [
                {
                  "type": "FLASHCARD",
                  "front": "give up",
                  "back": "сдаваться"
                },
                {
                  "type": "CLOZE_MC",
                  "question": "Broken card",
                  "options": ["a", "b"],
                  "correctIndex": 9
                },
                {
                  "type": "SWIPE_BOOL",
                  "statement": "Missing correction",
                  "isCorrect": false
                },
                {
                  "type": "SWIPE_BOOL",
                  "statement": "She likes coffee.",
                  "isCorrect": true
                }
              ]
            }
        """.trimIndent()

        val result = CardJsonParser.parse(raw)

        assertNull(result.fatalError)
        assertEquals(2, result.validCards.size)
        assertEquals(2, result.errors.size)
        assertEquals(2, result.errors[0].index)
        assertEquals(3, result.errors[1].index)
    }

    @Test
    fun `returns fatal error on empty or invalid text`() {
        assertNotNull(CardJsonParser.parse("   ").fatalError)
        assertNotNull(CardJsonParser.parse("Здесь просто текст без JSON").fatalError)
        assertNotNull(CardJsonParser.parse("{ invalid json }").fatalError)
    }

    @Test
    fun `round-trips encoded payload cleanly`() {
        val original = CardPayload.ClozeMc(
            question = "She ___ to Paris last year.",
            options = listOf("go", "went", "gone", "goes"),
            correctIndex = 1
        )
        val encoded = CardJsonParser.encodePayload(original)
        val decoded = CardJsonParser.decodePayload(encoded)
        assertTrue(decoded is CardPayload.ClozeMc)
        assertEquals(original, decoded)
    }

    @Test
    fun `exports deck and re-imports all four card types losslessly`() {
        val deck = com.example.data.local.DeckEntity(
            id = 42L,
            name = "Испанский A2",
            languageCode = "es-ES",
            tagsCsv = "travel,a2"
        )
        val cards = com.example.data.local.SeedData.spanishCards(deck.id).mapNotNull { entity ->
            val payload = CardJsonParser.decodePayload(entity.payloadJson) ?: return@mapNotNull null
            com.example.data.local.StudyCard(
                entity = entity,
                payload = payload,
                tags = entity.tagsCsv.split(",").filter { it.isNotBlank() }
            )
        }

        val exportedJson = CardJsonParser.exportDeckToJson(deck, cards)
        val reimported = CardJsonParser.parse(exportedJson)

        assertNull(reimported.fatalError)
        assertEquals("Испанский A2", reimported.deckSuggestion)
        assertEquals(listOf("travel", "a2"), reimported.tags)
        assertEquals(cards.size, reimported.validCards.size)
        assertEquals(0, reimported.errors.size)
    }

    @Test
    fun `parses and round-trips listening test card types`() {
        val raw = """
            ```json
            {
              "deckSuggestion": "Listening Deck",
              "tags": ["audio", "b1"],
              "cards": [
                {
                  "type": "LISTENING_MC",
                  "speechText": "She has been living here for five years.",
                  "options": [
                    "She has been living here for five years.",
                    "She have been living here since five years.",
                    "She is living there five years ago.",
                    "He has been working here for five weeks."
                  ],
                  "correctIndex": 0,
                  "translationHint": "Она живёт здесь уже пять лет.",
                  "explanation": "Present Perfect Continuous с for."
                },
                {
                  "type": "LISTENING_ORDER",
                  "speechText": "Where is the nearest station?",
                  "correctTokens": ["Where", "is", "the", "nearest", "station", "?"],
                  "extraTokens": ["are", "near", "stations"],
                  "translationHint": "Где ближайшая станция?",
                  "explanation": "Единственное число требует is."
                }
              ]
            }
            ```
        """.trimIndent()

        val result = CardJsonParser.parse(raw)
        assertNull(result.fatalError)
        assertEquals(0, result.errors.size)
        assertEquals(2, result.validCards.size)

        val mc = result.validCards[0].payload as CardPayload.ListeningMc
        assertEquals("She has been living here for five years.", mc.speechText)
        assertEquals(0, mc.correctIndex)
        assertEquals(mc, CardJsonParser.decodePayload(CardJsonParser.encodePayload(mc)))

        val order = result.validCards[1].payload as CardPayload.ListeningOrder
        assertEquals(listOf("Where", "is", "the", "nearest", "station", "?"), order.correctTokens)
        assertEquals(listOf("are", "near", "stations"), order.extraTokens)
        assertEquals(order, CardJsonParser.decodePayload(CardJsonParser.encodePayload(order)))

        val deck = com.example.data.local.DeckEntity(
            id = 99L,
            name = "Listening Deck",
            languageCode = "en-US",
            tagsCsv = "audio,b1"
        )
        val studyCards = result.validCards.mapIndexed { idx, parsed ->
            com.example.data.local.StudyCard(
                entity = parsed.toCardEntity(deck.id).copy(id = idx + 1L),
                payload = parsed.payload,
                tags = parsed.tags
            )
        }
        val exported = CardJsonParser.exportDeckToJson(deck, studyCards)
        val reimported = CardJsonParser.parse(exported)
        assertNull(reimported.fatalError)
        assertEquals(2, reimported.validCards.size)
        assertEquals(CardType.LISTENING_MC, reimported.validCards[0].type)
        assertEquals(CardType.LISTENING_ORDER, reimported.validCards[1].type)
    }

    @Test
    fun `round-trips isExcluded flag in deck JSON export and defaults omitted cards to false`() {
        val deck = com.example.data.local.DeckEntity(
            id = 7L,
            name = "Excluded Test",
            languageCode = "en-US"
        )
        val activePayload = CardPayload.Flashcard("active", "", "активная")
        val hiddenPayload = CardPayload.Flashcard("hidden", "", "скрытая")
        val cards = listOf(
            com.example.data.local.StudyCard(
                entity = com.example.data.local.CardEntity(
                    id = 1L,
                    deckId = 7L,
                    type = CardType.FLASHCARD.name,
                    payloadJson = CardJsonParser.encodePayload(activePayload),
                    isExcluded = false
                ),
                payload = activePayload,
                tags = emptyList()
            ),
            com.example.data.local.StudyCard(
                entity = com.example.data.local.CardEntity(
                    id = 2L,
                    deckId = 7L,
                    type = CardType.FLASHCARD.name,
                    payloadJson = CardJsonParser.encodePayload(hiddenPayload),
                    isExcluded = true
                ),
                payload = hiddenPayload,
                tags = emptyList()
            )
        )

        val exported = CardJsonParser.exportDeckToJson(deck, cards)
        val parsed = CardJsonParser.parse(exported)
        assertNull(parsed.fatalError)
        assertEquals(2, parsed.validCards.size)
        assertEquals(false, parsed.validCards[0].isExcluded)
        assertEquals(true, parsed.validCards[1].isExcluded)
        assertEquals(false, parsed.validCards[0].toCardEntity(7L).isExcluded)
        assertEquals(true, parsed.validCards[1].toCardEntity(7L).isExcluded)
    }

    @Test
    fun `deduplicates identical cards within imported batch keeping first occurrence`() {
        val raw = """
            {
              "deckSuggestion": "Dup Test",
              "cards": [
                {
                  "type": "FLASHCARD",
                  "front": "Look Forward To",
                  "back": "ждать с нетерпением"
                },
                {
                  "type": "FLASHCARD",
                  "front": "  look forward to ",
                  "back": "дубликат с другим регистром"
                },
                {
                  "type": "SWIPE_BOOL",
                  "statement": "She goes to school.",
                  "isCorrect": true
                },
                {
                  "type": "SWIPE_BOOL",
                  "statement": "she goes to school.",
                  "isCorrect": true
                },
                {
                  "type": "SWIPE_BOOL",
                  "statement": "Look Forward To",
                  "isCorrect": true
                }
              ]
            }
        """.trimIndent()

        val result = CardJsonParser.parse(raw)
        assertNull(result.fatalError)
        assertEquals(0, result.errors.size)
        assertEquals(3, result.validCards.size)
        assertEquals(2, result.duplicatesInBatchCount)
        assertEquals("ждать с нетерпением", (result.validCards[0].payload as CardPayload.Flashcard).back)
    }

    @Test
    fun `parses pipe-delimited Anki export with HTML br and u tags into front, context, and explanation`() {
        val raw = """
            сопоставляет факты<br><br>Инспектор быстро <u>сопоставляет факты</u>.<br><br>сложить два и два<br>связать все факты|ata cabos<br><br>La inspectora <u>ata cabos</u> rápido.<br><br>atar cabos<br>atar todos los cabos
            настаивает на своём<br><br>Он всегда <u>настаивает на своём</u>.|se sale con la suya<br><br>Él siempre <u>se sale con la suya</u>.
        """.trimIndent()

        val result = CardJsonParser.parseImport(raw)
        assertNull(result.fatalError)
        assertEquals(com.example.data.parser.ImportFormatKind.ANKI, result.detectedFormat)
        assertEquals("|", result.detectedDelimiter)
        assertEquals(2, result.validCards.size)
        assertEquals(0, result.errors.size)

        val first = result.validCards[0]
        val firstPayload = first.payload as CardPayload.Flashcard
        assertEquals("сопоставляет факты", firstPayload.front)
        assertEquals(
            "Инспектор быстро сопоставляет факты.\nсложить два и два\nсвязать все факты",
            firstPayload.frontContext
        )
        assertEquals("ata cabos", firstPayload.back)
        assertEquals(
            "La inspectora ata cabos rápido.\natar cabos\natar todos los cabos",
            first.explanation
        )
        assertEquals("ata cabos", first.ttsText)

        val swapped = CardJsonParser.parseImport(
            rawText = raw,
            ankiDelimiter = com.example.data.parser.AnkiDelimiter.PIPE,
            swapAnkiSides = true
        )
        val swappedPayload = swapped.validCards[0].payload as CardPayload.Flashcard
        assertEquals("ata cabos", swappedPayload.front)
        assertEquals("сопоставляет факты", swappedPayload.back)
        assertEquals("ata cabos", swapped.validCards[0].ttsText)
    }

    @Test
    fun `parses Anki directives and tab, semicolon, quoted comma, custom delimiters with batch dedup`() {
        val tabRaw = """
            #separator:Tab
            #html:true
            #deck:Spanish Verbs
            #tags:verbs b1
            hablar	говорить	регулярный глагол
            Hablar	говорить (дубль)	регулярный глагол
            comer	есть
        """.trimIndent()

        val tabResult = CardJsonParser.parseImport(tabRaw)
        assertNull(tabResult.fatalError)
        assertEquals("Tab", tabResult.detectedDelimiter)
        assertEquals("Spanish Verbs", tabResult.deckSuggestion)
        assertEquals(listOf("verbs", "b1"), tabResult.tags)
        assertEquals(2, tabResult.validCards.size)
        assertEquals(1, tabResult.duplicatesInBatchCount)

        val csvRaw = "\"to look up, search\";\"искать в словаре\";grammar\n\"take off\";\"взлетать\";phrasal"
        val semicolonResult = CardJsonParser.parseImport(
            rawText = csvRaw,
            ankiDelimiter = com.example.data.parser.AnkiDelimiter.SEMICOLON
        )
        assertNull(semicolonResult.fatalError)
        assertEquals(2, semicolonResult.validCards.size)
        assertEquals("to look up, search", (semicolonResult.validCards[0].payload as CardPayload.Flashcard).front)
        assertEquals(listOf("grammar"), semicolonResult.validCards[0].tags)

        val customRaw = "bonjour || привет\nmerci || спасибо"
        val customResult = CardJsonParser.parseImport(
            rawText = customRaw,
            ankiDelimiter = com.example.data.parser.AnkiDelimiter.CUSTOM,
            customDelimiter = "||"
        )
        assertNull(customResult.fatalError)
        assertEquals("||", customResult.detectedDelimiter)
        assertEquals(2, customResult.validCards.size)
        assertEquals("bonjour", (customResult.validCards[0].payload as CardPayload.Flashcard).front)
        assertEquals("привет", (customResult.validCards[0].payload as CardPayload.Flashcard).back)
    }
}

