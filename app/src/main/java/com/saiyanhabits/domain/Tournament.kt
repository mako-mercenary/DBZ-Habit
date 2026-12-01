package com.saiyanhabits.domain

import com.saiyanhabits.GameConfig
import kotlin.random.Random

/**
 * A card tournament: eight entrants in a bracket, you in slot 0 and seven
 * character cards as challengers. Three rounds: quarter-final, semi-final,
 * final. Lose a round and you're out; no cards change hands.
 */
data class TournamentRun(
    /** Card ids of the challengers in slots 1 to 7 (slot 0 is you). */
    val entrants: List<String>,
    /** The slots still in after each finished round, in bracket order. */
    val winners: List<List<Int>> = emptyList(),
    val status: Status = Status.ACTIVE,
) {
    enum class Status { ACTIVE, WON, OUT }

    /** 0 quarter-final, 1 semi-final, 2 final; 3 once it's over. */
    val round: Int get() = winners.size

    /** Who's still in going into the current round, in bracket order. */
    val alive: List<Int> get() = winners.lastOrNull() ?: (0 until SLOTS).toList()

    /** The slot you face this round. */
    val opponentSlot: Int? get() = if (status != Status.ACTIVE) null else alive.chunked(2).firstOrNull { 0 in it }?.firstOrNull { it != 0 }

    fun cardOf(slot: Int): String? = if (slot == 0) null else entrants.getOrNull(slot - 1)

    companion object {
        const val SLOTS = 8
        const val ROUNDS = 3
        val ROUND_NAMES = listOf("Quarter-final", "Semi-final", "Final")
    }
}

/** What winning a round paid. */
data class RoundReward(
    val zeni: Int,
    val card: CardDef?,
    val pack: List<CardDef> = emptyList(),
    val championZeni: Int = 0,
    /** Zeni was due but held back: today's habits aren't done yet. */
    val unpaid: Boolean = false,
) {
    val champion: Boolean get() = pack.isNotEmpty()
}

/** Tournament rules. No app state, so they can be tested. */
object TournamentRules {

    /** What the next entry today costs, or null when all of today's entries are used. */
    fun fee(entriesToday: Int): Int? = GameConfig.TOURNAMENT_FEES.getOrNull(entriesToday)

    /** Seven different character cards to fill the bracket. */
    fun draw(book: CardBook, random: Random): TournamentRun {
        val pool = book.cards.filter { it.source != CardSource.BOND }.shuffled(random)
        return TournamentRun(pool.take(TournamentRun.SLOTS - 1).map { it.id })
    }

    /** How hard each round's challenger plays: easy or medium, then hard, then very hard. */
    fun difficulty(round: Int, random: Random): Difficulty = when (round) {
        0 -> if (random.nextBoolean()) Difficulty.EASY else Difficulty.MEDIUM
        1 -> Difficulty.HARD
        else -> Difficulty.VERY_HARD
    }

    /**
     * After you win a round: the other matches are decided (the stronger card
     * is likelier to go through), and the bracket moves on. Winning the final
     * ends it as WON.
     */
    fun advance(run: TournamentRun, book: CardBook, random: Random): TournamentRun {
        val next = run.alive.chunked(2).map { pair ->
            when {
                0 in pair -> 0
                pair.size == 1 -> pair[0]
                else -> {
                    val a = book.card(run.cardOf(pair[0]) ?: "")?.strength ?: 0
                    val b = book.card(run.cardOf(pair[1]) ?: "")?.strength ?: 0
                    val chanceA = (a + 50).toDouble() / (a + b + 100)
                    if (random.nextDouble() < chanceA) pair[0] else pair[1]
                }
            }
        }
        val winners = run.winners + listOf(next)
        return run.copy(winners = winners, status = if (winners.size >= TournamentRun.ROUNDS) TournamentRun.Status.WON else TournamentRun.Status.ACTIVE)
    }

    /** Zeni for a round won: a random amount, from the card and/or Zeni roll. Null when this round pays a card only. */
    fun roundPays(random: Random): Pair<Int?, Boolean> = when (random.nextInt(3)) {
        0 -> randomZeni(random) to false
        1 -> null to true
        else -> randomZeni(random) to true
    }

    private fun randomZeni(random: Random): Int =
        random.nextInt(GameConfig.TOURNAMENT_ROUND_ZENI_MIN, GameConfig.TOURNAMENT_ROUND_ZENI_MAX + 1)

    /** The bracket as text for storage: "0,1,4,6|0,4". */
    fun encodeWinners(winners: List<List<Int>>): String = winners.joinToString("|") { it.joinToString(",") }

    fun decodeWinners(text: String): List<List<Int>> =
        if (text.isBlank()) emptyList() else text.split("|").map { r -> r.split(",").filter { it.isNotBlank() }.map { it.toInt() } }
}
