package com.saiyanhabits.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.saiyanhabits.GameConfig
import com.saiyanhabits.domain.Book
import com.saiyanhabits.domain.BookParser
import com.saiyanhabits.domain.BookRules
import com.saiyanhabits.domain.ReadingStage
import com.saiyanhabits.domain.ShopRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** What happened when you tried to buy a book. */
enum class BookPurchase { BOUGHT, TOO_POOR, ALREADY_OWNED, NOT_ON_SALE }

/** What finishing a book paid, if this page finished it. */
data class BookFinish(val zeni: Int, val bondXp: Int)

/**
 * The books written by the game's characters: three a day on sale in the
 * shop, your shelf, where you're up to, and Piccolo's opinions.
 */
class BookRepository(
    context: Context,
    private val db: AppDatabase,
    private val zeni: ZeniRepository,
    private val today: () -> LocalDate = LocalDate::now,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val appContext = context.applicationContext
    private val dao = db.bookDao()
    private val lock = Mutex()
    private var cached: List<Book>? = null

    suspend fun books(): List<Book> = lock.withLock {
        cached ?: withContext(Dispatchers.IO) {
            try {
                BookParser.parse(appContext.assets.open("books/books.json").bufferedReader().use { it.readText() })
            } catch (e: Exception) {
                Log.e("Books", "Could not read books.json: ${e.message}")
                emptyList()
            }
        }.also { cached = it }
    }

    suspend fun book(id: String): Book? = books().firstOrNull { it.id == id }

    val owned: Flow<List<BookOwnedEntity>> = dao.observeOwned()

    /** Today's books on sale, from those not owned at the start of the day. Bought ones stay listed as sold. */
    suspend fun offersToday(owned: List<BookOwnedEntity>): List<Book> {
        val day = today().toEpochDay()
        val before = owned.filter { it.boughtEpochDay < day }.map { it.bookId }.toSet()
        val all = books()
        return BookRules.offers(all.map { it.id }, before, day, GameConfig.BOOKS_PER_DAY).mapNotNull { id -> all.firstOrNull { it.id == id } }
    }

    suspend fun buy(id: String): BookPurchase = db.withTransaction {
        if (dao.get(id) != null) return@withTransaction BookPurchase.ALREADY_OWNED
        if (offersToday(dao.owned()).none { it.id == id }) return@withTransaction BookPurchase.NOT_ON_SALE
        if (!ShopRules.canAfford(zeni.balanceNow(), GameConfig.BOOK_PRICE)) return@withTransaction BookPurchase.TOO_POOR
        zeni.add(-GameConfig.BOOK_PRICE, SOURCE, id)
        dao.save(BookOwnedEntity(id, today().toEpochDay(), page = 0, furthestPage = -1, finishedAtMillis = null, grade = "", heard = 0, bondXp = 0))
        BookPurchase.BOUGHT
    }

    /** Turns to [page]. Reaching the last page for the first time finishes the book and pays for it. */
    suspend fun turnTo(id: String, page: Int): BookFinish? = db.withTransaction {
        val row = dao.get(id) ?: return@withTransaction null
        val book = book(id) ?: return@withTransaction null
        val furthest = maxOf(row.furthestPage, page)
        val finishing = row.finishedAtMillis == null && BookRules.isFinished(furthest, book.pages.size)
        dao.save(
            row.copy(
                page = page,
                furthestPage = furthest,
                finishedAtMillis = if (finishing) nowMillis() else row.finishedAtMillis,
                bondXp = if (finishing) GameConfig.BOOK_FINISH_BOND_XP else row.bondXp,
            ),
        )
        if (finishing) {
            zeni.add(GameConfig.BOOK_FINISH_ZENI, FINISH_SOURCE, book.title)
            BookFinish(GameConfig.BOOK_FINISH_ZENI, GameConfig.BOOK_FINISH_BOND_XP)
        } else {
            null
        }
    }

    suspend fun markHeard(id: String, stage: ReadingStage) {
        val row = dao.get(id) ?: return
        dao.save(row.copy(heard = row.heard or (1 shl stage.ordinal)))
    }

    suspend fun setGrade(id: String, grade: String) {
        val row = dao.get(id) ?: return
        dao.save(row.copy(grade = grade))
    }

    companion object {
        const val SOURCE = "BOOK"
        const val FINISH_SOURCE = "BOOK_FINISHED"
    }
}
