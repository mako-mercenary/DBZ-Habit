package com.saiyanhabits.ui.kids

import com.saiyanhabits.GameConfig
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.KidMomentEntity
import com.saiyanhabits.domain.Kid
import com.saiyanhabits.domain.KidsBook
import com.saiyanhabits.domain.KidsRules
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.PlayIdea
import com.saiyanhabits.domain.TimeBudget
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.MentorPortrait
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.SectionLabel
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

private enum class KidsTab(val label: String, val playIdea: Boolean = false) {
    TODAY("Today", playIdea = true), RAINY("Rainy day", playIdea = true), PROJECTS("Projects"), MOMENTS("Moments"), DAD("Dad wins");

    companion object {
        /** The tabs on show: the play-idea ones only while they're switched on. */
        val shown: List<KidsTab> get() = entries.filter { !it.playIdea || GameConfig.KIDS_PLAY_IDEAS_OPEN }
    }
}

private fun ages(kids: List<Kid>): List<Int> {
    val now = YearMonth.now()
    return kids.map { it.ageMonths(now.year, now.monthValue) }
}

/** Bulma's corner for the kids and family projects. */
@Composable
fun KidsScreen(onBack: () -> Unit, onOpenTodos: () -> Unit) {
    BackHandler(onBack = onBack)
    val app = LocalContext.current.applicationContext as SaiyanApp
    val book by produceState<KidsBook?>(null) { value = app.kidsRepository.book() }
    val kids by app.prefs.kids.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(KidsTab.shown.first()) }
    var editingKids by remember { mutableStateOf(false) }
    if (editingKids) KidsEditor(kids, onDone = { app.prefs.setKids(it); editingKids = false }, onCancel = { editingKids = false })
    SubScreen(title = "Kids & projects", onBack = onBack) {
        val b = book ?: return@SubScreen
        Row(verticalAlignment = Alignment.CenterVertically) {
            MentorPortrait(Mentor.BULMA, Modifier.size(52.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (!GameConfig.KIDS_PLAY_IDEAS_OPEN) {
                        "Projects to build together, the moments worth keeping, and your wins. Let's get to work."
                    } else {
                        b.intro.getOrNull((LocalDate.now().toEpochDay() % b.intro.size.coerceAtLeast(1)).toInt()) ?: ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
                Text(
                    kids.zip(ages(kids)).joinToString("  ·  ") { (k, a) -> "${k.name}: ${KidsRules.ageLabel(a)}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = SaiyanColors.Gold,
                )
            }
            TextButton(onClick = { editingKids = true }) { Text("Edit") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KidsTab.shown.forEach { t -> FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.label) }) }
        }
        when (tab) {
            KidsTab.TODAY -> TodayIdeas(b, kids)
            KidsTab.RAINY -> RainyDay(b, kids)
            KidsTab.PROJECTS -> Projects(b, onOpenTodos)
            KidsTab.MOMENTS -> Moments(b, kids)
            KidsTab.DAD -> DadWins(b)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun IdeaCard(idea: PlayIdea, who: String?, footer: @Composable () -> Unit = {}) {
    DbzPanel(style = PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            who?.let { TabLabel(it) }
            Text(idea.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(
                "${idea.minutes} min  ·  ${idea.placeLabel}  ·  ${idea.messLabel}  ·  ${if (idea.energy == "active") "Burns energy" else "Calm"}",
                style = MaterialTheme.typography.bodySmall,
                color = SaiyanColors.Gold,
            )
            Text(idea.how, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            footer()
        }
    }
}

/** One idea per child for today, with a shuffle. */
@Composable
private fun TodayIdeas(book: KidsBook, kids: List<Kid>) {
    val today = LocalDate.now().toEpochDay()
    val ageList = ages(kids)
    kids.forEachIndexed { i, kid ->
        var skip by remember(i) { mutableIntStateOf(0) }
        val idea = KidsRules.ideaOfDay(book.ideas, ageList[i], today, i, skip)
        if (idea == null) {
            Text("No ideas for ${kid.name}'s age yet.", color = SaiyanColors.TextDim)
        } else {
            IdeaCard(idea, "For ${kid.name} (${KidsRules.ageLabel(ageList[i])})") {
                TextButton(onClick = { skip++ }) { Text("Another idea") }
            }
        }
    }
    Text(
        "Ideas for under-3s never need small parts. Rule of thumb: if it fits through a toilet-roll tube, it's too small. Always supervise water play.",
        style = MaterialTheme.typography.bodySmall,
        color = SaiyanColors.TextDim,
    )
}

/** Indoors, right now: pick energy, time and who's playing; Bulma picks an idea. */
@Composable
private fun RainyDay(book: KidsBook, kids: List<Kid>) {
    var active by remember { mutableStateOf(true) }
    var time by remember { mutableStateOf(TimeBudget.SHORT) }
    var who by remember { mutableStateOf<Int?>(null) }
    var idea by remember { mutableStateOf<PlayIdea?>(null) }
    var tried by remember { mutableStateOf(false) }
    val ageList = ages(kids)
    Text("Stuck indoors? Tell Bulma what you've got.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
    TabLabel("Energy")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = active, onClick = { active = true }, label = { Text("Burn it off") })
        FilterChip(selected = !active, onClick = { active = false }, label = { Text("Calm it down") })
    }
    TabLabel("Time")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TimeBudget.entries.forEach { t -> FilterChip(selected = time == t, onClick = { time = t }, label = { Text(t.label) }) }
    }
    TabLabel("Who's playing")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = who == null, onClick = { who = null }, label = { Text("Both") })
        kids.forEachIndexed { i, k -> FilterChip(selected = who == i, onClick = { who = i }, label = { Text(k.name) }) }
    }
    DbzPrimaryButton(
        onClick = {
            val forAges = who?.let { listOf(ageList[it]) } ?: ageList
            idea = KidsRules.rainyDay(book.ideas, forAges, active, time, Random(System.nanoTime()), not = idea?.id)
            tried = true
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (idea == null) "Rescue me, Bulma" else "Something else") }
    idea?.let { IdeaCard(it, null) }
    if (tried && idea == null) Text("Nothing fits all of that. Try more time, or the other energy.", color = SaiyanColors.TextDim)
}

