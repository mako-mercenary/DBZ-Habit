package com.saiyanhabits.domain

import com.saiyanhabits.GameConfig
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.random.Random

/** How weights are shown. Everything is stored in kilograms. */
enum class WeightUnit(val label: String) {
    LB("lb"),
    KG("kg"),
    ;

    fun fromKg(kg: Double): Double = if (this == LB) kg * KG_TO_LB else kg
    fun toKg(value: Double): Double = if (this == LB) value / KG_TO_LB else value

    /** [kg] in this unit, one decimal place. */
    fun format(kg: Double): String = String.format(Locale.US, "%.1f", fromKg(kg))

    /** The size of a change, no sign, one decimal place. */
    fun formatChange(kg: Double): String = format(abs(kg))

    /** A change with its sign: "-1.2" or "+0.4". */
    fun formatSigned(kg: Double): String {
        val v = fromKg(kg)
        return (if (v > 0.05) "+" else if (v < -0.05) "-" else "±") + String.format(Locale.US, "%.1f", abs(v))
    }

    /** The step between milestones, in kilograms. */
    val milestoneKg: Double
        get() = if (this == LB) GameConfig.WEIGHT_MILESTONE_LB / KG_TO_LB else GameConfig.WEIGHT_MILESTONE_KG

    companion object {
        const val KG_TO_LB = 2.2046226218
        fun fromName(name: String?): WeightUnit = entries.firstOrNull { it.name == name } ?: LB
    }
}

/** One reading off the scale. */
data class WeighIn(val epochDay: Long, val kg: Double)

/** A reading with the smoothed trend at that day. */
data class TrendPoint(val epochDay: Long, val kg: Double, val trendKg: Double)

/** A milestone on the way: the trend first went past [kg] on [epochDay]. */
data class WeightMilestone(val kg: Double, val stepsFromStart: Int, val epochDay: Long)

/** Everything the weight screen shows, worked out from the readings. */
data class WeightStats(
    val points: List<TrendPoint>,
    val goalKg: Double?,
    val todayEpochDay: Long,
) {
    val count: Int get() = points.size
    val first: TrendPoint? get() = points.firstOrNull()
    val latest: TrendPoint? get() = points.lastOrNull()
    val trendKg: Double? get() = latest?.trendKg

    /** The change in trend over the last 7 days (null under a week of readings). */
    val weekChangeKg: Double? = WeightRules.changeOver(points, 7)

    /** The fitted change per week over the last few weeks. */
    val weeklyRateKg: Double? = WeightRules.weeklyRate(points)

    /** The trend now against the first reading. */
    val sinceStartKg: Double? get() = latest?.let { it.trendKg - points.first().kg }

    val lowest: TrendPoint? get() = points.minByOrNull { it.kg }
    val highest: TrendPoint? get() = points.maxByOrNull { it.kg }

    /** The change from the reading before the latest one. */
    val dayChangeKg: Double? get() = if (points.size >= 2) points.last().kg - points[points.size - 2].kg else null

    /** How far the trend still has to go (positive), or null with no goal. */
    val toGoalKg: Double? get() = goalKg?.let { g -> trendKg?.let { t -> abs(t - g) } }

    /** True when the goal is below where you started, so down is the good direction. */
    val losing: Boolean get() = goalKg == null || first == null || goalKg <= first!!.kg

    val goalReached: Boolean
        get() {
            val g = goalKg ?: return false
            val t = trendKg ?: return false
            return if (losing) t <= g else t >= g
        }

    /** Days to the goal at the current rate, if it's heading there. */
    val daysToGoal: Int? get() = WeightRules.daysToGoal(trendKg, goalKg, weeklyRateKg)

    /** Days in a row with a reading, up to today (or yesterday, if today's isn't in yet). */
    val streak: Int = WeightRules.streak(points.map { it.epochDay }.toSet(), todayEpochDay)

    /** Days since the last reading (0 if today). */
    val daysSinceLast: Int? get() = latest?.let { (todayEpochDay - it.epochDay).toInt() }

    val loggedToday: Boolean get() = latest?.epochDay == todayEpochDay
}

