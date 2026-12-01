package com.saiyanhabits.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.mentor
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Shows one habit's reminder if the habit still needs doing today, then queues the next one. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SaiyanApp
        val habitId = inputData.getLong(KEY_HABIT_ID, -1)
        val habit = app.habitRepository.getHabit(habitId)
        if (habit == null || habit.archived || habit.reminderMinutes == null) return Result.success()

        val now = LocalDateTime.now()
        // The phone may have been off: a reminder that comes out hours late is just noise.
        val lateBy = System.currentTimeMillis() - inputData.getLong(KEY_DUE_AT_MILLIS, 0)
        val onTime = lateBy < TimeUnit.HOURS.toMillis(MAX_LATE_HOURS)
        if (onTime && app.habitRepository.needsDoingToday(habit)) {
            Notifications.showHabitReminder(applicationContext, habit)
        }

        // A minute's margin so a job that started a moment early can't pick the same time again.
        app.reminders.scheduleReminder(habit, now.plusMinutes(1), ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        const val KEY_HABIT_ID = "habitId"
        const val KEY_DUE_AT_MILLIS = "dueAtMillis"
        private const val MAX_LATE_HOURS = 3L
    }
}

/**
 * Runs each morning: closes off the days that have ended and, if yesterday
 * was missed and a healing bean could save the streak, says so.
 */
class MorningCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SaiyanApp
        app.habitRepository.syncDays()
        val offer = app.habitRepository.pendingBeanOffer()
        if (offer != null) Notifications.showBeanOffer(applicationContext, offer)
        // A new day: the widget's list and streak move on.
        com.saiyanhabits.widget.WidgetUpdater.update(applicationContext)

        app.reminders.scheduleMorningCheck(
            LocalDateTime.now().plusMinutes(1),
            ExistingWorkPolicy.APPEND_OR_REPLACE,
        )
        return Result.success()
    }
}

/**
 * Runs each evening at the time set in Settings: if anything that counts
 * today is still open, a mentor says so. Then queues tomorrow's.
 */
class EveningNudgeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SaiyanApp
        if (!app.prefs.eveningNudge.value) return Result.success()
        val lateBy = System.currentTimeMillis() - inputData.getLong(KEY_DUE_AT_MILLIS, 0)
        if (lateBy < TimeUnit.HOURS.toMillis(MAX_LATE_HOURS)) {
            val open = app.habitRepository.openToday()
            if (open.isNotEmpty()) {
                // The mentor who trains most of what's left does the nagging.
                val mentor = open.groupingBy { it.mentor }.eachCount().maxByOrNull { it.value }!!.key
                val lines = app.dialogue.all()[mentor]?.evening.orEmpty()
                val day = java.time.LocalDate.now().toEpochDay()
                val line = lines.getOrNull(com.saiyanhabits.domain.ReactionRules.lineIndex(day, mentor, lines.size))
                Notifications.showEveningNudge(applicationContext, mentor, line, open.map { it.name })
            }
        }
        app.reminders.scheduleEveningNudge(
            app.prefs.eveningNudgeMinutes.value,
            LocalDateTime.now().plusMinutes(1),
            ExistingWorkPolicy.APPEND_OR_REPLACE,
        )
        return Result.success()
    }

    companion object {
        const val KEY_DUE_AT_MILLIS = "dueAtMillis"
        private const val MAX_LATE_HOURS = 2L
    }
}

/**
 * A mentor's daily ring. Runs twice a day: once just after midnight to plan who
 * rings and when, and once at that time to ring (if you haven't talked to them
 * yet). Each run queues the next.
 */
class CallRingWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SaiyanApp
        if (!app.prefs.callsRing.value) return Result.success()
        if (inputData.getBoolean(KEY_RING, false)) {
            val lateBy = System.currentTimeMillis() - inputData.getLong(KEY_DUE_AT_MILLIS, 0)
            val name = inputData.getString(KEY_MENTOR)
            val mentor = com.saiyanhabits.domain.Mentor.entries.firstOrNull { it.name == name }
            if (mentor != null && lateBy < TimeUnit.HOURS.toMillis(MAX_LATE_HOURS) && mentor !in app.callRepository.answeredToday()) {
                app.callRepository.markRang(mentor)
                Notifications.showCall(applicationContext, mentor, app.callRepository.ringLine(mentor))
            }
        }
        app.reminders.scheduleNextCall(app.callRepository)
        return Result.success()
    }

    companion object {
        const val KEY_RING = "ring"
        const val KEY_MENTOR = "mentor"
        const val KEY_DUE_AT_MILLIS = "dueAtMillis"
        private const val MAX_LATE_HOURS = 2L
    }
}


/**
 * Piccolo's morning suggestion: at 4 AM, if you haven't meditated today, a
 * notification. Then queues tomorrow's.
 */
class MeditationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SaiyanApp
        val lateBy = System.currentTimeMillis() - inputData.getLong(KEY_DUE_AT_MILLIS, 0)
        if (lateBy < TimeUnit.HOURS.toMillis(MAX_LATE_HOURS) && !app.zeniRepository.paidToday(com.saiyanhabits.ui.games.MEDITATION_ZENI_SOURCE)) {
            val lines = com.saiyanhabits.ui.games.MeditationLines.load(applicationContext)
            Notifications.showMeditation(applicationContext, lines.pick("notify"))
        }
        app.reminders.scheduleMeditation(LocalDateTime.now().plusMinutes(1), ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        const val KEY_DUE_AT_MILLIS = "dueAtMillis"
        private const val MAX_LATE_HOURS = 3L
    }
}
