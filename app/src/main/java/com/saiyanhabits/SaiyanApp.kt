package com.saiyanhabits

import android.app.Application
import com.saiyanhabits.art.ArtRepository
import com.saiyanhabits.chamber.TimeChamber
import com.saiyanhabits.data.AppDatabase
import com.saiyanhabits.data.BackupRepository
import com.saiyanhabits.data.BondRepository
import com.saiyanhabits.data.DialogueRepository
import com.saiyanhabits.data.HabitRepository
import com.saiyanhabits.data.HistoryRepository
import com.saiyanhabits.data.QuestRepository
import com.saiyanhabits.data.StoryRepository
import com.saiyanhabits.data.WishRepository
import com.saiyanhabits.reminders.Notifications
import com.saiyanhabits.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

private const val WIDGET_REFRESH_DELAY_MILLIS = 300L

class SaiyanApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.create(this) }

    val habitRepository: HabitRepository by lazy { HabitRepository(database) }

    val questRepository: QuestRepository by lazy { QuestRepository(database) }

    val bondRepository: BondRepository by lazy { BondRepository(database) }

    val historyRepository: HistoryRepository by lazy { HistoryRepository(this, database) }

    val gameRepository: com.saiyanhabits.data.GameRepository by lazy { com.saiyanhabits.data.GameRepository(database) }

    val achievementRepository: com.saiyanhabits.data.AchievementRepository by lazy {
        com.saiyanhabits.data.AchievementRepository(this, database, habitRepository)
    }

    val dialogue: DialogueRepository by lazy { DialogueRepository(this) }

    val journalRepository: com.saiyanhabits.data.JournalRepository by lazy {
        com.saiyanhabits.data.JournalRepository(this, database)
    }

    val routineRepository: com.saiyanhabits.data.RoutineRepository by lazy {
        com.saiyanhabits.data.RoutineRepository(database)
    }

    val cardRepository: com.saiyanhabits.data.CardRepository by lazy {
        com.saiyanhabits.data.CardRepository(this, database, habitRepository)
    }

    val zeniRepository: com.saiyanhabits.data.ZeniRepository by lazy { com.saiyanhabits.data.ZeniRepository(database) }
    val shopRepository: com.saiyanhabits.data.ShopRepository by lazy {
        com.saiyanhabits.data.ShopRepository(this, database, cardRepository, zeniRepository)
    }
    val tournamentRepository: com.saiyanhabits.data.TournamentRepository by lazy {
        com.saiyanhabits.data.TournamentRepository(this, database, cardRepository, zeniRepository)
    }
    val todoRepository: com.saiyanhabits.data.TodoRepository by lazy { com.saiyanhabits.data.TodoRepository(database) }
    val kidsRepository: com.saiyanhabits.data.KidsRepository by lazy {
        com.saiyanhabits.data.KidsRepository(this, database, todoRepository, habitRepository, reminders)
    }
    val bookRepository: com.saiyanhabits.data.BookRepository by lazy {
        com.saiyanhabits.data.BookRepository(this, database, zeniRepository)
    }
    val weightRepository: com.saiyanhabits.data.WeightRepository by lazy {
        com.saiyanhabits.data.WeightRepository(this, database, zeniRepository)
    }
    val music: com.saiyanhabits.data.MusicPlayer by lazy {
        com.saiyanhabits.data.MusicPlayer(this, kotlinx.coroutines.MainScope(), prefs, shopRepository)
    }

    val callRepository: com.saiyanhabits.data.CallRepository by lazy {
        com.saiyanhabits.data.CallRepository(this, database, habitRepository, journalRepository)
    }

    val storyRepository: StoryRepository by lazy { StoryRepository(this) }

    val wishRepository: WishRepository by lazy { WishRepository(database) }

    val art: ArtRepository by lazy { ArtRepository(this) }

    val backupRepository: BackupRepository by lazy { BackupRepository(this, database) }

    val reminders: ReminderScheduler by lazy { ReminderScheduler(this) }

    val prefs: com.saiyanhabits.data.AppPrefs by lazy { com.saiyanhabits.data.AppPrefs(this) }

    val sounds: com.saiyanhabits.sound.SoundPlayer by lazy { com.saiyanhabits.sound.SoundPlayer(this, prefs.sound) }

    val timeChamber: TimeChamber by lazy { TimeChamber(this, habitRepository, questRepository) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannels(this)
        // Load the sound effects now, so the first one is ready when it's needed.
        appScope.launch { sounds }
        appScope.launch {
            habitRepository.syncDays()
            reminders.ensureScheduled(habitRepository.getActiveHabits())
            reminders.updateEveningNudge(prefs.eveningNudge.value, prefs.eveningNudgeMinutes.value, replace = false)
            timeChamber.restore()
            reminders.scheduleNextCall(callRepository)
            reminders.scheduleMeditation(java.time.LocalDateTime.now(), androidx.work.ExistingWorkPolicy.KEEP)
            // One-time fixes the owner asked for: a fresh go at today's tournament entries and daily challenger, and a second gift.
            if (zeniRepository.payOnce(com.saiyanhabits.GameConfig.ZENI_SECOND_GIFT, "GIFT_2", "Gift and a fresh start")) {
                val day = java.time.LocalDate.now().toEpochDay()
                database.tournamentDao().deleteOn(day)
                database.cardDao().deleteMatchesOn(day)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(
                        this@SaiyanApp,
                        "+${com.saiyanhabits.GameConfig.ZENI_SECOND_GIFT} Zeni! Today's tournament entries and challenger are reset.",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
            }
            // A one-time gift.
            if (zeniRepository.payOnce(com.saiyanhabits.GameConfig.ZENI_WELCOME_GIFT, "GIFT", "Welcome gift")) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(this@SaiyanApp, "A gift: +${com.saiyanhabits.GameConfig.ZENI_WELCOME_GIFT} Zeni!", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
        // Keep the home-screen widget in step with the app.
        appScope.launch {
            @OptIn(kotlinx.coroutines.FlowPreview::class)
            database.achievementDao().observeWidgetChanges()
                .debounce(WIDGET_REFRESH_DELAY_MILLIS)
                .collect { com.saiyanhabits.widget.WidgetUpdater.update(this@SaiyanApp) }
        }
    }
}
