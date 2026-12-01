package com.saiyanhabits.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.saiyanhabits.domain.HabitCategory
import com.saiyanhabits.domain.KidsBook
import com.saiyanhabits.domain.KidsParser
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.ProjectIdea
import com.saiyanhabits.domain.WeekSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/**
 * Bulma's kids and projects corner: play ideas, family projects (to-dos
 * tagged to Bulma), the kid moments journal, and dad-win habits.
 */
class KidsRepository(
    context: Context,
    private val db: AppDatabase,
    private val todos: TodoRepository,
    private val habits: HabitRepository,
    private val reminders: com.saiyanhabits.reminders.ReminderScheduler,
    private val today: () -> LocalDate = LocalDate::now,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val appContext = context.applicationContext
    private val lock = Mutex()
    private var cached: KidsBook? = null

    suspend fun book(): KidsBook = lock.withLock {
        cached ?: withContext(Dispatchers.IO) {
            try {
                KidsParser.parse(appContext.assets.open("dialogue/bulma_kids.json").bufferedReader().use { it.readText() })
            } catch (e: Exception) {
                Log.e("Kids", "Could not read bulma_kids.json: ${e.message}")
                KidsBook(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
            }
        }.also { cached = it }
    }

    val moments: Flow<List<KidMomentEntity>> = db.kidMomentDao().observeAll()

    /** Saves a moment, copying the photo (if any) into the app's own files, scaled down. */
    suspend fun addMoment(kid: String, text: String, photo: Uri?) = withContext(Dispatchers.IO) {
        val stamp = nowMillis()
        val file = photo?.let { savePhoto(it, stamp) }.orEmpty()
        db.kidMomentDao().insert(KidMomentEntity(0, today().toEpochDay(), kid, text.trim(), file, stamp))
    }

    suspend fun deleteMoment(moment: KidMomentEntity) = withContext(Dispatchers.IO) {
        if (moment.photo.isNotEmpty()) File(appContext.filesDir, moment.photo).delete()
        db.kidMomentDao().delete(moment.id)
    }

    fun photoFile(name: String): File = File(appContext.filesDir, name)

    private fun savePhoto(uri: Uri, stamp: Long): String? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        val bitmap = appContext.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("unreadable")
        val name = "moments/$stamp.jpg"
        val out = File(appContext.filesDir, name)
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    } catch (e: Exception) {
        Log.w("Kids", "Could not keep the photo: ${e.message}")
        null
    }

    /** Projects: open to-dos tagged to Bulma. */
    val projects: Flow<List<com.saiyanhabits.domain.Todo>> = todos.todos

    suspend fun startProject(idea: ProjectIdea) = todos.save(null, idea.title, null, Mentor.BULMA, idea.steps)

    /** Names of active habits, to show which dad wins are already set up. */
    suspend fun habitNames(): Set<String> = habits.getActiveHabits().map { it.name.lowercase() }.toSet()

    /** Adds a dad-win habit: an everyday habit with Bulma, easy difficulty. */
    suspend fun addDadWin(name: String) {
        val habit = HabitEntity(
            name = name,
            category = HabitCategory.PROJECTS,
            difficulty = 1,
            scheduleDays = WeekSchedule.EVERY_DAY,
            createdAtEpochDay = today().toEpochDay(),
        )
        val id = habits.saveHabit(habit)
        reminders.onHabitSaved(habit.copy(id = id))
    }
}