/** Family projects: Bulma's ideas to start, and the ones under way (to-dos tagged to her). */
@Composable
private fun Projects(book: KidsBook, onOpenTodos: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val scope = rememberCoroutineScope()
    val todos by app.kidsRepository.projects.collectAsStateWithLifecycle(initialValue = emptyList())
    val going = todos.filter { it.mentor == Mentor.BULMA && !it.done }
    SectionLabel("Under way")
    if (going.isEmpty()) Text("No projects yet. Start one below.", color = SaiyanColors.TextDim)
    going.forEach { t ->
        DbzPanel(style = PanelStyle.Blue, onClick = onOpenTodos, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                if (t.steps.isNotEmpty()) {
                    LinearProgressIndicator(progress = { t.stepsDone / t.steps.size.toFloat() }, modifier = Modifier.fillMaxWidth())
                    Text("${t.stepsDone} of ${t.steps.size} steps", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.Gold)
                    t.steps.firstOrNull { !it.done }?.let { Text("Next: ${it.text}", style = MaterialTheme.typography.bodySmall, color = Color.White) }
                }
            }
        }
    }
    Text("Projects live on your to-do list, tagged to Bulma: tick the steps off there.", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
    SectionLabel("Bulma's project ideas")
    book.projects.forEach { p ->
        val started = going.any { it.title == p.title }
        DbzPanel(style = PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(p.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(p.steps.joinToString("  →  "), style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                if (started) {
                    Text("Under way", color = SaiyanColors.Gold, style = MaterialTheme.typography.bodySmall)
                } else {
                    TextButton(onClick = { scope.launch { app.kidsRepository.startProject(p) } }) { Text("Start this project") }
                }
            }
        }
    }
}

private val MomentDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())

