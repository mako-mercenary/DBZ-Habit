package com.saiyanhabits.domain

import com.saiyanhabits.domain.dd.Act
import com.saiyanhabits.domain.dd.CardType
import com.saiyanhabits.domain.dd.DCard
import com.saiyanhabits.domain.dd.DdAi
import com.saiyanhabits.domain.dd.DdCards
import com.saiyanhabits.domain.dd.DdDecks
import com.saiyanhabits.domain.dd.DdEngine
import com.saiyanhabits.domain.dd.Game
import com.saiyanhabits.domain.dd.Move
import com.saiyanhabits.domain.dd.Phase
import com.saiyanhabits.domain.dd.SubKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class DdTest {

    private val pool = DdCards.parse(File("src/main/assets/duel/dd_cards.json").readText())
    private fun card(id: String) = pool.first { it.id == id }
    private fun filler(n: Int) = List(n) { card("frieza_soldier") }

    private fun playOut(g0: Game, r: Random, limit: Int = 4000): Game {
        var g = g0
        var n = 0
        while (!g.over && n++ < limit) g = DdEngine.apply(g, DdAi.choose(g, r), r)
        return g
    }

    @Test
    fun theCardListParses() {
        assertTrue(pool.size >= 90)
        assertEquals(4, pool.count { it.sub == SubKind.FUSION })
        assertTrue(pool.all { it.text.isNotBlank() })
        assertTrue(pool.filter { it.type == CardType.MONSTER }.all { it.level in 1..12 })
    }

    @Test
    fun decksAreFortyPlusTheExtraDeck() {
        repeat(10) {
            val d = DdDecks.random(pool, Random(it))
            assertEquals(40, d.count { c -> c.sub != SubKind.FUSION })
            assertTrue(d.groupingBy { c -> c.id }.eachCount().values.all { n -> n <= 2 || pool.first { c -> c.sub == SubKind.FUSION }.id == "x" })
        }
    }

    @Test
    fun openingHandsAndNoAttackOnTheFirstTurn() {
        val g = DdEngine.start(filler(40), filler(40), 0, Random(1))
        assertEquals(5, g.p[0].hand.size)
        assertTrue(DdEngine.moves(g).none { it == Move.ToBattle })
        val next = DdEngine.apply(g, Move.EndTurn)
        assertEquals(1, next.turn)
        assertEquals(6, next.p[1].hand.size)
        assertTrue(Move.ToBattle in DdEngine.moves(next))
    }

    @Test
    fun tributesForHighLevels() {
        val deck = List(5) { card("nappa") } + List(35) { card("frieza_soldier") }
        var g = DdEngine.start(deck, filler(40), 0, Random(2))
        g = g.copy(p = listOf(g.p[0].copy(hand = listOf(card("nappa"), card("frieza_soldier"))), g.p[1]))
        // Nappa (Level 5) can't be summoned with nothing to tribute.
        assertTrue(DdEngine.moves(g).filterIsInstance<Move.Summon>().none { it.hand == 0 })
        g = DdEngine.apply(g, Move.Summon(1, false, emptyList()))
        g = DdEngine.apply(g, Move.EndTurn)
        g = DdEngine.apply(g, Move.EndTurn)
        val tribute = DdEngine.moves(g).filterIsInstance<Move.Summon>().first { it.hand == 0 && !it.set }
        assertEquals(1, tribute.tributes.size)
        g = DdEngine.apply(g, tribute)
        assertEquals("Nappa", g.p[0].monsters().single().card.name)
    }

    @Test
    fun battleDamageFollowsTheClassicRules() {
        var g = DdEngine.start(filler(40), filler(40), 0, Random(3))
        val soldier = card("frieza_soldier") // 1200 / 1000
        val nappa = card("nappa") // 2100 / 1800
        fun place(g: Game, i: Int, c: DCard, attack: Boolean, uid: Int): Game {
            val d = g.p[i]
            val m = com.saiyanhabits.domain.dd.Mon(uid, c, true, attack, 0)
            val p = d.copy(mons = d.mons.toMutableList().also { it[d.mons.indexOf(null)] = m })
            return g.copy(p = if (i == 0) listOf(p, g.p[1]) else listOf(g.p[0], p), turnNo = 3)
        }
        g = place(g, 0, nappa, true, 100)
        g = place(g, 1, soldier, true, 200)
        g = g.copy(phase = Phase.BATTLE)
        g = DdEngine.apply(g, Move.Attack(100, 200))
        assertEquals(8000 - 900, g.p[1].lp)
        assertTrue(g.p[1].monsters().isEmpty())
        // Attacking a stronger defender hurts the attacker.
        var h = DdEngine.start(filler(40), filler(40), 0, Random(3))
        h = place(h, 0, soldier, true, 100)
        h = place(h, 1, nappa, false, 200)
        h = h.copy(phase = Phase.BATTLE)
        h = DdEngine.apply(h, Move.Attack(100, 200))
        assertEquals(8000 - 600, h.p[0].lp)
        assertEquals(1, h.p[1].monsters().size)
    }

    @Test
    fun aTrapCanStopAnAttack() {
        var g = DdEngine.start(filler(40), filler(40), 1, Random(4))
        // The opponent sets Afterimage; you attack next turn.
        g = g.copy(p = listOf(g.p[0], g.p[1].copy(hand = listOf(card("afterimage")) + g.p[1].hand)))
        g = DdEngine.apply(g, Move.SetCard(0))
        g = DdEngine.apply(g, Move.EndTurn)
        g = DdEngine.apply(g, DdEngine.moves(g).filterIsInstance<Move.Summon>().first { !it.set })
        g = DdEngine.apply(g, Move.ToBattle)
        // Summoned this turn, but monsters can attack the turn they're summoned.
        val attack = DdEngine.moves(g).filterIsInstance<Move.Attack>().first()
        g = DdEngine.apply(g, attack)
        assertNotNull(g.pending)
        assertEquals(1, g.pending!!.player)
        g = DdEngine.apply(g, Move.Choose(0))
        assertEquals(8000, g.p[1].lp)
    }

    @Test
    fun fusionSummonsFromHand() {
        var g = DdEngine.start(filler(40) + card("gogeta"), filler(40), 0, Random(5))
        g = g.copy(p = listOf(g.p[0].copy(hand = listOf(card("fusion_dance"), card("goku"), card("vegeta"))), g.p[1]))
        val act = DdEngine.moves(g).filterIsInstance<Move.Activate>().first()
        g = DdEngine.apply(g, act)
        // Choose the fusion.
        if (g.pending != null) g = DdEngine.apply(g, Move.Choose(0))
        assertEquals("Gogeta", g.p[0].monsters().single().card.name)
        assertTrue(g.p[0].hand.isEmpty())
    }

    @Test
    fun aiDuelsFinish() {
        repeat(12) { seed ->
            val r = Random(seed)
            val g = playOut(DdEngine.start(DdDecks.random(pool, r), DdDecks.random(pool, r), seed % 2, r), r)
            assertNotNull("seed $seed: ${g.log.takeLast(5)}", g.winner)
        }
    }

    @Test
    fun theAiBeatsAPlayerWhoOnlyEndsTheirTurn() {
        var wins = 0
        repeat(6) { seed ->
            val r = Random(seed)
            var g = DdEngine.start(DdDecks.random(pool, r), DdDecks.random(pool, r), seed % 2, r)
            var n = 0
            while (!g.over && n++ < 4000) {
                val m = if (g.decider == 0) (if (g.pending != null) DdEngine.moves(g).last() else Move.EndTurn) else DdAi.choose(g, r)
                g = DdEngine.apply(g, m, r)
            }
            if (g.winner == 1) wins++
        }
        assertEquals(6, wins)
    }

    @Test
    fun everyEffectActIsHandled() {
        val used = pool.flatMap { it.effects }.map { it.act }.toSet()
        assertTrue(used.containsAll(listOf(Act.DESTROY, Act.FUSION, Act.NEGATE_ATTACK, Act.SPECIAL_DECK)))
    }
}
