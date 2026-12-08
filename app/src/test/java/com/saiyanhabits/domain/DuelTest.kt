package com.saiyanhabits.domain

import com.saiyanhabits.domain.duel.DuelAction
import com.saiyanhabits.domain.duel.DuelAi
import com.saiyanhabits.domain.duel.DuelCard
import com.saiyanhabits.domain.duel.DuelDecks
import com.saiyanhabits.domain.duel.DuelKind
import com.saiyanhabits.domain.duel.DuelRules
import com.saiyanhabits.domain.duel.Keyword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class DuelTest {

    private val pool = DuelDecks.parse(File("src/main/assets/duel/duel_cards.json").readText())

    private fun fighter(power: Int, hp: Int, vararg kw: Keyword, cost: Int = 1) =
        DuelCard("f$power$hp", "F", DuelKind.FIGHTER, cost, power, hp, listOf("saiyan"), kw.toSet())

    @Test
    fun theCardListIsComplete() {
        assertEquals(40, pool.size)
        assertEquals(25, pool.count { it.kind == DuelKind.FIGHTER })
        val art = File("src/main/assets/cards/art")
        for (c in pool) assertTrue("${c.id} art ${c.art}", File(art, "${c.art}.webp").isFile || File(art, "${c.art}.png").isFile)
    }

    @Test
    fun decksAreTwentyCardsWithEveryKind() {
        repeat(20) {
            val deck = DuelDecks.random(pool, Random(it))
            assertEquals(20, deck.size)
            assertEquals(12, deck.count { c -> c.kind == DuelKind.FIGHTER })
            assertEquals(deck.size, deck.map { c -> c.id }.toSet().size)
        }
    }

    @Test
    fun kiGrowsEachTurn() {
        val deck = List(20) { fighter(1, 1) }
        var s = DuelRules.start(deck, deck, 0, Random(1))
        assertEquals(1, s.sides[0].ki)
        assertEquals(4, s.sides[0].hand.size)
        assertEquals(5, s.sides[1].hand.size)
        s = DuelRules.apply(s, DuelAction.Charge)
        assertEquals(1, s.sides[1].ki)
        s = DuelRules.apply(s, DuelAction.Attack)
        // Charging banked 2 extra.
        assertEquals(2 + DuelRules.CHARGE_KI, s.sides[0].ki)
    }

    @Test
    fun fightersAttackTheLaneOppositeOrTheOpponent() {
        val big = fighter(3, 3)
        val deck = List(20) { big }
        var s = DuelRules.start(deck, deck, 0, Random(1))
        s = s.copy(sides = s.sides.map { it.copy(ki = 10, maxKi = 10) })
        s = DuelRules.apply(s, DuelAction.PlayFighter(0, 0))
        // Not ready on the turn it arrives: no damage yet.
        s = DuelRules.apply(s, DuelAction.Attack)
        assertEquals(20, s.sides[1].life)
        s = DuelRules.apply(s, DuelAction.Charge)
        s = DuelRules.apply(s, DuelAction.Attack)
        assertEquals(17, s.sides[1].life)
    }

    @Test
    fun rushAndPierceAndBarrier() {
        val rusher = fighter(5, 2, Keyword.RUSH, Keyword.PIERCE)
        val wall = fighter(1, 3, Keyword.BARRIER)
        var s = DuelRules.start(List(20) { rusher }, List(20) { wall }, 1, Random(1))
        s = s.copy(sides = s.sides.map { it.copy(ki = 10, maxKi = 10) })
        s = DuelRules.apply(s, DuelAction.PlayFighter(0, 0))
        s = DuelRules.apply(s, DuelAction.Charge)
        s = s.copy(sides = s.sides.map { it.copy(ki = 10) })
        s = DuelRules.apply(s, DuelAction.PlayFighter(0, 0))
        s = DuelRules.apply(s, DuelAction.Attack)
        // The barrier soaks the first hit; nothing pierces through.
        assertEquals(3, s.sides[1].lanes[0]!!.hp)
        assertEquals(20, s.sides[1].life)
    }

    @Test
    fun aiDuelsFinish() {
        repeat(30) { seed ->
            val r = Random(seed)
            var s = DuelRules.start(DuelDecks.random(pool, r), DuelDecks.random(pool, r), seed % 2, r)
            var steps = 0
            while (!s.over && steps < 5000) {
                for (a in DuelAi.turn(s, r)) s = DuelRules.apply(s, a, r)
                steps++
            }
            assertNotNull("seed $seed", s.winner)
        }
    }

    @Test
    fun aGreedyAiBeatsOneThatOnlyAttacks() {
        var wins = 0
        repeat(40) { seed ->
            val r = Random(seed)
            var s = DuelRules.start(DuelDecks.random(pool, r), DuelDecks.random(pool, r), seed % 2, r)
            while (!s.over) {
                val actions = if (s.turn == 0) DuelAi.turn(s, r) else listOf(DuelAction.Attack)
                for (a in actions) s = DuelRules.apply(s, a, r)
            }
            if (s.winner == 0) wins++
        }
        assertTrue("won $wins of 40", wins >= 36)
    }
}
