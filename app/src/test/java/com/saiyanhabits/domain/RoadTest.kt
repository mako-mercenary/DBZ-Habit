package com.saiyanhabits.domain

import com.saiyanhabits.domain.dd.DdCards
import com.saiyanhabits.domain.dd.DdDecks
import com.saiyanhabits.domain.duel.NodeKind
import com.saiyanhabits.domain.duel.RoadRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class RoadTest {

    private val pool = DdCards.parse(File("src/main/assets/duel/dd_cards.json").readText())

    @Test
    fun mapsAreConnectedFromStartToBoss() {
        repeat(50) { seed ->
            val map = RoadRules.generate(Random(seed))
            val dist = map.distances(map.start)
            assertEquals("every spot reachable, seed $seed", map.nodes.size, dist.size)
            assertTrue(dist.getValue(map.boss) >= RoadRules.ROWS - 1)
            assertEquals(1, map.nodes.count { it.kind == NodeKind.BOSS })
            assertEquals(2, map.nodes.count { it.kind == NodeKind.DRAGON_BALL })
            assertEquals(2, map.nodes.count { it.kind == NodeKind.ELITE })
            assertTrue(map.nodes.all { it.x in 0f..1f && it.y in 0f..1f })
        }
    }

    @Test
    fun movementCardsGoExactlyThatFarWhenTheyCan() {
        val run = RoadRules.newRun(DdDecks.random(pool, Random(1)), Random(1))
        val dist = run.map.distances(run.at)
        for (steps in 1..6) {
            val dests = RoadRules.destinations(run, steps)
            assertTrue(dests.isNotEmpty())
            assertTrue(dests.all { dist.getValue(it) == steps })
        }
    }

    @Test
    fun movingUsesATurnAndDealsANewCard() {
        val r = Random(3)
        val run = RoadRules.newRun(DdDecks.random(pool, r), r)
        val to = RoadRules.destinations(run, run.moves[0]).first()
        val after = RoadRules.move(run, 0, to, r)
        assertEquals(to, after.at)
        assertEquals(run.turnsLeft - 1, after.turnsLeft)
        assertEquals(3, after.moves.size)
        assertTrue(after.moves.all { it in 1..6 })
    }

    @Test
    fun rivalsCloseIn() {
        val r = Random(5)
        var run = RoadRules.newRun(DdDecks.random(pool, r), r)
        val before = run.rivals.sumOf { run.map.distances(run.at).getValue(it.at) }
        repeat(6) { run = RoadRules.moveRivals(run, r) }
        val after = run.rivals.sumOf { run.map.distances(run.at).getValue(it.at) }
        assertTrue("$before -> $after", after < before)
    }

    @Test
    fun trainingAndHealing() {
        val goku = pool.first { it.id == "goku" }
        val trained = RoadRules.train(goku)
        assertEquals(goku.atk + 300, trained.atk)
        assertEquals("Goku+", trained.name)
        assertEquals("Goku+", RoadRules.train(trained).name)
        val run = RoadRules.newRun(listOf(goku), Random(1))
        assertEquals(RoadRules.MAX_LIFE, RoadRules.heal(run, 100).life)
    }

    @Test
    fun enemyDecksAreFullDecks() {
        for (kind in listOf(NodeKind.FIGHT, NodeKind.ELITE, NodeKind.BOSS)) {
            assertEquals(kind.name, 40, RoadRules.enemyDeck(pool, kind, Random(2)).count { it.sub != com.saiyanhabits.domain.dd.SubKind.FUSION })
        }
    }
}
