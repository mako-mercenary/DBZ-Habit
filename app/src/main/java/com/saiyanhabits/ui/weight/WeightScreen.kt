package com.saiyanhabits.ui.weight

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanhabits.GameConfig
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.WeighInEntity
import com.saiyanhabits.data.WeighInResult
import com.saiyanhabits.data.WeightRepository
import com.saiyanhabits.domain.GokuWeightBook
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.WeightRules
import com.saiyanhabits.domain.WeightStats
import com.saiyanhabits.domain.WeightUnit
import com.saiyanhabits.sound.LocalSoundPlayer
import com.saiyanhabits.sound.SoundKey
import com.saiyanhabits.ui.components.ChoiceTile
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.MentorPortrait
import com.saiyanhabits.ui.components.MentorWatermark
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.SectionLabel
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors
import com.saiyanhabits.ui.theme.color
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

private val DayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private val GoalDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

/** The chart's time ranges. */
private enum class WeightRange(val label: String, val days: Int?) {
    TWO_WEEKS("2W", 14),
    MONTH("1M", 30),
    QUARTER("3M", 90),
    YEAR("1Y", 365),
    ALL("All", null),
}

/** What you can ask Goku. */
private enum class GokuTopic(val label: String) {
    STATUS("How am I doing?"),
    TIP("Give me a tip"),
    STRUGGLE("I'm struggling"),
    WHY_UP("Why did it go up?"),
    STORY("Tell me a story"),
}

/** The weigh-in being edited: a new one for [day], or that day's existing reading. */
private data class LogEdit(val day: Long)

private fun WeightRepository.statsOf(rows: List<WeighInEntity>, goal: Double?): WeightStats =
    WeightRules.stats(WeightRepository.readings(rows), goal, LocalDate.now().toEpochDay())

