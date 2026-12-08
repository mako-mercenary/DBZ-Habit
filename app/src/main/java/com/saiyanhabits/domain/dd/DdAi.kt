package com.saiyanhabits.domain.dd

import kotlin.random.Random

/** Building decks. */
object DdDecks {
    /**
     * A random 40-card deck (up to two copies of a card): 22 monsters, mostly
     * Level 4 or lower; 10 spells; 8 traps. Every Fusion monster goes in the
     * Extra Deck. [prefer] weights monsters by race (a villain deck, say).
     */
    fun random(pool: List<DCard>, random: Random, prefer: Set<String> = emptySet()): List<DCard> {
        fun pick(options: List<DCard>, n: Int, weight: (DCard) -> Int = { 1 }): List<DCard> {
            val out = ArrayList<DCard>()
            val counts = HashMap<String, Int>()
            var guard = 0
            while (out.size < n && guard++ < 2000) {
                val avail = options.filter { (counts[it.id] ?: 0) < 2 }
                if (avail.isEmpty()) break
                val total = avail.sumOf(weight)
                var r = random.nextInt(total)
                val c = avail.first { r -= weight(it); r < 0 }
                out += c
                counts[c.id] = (counts[c.id] ?: 0) + 1
            }
            return out
        }
        val mons = pool.filter { it.type == CardType.MONSTER && it.sub != SubKind.FUSION }
        fun w(c: DCard) = (if (c.race in prefer) 3 else 1)
        val low = pick(mons.filter { it.level <= 4 }, 16, ::w)
        val mid = pick(mons.filter { it.level in 5..6 }, 4, ::w)
        val high = pick(mons.filter { it.level >= 7 }, 2, ::w)
        val spells = pick(pool.filter { it.type == CardType.SPELL }, 10)
        val traps = pick(pool.filter { it.type == CardType.TRAP }, 8)
        val extra = pool.filter { it.sub == SubKind.FUSION }
        return low + mid + high + spells + traps + extra
    }
}

/**
 * The computer opponent. For each decision it tries every option, plays it
 * forward to the next decision, and keeps the one that leaves the best
 * position. It knows face-down cards (a fair trade for not being clever).
 */
object DdAi {

    fun evaluate(g: Game, me: Int): Double {
        g.winner?.let { return if (it == me) 1e6 else -1e6 }
        fun side(i: Int): Double {
            val d = g.p[i]
            var v = d.lp / 100.0 + d.hand.size * 3.0
            for (m in d.monsters()) {
                v += 3.0
                v += when {
                    !m.faceUp -> DdEngine.def(m) / 130.0 + 4
                    m.attackPos -> DdEngine.atk(g, i, m) / 100.0
                    else -> maxOf(DdEngine.def(m), DdEngine.atk(g, i, m) / 2) / 120.0
                }
                if (m.card.effects.any { it.trigger == Trigger.STATIC || it.trigger == Trigger.STANDBY || it.trigger == Trigger.IGNITION }) v += 2.0
            }
            for (st in d.spellTraps()) v += if (st.faceUp) 5.0 else if (st.card.type == CardType.TRAP) 4.5 else 2.0
            return v
        }
        return side(me) - side(1 - me)
    }

    /** The next move for whoever must decide. */
    fun choose(g: Game, random: Random): Move {
        val me = g.decider
        val moves = DdEngine.moves(g)
        if (moves.isEmpty()) return Move.EndTurn
        if (g.pending != null) return best(g, moves, me, random) ?: moves.last()
        val here = evaluate(g, me)
        return when (g.phase) {
            Phase.BATTLE -> {
                val attacks = moves.filterIsInstance<Move.Attack>()
                val pick = best(g, attacks, me, random)
                if (pick != null && score(g, pick, me, random) >= here - 0.5) pick else Move.ToMain2
            }
            else -> {
                val plays = moves.filter { it !is Move.EndTurn && it !is Move.ToBattle && it !is Move.ToMain2 }
                val pick = best(g, plays, me, random)
                when {
                    pick != null && score(g, pick, me, random) > here + 0.8 -> pick
                    g.phase == Phase.MAIN1 && Move.ToBattle in moves -> Move.ToBattle
                    else -> Move.EndTurn
                }
            }
        }
    }

    private fun score(g: Game, m: Move, me: Int, random: Random): Double {
        var s = DdEngine.apply(g, m, random)
        // Play out our own follow-up questions (targets, cards) greedily.
        var guard = 0
        while (!s.over && s.pending != null && s.pending!!.player == me && guard++ < 6) {
            val opts = DdEngine.moves(s)
            s = opts.map { DdEngine.apply(s, it, random) }.maxByOrNull { evaluate(it, me) } ?: break
        }
        return evaluate(s, me) + random.nextDouble() * 0.2
    }

    private fun best(g: Game, moves: List<Move>, me: Int, random: Random): Move? =
        moves.maxByOrNull { score(g, it, me, random) }
}