/** Which of Goku's "how am I doing" answers fits. */
enum class WeightSituation(val key: String) {
    NONE("none"),
    FIRST("first"),
    AWAY("away"),
    RETURN("return"),
    GOAL("goal"),
    NEW_LOW("new_low"),
    EARLY("early"),
    CLOSE("close"),
    TOO_FAST("too_fast"),
    DAILY_UP("daily_up"),
    LOSING("losing"),
    GAINING("gaining"),
    GAINING_GOOD("gaining_good"),
    FLAT("flat"),
}

/** The weight tracker's rules. Pure functions, so they're easy to test. */
object WeightRules {

    /**
     * The trend line: an exponential moving average of the readings. A gap of
     * several days moves it as far as that many daily steps would, so a week
     * off doesn't leave the line stuck in the past.
     */
    fun trend(readings: List<WeighIn>, smoothing: Double = GameConfig.WEIGHT_TREND_SMOOTHING): List<TrendPoint> {
        val sorted = readings.sortedBy { it.epochDay }
        var t = 0.0
        return sorted.mapIndexed { i, r ->
            t = if (i == 0) {
                r.kg
            } else {
                val gap = (r.epochDay - sorted[i - 1].epochDay).coerceAtLeast(1)
                val a = 1 - (1 - smoothing).pow(gap.toDouble())
                t + a * (r.kg - t)
            }
            TrendPoint(r.epochDay, r.kg, t)
        }
    }

    /** The trend's change over the last [days] days, or null if the readings don't go back that far. */
    fun changeOver(points: List<TrendPoint>, days: Int): Double? {
        val last = points.lastOrNull() ?: return null
        val from = last.epochDay - days
        val before = points.lastOrNull { it.epochDay <= from } ?: return null
        return last.trendKg - before.trendKg
    }

    /**
     * The change per week, fitted (least squares) to the trend over the last
     * [windowDays]. Needs at least 3 readings spread over a week.
     */
    fun weeklyRate(points: List<TrendPoint>, windowDays: Int = GameConfig.WEIGHT_RATE_WINDOW_DAYS): Double? {
        val last = points.lastOrNull() ?: return null
        val window = points.filter { it.epochDay > last.epochDay - windowDays }
        if (window.size < 3 || last.epochDay - window.first().epochDay < 7) return null
        val xs = window.map { (it.epochDay - last.epochDay).toDouble() }
        val ys = window.map { it.trendKg }
        val mx = xs.average()
        val my = ys.average()
        val sxx = xs.sumOf { (it - mx) * (it - mx) }
        if (sxx == 0.0) return null
        val sxy = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
        return sxy / sxx * 7
    }

    /** Days until [trendKg] reaches [goalKg] at [weeklyRateKg], or null if it isn't heading that way. */
    fun daysToGoal(trendKg: Double?, goalKg: Double?, weeklyRateKg: Double?): Int? {
        if (trendKg == null || goalKg == null || weeklyRateKg == null) return null
        val gap = goalKg - trendKg
        if (abs(weeklyRateKg) < GameConfig.WEIGHT_FLAT_KG_PER_WEEK || gap * weeklyRateKg <= 0) return null
        return ceil(gap / weeklyRateKg * 7).toInt().coerceAtLeast(1)
    }

    /** Days in a row with a reading, ending today or, if today has none yet, yesterday. */
    fun streak(days: Set<Long>, todayEpochDay: Long): Int {
        var day = if (todayEpochDay in days) todayEpochDay else todayEpochDay - 1
        var n = 0
        while (day in days) {
            n++
            day--
        }
        return n
    }

    fun stats(readings: List<WeighIn>, goalKg: Double?, todayEpochDay: Long): WeightStats =
        WeightStats(trend(readings), goalKg, todayEpochDay)

