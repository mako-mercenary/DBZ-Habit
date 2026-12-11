package com.saiyanhabits.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Zeni: earned from habits, battles and games, spent in the shop. Kept as a ledger, so the balance can always be explained. */
class ZeniRepository(
    private val db: AppDatabase,
    private val today: () -> LocalDate = LocalDate::now,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.zeniDao()

    val balance: Flow<Long> = dao.observeBalance()

    suspend fun balanceNow(): Long = dao.balance()

    /** Adds [amount] (positive to earn, negative to spend). Does nothing for zero. */
    suspend fun add(amount: Int, source: String, note: String = "") {
        if (amount == 0) return
        dao.insert(ZeniEntryEntity(0, today().toEpochDay(), amount, source, note, nowMillis()))
    }

    /** Pays [amount] once ever under [source]. Returns true if it paid now. */
    suspend fun payOnce(amount: Int, source: String, note: String = ""): Boolean = db.withTransaction {
        if (dao.countSource(source) > 0) return@withTransaction false
        add(amount, source, note)
        true
    }

    /** How many times [source] has paid out today. */
    suspend fun timesPaidToday(source: String): Int = dao.countOn(source, today().toEpochDay())

    /** True if [source] has paid out already today. */
    suspend fun paidToday(source: String): Boolean = dao.countOn(source, today().toEpochDay()) > 0
}
