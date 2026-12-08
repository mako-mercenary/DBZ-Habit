package com.saiyanhabits.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class RandomBattleTest {

    private val book = CardParser.parse(File("src/main/assets/cards/cards.json").readText())

    @Test
    fun drawsFiveOfYourCardsLeavingOutOnesAtStake() {
        val ids = book.packCards.take(6).map { it.id }
        val owned = ids.associateWith { 1 }
        repeat(30) {
            val hand = RandomBattleRules.drawHand(owned, mapOf(ids[0] to 1), book, Random(it))
            assertEquals(5, hand.size)
            assertTrue(hand.none { c -> c.id == ids[0] })
            assertTrue(hand.all { c -> c.id in ids })
        }
    }

    @Test
    fun copiesCountSeparately() {
        val id = book.packCards[0].id
        val hand = RandomBattleRules.drawHand(mapOf(id to 5), emptyMap(), book, Random(1))
        assertEquals(List(5) { id }, hand.map { it.id })
    }

    @Test
    fun noBattleWithoutFiveCards() {
        val ids = book.packCards.take(4).map { it.id }
        assertEquals(emptyList<CardDef>(), RandomBattleRules.drawHand(ids.associateWith { 1 }, emptyMap(), book, Random(1)))
    }

    @Test
    fun theOpponentHasFivePackCards() {
        for (d in Difficulty.entries) {
            val hand = RandomBattleRules.opponentHand(book, d, Random(d.ordinal))
            assertEquals(5, hand.size)
            assertTrue(hand.all { it.source == CardSource.PACK })
        }
    }

    @Test
    fun aLossNeverLeavesYouUnderFiveCards() {
        assertEquals(5, RandomBattleRules.losable(40))
        assertEquals(3, RandomBattleRules.losable(8))
        assertEquals(0, RandomBattleRules.losable(5))
    }

    @Test
    fun plusIsOffForEveryChallenger() {
        assertTrue(Difficulty.entries.none { CardRules.forDifficulty(it).plus })
    }
}

class FavouriteHandTest {

    private val book = CardParser.parse(File("src/main/assets/cards/cards.json").readText())

    @Test
    fun picksYourFavouritesFromWhatYouOwn() {
        val a = book.packCards[0]
        val b = book.packCards[1]
        val c = book.packCards[2]
        val copies = listOf(c, a, b, a, c)
        assertEquals(listOf(1, 3, 2), CardCollecting.favouriteIndices(copies, listOf(a.id, a.id, b.id)))
        // A favourite you no longer own is skipped; a third copy you don't have isn't invented.
        assertEquals(listOf(1, 3), CardCollecting.favouriteIndices(copies, listOf(a.id, a.id, a.id, "gone")))
        assertEquals(emptyList<Int>(), CardCollecting.favouriteIndices(copies, emptyList()))
    }
}