    /**
     * Each step of [stepKg] the trend has moved past since the first reading,
     * in the direction of the goal, with the day it first got there.
     */
    fun milestones(points: List<TrendPoint>, stepKg: Double, losing: Boolean): List<WeightMilestone> {
        val start = points.firstOrNull()?.kg ?: return emptyList()
        if (stepKg <= 0) return emptyList()
        val out = mutableListOf<WeightMilestone>()
        var next = 1
        for (p in points) {
            val moved = if (losing) start - p.trendKg else p.trendKg - start
            while (moved >= next * stepKg - 1e-9) {
                out += WeightMilestone(if (losing) start - next * stepKg else start + next * stepKg, next, p.epochDay)
                next++
            }
        }
        return out
    }

    /**
     * The trend's change in each of the last [weeks] weeks, oldest first, keyed
     * by the week's last day (the newest week ends today). A week with no
     * reading, or nothing to compare it with, is null.
     */
    fun weeklyChanges(points: List<TrendPoint>, todayEpochDay: Long, weeks: Int): List<Pair<Long, Double?>> {
        fun trendAt(day: Long) = points.lastOrNull { it.epochDay <= day }?.trendKg
        return (0 until weeks).map { i ->
            val end = todayEpochDay - 7L * (weeks - 1 - i)
            val now = trendAt(end)
            val before = trendAt(end - 7)
            val any = points.any { it.epochDay in (end - 6)..end }
            end to if (now != null && before != null && any) now - before else null
        }
    }

    /** Which answer Goku gives to "how am I doing?". */
    fun situation(stats: WeightStats): WeightSituation {
        val points = stats.points
        val latest = stats.latest ?: return WeightSituation.NONE
        if (points.size == 1) return if (stats.daysSinceLast!! >= GameConfig.WEIGHT_AWAY_DAYS) WeightSituation.AWAY else WeightSituation.FIRST
        if (stats.daysSinceLast!! >= GameConfig.WEIGHT_AWAY_DAYS) return WeightSituation.AWAY
        val gapBefore = latest.epochDay - points[points.size - 2].epochDay
        if (stats.loggedToday && gapBefore >= GameConfig.WEIGHT_AWAY_DAYS) return WeightSituation.RETURN
        if (stats.goalReached) return WeightSituation.GOAL
        val earlier = points.dropLast(1)
        if (stats.loggedToday && stats.losing && points.size >= 3 && latest.kg < earlier.minOf { it.kg }) return WeightSituation.NEW_LOW
        val span = latest.epochDay - points.first().epochDay
        if (points.size < GameConfig.WEIGHT_EARLY_COUNT || span < 7) return WeightSituation.EARLY
        stats.toGoalKg?.let { if (it <= GameConfig.WEIGHT_CLOSE_KG) return WeightSituation.CLOSE }
        val rate = stats.weeklyRateKg ?: stats.weekChangeKg ?: 0.0
        val tooFast = -rate > latest.trendKg * GameConfig.WEIGHT_TOO_FAST_PERCENT_PER_WEEK / 100
        if (tooFast) return WeightSituation.TOO_FAST
        val day = stats.dayChangeKg ?: 0.0
        if (stats.loggedToday && gapBefore == 1L && stats.losing && day >= GameConfig.WEIGHT_DAILY_UP_KG && rate <= GameConfig.WEIGHT_FLAT_KG_PER_WEEK) {
            return WeightSituation.DAILY_UP
        }
        return when {
            abs(rate) < GameConfig.WEIGHT_FLAT_KG_PER_WEEK -> WeightSituation.FLAT
            stats.losing && rate < 0 -> WeightSituation.LOSING
            stats.losing -> WeightSituation.GAINING
            rate > 0 -> WeightSituation.GAINING_GOOD
            else -> WeightSituation.FLAT
        }
    }

