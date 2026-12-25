package com.acp.snakemath.core.model

/** A sort of thing the shop sells. Each sort has its own owned items and one in use. */
enum class ShopKind {
    SNAKE, BOARD;

    /** Everything of this sort, in the shop's order. The first is free and always owned. */
    val items: List<ShopItem> get() = when (this) {
        SNAKE -> SnakeSkin.entries
        BOARD -> BoardTheme.entries
    }
}

/** A thing bought with coins. [id] is what the saved file holds, so it never changes. */
sealed interface ShopItem {
    val id: String
    val price: Int
    val kind: ShopKind
}

/** The six snakes and their prices (DD-062). Colours and patterns belong to the drawing. */
enum class SnakeSkin(override val id: String, override val price: Int) : ShopItem {
    LEAFY("leafy", 0),
    BERRY("berry", 100),
    TIGER("tiger", 150),
    LOLLY("lolly", 200),
    CORAL("coral", 300),
    GALAXY("galaxy", 400);

    override val kind get() = ShopKind.SNAKE
}

/** The six boards and their prices (DD-062). How each looks and reacts belongs to the drawing. */
enum class BoardTheme(override val id: String, override val price: Int) : ShopItem {
    GRASS("grass", 0),
    SNOW("snow", 100),
    DESERT("desert", 150),
    NIGHT("night", 200),
    CANDY("candy", 250),
    STONE("stone", 300);

    override val kind get() = ShopKind.BOARD
}
