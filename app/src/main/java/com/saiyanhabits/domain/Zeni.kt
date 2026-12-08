package com.saiyanhabits.domain

import com.saiyanhabits.GameConfig

/** How much Zeni each thing pays. No app state, so it can be tested. */
object ZeniRules {

    /** A habit checked off: 25 Zeni, or 50 while that habit is on a streak (done on its last scheduled day too). */
    fun habit(onStreak: Boolean): Int = if (onStreak) GameConfig.ZENI_PER_HABIT_ON_STREAK else GameConfig.ZENI_PER_HABIT

    /** Every habit that counts today done: 100 Zeni, or 200 while the overall streak is going (yesterday counted too). */
    fun perfectDay(onStreak: Boolean): Int = if (onStreak) GameConfig.ZENI_PERFECT_DAY_ON_STREAK else GameConfig.ZENI_PERFECT_DAY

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
