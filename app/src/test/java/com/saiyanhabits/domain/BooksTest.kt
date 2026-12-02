package com.saiyanhabits.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BooksTest {

    private val books = BookParser.parse(File("src/main/assets/books/books.json").readText())

    @Test
    fun twentyTitlesInTwentySixBooks() {
        assertEquals(26, books.size)
        assertEquals(20, books.map { it.series.ifBlank { it.title } }.toSet().size)
        assertEquals(books.size, books.map { it.id }.toSet().size)
    }

    @Test
    fun everyBookIsReadableAndPiccoloHasATake() {
        for (b in books) {
            assertTrue(b.id, b.pages.size >= 3)
            assertTrue(b.id, b.pages.all { it.isNotEmpty() })
            assertTrue(b.id, b.words >= 200)
            with(b.piccolo) {
                listOf(start, mid, end, higher, lower, same).forEach { assertTrue(b.id, it.isNotBlank()) }
                assertTrue(b.id, grade in BookRules.GRADES)
            }
        }
    }

    @Test
    fun seriesAreComplete() {
        books.filter { it.series.isNotBlank() }.groupBy { it.series }.forEach { (series, vols) ->
            assertEquals(series, (1..vols.first().of).toList(), vols.map { it.volume }.sorted())
        }
    }

    @Test
    fun theArtBriefListsEveryCoverAndIllustration() {
        val brief = File("../docs/BOOK_ART_BRIEF.md").readText()
        for (b in books) {
            assertTrue("cover_${b.id}", "cover_${b.id}.png" in brief)
            b.pages.flatten().filter { it.kind == "img" }.forEach { assertTrue(it.image!!, "${it.image}.png" in brief) }
        }
    }

    @Test
    fun threeBooksADayFromThoseYouDontOwn() {
        val ids = books.map { it.id }
        val day = BookRules.offers(ids, emptySet(), 100, 3)
        assertEquals(3, day.size)
        assertEquals(day, BookRules.offers(ids, emptySet(), 100, 3))
        val owned = ids.drop(3).toSet()
        assertTrue(BookRules.offers(ids, owned, 101, 3).all { it !in owned })
        assertEquals(emptyList<String>(), BookRules.offers(ids, ids.toSet(), 102, 3))
        assertEquals(1, BookRules.offers(ids, ids.drop(1).toSet(), 103, 3).size)
    }

    @Test
    fun piccoloCallsFollowYourProgress() {
        assertEquals(ReadingStage.START, BookRules.stage(0, 8, false))
        assertEquals(ReadingStage.START, BookRules.stage(3, 8, false))
        assertEquals(ReadingStage.MID, BookRules.stage(4, 8, false))
        assertEquals(ReadingStage.END, BookRules.stage(7, 8, false))
        assertEquals(ReadingStage.END, BookRules.stage(2, 8, true))
    }

    @Test
    fun gradesCompareWithPiccolos() {
        assertEquals(GradeComparison.HIGHER, BookRules.compare("S", "B"))
        assertEquals(GradeComparison.LOWER, BookRules.compare("C", "A"))
        assertEquals(GradeComparison.SAME, BookRules.compare("B", "B"))
    }
}

class BookArtTest {

    @Test
    fun everyCoverAndIllustrationIsInTheApp() {
        val books = BookParser.parse(File("src/main/assets/books/books.json").readText())
        val art = File("src/main/assets/books/art")
        for (b in books) {
            assertTrue("cover_${b.id}", File(art, "cover_${b.id}.webp").isFile)
            b.pages.flatten().filter { it.kind == "img" }.forEach { assertTrue(it.image!!, File(art, "${it.image}.webp").isFile) }
        }
    }
}