/** Goku's weight tracker: today's weigh-in, the charts, the numbers, and Goku himself. */
@Composable
fun WeightScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val repo = app.weightRepository
    val sounds = LocalSoundPlayer.current
    val scope = rememberCoroutineScope()
    val rows by repo.weighIns.collectAsStateWithLifecycle(initialValue = null)
    val unit by repo.unit.collectAsStateWithLifecycle()
    val goalKg by repo.goalKg.collectAsStateWithLifecycle()
    var book by remember { mutableStateOf(GokuWeightBook.EMPTY) }
    var gokuSays by remember { mutableStateOf<List<String>>(emptyList()) }
    var lastReward by remember { mutableStateOf<WeighInResult?>(null) }
    var pointsToday by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<LogEdit?>(null) }
    var editingGoal by remember { mutableStateOf(false) }
    var range by rememberSaveable { mutableStateOf(WeightRange.MONTH) }
    val random = remember { Random(System.nanoTime()) }

    val all = rows.orEmpty()
    val stats = remember(all, goalKg) { repo.statsOf(all, goalKg) }
    // Click handlers and effects outlive a recomposition; they read the numbers through this.
    val currentStats by rememberUpdatedState(stats)
    val currentUnit by rememberUpdatedState(unit)
    val todayDay = LocalDate.now().toEpochDay()

    LaunchedEffect(Unit) {
        book = repo.book()
        pointsToday = repo.pointsToday()
    }
    // Goku says hello, then how you're doing, from the readings as they are in the database.
    LaunchedEffect(book) {
        if (gokuSays.isEmpty() && book != GokuWeightBook.EMPTY) {
            val fresh = repo.statsOf(repo.weighIns.first(), repo.goalKg.value)
            gokuSays = listOfNotNull(book.greetings.randomOrNull(random)) + book.status(fresh, repo.unit.value, random)
        }
    }

    fun ask(topic: GokuTopic) {
        lastReward = null
        gokuSays = when (topic) {
            GokuTopic.STATUS -> book.status(currentStats, currentUnit, random)
            GokuTopic.TIP -> book.tips.randomOrNull(random).orEmpty()
            GokuTopic.STRUGGLE -> book.struggle.randomOrNull(random).orEmpty()
            GokuTopic.WHY_UP -> book.fluctuation.randomOrNull(random).orEmpty()
            GokuTopic.STORY -> book.stories.randomOrNull(random).orEmpty()
        }.map { GokuWeightBook.fill(it, currentStats, currentUnit) }
    }

    SubScreen(title = "Weight", onBack = onBack) {
        TodayPanel(
            stats = stats,
            unit = unit,
            pointsToday = pointsToday,
            onLog = { editing = LogEdit(todayDay) },
        )

        GokuPanel(lines = gokuSays, reward = lastReward, onAsk = { ask(it) })

        SectionLabel("Your weight")
        DbzPanel(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WeightRange.entries.forEach { r ->
                        DbzPanel(
                            onClick = { range = r },
                            style = if (r == range) PanelStyle.Selected else PanelStyle.Blue,
                            corner = 10.dp,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                r.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (r == range) SaiyanColors.Gold else SaiyanColors.TextHigh,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            )
                        }
                    }
                }
                val from = range.days?.let { todayDay - it + 1 } ?: (stats.first?.epochDay ?: todayDay)
                DbzChartSurface {
                    WeightChart(stats.points, goalKg, unit, fromDay = minOf(from, todayDay), toDay = todayDay)
                }
                WeightLegend(showGoal = goalKg != null)
                Text(
                    "The dots are the scale. The line is your trend: it smooths out water and salt, so it shows where you're really heading. Tap or drag to read a day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SaiyanColors.TextDim,
                )
            }
        }

        StatsGrid(stats, unit)

        val weeks = remember(stats) { WeightRules.weeklyChanges(stats.points, todayDay, 10) }
        if (weeks.count { it.second != null } >= 2) {
            SectionLabel("Trend change by week")
            DbzPanel(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DbzChartSurface { WeeklyChangeChart(weeks, unit, Modifier.padding(8.dp)) }
                    Text(
                        "Bars below the line are weeks the trend went down. Tap a bar for its number.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SaiyanColors.TextDim,
                    )
                }
            }
        }

        Milestones(stats, unit)

        SectionLabel("Settings")
        DbzPanel(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceTile(unit == WeightUnit.LB, { repo.setUnit(WeightUnit.LB) }, "lb", "Pounds", Modifier.weight(1f))
                    ChoiceTile(unit == WeightUnit.KG, { repo.setUnit(WeightUnit.KG) }, "kg", "Kilograms", Modifier.weight(1f))
                }
                DbzSecondaryButton(onClick = { editingGoal = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(goalKg?.let { "Goal: ${unit.format(it)} ${unit.label}" } ?: "Set a goal weight")
                }
            }
        }

        History(all, unit, onEdit = { editing = LogEdit(it) })
        DbzSecondaryButton(
            onClick = { editing = LogEdit(todayDay - 1) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Add an earlier day") }
        Text(
            "Earlier days fill in the chart but don't pay. Only today's weigh-in does.",
            style = MaterialTheme.typography.bodySmall,
            color = SaiyanColors.TextDim,
        )
        Spacer(Modifier.size(12.dp))
    }

    editing?.let { edit ->
        LogDialog(
            startDay = edit.day,
            rows = all,
            unit = unit,
            lastKg = stats.latest?.kg,
            onDismiss = { editing = null },
            onSave = { day, kg, note ->
                editing = null
                scope.launch {
                    val before = repo.weighIns.first()
                    val result = repo.log(day, kg, note)
                    if (result.paid) sounds?.play(SoundKey.CHECK_OFF)
                    lastReward = result.takeIf { it.paid }
                    val after = WeightRules.stats(
                        WeightRepository.readings(before.filter { it.epochDay != day }) + com.saiyanhabits.domain.WeighIn(day, kg),
                        repo.goalKg.value,
                        todayDay,
                    )
                    gokuSays = listOfNotNull(book.logged.randomOrNull(random)) + book.status(after, repo.unit.value, random)
                    pointsToday = repo.pointsToday()
                }
            },
            onDelete = { day ->
                editing = null
                scope.launch {
                    repo.delete(day)
                    lastReward = null
                }
            },
        )
    }

    if (editingGoal) {
        GoalDialog(
            unit = unit,
            goalKg = goalKg,
            onDismiss = { editingGoal = false },
            onSave = {
                repo.setGoal(it)
                editingGoal = false
            },
        )
    }
}

