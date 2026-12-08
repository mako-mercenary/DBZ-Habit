package com.saiyanhabits.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ShopTest {

    private val book = CardParser.parse(File("src/main/assets/cards/cards.json").readText())

    @Test
    fun affordingNeedsTheWholePrice() {
        assertTrue(ShopRules.canAfford(500, 500))
        assertFalse(ShopRules.canAfford(499, 500))
        assertTrue(ShopRules.canAfford(0, 0))
    }

    @Test
    fun standardPackIsFivePackCards() {
        repeat(50) {
            val pack = ShopRules.standardPack(book, Random(it))
            assertEquals(5, pack.size)
            assertTrue(pack.all { c -> c.source == CardSource.PACK })
        }
    }

    @Test
    fun epicPackHoldsAnEpicYouDontOwn() {
        val ownedEpics = book.packCards.filter { it.rarity == CardRarity.EPIC }.dropLast(1)
        val owned = ownedEpics.associate { it.id to 1 }
        val missing = book.packCards.first { it.rarity == CardRarity.EPIC && it.id !in owned }
        repeat(50) {
            val pack = ShopRules.epicPack(book, owned, Random(it))
            assertEquals(5, pack.size)
            assertTrue(missing in pack)
        }
    }

    @Test
    fun withEveryEpicOwnedItGivesTwoUnownedLowerCards() {
        val owned = book.packCards.filter { it.rarity == CardRarity.EPIC }.associate { it.id to 2 } +
            book.packCards.filter { it.rarity.rank < CardRarity.EPIC.rank }.drop(2).associate { it.id to 1 }
        val lowerUnowned = book.packCards.filter { it.rarity.rank < CardRarity.EPIC.rank && it.id !in owned }
        assertEquals(2, lowerUnowned.size)
        repeat(50) {
            val pack = ShopRules.epicPack(book, owned, Random(it))
            assertEquals(5, pack.size)
            assertTrue(pack.containsAll(lowerUnowned))
        }
    }

    @Test
    fun withEverythingOwnedItIsStillAFullPack() {
        val owned = book.packCards.associate { it.id to 1 }
        assertEquals(5, ShopRules.epicPack(book, owned, Random(3)).size)
    }

    @Test
    fun songsAreBoughtBlindFromThoseNotOwned() {
        val all = listOf("a.mp3", "b.mp3", "c.mp3")
        repeat(30) {
            val got = ShopRules.randomSong(all, setOf("a.mp3"), Random(it))
            assertTrue(got == "b.mp3" || got == "c.mp3")
        }
        assertNull(ShopRules.randomSong(all, all.toSet(), Random(1)))
        val seen = (0 until 60).map { ShopRules.randomSong(all, emptySet(), Random(it)) }.toSet()
        assertEquals(all.toSet(), seen)
    }

    @Test
    fun songManifestHasThreeFreeSongsAndEveryFileHasAThumbnail() {
        val text = File("src/main/assets/music/manifest.json").readText()
        val songs = MiniJson.parse(text) as List<*>
        assertEquals(21, songs.size)
        assertEquals(3, songs.count { (it as Map<*, *>)["free"] == true })
        for (s in songs) {
            val file = (s as Map<*, *>)["file"] as String
            assertTrue(file, File("src/main/assets/music/$file").isFile)
            assertTrue(file, File("src/main/assets/music/thumbs/${file.substringBeforeLast('.')}.webp").isFile)
        }
    }
}

class ZeniRulesTest {

    @Test
    fun habitsPay25And50OnAStreak() {
        assertEquals(25, ZeniRules.habit(onStreak = false))
        assertEquals(50, ZeniRules.habit(onStreak = true))
        assertEquals(100, ZeniRules.perfectDay(onStreak = false))
        assertEquals(200, ZeniRules.perfectDay(onStreak = true))
        assertEquals(12, MinimumVersion.zeni(25))
    }

    @Test
    fun cardWinsPayByDifficultyAndFriendlyWinsALittle() {
        assertEquals(50, ZeniRules.cardWin(Difficulty.EASY, friendly = false))
        assertEquals(100, ZeniRules.cardWin(Difficulty.MEDIUM, friendly = false))
        assertEquals(150, ZeniRules.cardWin(Difficulty.HARD, friendly = false))
        assertEquals(250, ZeniRules.cardWin(Difficulty.VERY_HARD, friendly = false))
        assertEquals(10, ZeniRules.cardWin(Difficulty.VERY_HARD, friendly = true))
    }
}

class TradeRulesTest {

    private fun card(rarity: CardRarity, source: CardSource = CardSource.PACK) =
        CardDef("x", "X", rarity, CardElement.KI, source, 1, 1, 1, 1)

    @Test
    fun tradeValuesByRarityAndKind() {
        assertEquals(40, TradeRules.value(card(CardRarity.COMMON)))
        assertEquals(100, TradeRules.value(card(CardRarity.RARE)))
        assertEquals(300, TradeRules.value(card(CardRarity.EPIC)))
        assertEquals(1000, TradeRules.value(card(CardRarity.LEGENDARY)))
        assertEquals(500, TradeRules.value(card(CardRarity.SIGNATURE, CardSource.SIGNATURE)))
        assertEquals(1500, TradeRules.value(card(CardRarity.LEGENDARY, CardSource.BOND)))
    }

    @Test
    fun youAlwaysKeepOneAndCardsAtStakeAreNotSpare() {
        assertEquals(0, TradeRules.spares(1, 0))
        assertEquals(2, TradeRules.spares(3, 0))
        assertEquals(1, TradeRules.spares(3, 1))
        assertEquals(0, TradeRules.spares(2, 1))
        assertEquals(0, TradeRules.spares(0, 0))
    }
}
