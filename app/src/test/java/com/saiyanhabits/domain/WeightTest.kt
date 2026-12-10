package com.saiyanhabits.domain

import com.saiyanhabits.GameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class WeightTest {

    private val today = 20_000L

    /** One reading a day for [n] days ending today, starting at [start] kg and moving [perDay] each day. */
    private fun daily(n: Int, start: Double, perDay: Double): List<WeighIn> =
        List(n) { WeighIn(today - (n - 1 - it), start + perDay * it) }

    @Test
    fun `units convert both ways`() {
        assertEquals(100.0, WeightUnit.LB.toKg(WeightUnit.LB.fromKg(100.0)), 1e-9)
        assertEquals(220.5, WeightUnit.LB.fromKg(100.0), 0.05)
        assertEquals("220.5", WeightUnit.LB.format(100.0))
        assertEquals("100.0", WeightUnit.KG.format(100.0))
        assertEquals("-1.0", WeightUnit.KG.formatSigned(-1.0))
        assertEquals("+0.5", WeightUnit.KG.formatSigned(0.5))
        assertEquals("±0.0", WeightUnit.KG.formatSigned(0.01))
        assertEquals(WeightUnit.LB, WeightUnit.fromName(null))
        assertEquals(WeightUnit.KG, WeightUnit.fromName("KG"))
    }

    @Test
    fun `the trend starts at the first reading and follows slowly`() {
        val t = WeightRules.trend(listOf(WeighIn(1, 100.0), WeighIn(2, 90.0)))
        assertEquals(100.0, t[0].trendKg, 1e-9)
        assertEquals(100.0 - 10 * GameConfig.WEIGHT_TREND_SMOOTHING, t[1].trendKg, 1e-9)
    }

    @Test
    fun `a gap moves the trend as far as that many days would`() {
        val a = 1 - (1 - GameConfig.WEIGHT_TREND_SMOOTHING).let { it * it * it }
        val t = WeightRules.trend(listOf(WeighIn(1, 100.0), WeighIn(4, 90.0)))
        assertEquals(100.0 - 10 * a, t[1].trendKg, 1e-9)
    }

    @Test
    fun `readings are sorted by day`() {
        val t = WeightRules.trend(listOf(WeighIn(5, 80.0), WeighIn(1, 90.0)))
        assertEquals(listOf(1L, 5L), t.map { it.epochDay })
    }

    @Test
    fun `a steady loss gives a matching weekly rate`() {
        val points = WeightRules.trend(daily(60, 100.0, -0.1))
        val rate = WeightRules.weeklyRate(points)!!
        assertEquals(-0.7, rate, 0.05)
    }

    @Test
    fun `no rate without a week of readings`() {
        assertNull(WeightRules.weeklyRate(WeightRules.trend(daily(5, 100.0, -0.1))))
        assertNull(WeightRules.weeklyRate(emptyList()))
    }

    @Test
    fun `days to goal only when heading towards it`() {
        assertEquals(70, WeightRules.daysToGoal(100.0, 95.0, -0.5))
        assertNull(WeightRules.daysToGoal(100.0, 95.0, 0.5))
        assertNull(WeightRules.daysToGoal(100.0, 95.0, 0.0))
        assertNull(WeightRules.daysToGoal(100.0, null, -0.5))
        assertEquals(14, WeightRules.daysToGoal(70.0, 71.0, 0.5))
    }

    @Test
    fun `the streak counts back from today or yesterday`() {
        assertEquals(3, WeightRules.streak(setOf(today, today - 1, today - 2, today - 4), today))
        assertEquals(2, WeightRules.streak(setOf(today - 1, today - 2), today))
        assertEquals(0, WeightRules.streak(setOf(today - 2), today))
    }

    @Test
    fun `milestones mark each step past the start`() {
        val points = WeightRules.trend(daily(200, 100.0, -0.05))
        val marks = WeightRules.milestones(points, 2.0, losing = true)
        assertTrue(marks.isNotEmpty())
        assertEquals(98.0, marks[0].kg, 1e-9)
        assertEquals((1..marks.size).toList(), marks.map { it.stepsFromStart })
        assertTrue(marks.zipWithNext().all { (a, b) -> a.epochDay <= b.epochDay })
        assertTrue(WeightRules.milestones(points, 2.0, losing = false).isEmpty())
    }

    @Test
    fun `weekly changes line up with the trend`() {
        val points = WeightRules.trend(daily(40, 100.0, -0.1))
        val weeks = WeightRules.weeklyChanges(points, today, 8)
        assertEquals(8, weeks.size)
        assertEquals(today, weeks.last().first)
        assertNull(weeks.first().second)
        assertTrue(weeks.last().second!! < 0)
    }

    @Test
    fun `stats know the goal direction`() {
        val down = WeightRules.stats(daily(10, 100.0, -0.2), 90.0, today)
        assertTrue(down.losing)
        assertFalse(down.goalReached)
        val up = WeightRules.stats(daily(10, 60.0, 0.1), 70.0, today)
        assertFalse(up.losing)
        val reached = WeightRules.stats(daily(10, 100.0, -0.2), 99.9, today)
        assertTrue(reached.goalReached)
    }

    /** [readings] with today's a little above yesterday's, so it isn't a new low. */
    private fun bumped(readings: List<WeighIn>): List<WeighIn> =
        readings.dropLast(1) + readings.last().copy(kg = readings[readings.size - 2].kg + 0.3)

    private fun situation(readings: List<WeighIn>, goal: Double? = null) =
        WeightRules.situation(WeightRules.stats(readings, goal, today))

    @Test
    fun `goku picks the right situation`() {
        assertEquals(WeightSituation.NONE, situation(emptyList()))
        assertEquals(WeightSituation.FIRST, situation(listOf(WeighIn(today, 90.0))))
        assertEquals(WeightSituation.EARLY, situation(listOf(WeighIn(today - 1, 90.0), WeighIn(today, 90.2))))
        assertEquals(WeightSituation.AWAY, situation(daily(10, 90.0, 0.0).map { it.copy(epochDay = it.epochDay - 10) }))
        assertEquals(WeightSituation.RETURN, situation(listOf(WeighIn(today - 30, 90.0), WeighIn(today - 29, 90.0), WeighIn(today, 91.0))))
        assertEquals(WeightSituation.LOSING, situation(bumped(daily(30, 100.0, -0.1))))
        assertEquals(WeightSituation.TOO_FAST, situation(bumped(daily(30, 100.0, -0.4))))
        assertEquals(WeightSituation.GAINING, situation(daily(30, 90.0, 0.1)))
        assertEquals(WeightSituation.GAINING_GOOD, situation(daily(30, 60.0, 0.05), goal = 70.0))
        assertEquals(WeightSituation.FLAT, situation(daily(30, 90.0, 0.0)))
        assertEquals(WeightSituation.GOAL, situation(daily(30, 100.0, -0.1), goal = 99.0))
        assertEquals(WeightSituation.CLOSE, situation(bumped(daily(30, 100.0, -0.05)), goal = 97.0))
    }

    @Test
    fun `a new lowest reading today is a new low`() {
        val readings = listOf(WeighIn(today - 3, 90.0), WeighIn(today - 2, 89.8), WeighIn(today - 1, 89.9), WeighIn(today, 89.5))
        assertEquals(WeightSituation.NEW_LOW, situation(readings))
    }

    @Test
    fun `a jump overnight on a flat trend is just water`() {
        val readings = daily(30, 90.0, 0.0).dropLast(1) + WeighIn(today, 91.0)
        assertEquals(WeightSituation.DAILY_UP, situation(readings))
    }

    @Test
    fun `typed weights are checked`() {
        assertEquals(182.4, WeightRules.parse("182,4")!!, 1e-9)
        assertNull(WeightRules.parse("abc"))
        assertTrue(WeightRules.valid(180.0, WeightUnit.LB))
        assertFalse(WeightRules.valid(10.0, WeightUnit.KG))
        assertFalse(WeightRules.valid(null, WeightUnit.KG))
        assertFalse(WeightRules.valid(1000.0, WeightUnit.LB))
    }

    @Test
    fun `gridlines are round numbers inside the range`() {
        val lines = WeightRules.gridLines(181.3, 188.9, 4)
        assertTrue(lines.isNotEmpty())
        assertTrue(lines.all { it in 181.3..188.9 })
        assertTrue(lines.all { (it * 2) % 1.0 == 0.0 })
    }

    @Test
    fun `goku's lines file covers every situation and fills every placeholder`() {
        val book = GokuWeightParser.parse(File("src/main/assets/dialogue/goku_weight.json").readText())
        WeightSituation.entries.forEach { s ->
            assertTrue("no lines for ${s.key}", book.status[s.key].orEmpty().isNotEmpty())
        }
        assertTrue(book.tips.size >= 15)
        assertTrue(book.struggle.isNotEmpty() && book.fluctuation.isNotEmpty() && book.stories.isNotEmpty())
        assertTrue(book.greetings.isNotEmpty() && book.logged.isNotEmpty())
        val stats = WeightRules.stats(daily(30, 100.0, -0.1), 90.0, today)
        val all = book.status.values.flatten() + book.tips + book.struggle + book.fluctuation + book.stories
        all.flatten().forEach { line ->
            val filled = GokuWeightBook.fill(line, stats, WeightUnit.LB)
            assertFalse("unfilled placeholder in: $line", Regex("\\{[a-zA-Z]+\\}").containsMatchIn(filled))
        }
        assertNotNull(book.status(stats, WeightUnit.KG, Random(1)).firstOrNull())
    }
}
