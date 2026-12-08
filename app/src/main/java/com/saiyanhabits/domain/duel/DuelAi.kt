package com.saiyanhabits.domain.duel

import kotlin.random.Random

/**
 * The duel opponent. Plays greedily: tries every card it could play, keeps
 * the one that leaves the best position, and repeats while that helps; then
 * attacks or charges, whichever scores better. A little randomness keeps it
 * from playing identically every time.
 */
object DuelAi {

    /** How good [state] is for side [me]. */
    fun evaluate(state: DuelState, me: Int): Double {
        state.winner?.let { return if (it == me) 10_000.0 else -10_000.0 }
        val mine = state.sides[me]
        val theirs = state.sides[1 - me]
        fun board(s: Side) = s.lanes.sumOf { u -> if (u == null) 0.0 else u.power * 1.2 + u.hp + u.keywords.size * 0.8 + (if (u.shield) 1.0 else 0.0) }
        return (mine.life - theirs.life) * 2.0 +
            board(mine) - board(theirs) +
            (mine.hand.size - theirs.hand.size) * 0.6 +
            mine.counters.count { it != null } * 1.5 - theirs.counters.count { it != null } * 1.5 +
            mine.banked * 0.4
    }

    /** The actions the side to move takes this turn, ending with Attack or Charge. */
    fun turn(state: DuelState, random: Random): List<DuelAction> {
        val me = state.turn
        val actions = ArrayList<DuelAction>()
        var s = state
        repeat(12) {
            if (s.over) return actions
            val options = DuelRules.legal(s).filter { it != DuelAction.Attack && it != DuelAction.Charge }
            val here = evaluate(s, me)
            val best = options
                .map { a -> a to evaluate(DuelRules.apply(s, a, random), me) + random.nextDouble() * 0.3 }
                .maxByOrNull { it.second }
            // A card is worth playing if it helps, or at least spends ki that would otherwise go to waste.
            if (best == null || best.second < here - 0.5) return@repeat
            actions += best.first
            s = DuelRules.apply(s, best.first, random)
        }
        if (s.over) return actions
        val attack = evaluate(DuelRules.apply(s, DuelAction.Attack, random), me)
        val charge = evaluate(DuelRules.apply(s, DuelAction.Charge, random), me) - 1.5
        actions += if (charge > attack) DuelAction.Charge else DuelAction.Attack
        return actions
    }
}
