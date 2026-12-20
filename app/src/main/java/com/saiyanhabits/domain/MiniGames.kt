package com.saiyanhabits.domain

import com.saiyanhabits.GameConfig

/** The mini games, one per mentor. Stored by name: do not rename. */
enum class MiniGame(
    val mentor: Mentor,
    val title: String,
    val blurb: String,
    /** What a play's score is, e.g. "Best distance". */
    val scoreLabel: String,
    /** Unit shown after a score. */
    val scoreUnit: String,
    val higherIsBetter: Boolean = true,
    /** False for games you can't open any more (retired or set aside); their past plays stay in the history. */
    val listed: Boolean = true,
) {
    HOVER_BIKE(Mentor.BULMA, "Hover-bike run", "Tilt to weave through West City traffic and grab capsules.", "Best distance", "m", listed = false),
    MEDITATION(Mentor.PICCOLO, "Meditation", "Guided breathing with Piccolo. Eyes closed is fine.", "Longest session", "min", listed = false),
    FISHING(Mentor.GOKU, "Fishing", "Cast, wait for the bite, reel it in. Goku is very excited.", "Biggest catch", "kg", listed = false),
    CHESS(Mentor.ROSHI, "Chess", "A game against Roshi, from napping to serious.", "Wins", ""),
    RHYTHM(Mentor.VEGETA, "Gravity-room sparring", "Hit the beats as the gravity climbs.", "Best score", ""),
    ;

    companion object {
        /** The game you can play with [mentor], if they have one. */
        fun of(mentor: Mentor): MiniGame? = entries.firstOrNull { it.mentor == mentor && it.listed }

        /** What a mentor's page offers to do: their game, or Piccolo's meditation. */
        fun onPage(mentor: Mentor): MiniGame? =
            (if (com.saiyanhabits.GameConfig.GAMES_OPEN) of(mentor) else null) ?: if (mentor == Mentor.PICCOLO) MEDITATION else null

        /** Whether [game] can be opened now: meditation always, the others only while games are switched on. */
        fun canOpen(game: MiniGame): Boolean = game == MEDITATION || (com.saiyanhabits.GameConfig.GAMES_OPEN && game.listed)
    }
}

/** Mini game rules. Pure functions, no Android. */
object MiniGameRules {

    /** Bond XP a finished play gives, when [alreadyToday] has already been earned from games with that mentor today. */
    fun bondXp(alreadyToday: Int): Int =
        GameConfig.MINIGAME_BOND_XP_PER_PLAY.coerceAtMost(GameConfig.MINIGAME_DAILY_BOND_XP_CAP - alreadyToday).coerceAtLeast(0)
}
