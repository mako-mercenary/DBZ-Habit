package com.saiyanhabits.ui.todo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanhabits.GameConfig
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.Todo
import com.saiyanhabits.domain.TodoGroup
import com.saiyanhabits.domain.TodoRules
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.MentorPortrait
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.SectionLabel
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DueFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

private fun dueLabel(day: Long, today: Long): String = when (day - today) {
    0L -> "Due today"
    1L -> "Due tomorrow"
    -1L -> "Due yesterday"
    else -> "Due " + LocalDate.ofEpochDay(day).format(DueFormat)
}

/** The to-do list: open to-dos by when they're due, each with its steps; finished ones below. */
@Composable
fun TodoScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val repo = (context.applicationContext as SaiyanApp).todoRepository
    val todos by repo.todos.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val today = LocalDate.now().toEpochDay()
    var editing by remember { mutableStateOf<Todo?>(null) }
    var adding by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<Long?>(null) }
    var showDone by remember { mutableStateOf(false) }

    fun finish(todo: Todo, done: Boolean) {
        scope.launch {
            val z = repo.setDone(todo, done)
            if (z > 0) android.widget.Toast.makeText(context, "Done! +$z Zeni", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    if (adding || editing != null) {
        TodoEditor(
            todo = editing,
            onCancel = { adding = false; editing = null },
            onSave = { title, due, mentor, steps ->
                val id = editing?.id
                adding = false
                editing = null
                scope.launch { repo.save(id, title, due, mentor, steps) }
            },
            onDelete = editing?.let { t -> { editing = null; scope.launch { repo.delete(t) } } },
        )
        return
    }

    SubScreen(title = "To-do list", onBack = onBack) {
        Text(
            "One-off jobs, with a due day and steps if you want them. Each one finished: +${GameConfig.ZENI_PER_TODO} Zeni.",
            style = MaterialTheme.typography.bodyMedium,
            color = SaiyanColors.TextDim,
        )
        DbzPrimaryButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Add a to-do") }
        val groups = TodoRules.arrange(todos, today)
        if (groups.isEmpty()) {
            Text("Nothing on the list. Enjoy it, or add something.", color = SaiyanColors.TextDim)
        }
        groups.forEach { (group, list) ->
            SectionLabel(group.label)
            list.forEach { t ->
                TodoRow(
                    todo = t,
                    today = today,
                    overdue = group == TodoGroup.OVERDUE,
                    expanded = expanded == t.id,
                    onExpand = { expanded = if (expanded == t.id) null else t.id },
                    onDone = { finish(t, true) },
                    onStep = { s -> scope.launch { repo.toggleStep(s) } },
                    onEdit = { editing = t },
                )
            }
        }
        val done = todos.filter { it.done }.sortedByDescending { it.doneAtMillis }
        if (done.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { showDone = !showDone }) { Text(if (showDone) "Hide finished (${done.size})" else "Show finished (${done.size})") }
            if (showDone) {
                done.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().toggleable(value = true, onValueChange = { finish(t, false) })) {
                        Checkbox(checked = true, onCheckedChange = null)
                        Text(t.title, textDecoration = TextDecoration.LineThrough, color = SaiyanColors.TextDim, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                DbzSecondaryButton(onClick = { scope.launch { repo.clearDone() } }, modifier = Modifier.fillMaxWidth()) { Text("Clear finished") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TodoRow(
    todo: Todo,
    today: Long,
    overdue: Boolean,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDone: () -> Unit,
    onStep: (com.saiyanhabits.domain.TodoStep) -> Unit,
    onEdit: () -> Unit,
) {
    DbzPanel(style = if (overdue) PanelStyle.Orange else PanelStyle.Blue, onClick = onExpand, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = false, onCheckedChange = { onDone() })
                todo.mentor?.let { MentorPortrait(it, Modifier.size(30.dp)); Spacer(Modifier.width(8.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(todo.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    val bits = listOfNotNull(
                        todo.dueEpochDay?.let { dueLabel(it, today) },
                        if (todo.steps.isNotEmpty()) "${todo.stepsDone}/${todo.steps.size} steps" else null,
                        todo.mentor?.let { "with ${it.displayName}" },
                    )
                    if (bits.isNotEmpty()) {
                        Text(bits.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = if (overdue) SaiyanColors.Danger else SaiyanColors.Gold)
                    }
                }
            }
            if (expanded) {
                todo.steps.forEach { s ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp).toggleable(value = s.done, onValueChange = { onStep(s) }),
                    ) {
                        Checkbox(checked = s.done, onCheckedChange = null)
                        Text(
                            s.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (s.done) SaiyanColors.TextDim else Color.White,
                            textDecoration = if (s.done) TextDecoration.LineThrough else null,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onEdit) { Text("Edit") }
                    TextButton(onClick = onDone) { Text("Done") }
                }
            }
        }
    }
}

/** Adding or changing a to-do: title, optional due day, optional mentor, optional steps (one per line). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoEditor(
    todo: Todo?,
    onCancel: () -> Unit,
    onSave: (String, Long?, Mentor?, List<String>) -> Unit,
    onDelete: (() -> Unit)?,
) {
    BackHandler(onBack = onCancel)
    var title by remember { mutableStateOf(todo?.title.orEmpty()) }
    var due by remember { mutableStateOf(todo?.dueEpochDay) }
    var mentor by remember { mutableStateOf(todo?.mentor) }
    var steps by remember { mutableStateOf(todo?.steps?.joinToString("\n") { it.text }.orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    val today = LocalDate.now().toEpochDay()
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (due ?: today) * 86_400_000L,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { due = java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
    SubScreen(title = if (todo == null) "New to-do" else "Edit to-do", onBack = onCancel) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("What needs doing?") }, modifier = Modifier.fillMaxWidth())
        TabLabel("Due")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = due == null, onClick = { due = null }, label = { Text("No date") })
            FilterChip(selected = due == today, onClick = { due = today }, label = { Text("Today") })
            FilterChip(selected = due == today + 1, onClick = { due = today + 1 }, label = { Text("Tomorrow") })
            FilterChip(
                selected = due != null && due!! > today + 1 || (due != null && due!! < today),
                onClick = { picking = true },
                label = { Text(due?.takeIf { it > today + 1 || it < today }?.let { LocalDate.ofEpochDay(it).format(DueFormat) } ?: "Pick…") },
            )
        }
        TabLabel("Mentor (optional)")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = mentor == null, onClick = { mentor = null }, label = { Text("None") })
            Mentor.entries.forEach { m ->
                MentorPortrait(
                    m,
                    Modifier
                        .size(if (mentor == m) 40.dp else 32.dp)
                        .clickable { mentor = if (mentor == m) null else m },
                )
            }
        }
        mentor?.let { Text("Tagged to ${it.displayName}.", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim) }
        TabLabel("Steps (optional)")
        OutlinedTextField(
            value = steps,
            onValueChange = { steps = it },
            label = { Text("One step per line") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        DbzPrimaryButton(
            onClick = { onSave(title, due, mentor, TodoRules.stepsFrom(steps)) },
            enabled = title.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save") }
        if (onDelete != null) {
            DbzSecondaryButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) { Text("Delete") }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** On the home screen: what's due today and overdue, or how many are open. */
@Composable
fun TodoHomeCard(onClick: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val todos by app.todoRepository.todos.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val today = LocalDate.now().toEpochDay()
    val due = TodoRules.dueNow(todos, today)
    val open = todos.count { !it.done }
    DbzPanel(onClick = onClick, style = if (due.isNotEmpty()) PanelStyle.Orange else PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            TabLabel(if (due.isEmpty()) "To-do" else "To-do · ${due.size} due")
            if (due.isEmpty()) {
                Text(
                    if (open == 0) "Nothing on the list. Tap to add a job." else "$open open, nothing due today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
            }
            due.take(3).forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = false, onCheckedChange = { scope.launch { app.todoRepository.setDone(t, true) } })
                    Text(
                        t.title + if (t.dueEpochDay != null && t.dueEpochDay < today) "  (overdue)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
            if (due.size > 3) Text("and ${due.size - 3} more", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
        }
    }
}
