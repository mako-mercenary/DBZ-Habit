package com.saiyanhabits.domain

import com.saiyanhabits.GameConfig

/** How much Zeni each thing pays. No app state, so it can be tested. */
object ZeniRules {

    /** A habit checked off: 10 Zeni per point of difficulty. */
    fun habit(difficulty: Int): Int = GameConfig.ZENI_PER_HABIT_DIFFICULTY * difficulty.coerceAtLeast(1)

    /** A card battle won: by the challenger's difficulty, or a little for a friendly rematch. */
    fun cardWin(difficulty: Difficulty, friendly: Boolean): Int =
        if (friendly) GameConfig.ZENI_CARD_FRIENDLY_WIN else GameConfig.ZENI_CARD_WIN[difficulty.ordinal]

    /** The ledger source names. */
    const val HABIT = "HABIT"
    const val PERFECT_DAY = "PERFECT_DAY"
    const val CARD_WIN = "CARD_WIN"

    /** The ledger note that ties a habit's Zeni to the habit, so an undo can take it back. */
    fun habitNote(habitId: Long): String = "habit:$habitId"
}

/** A habit's minimum version: still counts for the streak, for a share of the points and Zeni. */
object MinimumVersion {
    fun points(full: Int): Int = (full * com.saiyanhabits.GameConfig.MINIMUM_VERSION_SHARE).toInt().coerceAtLeast(1)
    fun zeni(full: Int): Int = (full * com.saiyanhabits.GameConfig.MINIMUM_VERSION_SHARE).toInt().coerceAtLeast(1)
}
