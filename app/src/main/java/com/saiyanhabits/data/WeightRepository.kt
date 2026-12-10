package com.saiyanhabits.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.room.withTransaction
import com.saiyanhabits.GameConfig
import com.saiyanhabits.domain.GokuWeightBook
import com.saiyanhabits.domain.GokuWeightParser
import com.saiyanhabits.domain.Gravity
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.PowerCalculator
import com.saiyanhabits.domain.PowerSource
import com.saiyanhabits.domain.WeighIn
import com.saiyanhabits.domain.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** What logging a weigh-in paid (all zero when it wasn't the day's first, or was for another day). */
data class WeighInResult(val points: Int, val bondXp: Int, val zeni: Int, val bondLevelUp: Int?) {
    val paid: Boolean get() = points > 0 || bondXp > 0 || zeni > 0
}

/**
 * Goku's weight tracker: one weigh-in per day, the unit and goal (kept on the
 * phone), and the reward for weighing in, which matches a difficulty-1
 * Workouts habit.
 */
class WeightRepository(
    context: Context,
    private val db: AppDatabase,
    private val zeni: ZeniRepository,
    private val today: () -> LocalDate = LocalDate::now,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val appContext = context.applicationContext
    private val dao = db.weighInDao()
    private val prefs = appContext.getSharedPreferences("weight", Context.MODE_PRIVATE)
    private val lock = Mutex()
    private var cachedBook: GokuWeightBook? = null

    private val _unit = MutableStateFlow(WeightUnit.fromName(prefs.getString(KEY_UNIT, null)))
    private val _goalKg = MutableStateFlow(prefs.getFloat(KEY_GOAL, -1f).takeIf { it > 0 }?.toDouble())
    private val _levelUps = MutableSharedFlow<GameEvent.BondLevelUp>(extraBufferCapacity = 4)

    val unit: StateFlow<WeightUnit> = _unit
    val goalKg: StateFlow<Double?> = _goalKg
    val levelUps: SharedFlow<GameEvent.BondLevelUp> = _levelUps

    /** Every weigh-in, oldest first. */
    val weighIns: Flow<List<WeighInEntity>> = dao.observeAll()

    fun setUnit(unit: WeightUnit) {
        prefs.edit { putString(KEY_UNIT, unit.name) }
        _unit.value = unit
    }

    /** Sets the goal, or clears it with null. */
    fun setGoal(kg: Double?) {
        prefs.edit { putFloat(KEY_GOAL, kg?.toFloat() ?: -1f) }
        _goalKg.value = kg
    }

    suspend fun book(): GokuWeightBook = lock.withLock {
        cachedBook ?: withContext(Dispatchers.IO) {
            try {
                GokuWeightParser.parse(appContext.assets.open(FILE).bufferedReader().use { it.readText() })
            } catch (e: Exception) {
                Log.e("Weight", "Could not read $FILE: ${e.message}")
                GokuWeightBook.EMPTY
            }
        }.also { cachedBook = it }
    }

    /** The points today's weigh-in is worth, with today's perks. */
    suspend fun pointsToday(): Int =
        PowerCalculator.completionPoints(GameConfig.WEIGHT_REWARD_DIFFICULTY, Gravity.NORMAL, Mentor.GOKU, db.readPerks(today().toEpochDay()))

    /**
     * Saves [kg] for [epochDay], replacing that day's reading if there is one.
     * Today's first weigh-in pays; correcting it, or filling in an earlier day, doesn't.
     */
    suspend fun log(epochDay: Long, kg: Double, note: String = ""): WeighInResult {
        val day = today().toEpochDay()
        require(epochDay <= day) { "Can't weigh in for a day that hasn't happened" }
        val (result, levelUp) = db.withTransaction {
            val existing = dao.get(epochDay)
            val pays = epochDay == day && existing == null
            val before = db.bondDao().getBondXp().toLevels().getValue(Mentor.GOKU)
            val points = if (pays) PowerCalculator.completionPoints(GameConfig.WEIGHT_REWARD_DIFFICULTY, Gravity.NORMAL, Mentor.GOKU, db.readPerks(day)) else 0
            val bond = if (pays) GameConfig.BOND_XP_PER_CHECK_OFF else 0
            val coins = if (pays) GameConfig.ZENI_PER_HABIT else 0
            dao.save(
                WeighInEntity(
                    epochDay = epochDay,
                    kg = kg,
                    note = note.trim(),
                    points = (existing?.points ?: 0) + points,
                    bondXp = (existing?.bondXp ?: 0) + bond,
                    zeni = (existing?.zeni ?: 0) + coins,
                    createdAtMillis = existing?.createdAtMillis ?: nowMillis(),
                ),
            )
            if (points > 0) db.powerDao().insert(PowerEventEntity(0, day, points, PowerSource.WEIGH_IN, epochDay, nowMillis()))
            if (coins > 0) zeni.add(coins, ZENI_SOURCE, "Weigh-in")
            val after = db.bondDao().getBondXp().toLevels().getValue(Mentor.GOKU)
            WeighInResult(points, bond, coins, after.takeIf { it > before }) to after.takeIf { it > before }
        }
        levelUp?.let { _levelUps.emit(GameEvent.BondLevelUp(Mentor.GOKU, it)) }
        return result
    }

    /** Deletes a day's reading and takes back what it paid. */
    suspend fun delete(epochDay: Long) {
        db.withTransaction {
            val row = dao.get(epochDay) ?: return@withTransaction
            dao.delete(epochDay)
            db.powerDao().delete(PowerSource.WEIGH_IN, epochDay)
            if (row.zeni > 0) zeni.add(-row.zeni, ZENI_SOURCE, "Weigh-in deleted")
        }
    }

    companion object {
        const val ZENI_SOURCE = "WEIGH_IN"
        private const val FILE = "dialogue/goku_weight.json"
        private const val KEY_UNIT = "unit"
        private const val KEY_GOAL = "goal_kg"

        fun readings(rows: List<WeighInEntity>): List<WeighIn> = rows.map { WeighIn(it.epochDay, it.kg) }
    }
}
