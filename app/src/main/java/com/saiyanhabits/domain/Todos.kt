package com.saiyanhabits.domain

/** A to-do: a one-off task with an optional due day, optional steps, and optionally a mentor. */
data class Todo(
    val id: Long,
    val title: String,
    val dueEpochDay: Long?,
    val mentor: Mentor?,
    val steps: List<TodoStep>,
    val doneAtMillis: Long?,
    val createdAtMillis: Long,
) {
    val done: Boolean get() = doneAtMillis != null
    val stepsDone: Int get() = steps.count { it.done }
}

data class TodoStep(val id: Long, val text: String, val done: Boolean)

/** Where an open to-do sits on the list. */
enum class TodoGroup(val label: String) {
    OVERDUE("Overdue"),
    TODAY("Today"),
    SOON("This week"),
    LATER("Later"),
    ANYTIME("Anytime"),
}

/** To-do rules. No app state, so they can be tested. */
object TodoRules {

    fun group(dueEpochDay: Long?, today: Long): TodoGroup = when {
        dueEpochDay == null -> TodoGroup.ANYTIME
        dueEpochDay < today -> TodoGroup.OVERDUE
        dueEpochDay == today -> TodoGroup.TODAY
        dueEpochDay <= today + 7 -> TodoGroup.SOON
        else -> TodoGroup.LATER
    }

    /** The open to-dos, grouped and in order: soonest due first, then oldest first. */
    fun arrange(todos: List<Todo>, today: Long): List<Pair<TodoGroup, List<Todo>>> =
        todos.filter { !it.done }
            .sortedWith(compareBy<Todo>({ it.dueEpochDay ?: Long.MAX_VALUE }, { it.createdAtMillis }))
            .groupBy { group(it.dueEpochDay, today) }
            .toSortedMap(compareBy { it.ordinal })
            .map { (g, list) -> g to list }

    /** What needs doing today: overdue and due today. */
    fun dueNow(todos: List<Todo>, today: Long): List<Todo> =
        todos.filter { !it.done && it.dueEpochDay != null && it.dueEpochDay <= today }.sortedBy { it.dueEpochDay }

    /** Steps typed one per line become a checklist, blank lines dropped. */
    fun stepsFrom(text: String): List<String> = text.lines().map { it.trim().removePrefix("-").removePrefix("•").trim() }.filter { it.isNotEmpty() }
}