    /** True if [value] (in [unit]) is a plausible scale reading. */
    fun valid(value: Double?, unit: WeightUnit): Boolean =
        value != null && unit.toKg(value) in GameConfig.WEIGHT_MIN_KG..GameConfig.WEIGHT_MAX_KG

    /** Reads what was typed in the weight box: "182.4" or "182,4". */
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    /** Nice round gridline values between [min] and [max] (in display units), about [count] of them. */
    fun gridLines(min: Double, max: Double, count: Int = 4): List<Double> {
        if (max <= min) return listOf(min)
        val raw = (max - min) / count
        val mag = 10.0.pow(floor(kotlin.math.log10(raw)))
        val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.first { it >= raw }
        val out = mutableListOf<Double>()
        var v = ceil(min / step) * step
        while (v <= max + 1e-9) {
            out += v
            v += step
        }
        return out
    }
}

/** Goku's lines for the weight screen, from assets/dialogue/goku_weight.json. */
data class GokuWeightBook(
    val status: Map<String, List<List<String>>>,
    val tips: List<List<String>>,
    val struggle: List<List<String>>,
    val fluctuation: List<List<String>>,
    val stories: List<List<String>>,
    val greetings: List<String>,
    val logged: List<String>,
) {
    /** Goku's answer to "how am I doing?", with the numbers filled in. */
    fun status(stats: WeightStats, unit: WeightUnit, random: Random): List<String> {
        val situation = WeightRules.situation(stats)
        val options = status[situation.key].orEmpty().ifEmpty { status["flat"].orEmpty() }
        return options.randomOrNull(random)?.map { fill(it, stats, unit) } ?: emptyList()
    }

    companion object {
        val EMPTY = GokuWeightBook(emptyMap(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

        /** Swaps the {placeholders} in [line] for the numbers in [stats]. */
        fun fill(line: String, stats: WeightStats, unit: WeightUnit): String {
            fun f(kg: Double?) = kg?.let { unit.formatChange(it) } ?: "?"
            fun w(kg: Double?) = kg?.let { unit.format(it) } ?: "?"
            return line
                .replace("{weight}", w(stats.latest?.kg))
                .replace("{trend}", w(stats.trendKg))
                .replace("{week}", f(stats.weekChangeKg ?: stats.weeklyRateKg))
                .replace("{rate}", f(stats.weeklyRateKg ?: stats.weekChangeKg))
                .replace("{start}", w(stats.first?.kg))
                .replace("{since}", f(stats.sinceStartKg))
                .replace("{goal}", w(stats.goalKg))
                .replace("{toGoal}", f(stats.toGoalKg))
                .replace("{days}", stats.daysToGoal?.toString() ?: "?")
                .replace("{low}", w(stats.lowest?.kg))
                .replace("{unit}", unit.label)
                .replace("{count}", stats.count.toString())
                .replace("{streak}", stats.streak.toString())
                .replace("{dayChange}", f(stats.dayChangeKg))
                .replace("{away}", stats.daysSinceLast?.toString() ?: "?")
        }
    }
}

object GokuWeightParser {
    fun parse(json: String): GokuWeightBook {
        val root = MiniJson.parse(json).asObject("the file")
        fun answers(key: String): List<List<String>> =
            root[key].asArray("\"$key\"").map { a -> a.asArray("an answer in $key").map { it.asString("a line in $key") } }
        val statusJson = root["status"].asObject("\"status\"")
        val status = statusJson.mapValues { (k, v) ->
            v.asArray("status.$k").map { a -> a.asArray("an answer in status.$k").map { it.asString("a line") } }
        }
        return GokuWeightBook(
            status = status,
            tips = answers("tips"),
            struggle = answers("struggle"),
            fluctuation = answers("fluctuation"),
            stories = answers("stories"),
            greetings = root["greetings"].asArray("\"greetings\"").map { it.asString("a greeting") },
            logged = root["logged"].asArray("\"logged\"").map { it.asString("a logged line") },
        )
    }
}
