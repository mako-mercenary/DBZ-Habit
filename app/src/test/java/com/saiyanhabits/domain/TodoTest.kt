package com.saiyanhabits.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TodoTest {

    private fun todo(id: Long, due: Long?, done: Boolean = false, created: Long = id) =
        Todo(id, "t$id", due, null, emptyList(), if (done) 1L else null, created)

    @Test
    fun groupsByWhenItsDue() {
        assertEquals(TodoGroup.OVERDUE, TodoRules.group(9, 10))
        assertEquals(TodoGroup.TODAY, TodoRules.group(10, 10))
        assertEquals(TodoGroup.SOON, TodoRules.group(17, 10))
        assertEquals(TodoGroup.LATER, TodoRules.group(18, 10))
        assertEquals(TodoGroup.ANYTIME, TodoRules.group(null, 10))
    }

    @Test
    fun arrangesOpenOnesSoonestFirstAndLeavesOutFinished() {
        val list = listOf(todo(1, null), todo(2, 12), todo(3, 8), todo(4, 10), todo(5, 10, done = true))
        val arranged = TodoRules.arrange(list, 10)
        assertEquals(listOf(TodoGroup.OVERDUE, TodoGroup.TODAY, TodoGroup.SOON, TodoGroup.ANYTIME), arranged.map { it.first })
        assertEquals(listOf(4L), arranged[1].second.map { it.id })
    }

    @Test
    fun dueNowIsOverdueAndToday() {
        val list = listOf(todo(1, null), todo(2, 12), todo(3, 8), todo(4, 10), todo(5, 9, done = true))
        assertEquals(listOf(3L, 4L), TodoRules.dueNow(list, 10).map { it.id })
    }

    @Test
    fun stepsAreOnePerLine() {
        assertEquals(listOf("Buy paint", "Sand the shelf", "Paint it"), TodoRules.stepsFrom("- Buy paint\n\n  Sand the shelf \n• Paint it\n"))
    }
}
