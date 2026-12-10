package com.saiyanhabits.ui.weight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanhabits.domain.TrendPoint
import com.saiyanhabits.domain.WeightRules
import com.saiyanhabits.domain.WeightUnit
import com.saiyanhabits.ui.theme.SaiyanColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** Chart colours, checked for colour-blind separation and contrast on the panel colour. */
object WeightColors {
    val Scale = Color(0xFF338CED)
    val Trend = Color(0xFFE76624)
    val Goal = Color(0xFF9C9C9C)
    val Surface = SaiyanColors.Panel
    val Grid = Color(0x33B4C1E4)
}

private val ShortDate = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
private val LongDate = DateTimeFormatter.ofPattern("EEE MMM d", Locale.getDefault())

/**
 * Weigh-ins as dots and the trend as a line, from [fromDay] to [toDay], with
 * the goal as a dashed line when it's in view. Tap or drag to read a day.
 */
@Composable
fun WeightChart(
    points: List<TrendPoint>,
    goalKg: Double?,
    unit: WeightUnit,
    fromDay: Long,
    toDay: Long,
    modifier: Modifier = Modifier,
) {
    val visible = remember(points, fromDay, toDay) { points.filter { it.epochDay in fromDay..toDay } }
    val measurer = rememberTextMeasurer()
    var selected by remember(visible) { mutableStateOf<Int?>(null) }
    val description = visible.lastOrNull()?.let {
        "Weight chart, ${visible.size} weigh-ins. Latest ${unit.format(it.kg)} ${unit.label}, trend ${unit.format(it.trendKg)}."
    } ?: "Weight chart, no weigh-ins in this range."

    Box(modifier.fillMaxWidth().height(230.dp).semantics { contentDescription = description }) {
        if (visible.isEmpty()) {
            Text(
                "No weigh-ins in this range yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = SaiyanColors.TextDim,
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }
        val layout = remember(visible, goalKg, unit, fromDay, toDay) { ChartLayout.of(visible, goalKg, unit, fromDay, toDay) }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(230.dp)
                .pointerInput(layout) {
                    detectTapGestures { pos -> selected = layout.nearest(pos.x, size.width.toFloat(), density) }
                }
                .pointerInput(layout) {
                    detectHorizontalDragGestures(onDragEnd = {}) { change, _ ->
                        selected = layout.nearest(change.position.x, size.width.toFloat(), density)
                    }
                },
        ) {
            drawWeightChart(layout, visible, unit, measurer, selected)
        }
    }
}

/** Where everything goes, in display units. */
private class ChartLayout(
    val fromDay: Long,
    val toDay: Long,
    val yMin: Double,
    val yMax: Double,
    /** The goal in display units if it fits on the chart. */
    val goal: Double?,
    /** The goal is off the chart: -1 below, +1 above, 0 neither. */
    val goalOff: Int,
    val goalLabel: String?,
    val days: List<Long>,
) {
    fun leftPx(density: Float) = 42f * density
    fun rightPx(density: Float) = 10f * density
    fun topPx(density: Float) = 12f * density
    fun bottomPx(density: Float) = 22f * density

    fun x(day: Long, width: Float, density: Float): Float {
        val l = leftPx(density)
        val r = width - rightPx(density)
        if (toDay == fromDay) return (l + r) / 2
        return l + (r - l) * (day - fromDay).toFloat() / (toDay - fromDay).toFloat()
    }

    fun y(value: Double, height: Float, density: Float): Float {
        val t = topPx(density)
        val b = height - bottomPx(density)
        return (b - (b - t) * (value - yMin) / (yMax - yMin)).toFloat()
    }

    /** The reading nearest to [px] across, within reach of a finger. */
    fun nearest(px: Float, width: Float, density: Float): Int? {
        if (days.isEmpty()) return null
        val i = days.indices.minBy { abs(x(days[it], width, density) - px) }
        return i.takeIf { abs(x(days[i], width, density) - px) < 48 * density }
    }

    companion object {
        fun of(visible: List<TrendPoint>, goalKg: Double?, unit: WeightUnit, fromDay: Long, toDay: Long): ChartLayout {
            val values = visible.flatMap { listOf(unit.fromKg(it.kg), unit.fromKg(it.trendKg)) }
            var lo = values.min()
            var hi = values.max()
            val span = max(hi - lo, if (unit == WeightUnit.LB) 4.0 else 2.0)
            val goal = goalKg?.let { unit.fromKg(it) }
            // Draw the goal only when it's near enough not to squash the readings.
            val goalFits = goal != null && goal >= lo - span && goal <= hi + span
            if (goalFits) {
                lo = minOf(lo, goal!!)
                hi = maxOf(hi, goal)
            }
            val mid = (lo + hi) / 2
            val half = max(hi - lo, span) / 2 * 1.12
            return ChartLayout(
                fromDay = fromDay,
                toDay = toDay,
                yMin = mid - half,
                yMax = mid + half,
                goal = goal.takeIf { goalFits },
                goalOff = when {
                    goal == null || goalFits -> 0
                    goal < lo -> -1
                    else -> 1
                },
                goalLabel = goal?.let { "Goal ${String.format(Locale.US, "%.1f", it)}" },
                days = visible.map { it.epochDay },
            )
        }
    }
}

