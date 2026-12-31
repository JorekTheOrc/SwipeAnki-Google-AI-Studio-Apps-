package com.example.domain.gamification

import kotlin.random.Random

enum class ShopCategory(val label: String) {
    CONSUMABLES("Бустеры"),
    CHESTS("Сундуки"),
    TROPHIES("Трофеи"),
    THEMES("Темы")
}

enum class AccentPalette(
    val id: String,
    val title: String,
    val description: String,
    val previewHex: Long
) {
    ZINC("zinc", "Zinc (база)", "Классический монохром shadcn/ui", 0xFF18181B),
    EMERALD("emerald", "Изумруд", "Спокойный зелёный акцент", 0xFF059669),
    OCEAN("ocean", "Океан", "Глубокий синий акцент", 0xFF2563EB),
    AMBER("amber", "Янтарь", "Тёплый золотой акцент", 0xFFD97706),
    VIOLET("violet", "Аметист", "Насыщенный фиолетовый", 0xFF7C3AED),
    ROSE("rose", "Роза", "Яркий кораллово-розовый", 0xFFE11D48);

    companion object {
        fun fromId(id: String?): AccentPalette =
            entries.find { it.id == id } ?: ZINC
    }
}

data class ShopItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ShopCategory,
    val priceCoins: Int,
    val rarity: String = "Обычный",
    val paletteId: String? = null
)

data class ChestRewardResult(
    val chestTitle: String,
    val coinsEarned: Int,
    val xpEarned: Int,
    val streakFreezesEarned: Int,
    val unlockedTrophy: ShopItem?
)

object ShopCatalog {
    const val ITEM_HEART_REFILL = "consumable_heart_refill"
    const val ITEM_STREAK_FREEZE = "consumable_streak_freeze"
    const val ITEM_CHEST_BASIC = "chest_basic"
    const val ITEM_CHEST_RARE = "chest_rare"

    val consumables = listOf(
        ShopItem(
            id = ITEM_HEART_REFILL,
            title = "Пополнение сердец",
            subtitle = "Восстанавливает суточный запас до 5/5 для тестов",
            category = ShopCategory.CONSUMABLES,
            priceCoins = 180,
            rarity = "Бустер"
        ),
        ShopItem(
            id = ITEM_STREAK_FREEZE,
            title = "Заморозка стрика",
            subtitle = "Автоматически защитит серию, если вы пропустите день",
            category = ShopCategory.CONSUMABLES,
            priceCoins = 320,
            rarity = "Защита"
        )
    )

    val chests = listOf(
        ShopItem(
            id = ITEM_CHEST_BASIC,
            title = "Сундук ученика",
            subtitle = "Монеты, бонус XP и шанс получить заморозку или трофей",
            category = ShopCategory.CHESTS,
            priceCoins = 250,
            rarity = "Обычный"
        ),
        ShopItem(
            id = ITEM_CHEST_RARE,
            title = "Редкий сундук",
            subtitle = "Щедрая награда монет, XP, заморозка и высокий шанс на трофей",
            category = ShopCategory.CHESTS,
            priceCoins = 550,
            rarity = "Редкий"
        )
    )