/** A dark plate for charts, the colour their palette was checked against. */
@Composable
private fun DbzChartSurface(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(WeightColors.Surface, RoundedCornerShape(12.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) { content() }
}

@Composable
private fun TodayPanel(stats: WeightStats, unit: WeightUnit, pointsToday: Int, onLog: () -> Unit) {
    DbzPanel(
        modifier = Modifier.fillMaxWidth(),
        style = PanelStyle.Orange,
        watermark = { MentorWatermark(Mentor.GOKU) },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MentorPortrait(Mentor.GOKU, Modifier.size(52.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    TabLabel(if (stats.loggedToday) "Weighed in today" else "Today's weigh-in")
                    Text("with Goku", style = MaterialTheme.typography.bodySmall, color = Color.White)
                }
            }
            val latest = stats.latest
            if (latest != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        unit.format(latest.kg),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(unit.label, style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.padding(bottom = 8.dp))
                }
                val parts = buildList {
                    add("Trend ${unit.format(latest.trendKg)}")
                    stats.weekChangeKg?.let { add("${unit.formatSigned(it)} this week") }
                    if (!stats.loggedToday) add("last ${LocalDate.ofEpochDay(latest.epochDay).format(DayFormat)}")
                }
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Color.White)
            } else {
                Text("No weigh-ins yet. Step on the scale and tell Goku the number.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
            Text(
                if (stats.loggedToday) {
                    "Today's done. You can correct the number; it won't pay twice."
                } else {
                    "Weigh in for +$pointsToday power, +${GameConfig.BOND_XP_PER_CHECK_OFF} bond with Goku and +${GameConfig.ZENI_PER_HABIT} Zeni."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (stats.loggedToday) Color.White else SaiyanColors.TabInk,
            )
            DbzPrimaryButton(onClick = onLog, modifier = Modifier.fillMaxWidth()) {
                Text(if (stats.loggedToday) "Edit today's weight" else "Log today's weight")
            }
        }
    }
}

@Composable
private fun GokuPanel(lines: List<String>, reward: WeighInResult?, onAsk: (GokuTopic) -> Unit) {
    DbzPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                MentorPortrait(Mentor.GOKU, Modifier.size(44.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("GOKU", style = MaterialTheme.typography.labelLarge, color = Mentor.GOKU.color)
                    if (lines.isEmpty()) {
                        Text("…", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }
                    lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Color.White) }
                    reward?.let { r ->
                        Text(
                            "+${r.points} power · +${r.bondXp} bond with Goku · +${r.zeni} Zeni" +
                                (r.bondLevelUp?.let { " · Bond level $it!" } ?: ""),
                            style = MaterialTheme.typography.titleSmall,
                            color = SaiyanColors.Gold,
                        )
                    }
                }
            }
            Text("Talk to Goku", style = MaterialTheme.typography.labelLarge, color = SaiyanColors.TextDim)
            GokuTopic.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { topic ->
                        DbzSecondaryButton(onClick = { onAsk(topic) }, modifier = Modifier.weight(1f)) {
                            Text(topic.label, textAlign = TextAlign.Center)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StatsGrid(stats: WeightStats, unit: WeightUnit) {
    if (stats.count == 0) return
    SectionLabel("The numbers")
    val u = unit.label
    val tiles = buildList {
        add(Triple("This week", stats.weekChangeKg?.let { "${unit.formatSigned(it)} $u" } ?: "—", "change in trend"))
        add(Triple("Since start", stats.sinceStartKg?.let { "${unit.formatSigned(it)} $u" } ?: "—", "from ${stats.first?.let { unit.format(it.kg) } ?: "—"}"))
        add(Triple("Per week", stats.weeklyRateKg?.let { "${unit.formatSigned(it)} $u" } ?: "—", if (stats.weeklyRateKg == null) "needs a week of readings" else "over the last 4 weeks"))
        if (stats.goalKg != null) {
            val eta = stats.daysToGoal?.let { LocalDate.now().plusDays(it.toLong()).format(GoalDate) }
            add(
                Triple(
                    "To goal",
                    if (stats.goalReached) "Reached!" else "${stats.toGoalKg?.let { unit.formatChange(it) } ?: "—"} $u",
                    when {
                        stats.goalReached -> "now hold the line"
                        eta != null -> "around $eta"
                        else -> "set a pace to see a date"
                    },
                ),
            )
        }
        add(Triple("Lowest", stats.lowest?.let { "${unit.format(it.kg)} $u" } ?: "—", stats.lowest?.let { LocalDate.ofEpochDay(it.epochDay).format(DayFormat) } ?: ""))
        add(Triple("Streak", "${stats.streak} day${if (stats.streak == 1) "" else "s"}", "${stats.count} weigh-ins in all"))
    }
    tiles.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { (label, value, caption) ->
                DbzPanel(modifier = Modifier.weight(1f), corner = 12.dp) {
                    Column(Modifier.padding(10.dp)) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = SaiyanColors.TextDim)
                        Text(value, style = MaterialTheme.typography.titleLarge, color = SaiyanColors.TextHigh, maxLines = 1)
                        Text(caption, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim, maxLines = 1)
                    }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Milestones(stats: WeightStats, unit: WeightUnit) {
    val list = remember(stats, unit) { WeightRules.milestones(stats.points, unit.milestoneKg, stats.losing) }
    if (stats.count < 2) return
    SectionLabel("Milestones")
    DbzPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val step = if (unit == WeightUnit.LB) GameConfig.WEIGHT_MILESTONE_LB else GameConfig.WEIGHT_MILESTONE_KG
            fun amount(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
            val stepText = "${amount(step)} ${unit.label}"
            if (list.isEmpty()) {
                Text(
                    "Every $stepText ${if (stats.losing) "down" else "up"} on the trend gets a mark here. The first one's coming!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SaiyanColors.TextDim,
                )
            }
            list.reversed().forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("★", color = SaiyanColors.Gold, fontSize = 18.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${amount(m.stepsFromStart * step)} ${unit.label} ${if (stats.losing) "down" else "up"} · ${unit.format(m.kg)} ${unit.label}",
                            style = MaterialTheme.typography.titleSmall,
                            color = SaiyanColors.TextHigh,
                        )
                        Text(LocalDate.ofEpochDay(m.epochDay).format(DayFormat), style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                    }
                }
            }
        }
    }
}

@Composable
private fun History(rows: List<WeighInEntity>, unit: WeightUnit, onEdit: (Long) -> Unit) {
    if (rows.isEmpty()) return
    SectionLabel("Weigh-ins")
    var showAll by remember { mutableStateOf(false) }
    val newest = rows.asReversed()
    val shown = if (showAll) newest else newest.take(14)
    DbzPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) {
            shown.forEachIndexed { i, row ->
                val before = newest.getOrNull(i + 1)
                DbzPanel(
                    onClick = { onEdit(row.epochDay) },
                    corner = 10.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(LocalDate.ofEpochDay(row.epochDay).format(DayFormat), style = MaterialTheme.typography.titleSmall, color = SaiyanColors.TextHigh)
                            if (row.note.isNotBlank()) {
                                Text(row.note, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim, maxLines = 2)
                            }
                        }
                        before?.let {
                            Text(
                                unit.formatSigned(row.kg - it.kg),
                                style = MaterialTheme.typography.bodySmall,
                                color = SaiyanColors.TextDim,
                                modifier = Modifier.padding(end = 10.dp),
                            )
                        }
                        Text("${unit.format(row.kg)} ${unit.label}", style = MaterialTheme.typography.titleMedium, color = SaiyanColors.TextHigh)
                    }
                }
            }
            if (newest.size > shown.size || showAll && newest.size > 14) {
                TextButton(onClick = { showAll = !showAll }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (showAll) "Show fewer" else "Show all ${newest.size}", color = SaiyanColors.TextDim)
                }
            }
        }
    }
}

