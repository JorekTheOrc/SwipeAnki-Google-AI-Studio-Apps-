package com.example.data.local

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SeedData {
    private val json = Json { encodeDefaults = true }

    fun builtInPresets(): List<PromptPresetEntity> = listOf(
        PromptPresetEntity(
            title = "Английский B1: Грамматика",
            targetLanguage = "Английский (English)",
            explanationLanguage = "Русский",
            topic = "Past Perfect vs Past Simple, предлоги времени for/since/ago, косвенные вопросы",
            cefrLevel = "B1",
            flashcardCount = 4,
            swipeBoolCount = 4,
            clozeCount = 4,
            wordOrderCount = 3,
            clozeOptionsCount = 4,
            isBuiltIn = true
        ),
        PromptPresetEntity(
            title = "Испанский A2: Путешествия",
            targetLanguage = "Испанский (Español)",
            explanationLanguage = "Русский",
            topic = "Отель, ресторан, дорога, разница ser/estar в поездках",
            cefrLevel = "A2",
            flashcardCount = 5,
            swipeBoolCount = 3,
            clozeCount = 4,
            wordOrderCount = 3,
            clozeOptionsCount = 4,
            isBuiltIn = true
        ),
        PromptPresetEntity(
            title = "Немецкий B1: Повседневный",
            targetLanguage = "Немецкий (Deutsch)",
            explanationLanguage = "Русский",
            topic = "Отделяемые приставки, порядок слов в придаточных с weil/dass",
            cefrLevel = "B1",
            flashcardCount = 4,
            swipeBoolCount = 4,
            clozeCount = 3,
            wordOrderCount = 4,
            clozeOptionsCount = 4,
            isBuiltIn = true
        )
    )

    fun englishDeck(): DeckEntity = DeckEntity(
        name = "Английский B1",
        languageCode = "en-US",
        tagsCsv = "grammar,b1,phrasal,past_tenses"
    )

    fun englishCards(deckId: Long): List<CardEntity> = listOf(
        card(
            deckId = deckId,
            type = CardType.FLASHCARD,
            payload = CardPayload.Flashcard(
                front = "look forward to",
                frontContext = "I look forward to hearing from you soon.",
                back = "с нетерпением ждать чего-либо"
            ),
            tags = "phrasal,b1",
            explanation = "После 'to' в этом фразовом глаголе всегда идет герундий (глагол с -ing) или существительное.",
            ttsText = "I look forward to hearing from you soon."
        ),
        card(
            deckId = deckId,
            type = CardType.SWIPE_BOOL,
            payload = CardPayload.SwipeBool(
                statement = "She has been living here since five years.",
                isCorrect = false,
                correction = "She has been living here for five years."
            ),
            tags = "grammar,past_tenses",
            explanation = "С длительностью периода (five years) используется 'for', а 'since' указывает на точку отсчета (since 2021).",
            ttsText = "She has been living here for five years."
        ),
        card(
            deckId = deckId,
            type = CardType.CLOZE_MC,
            payload = CardPayload.ClozeMc(
                question = "He ___ me that he would be late for the meeting.",
                options = listOf("said", "told", "spoke", "talked"),
                correctIndex = 1
            ),
            tags = "grammar,b1",
            explanation = "После 'tell' сразу идет адресат без предлога (told me), тогда как после 'say' требуется 'to' (said to me).",
            ttsText = "He told me that he would be late for the meeting."
        ),
        card(
            deckId = deckId,
            type = CardType.WORD_ORDER,
            payload = CardPayload.WordOrder(
                prompt = "Спросите вежливо, где находится ближайшая станция",
                correctTokens = listOf("Could", "you", "tell", "me", "where", "the", "nearest", "station", "is", "?"),
                extraTokens = listOf("do", "is")
            ),
            tags = "grammar,b1",
            explanation = "В косвенных вопросах после 'Could you tell me' используется прямой порядок слов: подлежащее + глагол.",
            ttsText = "Could you tell me where the nearest station is?"
        ),
        card(
            deckId = deckId,
            type = CardType.CLOZE_MC,
            payload = CardPayload.ClozeMc(
                question = "By the time we arrived at the cinema, the movie ___ already ___.",
                options = listOf("had / started", "has / started", "was / starting", "did / start"),
                correctIndex = 0
            ),
            tags = "grammar,past_tenses",
            explanation = "Для действия, которое завершилось раньше другого действия в прошлом, используется Past Perfect (had + V3).",
            ttsText = "By the time we arrived at the cinema, the movie had already started."
        ),
        card(
            deckId = deckId,
            type = CardType.SWIPE_BOOL,
            payload = CardPayload.SwipeBool(
                statement = "I am used to waking up early on weekdays.",
                isCorrect = true,
                correction = ""
            ),
            tags = "grammar,b1",
            explanation = "Конструкция 'be used to' означает привычку и требует герундия (waking up), поэтому предложение составлено верно.",
            ttsText = "I am used to waking up early on weekdays."
        ),
        card(
            deckId = deckId,
            type = CardType.FLASHCARD,
            payload = CardPayload.Flashcard(
                front = "put off",
                frontContext = "We had to put off the trip until next Friday.",
                back = "отложить, перенести на более поздний срок"
            ),
            tags = "phrasal,b1",
            explanation = "Синоним — postpone. В разговорной речи 'put off' звучит гораздо естественнее и чаще встречается.",
            ttsText = "We had to put off the trip until next Friday."
        ),
        card(
            deckId = deckId,
            type = CardType.SWIPE_BOOL,
            payload = CardPayload.SwipeBool(
                statement = "If I will have enough time, I'll call you tonight.",
                isCorrect = false,
                correction = "If I have enough time, I'll call you tonight."
            ),
            tags = "grammar,b1",
            explanation = "В придаточном условия (First Conditional) после 'if' не ставится 'will' — используется Present Simple.",
            ttsText = "If I have enough time, I will call you tonight."
        ),
        card(
            deckId = deckId,
            type = CardType.CLOZE_MC,
            payload = CardPayload.ClozeMc(
                question = "I didn't expect the presentation to be ___ interesting.",
                options = listOf("such", "so", "too much", "very much"),
                correctIndex = 1
            ),
            tags = "grammar,b1",
            explanation = "Перед одиночным прилагательным без существительного используется 'so' (so interesting). 'Such' требует существительного.",
            ttsText = "I didn't expect the presentation to be so interesting."
        ),
        card(
            deckId = deckId,
            type = CardType.WORD_ORDER,
            payload = CardPayload.WordOrder(
                prompt = "Скажите: «Я бы хотел заказать чашку кофе, пожалуйста»",
                correctTokens = listOf("I", "would", "like", "to", "order", "a", "cup", "of", "coffee", "please"),
                extraTokens = listOf("am", "for")
            ),
            tags = "b1",
            explanation = "Вежливая форма желания — 'would like to + V1', без лишнего предлога 'for' перед объектом заказа.",
            ttsText = "I would like to order a cup of coffee, please."
        ),
        card(
            deckId = deckId,
            type = CardType.FLASHCARD,
            payload = CardPayload.Flashcard(
                front = "turn out",
                frontContext = "The exam turned out to be much easier than I thought.",
                back = "оказаться (в итоге)"
            ),
            tags = "phrasal,b1",
            explanation = "Используется, когда результат оказался неожиданным или прояснился к концу ситуации.",
            ttsText = "The exam turned out to be much easier than I thought."
        ),
        card(
            deckId = deckId,
            type = CardType.CLOZE_MC,
            payload = CardPayload.ClozeMc(
                question = "She stopped ___ because she felt out of breath.",
                options = listOf("run", "to run", "running", "ran"),
                correctIndex = 2
            ),
            tags = "grammar,b1",
            explanation = "'Stop + V-ing' означает прекратить само действие. 'Stop + to V' — остановиться, чтобы начать другое действие.",
            ttsText = "She stopped running because she felt out of breath."
        )
    )

    fun spanishDeck(): DeckEntity = DeckEntity(
        name = "Испанский База",
        languageCode = "es-ES",
        tagsCsv = "travel,a2,phrases"
    )

    fun spanishCards(deckId: Long): List<CardEntity> = listOf(
        card(
            deckId = deckId,
            type = CardType.FLASHCARD,
            payload = CardPayload.Flashcard(
                front = "¿La cuenta, por favor?",
                frontContext = "Perdone, ¿me trae la cuenta, por favor?",
                back = "Счёт, пожалуйста"
            ),
            tags = "travel,phrases",
            explanation = "Универсальная вежливая фраза для кафе и ресторанов в Испании и Латинской Америке.",
            ttsText = "Perdone, ¿me trae la cuenta, por favor?"
        ),
        card(
            deckId = deckId,
            type = CardType.SWIPE_BOOL,
            payload = CardPayload.SwipeBool(
                statement = "El hotel es muy cerca de la playa.",
                isCorrect = false,
                correction = "El hotel está muy cerca de la playa."
            ),
            tags = "travel,a2",
            explanation = "Для указания местоположения объектов в пространстве всегда используется глагол 'estar', а не 'ser'.",
            ttsText = "El hotel está muy cerca de la playa."
        ),
        card(
            deckId = deckId,
            type = CardType.CLOZE_MC,
            payload = CardPayload.ClozeMc(
                question = "Mañana ___ a visitar el museo del Prado.",
                options = listOf("voy", "estoy", "soy", "tengo"),
                correctIndex = 0
            ),
            tags = "travel,a2",
            explanation = "Конструкция ближайшего будущего: 'ir a + infinitivo'. Для 'yo' форма глагола 'ir' — 'voy'.",
            ttsText = "Mañana voy a visitar el museo del Prado."
        ),
        card(
            deckId = deckId,
            type = CardType.WORD_ORDER,
            payload = CardPayload.WordOrder(
                prompt = "Спросите: «Где находится станция метро?»",
                correctTokens = listOf("¿Dónde", "está", "la", "estación", "de", "metro", "?"),
                extraTokens = listOf("es", "un")
            ),
            tags = "travel,phrases",
            explanation = "С вопросительным словом '¿Dónde?' для локации применяется 'está', а существительное 'estación' — женского рода (la).",
            ttsText = "¿Dónde está la estación de metro?"
        ),
        card(
            deckId = deckId,
            type = CardType.FLASHCARD,
            payload = CardPayload.Flashcard(
                front = "No entiendo",
                frontContext = "Lo siento, no entiendo. ¿Puede hablar más despacio?",
                back = "Я не понимаю"
            ),
            tags = "travel,phrases",
            explanation = "Добавив '¿Puede hablar más despacio?', вы вежливо попросите собеседника говорить медленнее.",
            ttsText = "Lo siento, no entiendo. ¿Puede hablar más despacio?"
        ),
        card(
            deckId = deckId,
            type = CardType.SWIPE_BOOL,
            payload = CardPayload.SwipeBool(
                statement = "Necesito comprar un billete de ida y vuelta.",
                isCorrect = true,
                correction = ""
            ),
            tags = "travel,phrases",
            explanation = "'Billete de ida y vuelta' — устойчивое выражение для билета туда и обратно. Предложение полностью корректно.",
            ttsText = "Necesito comprar un billete de ida y vuelta."
        ),
        card(
            deckId = deckId,
            type = CardType.CLOZE_MC,
            payload = CardPayload.ClozeMc(
                question = "¿A qué hora ___ el último tren a Madrid?",
                options = listOf("sale", "salgo", "salen", "salimos"),
                correctIndex = 0
            ),
            tags = "travel,a2",
            explanation = "Подлежащее 'el último tren' (он, 3-е лицо ед. ч.), поэтому глагол 'salir' принимает форму 'sale'.",
            ttsText = "¿A qué hora sale el último tren a Madrid?"
        ),
        card(
            deckId = deckId,
            type = CardType.WORD_ORDER,
            payload = CardPayload.WordOrder(
                prompt = "Скажите: «Я хотел бы столик на двоих»",
                correctTokens = listOf("Quisiera", "una", "mesa", "para", "dos", "personas"),
                extraTokens = listOf("por", "un")
            ),
            tags = "travel,phrases",
            explanation = "'Quisiera' — вежливое «я бы хотел», а для количества людей за столиком используется предлог 'para'.",
            ttsText = "Quisiera una mesa para dos personas."
        )
    )

    private fun card(
        deckId: Long,
        type: CardType,
        payload: CardPayload,
        tags: String,
        explanation: String,
        ttsText: String
    ): CardEntity = CardEntity(
        deckId = deckId,
        type = type.name,
        payloadJson = json.encodeToString(CardPayload.serializer(), payload),
        tagsCsv = tags,
        explanation = explanation,
        ttsText = ttsText,
        dueAtMillis = 0L
    )
}
