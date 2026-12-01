package com.saiyanhabits.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class TournamentTest {

    private val book = CardParser.parse(File("src/main/assets/cards/cards.json").readText())

    @Test
    fun threeEntriesADayFirstFree() {
        assertEquals(0, TournamentRules.fee(0))
        assertEquals(30, TournamentRules.fee(1))
        assertEquals(100, TournamentRules.fee(2))
        assertNull(TournamentRules.fee(3))
    }

    @Test
    fun theBracketHasSevenDifferentCharacterCards() {
        repeat(20) {
            val run = TournamentRules.draw(book, Random(it))
            assertEquals(7, run.entrants.size)
            assertEquals(7, run.entrants.toSet().size)
            assertTrue(run.entrants.all { id -> book.card(id)!!.source != CardSource.BOND })
        }
    }

    @Test
    fun youFaceYourNeighbourAndWinningThreeRoundsMakesYouChampion() {
        var run = TournamentRules.draw(book, Random(1))
        assertEquals(1, run.opponentSlot)
        run = TournamentRules.advance(run, book, Random(2))
        assertEquals(4, run.alive.size)
        assertTrue(0 in run.alive)
        assertTrue(run.opponentSlot in listOf(2, 3))
        run = TournamentRules.advance(run, book, Random(3))
        assertEquals(2, run.alive.size)
        assertTrue(run.opponentSlot in 4..7)
        assertEquals(TournamentRun.Status.ACTIVE, run.status)
        run = TournamentRules.advance(run, book, Random(4))
        assertEquals(listOf(0), run.alive)
        assertEquals(TournamentRun.Status.WON, run.status)
        assertNull(run.opponentSlot)
    }

    @Test
    fun roundsGetHarder() {
        repeat(20) { assertTrue(TournamentRules.difficulty(0, Random(it)) in listOf(Difficulty.EASY, Difficulty.MEDIUM)) }
        assertEquals(Difficulty.HARD, TournamentRules.difficulty(1, Random(0)))
        assertEquals(Difficulty.VERY_HARD, TournamentRules.difficulty(2, Random(0)))
    }

    @Test
    fun roundRewardsAreACardAndOrZeniInRange() {
        repeat(200) {
            val (zeni, card) = TournamentRules.roundPays(Random(it))
            assertTrue(zeni != null || card)
            zeni?.let { z -> assertTrue(z in 25..100) }
        }
    }

    @Test
    fun theBracketSurvivesStorage() {
        val w = listOf(listOf(0, 2, 5, 7), listOf(0, 5))
        assertEquals(w, TournamentRules.decodeWinners(TournamentRules.encodeWinners(w)))
        assertEquals(emptyList<List<Int>>(), TournamentRules.decodeWinners(""))
    }

    @Test
    fun ownedBadgesMarkNewAndCounts() {
        val a = book.packCards[0]
        val b = book.packCards[1]
        // After adding [a, a, b]: a is new (first copy only), b was owned once before.
        val badges = com.saiyanhabits.ui.cards.ownedBadges(listOf(a, a, b), mapOf(a.id to 2, b.id to 2))
        assertEquals("NEW" to true, badges[0])
        assertEquals("×2" to false, badges[1])
        assertEquals("×2" to false, badges[2])
    }
}
