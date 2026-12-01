package com.saiyanhabits.domain

import com.saiyanhabits.data.HabitEntity
import com.saiyanhabits.data.countingForStreak
import org.junit.Assert.assertEquals
import org.junit.Test

class CoreHabitsTest {

    private fun habit(id: Long, core: Boolean = false) =
        HabitEntity(id = id, name = "h$id", category = HabitCategory.DAILY_BASICS, difficulty = 1, scheduleDays = WeekSchedule.EVERY_DAY, createdAtEpochDay = 0, isCore = core)

    @Test
    fun withNoCoreHabitsEverythingCounts() {
        val all = listOf(habit(1), habit(2), habit(3))
        assertEquals(all, all.countingForStreak())
    }

    @Test
    fun onceAnyIsCoreOnlyCoreHabitsCount() {
        val all = listOf(habit(1, core = true), habit(2), habit(3, core = true))
        assertEquals(listOf(1L, 3L), all.countingForStreak().map { it.id })
    }

    @Test
    fun aDayIsPerfectWhenTheCoreHabitsAreDoneEvenIfBonusOnesArent() {
        val all = listOf(habit(1, core = true), habit(2), habit(3, core = true))
        val counted = StreakRules.countedOn(all.countingForStreak().map { ScheduledHabit(it.id, it.scheduleDays, 0) }, 10, mapOf(10L to setOf(1L, 3L)))
        assertEquals(true, StreakRules.isPerfect(counted, setOf(1L, 3L)))
    }

    @Test
    fun theMinimumVersionPaysHalf() {
        assertEquals(5, MinimumVersion.points(10))
        assertEquals(1, MinimumVersion.points(1))
        assertEquals(10, MinimumVersion.zeni(20))
    }
}
