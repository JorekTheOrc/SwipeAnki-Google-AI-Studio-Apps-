package com.example

import com.example.data.local.CardEntity
import com.example.data.local.CardPayload
import com.example.data.local.StudyCard
import com.example.domain.gamification.ShopCatalog
import com.example.domain.study.ListeningTestGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ListeningAndShopTest {

    private fun flashcard(
        id: Long,
        front: String,
        context: String,
        back: String,
        tags: List<String> = emptyList(),
        explanation: String = "",
        ttsText: String = context
    ): StudyCard {
        val payload = CardPayload.Flashcard(front = front, frontContext = context, back = back)
        return StudyCard(
            entity = CardEntity(
                id = id,
                deckId = 1L,
                type = "FLASHCARD",
                payloadJson = "{}",
                explanation = explanation,
                ttsText = ttsText,
                tagsCsv = tags.joinToString(",")
            ),
            payload = payload,
            tags = tags
        )
    }

    @Test
    fun `listening mc generator creates 3 to 4 options containing the spoken text`() {
        val deckCards = listOf(
            flashcard(1L, "give up", "Do not give up so easily.", "Не сдавайся так легко."),
            flashcard(2L, "look forward", "I look forward to seeing you.", "Жду встречи с тобой.")
        )

        val queue = ListeningTestGenerator.buildListeningMcQueue(
            allDeckCards = deckCards,
            preferredOptionsCount = 4,
            random = Random(42)
        )

        assertEquals(2, queue.size)
        queue.forEach { card ->
            val payload = card.payload as CardPayload.ListeningMc
            assertTrue(payload.options.size in 3..4)
            assertTrue(payload.correctIndex in payload.options.indices)
            assertEquals(payload.speechText, payload.options[payload.correctIndex])
        }
    }

    @Test
    fun `listening order generator provides wrong-form distractors without duplicating correct tokens`() {
        val deckCards = listOf(
            flashcard(1L, "living", "She is living in London now.", "Она сейчас живёт в Лондоне."),
            flashcard(2L, "station", "We arrived at the station early.", "Мы рано приехали на станцию.")
        )

        val queue = ListeningTestGenerator.buildListeningOrderQueue(
            allDeckCards = deckCards,
            random = Random(7)
        )

        assertEquals(2, queue.size)
        queue.forEach { card ->
            val payload = card.payload as CardPayload.ListeningOrder
            assertTrue(payload.correctTokens.size >= 2)
            assertTrue(payload.extraTokens.isNotEmpty())
            val correctLower = payload.correctTokens.map { it.lowercase() }.toSet()
            payload.extraTokens.forEach { extra ->
                assertFalse(
                    "Extra token '$extra' should not duplicate correct tokens",
                    extra.lowercase() in correctLower
                )
            }
        }
    }

    @Test
    fun `chest reward never unlocks an already owned trophy and grants coins and xp`() {
        val ownedAllButOne = ShopCatalog.trophies
            .dropLast(1)
            .map { it.id }
            .toSet()
        val lastTrophyId = ShopCatalog.trophies.last().id

        repeat(20) { seed ->
            val reward = ShopCatalog.rollChestReward(
                isRare = true,
                ownedIds = ownedAllButOne,
                random = Random(seed)
            )
            assertTrue(reward.coinsEarned > 0)
            assertTrue(reward.xpEarned > 0)
            if (reward.unlockedTrophy != null) {
                assertEquals(lastTrophyId, reward.unlockedTrophy.id)
            }
        }

        val allOwned = ShopCatalog.trophies.map { it.id }.toSet()
        repeat(20) { seed ->
            val reward = ShopCatalog.rollChestReward(
                isRare = true,
                ownedIds = allOwned,
                random = Random(seed)
            )
            assertEquals(null, reward.unlockedTrophy)
        }
    }

    @Test
    fun `matchesQuery checks title subtitle explanation ttsText and hashtag`() {
        val card = flashcard(
            id = 1L,
            front = "break down",
            context = "My car broke down yesterday.",
            back = "сломаться",
            tags = listOf("phrasal", "travel"),
            explanation = "Часто используется для техники.",
            ttsText = "My old car broke down."
        )

        assertTrue(card.matchesQuery(""))
        assertTrue(card.matchesQuery("break"))
        assertTrue(card.matchesQuery("сломат"))
        assertTrue(card.matchesQuery("техники"))
        assertTrue(card.matchesQuery("old car"))
        assertTrue(card.matchesQuery("#phrasal"))
        assertTrue(card.matchesQuery("TRAVEL"))
        assertFalse(card.matchesQuery("impossible_query_xyz"))
    }

    @Test
    fun `listening mc generator never uses English fallback phrases for non-English decks`() {
        val spanishDeck = listOf(
            flashcard(1L, "estación", "¿Dónde está la estación ahora?", "Где сейчас станция?"),
            flashcard(2L, "hotel", "Quiero reservar una habitación.", "Я хочу забронировать номер.")
        )

        val queue = ListeningTestGenerator.buildListeningMcQueue(
            allDeckCards = spanishDeck,
            preferredOptionsCount = 4,
            random = Random(123)
        )

        assertEquals(2, queue.size)
        val forbiddenEnglish = listOf(
            "I am going home",
            "buy a ticket",
            "weather is nice",
            "near the train station"
        )
        queue.forEach { card ->
            val payload = card.payload as CardPayload.ListeningMc
            assertTrue(payload.options.size in 2..4)
            assertEquals(payload.speechText, payload.options[payload.correctIndex])
            payload.options.forEach { option ->
                forbiddenEnglish.forEach { english ->
                    assertFalse(
                        "Unexpected English fallback '$english' in '$option'",
                        option.contains(english, ignoreCase = true)
                    )
                }
            }
        }
    }
}