@Composable
private fun LogDialog(
    startDay: Long,
    rows: List<WeighInEntity>,
    unit: WeightUnit,
    lastKg: Double?,
    onDismiss: () -> Unit,
    onSave: (day: Long, kg: Double, note: String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val todayDay = LocalDate.now().toEpochDay()
    var day by remember { mutableLongStateOf(startDay) }
    val existing = rows.firstOrNull { it.epochDay == day }
    var text by remember(day) { mutableStateOf(existing?.let { unit.format(it.kg) } ?: "") }
    var note by remember(day) { mutableStateOf(existing?.note ?: "") }
    val value = WeightRules.parse(text)
    val valid = WeightRules.valid(value, unit)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Edit weigh-in" else "Weigh in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { day -= 1 }) { Text("◀") }
                    Text(
                        when (day) {
                            todayDay -> "Today"
                            todayDay - 1 -> "Yesterday"
                            else -> LocalDate.ofEpochDay(day).format(DayFormat)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { day += 1 }, enabled = day < todayDay) { Text("▶") }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                    label = { Text("Weight (${unit.label})") },
                    placeholder = { lastKg?.let { Text(unit.format(it)) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = text.isNotEmpty() && !valid,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("Big dinner, slept badly, new shoes…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    when {
                        day != todayDay -> "Earlier days go on the chart but don't pay."
                        existing != null -> "Today's reward is already yours."
                        else -> "Same time each day is best: morning, before breakfast."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(day, unit.toKg(value!!), note) }, enabled = valid) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    TextButton(onClick = { onDelete(day) }) { Text("Delete", color = SaiyanColors.Danger) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun GoalDialog(unit: WeightUnit, goalKg: Double?, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var text by remember { mutableStateOf(goalKg?.let { unit.format(it) } ?: "") }
    val value = WeightRules.parse(text)
    val valid = WeightRules.valid(value, unit)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Goal weight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                    label = { Text("Goal (${unit.label})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = text.isNotEmpty() && !valid,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Goku shows how far you've got to go and when you'll get there at your current pace. " +
                        "A healthy pace is about half a percent to one percent of your weight a week.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(unit.toKg(value!!)) }, enabled = valid) { Text("Save") } },
        dismissButton = {
            Row {
                if (goalKg != null) TextButton(onClick = { onSave(null) }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** The weigh-in card on the home screen. */
@Composable
fun WeightHomeCard(onClick: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val rows by app.weightRepository.weighIns.collectAsStateWithLifecycle(initialValue = emptyList())
    val unit by app.weightRepository.unit.collectAsStateWithLifecycle()
    val goalKg by app.weightRepository.goalKg.collectAsStateWithLifecycle()
    val stats = remember(rows, goalKg) { app.weightRepository.statsOf(rows, goalKg) }
    DbzPanel(
        onClick = onClick,
        style = if (stats.loggedToday) PanelStyle.Blue else PanelStyle.Orange,
        watermark = { MentorWatermark(Mentor.GOKU) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MentorPortrait(Mentor.GOKU, Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                TabLabel(if (stats.loggedToday) "Weigh-in · done today" else "Weigh-in")
                Text(
                    stats.latest?.let { latest ->
                        if (stats.loggedToday) {
                            "${unit.format(latest.kg)} ${unit.label} · trend ${unit.format(latest.trendKg)}" +
                                (stats.weekChangeKg?.let { " · ${unit.formatSigned(it)} this week" } ?: "")
                        } else {
                            "Step on the scale and tell Goku. Pays like a Workouts habit."
                        }
                    } ?: "Start tracking your weight with Goku. Pays like a Workouts habit.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 2,
                )
            }
        }
    }
}
