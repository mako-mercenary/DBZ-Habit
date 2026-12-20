package com.saiyanhabits.ui.settings

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.selection.toggleable

import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.DbzPanel
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.saiyanhabits.GameConfig
import com.saiyanhabits.data.WishEntity
import com.saiyanhabits.data.WishRepository
import com.saiyanhabits.reminders.Notifications
import com.saiyanhabits.ui.components.SectionLabel
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val MAX_WISH_LENGTH = 120
private val GrantedDate = DateTimeFormatter.ofPattern("MMM d, yyyy")

class WishesViewModel(private val repository: WishRepository) : ViewModel() {

    /** Every wish: those still waiting first, then the granted ones. */
    val wishes: StateFlow<List<WishEntity>> = repository.wishes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(text: String) {
        viewModelScope.launch { repository.addWish(text) }
    }

    fun remove(id: Long) {
        viewModelScope.launch { repository.removeWish(id) }
    }

    fun grant(id: Long) {
        viewModelScope.launch { repository.grantWish(id) }
    }
}

@Composable
fun SettingsScreen(
    wishes: List<WishEntity>,
    onAddWish: (String) -> Unit,
    onRemoveWish: (Long) -> Unit,
    onOpenArt: () -> Unit,
    data: DataUiState,
    onExport: (android.net.Uri) -> Unit,
    onImport: (android.net.Uri) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    nudgeOn: Boolean,
    nudgeMinutes: Int,
    onNudge: (Boolean) -> Unit,
    onNudgeTime: (Int) -> Unit,
    soundOn: Boolean,
    onSound: (Boolean) -> Unit,
    callsOn: Boolean,
    onCalls: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val waiting = wishes.filter { it.grantedAtEpochDay == null }
    val granted = wishes.filter { it.grantedAtEpochDay != null }
    var draft by rememberSaveable { mutableStateOf("") }

    SubScreen(title = "Settings", onBack = onBack) {
        SectionLabel("Wishes")
        Text(
            "Write down real-life rewards you'd like. Collect ${GameConfig.WISH_ORBS_NEEDED} Dragon Balls, one per " +
                "perfect week, then summon the dragon from the home screen and claim one.",
            style = MaterialTheme.typography.bodyMedium,
            color = SaiyanColors.TextDim,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(MAX_WISH_LENGTH) },
                placeholder = { Text("e.g. A weekend away") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            DbzPrimaryButton(
                onClick = {
                    onAddWish(draft)
                    draft = ""
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier.height(52.dp),
            ) { Text("Add") }
        }
        if (waiting.isEmpty()) {
            Text("No wishes waiting yet.", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
        }
        waiting.forEach { wish ->
            WishRow(text = wish.text, detail = null) {
                TextButton(onClick = { onRemoveWish(wish.id) }) { Text("Remove", color = SaiyanColors.TextDim) }
            }
        }
        if (granted.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            SectionLabel("Granted")
            granted.forEach { wish ->
                WishRow(
                    text = wish.text,
                    detail = wish.grantedAtEpochDay?.let { "Granted ${LocalDate.ofEpochDay(it).format(GrantedDate)}" },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionLabel("Art")
        Text(
            "Use your own pictures for the mentors, bosses, your portrait and more.",
            style = MaterialTheme.typography.bodyMedium,
            color = SaiyanColors.TextDim,
        )
        DbzSecondaryButton(onClick = onOpenArt, modifier = Modifier.fillMaxWidth()) { Text("Choose images") }

        Spacer(Modifier.height(12.dp))
        SectionLabel("Extras")
        EveningNudgeRow(nudgeOn, nudgeMinutes, onNudge, onNudgeTime)
        SwitchRow(
            title = "Mentor calls ring",
            detail = "Once a day, one mentor rings. Pick up within the hour for extra bond XP.",
            checked = callsOn,
            onChange = onCalls,
        )
        SwitchRow(
            title = "Sound effects",
            detail = "Check-offs, boss hits, transformations and more.",
            checked = soundOn,
            onChange = onSound,
        )

        Spacer(Modifier.height(12.dp))
        MusicSettingsSection()

        Spacer(Modifier.height(12.dp))
        DataSection(data, onExport, onImport, onConfirmImport, onCancelImport)

        Spacer(Modifier.height(12.dp))
        NotificationSettings()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WishRow(text: String, detail: String?, trailing: @Composable () -> Unit = {}) {
    DbzPanel(
        style = PanelStyle.Blue,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Text(text, style = MaterialTheme.typography.titleSmall)
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                }
            }
            trailing()
        }
    }
}

@Composable
private fun NotificationSettings() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Notifications.areEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        // The answer may have changed while the system settings were open.
        allowed = Notifications.areEnabled(context)
        onPauseOrDispose { }
    }
    SectionLabel("Notifications")
    Text(
        if (allowed) {
            "Notifications are on. Habit reminders, the morning streak check and the time chamber " +
                "can each be turned off separately in your phone's settings."
        } else {
            "Notifications are off for Saiyan Habits, so reminders, the morning streak check and the " +
                "time chamber alert can't show."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (allowed) SaiyanColors.TextDim else SaiyanColors.Danger,
    )
    DbzSecondaryButton(
        onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Open notification settings") }
}

@Composable
private fun EveningNudgeRow(on: Boolean, minutes: Int, onToggle: (Boolean) -> Unit, onTime: (Int) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    SwitchRow(
        title = "Evening nudge",
        detail = if (on) {
            "At ${com.saiyanhabits.ui.habits.formatReminderTime(minutes)}, if today's training isn't finished, " +
                "a mentor tells you what's left."
        } else {
            "Off."
        },
        checked = on,
        onChange = onToggle,
        trailing = if (on) {
            { androidx.compose.material3.TextButton(onClick = { picking = true }) { Text("Change time", color = SaiyanColors.Orange) } }
        } else {
            null
        },
    )
    if (picking) {
        com.saiyanhabits.ui.habits.ReminderTimeDialog(
            initialMinutes = minutes,
            onConfirm = {
                onTime(it)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

/** A setting that is on or off; the whole row flips it. */
@Composable
private fun SwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    DbzPanel(style = PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .settingToggle(checked, onChange)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                }
                androidx.compose.material3.Switch(checked = checked, onCheckedChange = null, modifier = Modifier.padding(start = 12.dp))
            }
            if (trailing != null) Box(Modifier.padding(start = 6.dp, bottom = 4.dp)) { trailing() }
        }
    }
}

private fun Modifier.settingToggle(checked: Boolean, onChange: (Boolean) -> Unit): Modifier =
    this.then(
        Modifier.toggleable(
            value = checked,
            role = androidx.compose.ui.semantics.Role.Switch,
            onValueChange = onChange,
        ),
    )

/**
 * Background music outside the games: on or off, its volume, and the songs for
 * the main menu and the shop, from the songs you own. One song repeats;
 * several play in turn.
 */
@Composable
private fun MusicSettingsSection() {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.saiyanhabits.SaiyanApp
    val settings by app.prefs.music.collectAsStateWithLifecycle()
    val owned by app.shopRepository.ownedSongs.collectAsStateWithLifecycle(initialValue = emptyList())
    var picking by remember { mutableStateOf<String?>(null) }
    SectionLabel("Music")
    SwitchRow(
        title = "Background music",
        detail = "Plays outside the games. Pick one song to repeat it, or several to play them in turn.",
        checked = settings.on,
        onChange = { on ->
            // Switching on with nothing picked starts with the first song you own.
            val menu = if (on && settings.menuSongs.isEmpty()) owned.take(1).map { it.file } else settings.menuSongs
            app.prefs.setMusic(settings.copy(on = on, menuSongs = menu))
        },
    )
    if (settings.on) {
        DbzPanel(style = PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Volume", style = MaterialTheme.typography.titleMedium)
                androidx.compose.material3.Slider(
                    value = settings.volume,
                    onValueChange = { app.prefs.setMusic(settings.copy(volume = it)) },
                    valueRange = 0.05f..1f,
                )
                fun names(files: List<String>) = owned.filter { it.file in files }.joinToString(", ") { it.title }
                Text("Main menu", style = MaterialTheme.typography.titleMedium)
                Text(names(settings.menuSongs).ifEmpty { "No songs picked" }, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                TextButton(onClick = { picking = "menu" }) { Text("Choose songs") }
                if (com.saiyanhabits.GameConfig.SHOP_OPEN) {
                    Text("Shop", style = MaterialTheme.typography.titleMedium)
                    Text(names(settings.shopSongs).ifEmpty { "Same as the main menu" }, style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                    TextButton(onClick = { picking = "shop" }) { Text("Choose songs") }
                }
            }
        }
    }
    picking?.let { which ->
        val start = if (which == "menu") settings.menuSongs else settings.shopSongs
        var chosen by remember(which) { mutableStateOf(start.toSet()) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { picking = null },
            title = { Text(if (which == "menu") "Main menu music" else "Shop music") },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    if (which == "shop") Text("Pick none to use the main menu's songs.", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                    owned.forEach { song ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(value = song.file in chosen, onValueChange = { on -> chosen = if (on) chosen + song.file else chosen - song.file }),
                        ) {
                            androidx.compose.material3.Checkbox(checked = song.file in chosen, onCheckedChange = null)
                            Text(song.title, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    if (com.saiyanhabits.GameConfig.SHOP_OPEN) Text("More songs are in the shop.", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // Keep the order of the song list.
                    val files = owned.map { it.file }.filter { it in chosen }
                    app.prefs.setMusic(if (which == "menu") settings.copy(menuSongs = files) else settings.copy(shopSongs = files))
                    picking = null
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } },
        )
    }
}