/** The kid moments journal: quick notes, a prompt from Bulma, an optional photo. */
@Composable
private fun Moments(book: KidsBook, kids: List<Kid>) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val scope = rememberCoroutineScope()
    val moments by app.kidsRepository.moments.collectAsStateWithLifecycle(initialValue = emptyList())
    var text by remember { mutableStateOf("") }
    var who by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var deleting by remember { mutableStateOf<KidMomentEntity?>(null) }
    val today = LocalDate.now().toEpochDay()
    val prompt = book.momentPrompts.getOrNull((today % book.momentPrompts.size.coerceAtLeast(1)).toInt()) ?: ""
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) photo = uri }
    Text("Bulma asks: $prompt", style = MaterialTheme.typography.titleSmall, color = SaiyanColors.Gold)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = who == "", onClick = { who = "" }, label = { Text("Both") })
        kids.forEach { k -> FilterChip(selected = who == k.name, onClick = { who = k.name }, label = { Text(k.name) }) }
    }
    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("What happened?") }, minLines = 2, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DbzSecondaryButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(if (photo == null) "Add a photo" else "Photo added ✓")
        }
        DbzPrimaryButton(
            onClick = {
                val t = text
                val p = photo
                val k = who
                text = ""
                photo = null
                scope.launch { app.kidsRepository.addMoment(k, t, p) }
            },
            enabled = text.isNotBlank(),
            modifier = Modifier.weight(1f),
        ) { Text("Save moment") }
    }
    Text("Photos stay on this phone (they aren't in the data export).", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
    moments.forEach { m ->
        DbzPanel(style = PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    LocalDate.ofEpochDay(m.epochDay).format(MomentDate) + (if (m.kid.isNotEmpty()) "  ·  ${m.kid}" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = SaiyanColors.Gold,
                )
                if (m.photo.isNotEmpty()) MomentPhoto(m.photo)
                Text(m.text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { deleting = m }) { Text("Delete") }
                }
            }
        }
    }
    deleting?.let { m ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this moment?") },
            text = { Text("It can't be brought back.") },
            confirmButton = { TextButton(onClick = { deleting = null; scope.launch { app.kidsRepository.deleteMoment(m) } }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun MomentPhoto(name: String) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val image by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(app.kidsRepository.photoFile(name).path, opts)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }
    image?.let {
        Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(10.dp)))
    }
}

/** Dad-win habits: everyday habits with the boys, added with one tap; they count like any other habit. */
@Composable
private fun DadWins(book: KidsBook) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    val have by produceState(emptySet<String>(), refresh) { value = app.kidsRepository.habitNames() }
    Text(
        "Small daily wins with the boys. Add any as a habit: they count towards your streak and power like the rest, trained by Bulma.",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White,
    )
    book.dadWins.forEach { w ->
        val added = w.name.lowercase() in have
        DbzPanel(style = if (added) PanelStyle.Selected else PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(w.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(w.detail, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                }
                if (added) {
                    Text("Added", color = SaiyanColors.Gold)
                } else {
                    TextButton(onClick = { scope.launch { app.kidsRepository.addDadWin(w.name); refresh++ } }) { Text("Add") }
                }
            }
        }
    }
}

/** Names and birth months for the boys, so the ideas grow with them. */
@Composable
private fun KidsEditor(kids: List<Kid>, onDone: (List<Kid>) -> Unit, onCancel: () -> Unit) {
    var edited by remember { mutableStateOf(kids) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Your boys") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Name and birth month (MM/YYYY). Ideas follow their ages.", style = MaterialTheme.typography.bodySmall)
                edited.forEachIndexed { i, k ->
                    var born by remember(i) { mutableStateOf("%02d/%d".format(k.birthMonth, k.birthYear)) }
                    OutlinedTextField(value = k.name, onValueChange = { v -> edited = edited.toMutableList().also { it[i] = k.copy(name = v) } }, label = { Text("Name") })
                    OutlinedTextField(
                        value = born,
                        onValueChange = { v ->
                            born = v
                            val bits = v.split("/")
                            val m = bits.getOrNull(0)?.trim()?.toIntOrNull()
                            val y = bits.getOrNull(1)?.trim()?.toIntOrNull()
                            if (m != null && y != null && m in 1..12 && y in 2000..2100) edited = edited.toMutableList().also { it[i] = k.copy(birthMonth = m, birthYear = y) }
                        },
                        label = { Text("Born (MM/YYYY)") },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(edited.filter { it.name.isNotBlank() }) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** On the home screen: today's play idea for each boy. */
@Composable
fun KidsHomeCard(onClick: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val book by produceState<KidsBook?>(null) { value = app.kidsRepository.book() }
    val kids by app.prefs.kids.collectAsStateWithLifecycle()
    val b = book ?: return
    val today = LocalDate.now().toEpochDay()
    val ageList = ages(kids)
    DbzPanel(onClick = onClick, style = PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MentorPortrait(Mentor.BULMA, Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (GameConfig.KIDS_PLAY_IDEAS_OPEN) {
                    TabLabel("Play ideas")
                    kids.forEachIndexed { i, k ->
                        KidsRules.ideaOfDay(b.ideas, ageList[i], today, i)?.let { idea ->
                            Text("${k.name}: ${idea.title} (${idea.minutes} min)", style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1)
                        }
                    }
                } else {
                    TabLabel("Kids & projects")
                    Text("Projects, moments and wins with the kids.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
        }
    }
}
