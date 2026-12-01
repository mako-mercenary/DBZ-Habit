package com.saiyanhabits.data

import androidx.room.withTransaction
import com.saiyanhabits.GameConfig
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.Todo
import com.saiyanhabits.domain.TodoStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** The to-do list: one-off tasks with optional due days, steps and mentors. Each one finished pays a little Zeni. */
class TodoRepository(
    private val db: AppDatabase,
    private val today: () -> LocalDate = LocalDate::now,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.todoDao()

    val todos: Flow<List<Todo>> = combine(dao.observeTodos(), dao.observeSteps()) { todos, steps ->
        val byTodo = steps.groupBy { it.todoId }
        todos.map { t ->
            Todo(
                id = t.id,
                title = t.title,
                dueEpochDay = t.dueEpochDay,
                mentor = Mentor.entries.firstOrNull { it.name == t.mentor },
                steps = byTodo[t.id].orEmpty().map { TodoStep(it.id, it.text, it.done) },
                doneAtMillis = t.doneAtMillis,
                createdAtMillis = t.createdAtMillis,
            )
        }
    }

    /** Adds a to-do, or replaces one's details and steps (steps already ticked stay ticked if their text is unchanged). */
    suspend fun save(id: Long?, title: String, dueEpochDay: Long?, mentor: Mentor?, steps: List<String>) = db.withTransaction {
        val old = id?.let { dao.todo(it) }
        val ticked = id?.let { dao.steps(it).filter { s -> s.done }.map { s -> s.text }.toSet() }.orEmpty()
        val saved = dao.save(
            TodoEntity(old?.id ?: 0, title.trim(), dueEpochDay, mentor?.name, old?.doneAtMillis, old?.createdAtMillis ?: nowMillis()),
        )
        val todoId = old?.id ?: saved
        dao.deleteSteps(todoId)
        dao.insertSteps(steps.mapIndexed { i, text -> TodoStepEntity(0, todoId, i, text, text in ticked) })
    }

    /** Ticks a step, or unticks it. */
    suspend fun toggleStep(step: TodoStep) {
        val row = dao.step(step.id) ?: return
        dao.updateStep(row.copy(done = !row.done))
    }

    /** Marks a to-do done (paying its Zeni) or open again (taking it back). Returns the Zeni change. */
    suspend fun setDone(todo: Todo, done: Boolean): Int = db.withTransaction {
        val row = dao.todo(todo.id) ?: return@withTransaction 0
        if (done == (row.doneAtMillis != null)) return@withTransaction 0
        dao.update(row.copy(doneAtMillis = if (done) nowMillis() else null))
        val note = "todo:${todo.id}"
        if (done) {
            db.zeniDao().insert(ZeniEntryEntity(0, today().toEpochDay(), GameConfig.ZENI_PER_TODO, SOURCE, note, nowMillis()))
            GameConfig.ZENI_PER_TODO
        } else {
            db.zeniDao().deleteBySourceNote(SOURCE, note)
            -GameConfig.ZENI_PER_TODO
        }
    }

    suspend fun delete(todo: Todo) = db.withTransaction {
        dao.deleteSteps(todo.id)
        dao.delete(todo.id)
    }

    /** Clears finished to-dos off the list (their Zeni stays). */
    suspend fun clearDone() = db.withTransaction {
        dao.deleteDone()
        dao.deleteOrphanSteps()
    }

    companion object {
        const val SOURCE = "TODO"
    }
}