    val trophies = listOf(
        ShopItem(
            id = "trophy_rocket",
            title = "Звёздный старт",
            subtitle = "Значок за смелый старт обучения",
            category = ShopCategory.TROPHIES,
            priceCoins = 200,
            rarity = "Обычный"
        ),
        ShopItem(
            id = "trophy_headphones",
            title = "Меломан",
            subtitle = "Золотые наушники мастера аудирования",
            category = ShopCategory.TROPHIES,
            priceCoins = 350,
            rarity = "Редкий"
        ),
        ShopItem(
            id = "trophy_owl",
            title = "Мудрая сова",
            subtitle = "Символ дисциплины и памяти",
            category = ShopCategory.TROPHIES,
            priceCoins = 450,
            rarity = "Редкий"
        ),
        ShopItem(
            id = "trophy_flame",
            title = "Хранитель огня",
            subtitle = "Пламя неугасающего стрика",
            category = ShopCategory.TROPHIES,
            priceCoins = 600,
            rarity = "Эпический"
        ),
        ShopItem(
            id = "trophy_diamond",
            title = "Алмазный ум",
            subtitle = "Награда для самых упорных учеников",
            category = ShopCategory.TROPHIES,
            priceCoins = 900,
            rarity = "Легендарный"
        ),
        ShopItem(
            id = "trophy_crown",
            title = "Корона полиглота",
            subtitle = "Высший трофей вашей коллекции",
            category = ShopCategory.TROPHIES,
            priceCoins = 1300,
            rarity = "Легендарный"
        )
    )

    val themeItems = listOf(
        ShopItem(
            id = "theme_zinc",
            title = AccentPalette.ZINC.title,
            subtitle = AccentPalette.ZINC.description,
            category = ShopCategory.THEMES,
            priceCoins = 0,
            rarity = "База",
            paletteId = AccentPalette.ZINC.id
        ),
        ShopItem(
            id = "theme_emerald",
            title = AccentPalette.EMERALD.title,
            subtitle = AccentPalette.EMERALD.description,
            category = ShopCategory.THEMES,
            priceCoins = 400,
            rarity = "Стиль",
            paletteId = AccentPalette.EMERALD.id
        ),
        ShopItem(
            id = "theme_ocean",
            title = AccentPalette.OCEAN.title,
            subtitle = AccentPalette.OCEAN.description,
            category = ShopCategory.THEMES,
            priceCoins = 400,
            rarity = "Стиль",
            paletteId = AccentPalette.OCEAN.id
        ),
        ShopItem(
            id = "theme_amber",
            title = AccentPalette.AMBER.title,
            subtitle = AccentPalette.AMBER.description,
            category = ShopCategory.THEMES,
            priceCoins = 450,
            rarity = "Редкая",
            paletteId = AccentPalette.AMBER.id
        ),
        ShopItem(
            id = "theme_violet",
            title = AccentPalette.VIOLET.title,
            subtitle = AccentPalette.VIOLET.description,
            category = ShopCategory.THEMES,
            priceCoins = 550,
            rarity = "Редкая",
            paletteId = AccentPalette.VIOLET.id
        ),
        ShopItem(
            id = "theme_rose",
            title = AccentPalette.ROSE.title,
            subtitle = AccentPalette.ROSE.description,
            category = ShopCategory.THEMES,
            priceCoins = 550,
            rarity = "Эпическая",
            paletteId = AccentPalette.ROSE.id
        )
    )

    val allItems: List<ShopItem> = consumables + chests + trophies + themeItems

    fun findById(id: String): ShopItem? = allItems.find { it.id == id }

    fun rollChestReward(
        isRare: Boolean,
        ownedIds: Set<String>,
        random: Random = Random.Default
    ): ChestRewardResult {
        val unownedTrophies = trophies.filter { it.id !in ownedIds }
        val trophyChance = if (isRare) 0.55f else 0.25f
        val trophy = if (unownedTrophies.isNotEmpty() && random.nextFloat() < trophyChance) {
            unownedTrophies.random(random)
        } else null

        val coins = if (isRare) random.nextInt(180, 420) else random.nextInt(80, 190)
        val xp = if (isRare) random.nextInt(80, 180) else random.nextInt(35, 90)
        val freezes = if (isRare && random.nextFloat() < 0.6f) 1 else if (!isRare && random.nextFloat() < 0.25f) 1 else 0

        return ChestRewardResult(
            chestTitle = if (isRare) "Редкий сундук" else "Сундук ученика",
            coinsEarned = coins,
            xpEarned = xp,
            streakFreezesEarned = freezes,
            unlockedTrophy = trophy
        )
    }
}
