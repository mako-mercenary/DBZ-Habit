package com.saiyanhabits.domain

import com.saiyanhabits.domain.games.ChartMaker
import com.saiyanhabits.domain.games.Judgement
import com.saiyanhabits.domain.games.OnsetDetector
import com.saiyanhabits.domain.games.RhythmLevel
import com.saiyanhabits.domain.games.RhythmRun
import com.saiyanhabits.domain.games.RhythmScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class RhythmTest {

    /** A synthetic drum track: low kicks and high hats at known times, over quiet noise. */
    private fun track(rate: Int, seconds: Int, hits: List<Pair<Long, Boolean>>): FloatArray {
        val out = FloatArray(rate * seconds)
        val noise = Random(1)
        for (i in out.indices) out[i] = (noise.nextFloat() - 0.5f) * 0.01f
        for ((ms, low) in hits) {
            val start = (ms * rate / 1000).toInt()
            for (k in 0 until rate / 8) {
                val t = k.toFloat() / rate
                val env = exp(-t * 30).toFloat()
                val s = if (low) sin(2 * PI * 70 * t).toFloat() else (noise.nextFloat() - 0.5f) * 1.6f
                if (start + k < out.size) out[start + k] += s * env
            }
        }
        return out
    }

    @Test
    fun `the FFT finds a pure tone in the right bin`() {
        val n = 512
        val re = FloatArray(n) { sin(2 * PI * 32 * it / n).toFloat() }
        val im = FloatArray(n)
        OnsetDetector.fft(re, im)
        val mags = (0 until n / 2).map { re[it] * re[it] + im[it] * im[it] }
        assertEquals(32, mags.indices.maxBy { mags[it] })
    }

    @Test
    fun `beats are found where they are, from audio fed in chunks`() {
        val rate = 44100
        val hits = (0 until 16).map { (1000L + it * 500L) to (it % 2 == 0) }
        val audio = track(rate, 10, hits)
        val detector = OnsetDetector(rate)
        audio.toList().chunked(4096).forEach { chunk -> detector.feed(chunk.toFloatArray()) }
        val onsets = detector.onsets()
        for ((ms, _) in hits) {
            assertTrue("missing the hit at $ms ms in ${onsets.map { it.timeMs }}", onsets.any { abs(it.timeMs - ms) <= 40 })
        }
        // And not much else: allow a few stray detections.
        assertTrue("${onsets.size} onsets", onsets.size <= hits.size + 4)
        // Kicks sit lower than hats.
        val kick = onsets.filter { o -> hits.any { (ms, low) -> low && abs(o.timeMs - ms) <= 40 } }.map { it.pitch }.average()
        val hat = onsets.filter { o -> hits.any { (ms, low) -> !low && abs(o.timeMs - ms) <= 40 } }.map { it.pitch }.average()
        assertTrue("kick $kick hat $hat", kick < hat)
    }

    @Test
    fun `charts get busier with difficulty, keep their spacing and use every lane`() {
        val rate = 22050
        val hits = (0 until 60).map { (1600L + it * 180L) to (it % 3 != 0) }
        val detector = OnsetDetector(rate)
        detector.feed(track(rate, 14, hits))
        val onsets = detector.onsets()
        val easy = ChartMaker.make(onsets, RhythmLevel.EASY)
        val hard = ChartMaker.make(onsets, RhythmLevel.HARD)
        assertTrue("easy ${easy.size} hard ${hard.size}", easy.size < hard.size)
        for (level in RhythmLevel.entries) {
            val chart = ChartMaker.make(onsets, level)
            assertTrue(chart.zipWithNext().all { (a, b) -> b.timeMs - a.timeMs >= level.minGapMs })
            assertTrue(chart.all { it.lane in 0 until RhythmScoring.LANES })
        }
        assertEquals((0 until RhythmScoring.LANES).toSet(), hard.map { it.lane }.toSet())
        // No more than three notes in a row in one lane.
        assertTrue(hard.windowed(4).none { w -> w.all { it.lane == w[0].lane } })
    }

    @Test
    fun `taps are judged by how close they land, and combos raise the multiplier`() {
        assertEquals(Judgement.PERFECT, RhythmScoring.judge(-30))
        assertEquals(Judgement.GREAT, RhythmScoring.judge(80))
        assertEquals(Judgement.GOOD, RhythmScoring.judge(-140))
        assertEquals(Judgement.MISS, RhythmScoring.judge(400))
        assertEquals(1, RhythmScoring.multiplier(0))
        assertEquals(2, RhythmScoring.multiplier(25))
        assertEquals(4, RhythmScoring.multiplier(500))
        assertEquals(100, RhythmScoring.gravity(120))
    }

    @Test
    fun staminaDrainsOnMissesAndRefillsOnHits() {
        assertEquals(92, RhythmRun.stamina(100, hit = false))
        assertEquals(100, RhythmRun.stamina(99, hit = true))
        assertEquals(52, RhythmRun.stamina(50, hit = true))
        assertEquals(0, RhythmRun.stamina(5, hit = false))
        // Thirteen misses in a row from full collapses him.
        var s = 100
        repeat(13) { s = RhythmRun.stamina(s, hit = false) }
        assertEquals(0, s)
    }

    @Test
    fun powerFillsOverThirtyHitsAndAMissEmptiesIt() {
        var p = 0f
        repeat(29) { p = RhythmRun.power(p, hit = true) }
        assertTrue(p < 1f)
        p = RhythmRun.power(p, hit = true)
        assertEquals(1f, p, 0.0001f)
        assertEquals(1f, RhythmRun.power(p, hit = true), 0.0001f)
        assertEquals(0f, RhythmRun.power(p, hit = false), 0f)
    }

    @Test
    fun accuracyBonusesStepAtHalfThreeQuartersAndAll() {
        assertEquals(0, RhythmRun.accuracy(0, 0))
        assertEquals(49, RhythmRun.accuracy(49, 100))
        assertEquals(0, RhythmRun.bonus(49))
        assertEquals(20, RhythmRun.bonus(50))
        assertEquals(20, RhythmRun.bonus(74))
        assertEquals(40, RhythmRun.bonus(75))
        assertEquals(40, RhythmRun.bonus(99))
        assertEquals(100, RhythmRun.bonus(100))
    }

    @Test
    fun officialRunIsFixedForTheDayAndWithinTheSongs() {
        assertEquals(null, RhythmRun.officialRun(0, 100))
        for (day in 0L until 200L) {
            val run = RhythmRun.officialRun(3, day)!!
            assertTrue(run.first in 0 until 3)
            assertEquals(run, RhythmRun.officialRun(3, day))
        }
        // Over many days every song and every level comes up.
        val runs = (0L until 200L).map { RhythmRun.officialRun(3, it)!! }
        assertEquals(3, runs.map { it.first }.toSet().size)
        assertEquals(RhythmLevel.entries.size, runs.map { it.second }.toSet().size)
    }

    @Test
    fun gradesByAccuracy() {
        assertEquals("S", RhythmRun.grade(100))
        assertEquals("S", RhythmRun.grade(95))
        assertEquals("A", RhythmRun.grade(85))
        assertEquals("B", RhythmRun.grade(70))
        assertEquals("C", RhythmRun.grade(69))
        assertEquals("C", RhythmRun.grade(0))
    }

    @Test
    fun calibrationFindsTheTypicalDelay() {
        val beats = (0 until 12).map { 1800L + it * 600L }
        val taps = beats.mapIndexed { i, b -> b + 120 + (if (i % 2 == 0) 10 else -10) } + listOf(5000L + 400)
        assertEquals(120, RhythmRun.calibrate(beats, taps.dropLast(1)))
        assertEquals(null, RhythmRun.calibrate(beats, taps.take(3)))
        // Wild taps can't push it past the limits.
        assertEquals(400, RhythmRun.calibrate(listOf(0L, 10_000L), List(6) { 4_000L }))
    }

    @Test
    fun playDetailsKeepSongLevelAndAccuracy() {
        val d = RhythmRun.detail("happy.mp3", RhythmLevel.HARD, 93)
        assertTrue(RhythmRun.isPlayOf(d, "happy.mp3", RhythmLevel.HARD))
        assertEquals(93, RhythmRun.accuracyOf(d))
        // Older plays had no accuracy.
        assertTrue(RhythmRun.isPlayOf("happy.mp3|HARD", "happy.mp3", RhythmLevel.HARD))
        assertEquals(null, RhythmRun.accuracyOf("happy.mp3|HARD"))
    }
}
