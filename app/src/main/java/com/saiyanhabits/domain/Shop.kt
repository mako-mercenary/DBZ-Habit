package com.saiyanhabits.domain

import kotlin.random.Random

/** The two kinds of card pack in the shop. */
enum class PackKind(val title: String, val blurb: String) {
    STANDARD("Standard pack", "5 random cards, at the same odds as the daily pack."),
    EPIC(
        "Epic pack",
        "5 cards, one of them an epic you don't own yet. Once every epic is yours, two of them are lower cards you don't own instead.",
    ),
}

/** The shop's rules: what's in a pack and which song you get. No app state, so they can be tested. */
object ShopRules {

    /** True if [balance] covers [price]. */
    fun canAfford(balance: Long, price: Int): Boolean = price >= 0 && balance >= price

    /** A Standard pack: the daily pack's odds. */
    fun standardPack(book: CardBook, random: Random): List<CardDef> = CardCollecting.openPack(book, random)

    /**
     * An Epic pack: one epic you don't own, plus the rest of a normal pack. With
     * every epic owned, two cards you don't own from below epic instead; with
     * those all owned too, just a normal pack.
     */
    fun epicPack(book: CardBook, owned: Map<String, Int>, random: Random): List<CardDef> {
        fun unowned(c: CardDef) = (owned[c.id] ?: 0) <= 0
        val epics = book.packCards.filter { it.rarity == CardRarity.EPIC && unowned(it) }
        val guaranteed = if (epics.isNotEmpty()) {
            listOf(epics[random.nextInt(epics.size)])
        } else {
            book.packCards.filter { it.rarity.rank < CardRarity.EPIC.rank && unowned(it) }.shuffled(random).take(2)
        }
        val rest = CardCollecting.openPack(book, random).take(CardCollecting.PACK_SIZE - guaranteed.size)
        return (guaranteed + rest).shuffled(random)
    }

    /** A random song from [all] that isn't in [owned], or null when you have them all. */
    fun randomSong(all: List<String>, owned: Set<String>, random: Random): String? {
        val left = all.filter { it !in owned }
        return if (left.isEmpty()) null else left[random.nextInt(left.size)]
    }
}

/** Trading spare cards for Zeni. You always keep one of each. */
object TradeRules {

    /** What one spare of [card] trades for. */
    fun value(card: CardDef): Int = when (card.source) {
        CardSource.BOND -> com.saiyanhabits.GameConfig.TRADE_IN_BOND
        CardSource.SIGNATURE -> com.saiyanhabits.GameConfig.TRADE_IN_SIGNATURE
        CardSource.PACK -> com.saiyanhabits.GameConfig.TRADE_IN_BY_RARITY[card.rarity.rank.coerceAtMost(3)]
    }

    /**
     * How many of a card can be traded: all but one, less any still at stake
     * (saved by redoing a habit, which could yet be lost).
     */
    fun spares(owned: Int, atStake: Int): Int = (owned - 1 - atStake).coerceAtLeast(0)
}
