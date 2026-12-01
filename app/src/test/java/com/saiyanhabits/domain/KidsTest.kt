package com.saiyanhabits.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class KidsTest {

    private val book = KidsParser.parse(File("src/main/assets/dialogue/bulma_kids.json").readText())

    @Test
    fun contentIsThere() {
        assertTrue(book.ideas.size >= 40)
        assertTrue(book.projects.size >= 4)
        assertTrue(book.momentPrompts.size >= 10)
        assertEquals(7, book.dadWins.size)
        assertTrue(book.projects.all { it.steps.size >= 3 })
    }

    @Test
    fun underThreesNeverGetSmallParts() {
        for (age in 0 until 36) {
            assertTrue(book.ideas.filter { it.suits(age) }.none { it.smallParts })
        }
        for (idea in book.ideas.filter { it.smallParts }) assertTrue(idea.id, idea.minMonths >= 36)
    }

    @Test
    fun noBalloonsAnywhere() {
        // Balloons are a choking hazard for young children: Bulma never suggests them.
        assertTrue(book.ideas.none { "balloon" in (it.title + it.how).lowercase() })
    }

    @Test
    fun everyAgeFromOneToFiveHasIdeasEveryDay() {
        for (age in 12..60) {
            for (day in 0L until 30L) assertNotNull("age $age day $day", KidsRules.ideaOfDay(book.ideas, age, day, 0))
        }
    }

    @Test
    fun theDaysIdeaStaysPutAndDiffersByChild() {
        val a = KidsRules.ideaOfDay(book.ideas, 40, 100, 0)
        assertEquals(a, KidsRules.ideaOfDay(book.ideas, 40, 100, 0))
        val days = (0L until 20L).map { KidsRules.ideaOfDay(book.ideas, 40, it, 0)?.id }.toSet()
        assertTrue(days.size > 5)
    }

    @Test
    fun rainyDayIdeasAreIndoorsAndFitBothBoys() {
        for (active in listOf(true, false)) for (time in TimeBudget.entries) {
            repeat(10) {
                val idea = KidsRules.rainyDay(book.ideas, listOf(14, 38), active, time, Random(it)) ?: return@repeat
                assertTrue(idea.indoors)
                assertTrue(idea.suits(14) && idea.suits(38))
                assertTrue(idea.minutes <= time.maxMinutes)
                assertEquals(active, idea.energy == "active")
            }
        }
        // With a little time, there's always something for both boys, calm or active.
        assertNotNull(KidsRules.rainyDay(book.ideas, listOf(14, 38), true, TimeBudget.SHORT, Random(1)))
        assertNotNull(KidsRules.rainyDay(book.ideas, listOf(14, 38), false, TimeBudget.SHORT, Random(1)))
    }

    @Test
    fun agesReadNaturally() {
        assertEquals("11 months", KidsRules.ageLabel(11))
        assertEquals("1 year", KidsRules.ageLabel(12))
        assertEquals("1 year 2 months", KidsRules.ageLabel(14))
        assertEquals("3 years 1 month", KidsRules.ageLabel(37))
        assertEquals(14, Kid("a", 2025, 10).ageMonths(2026, 12))
    }

    @Test
    fun kidsSurviveStorage() {
        val kids = listOf(Kid("Leo", 2025, 10), Kid("Max", 2023, 4))
        assertEquals(kids, KidsRules.decode(KidsRules.encode(kids)))
        assertFalse(KidsRules.decode("junk").isNotEmpty())
    }
}