private fun DrawScope.drawWeightChart(
    layout: ChartLayout,
    visible: List<TrendPoint>,
    unit: WeightUnit,
    measurer: TextMeasurer,
    selected: Int?,
) {
    val d = density
    val w = size.width
    val h = size.height
    val label = TextStyle(color = SaiyanColors.TextDim, fontSize = 11.sp)
    val left = layout.leftPx(d)
    val right = w - layout.rightPx(d)

    // Gridlines and their values.
    for (v in WeightRules.gridLines(layout.yMin, layout.yMax, 4)) {
        val y = layout.y(v, h, d)
        drawLine(WeightColors.Grid, Offset(left, y), Offset(right, y), strokeWidth = 1f * d)
        val text = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
        val m = measurer.measure(text, label)
        drawText(m, topLeft = Offset(left - m.size.width - 6 * d, y - m.size.height / 2f))
    }

    // Dates along the bottom: first, middle, last.
    val baseY = h - layout.bottomPx(d) + 5 * d
    val dates = if (layout.toDay - layout.fromDay >= 4) {
        listOf(layout.fromDay, (layout.fromDay + layout.toDay) / 2, layout.toDay)
    } else {
        listOf(layout.toDay)
    }
    dates.forEachIndexed { i, day ->
        val m = measurer.measure(LocalDate.ofEpochDay(day).format(ShortDate), label)
        val x = layout.x(day, w, d)
        val tx = when {
            dates.size == 1 -> x - m.size.width / 2f
            i == 0 -> x
            i == dates.lastIndex -> x - m.size.width
            else -> x - m.size.width / 2f
        }
        drawText(m, topLeft = Offset(tx.coerceIn(0f, w - m.size.width), baseY))
    }

    // The goal: dashed and labelled; or a note at the edge when it's off the chart.
    layout.goal?.let { g ->
        val y = layout.y(g, h, d)
        drawLine(
            WeightColors.Goal,
            Offset(left, y),
            Offset(right, y),
            strokeWidth = 1.5f * d,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * d, 5 * d)),
        )
        val m = measurer.measure(layout.goalLabel ?: "Goal", label)
        val above = y - m.size.height - 2 * d > layout.topPx(d)
        drawText(m, topLeft = Offset(right - m.size.width, if (above) y - m.size.height - 2 * d else y + 2 * d))
    }
    if (layout.goalOff != 0) {
        val m = measurer.measure((layout.goalLabel ?: "Goal") + if (layout.goalOff < 0) " ↓" else " ↑", label)
        val y = if (layout.goalOff < 0) h - layout.bottomPx(d) - m.size.height - 2 * d else layout.topPx(d)
        drawText(m, topLeft = Offset(right - m.size.width, y))
    }

    // The trend line.
    if (visible.size >= 2) {
        val path = Path()
        visible.forEachIndexed { i, p ->
            val x = layout.x(p.epochDay, w, d)
            val y = layout.y(unit.fromKg(p.trendKg), h, d)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, WeightColors.Trend, style = Stroke(width = 2.5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    // The readings, with a ring of the surface colour so they stand off the line.
    val r = if (visible.size > 120) 2.5f * d else 4f * d
    for (p in visible) {
        val c = Offset(layout.x(p.epochDay, w, d), layout.y(unit.fromKg(p.kg), h, d))
        drawCircle(WeightColors.Surface, r + 1.5f * d, c)
        drawCircle(WeightColors.Scale, r, c)
    }

    // The day being read: crosshair, bigger dot and a tooltip.
    selected?.let { visible.getOrNull(it) }?.let { p ->
        val x = layout.x(p.epochDay, w, d)
        drawLine(SaiyanColors.TextDim.copy(alpha = 0.6f), Offset(x, layout.topPx(d)), Offset(x, h - layout.bottomPx(d)), strokeWidth = 1f * d)
        val dot = Offset(x, layout.y(unit.fromKg(p.kg), h, d))
        drawCircle(WeightColors.Surface, 7.5f * d, dot)
        drawCircle(WeightColors.Scale, 6f * d, dot)
        drawCircle(WeightColors.Trend, 4f * d, Offset(x, layout.y(unit.fromKg(p.trendKg), h, d)))

        val title = measurer.measure(LocalDate.ofEpochDay(p.epochDay).format(LongDate), TextStyle(color = SaiyanColors.TextHigh, fontSize = 12.sp))
        val line1 = measurer.measure("Scale  ${unit.format(p.kg)} ${unit.label}", TextStyle(color = SaiyanColors.TextHigh, fontSize = 12.sp))
        val line2 = measurer.measure("Trend  ${unit.format(p.trendKg)} ${unit.label}", TextStyle(color = SaiyanColors.TextHigh, fontSize = 12.sp))
        val pad = 8 * d
        val swatch = 10 * d
        val boxW = maxOf(title.size.width.toFloat(), line1.size.width + swatch + 4 * d, line2.size.width + swatch + 4 * d) + pad * 2
        val boxH = title.size.height + line1.size.height + line2.size.height + pad * 2
        val bx = if (x + 12 * d + boxW < w) x + 12 * d else x - 12 * d - boxW
        val by = layout.topPx(d)
        drawRoundRect(Color(0xF0202842), Offset(bx, by), Size(boxW, boxH), CornerRadius(8 * d))
        drawRoundRect(SaiyanColors.Outline, Offset(bx, by), Size(boxW, boxH), CornerRadius(8 * d), style = Stroke(1f * d))
        drawText(title, topLeft = Offset(bx + pad, by + pad))
        val y1 = by + pad + title.size.height
        drawCircle(WeightColors.Scale, 4 * d, Offset(bx + pad + 4 * d, y1 + line1.size.height / 2f))
        drawText(line1, topLeft = Offset(bx + pad + swatch + 4 * d, y1))
        val y2 = y1 + line1.size.height
        drawLine(
            WeightColors.Trend,
            Offset(bx + pad, y2 + line2.size.height / 2f),
            Offset(bx + pad + swatch, y2 + line2.size.height / 2f),
            strokeWidth = 2.5f * d,
            cap = StrokeCap.Round,
        )
        drawText(line2, topLeft = Offset(bx + pad + swatch + 4 * d, y2))
    }
}

/** The key under the weight chart. */
@Composable
fun WeightLegend(showGoal: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem("Weigh-in") { drawCircle(WeightColors.Scale, 4.dp.toPx()) }
        LegendItem("Trend") {
            drawLine(WeightColors.Trend, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
        if (showGoal) {
            LegendItem("Goal") {
                drawLine(
                    WeightColors.Goal,
                    Offset(0f, center.y),
                    Offset(size.width, center.y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            }
        }
    }
}

@Composable
private fun LegendItem(text: String, swatch: DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 16.dp, height = 10.dp), onDraw = swatch)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextHigh)
    }
}

/**
 * How much the trend moved each week, as bars from a zero line: below the
 * line is down. Tap a bar to read it.
 */
@Composable
fun WeeklyChangeChart(weeks: List<Pair<Long, Double?>>, unit: WeightUnit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    var selected by remember(weeks) { mutableStateOf<Int?>(weeks.indexOfLast { it.second != null }.takeIf { it >= 0 }) }
    val values = weeks.mapNotNull { it.second?.let(unit::fromKg) }
    // Room above and below the zero line in proportion to the biggest gain and loss, so an all-loss chart uses the whole height.
    val floor = if (unit == WeightUnit.LB) 0.5 else 0.25
    val up = max(values.maxOrNull()?.coerceAtLeast(0.0) ?: 0.0, floor * 0.2)
    val down = max(-(values.minOrNull()?.coerceAtMost(0.0) ?: 0.0), floor * 0.2)
    val total = max(up + down, floor) * 1.1
    Canvas(
        modifier
            .fillMaxWidth()
            .height(150.dp)
            .semantics { contentDescription = "Trend change by week, ${values.size} weeks" }
            .pointerInput(weeks) {
                detectTapGestures { pos ->
                    val slot = size.width / weeks.size.coerceAtLeast(1)
                    selected = (pos.x / slot).toInt().coerceIn(0, weeks.lastIndex).takeIf { weeks[it].second != null }
                }
            },
    ) {
        val d = density
        val label = TextStyle(color = SaiyanColors.TextDim, fontSize = 11.sp)
        val labelH = 18 * d
        val plotTop = labelH
        val plotBottom = size.height - labelH * 2
        val perUnit = ((plotBottom - plotTop) / total).toFloat()
        val zero = plotTop + (up * 1.05 * perUnit).toFloat()
        val slot = size.width / weeks.size.coerceAtLeast(1)
        val barW = (slot - 4 * d).coerceAtMost(28 * d)
        drawLine(SaiyanColors.TextDim.copy(alpha = 0.5f), Offset(0f, zero), Offset(size.width, zero), strokeWidth = 1f * d)
        weeks.forEachIndexed { i, (endDay, kg) ->
            val cx = slot * i + slot / 2
            if (kg != null) {
                val v = unit.fromKg(kg)
                val hPx = (abs(v) * perUnit).toFloat().coerceAtLeast(2 * d)
                val y = if (v < 0) zero else zero - hPx
                drawRoundRect(
                    if (selected == i || selected == null) WeightColors.Trend else WeightColors.Trend.copy(alpha = 0.55f),
                    Offset(cx - barW / 2, y),
                    Size(barW, hPx),
                    CornerRadius(3 * d),
                )
                if (selected == i) {
                    val m = measurer.measure(unit.formatSigned(kg), TextStyle(color = SaiyanColors.TextHigh, fontSize = 11.sp))
                    val ty = if (v < 0) zero + hPx + 2 * d else zero - hPx - m.size.height - 2 * d
                    drawText(m, topLeft = Offset((cx - m.size.width / 2f).coerceIn(0f, size.width - m.size.width), ty.coerceIn(0f, size.height - m.size.height)))
                }
            }
            if (i == 0 || i == weeks.lastIndex || i == weeks.size / 2) {
                val m = measurer.measure(LocalDate.ofEpochDay(endDay).format(ShortDate), label)
                drawText(m, topLeft = Offset((cx - m.size.width / 2f).coerceIn(0f, size.width - m.size.width), size.height - m.size.height))
            }
        }
    }
}
