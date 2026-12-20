package com.saiyanhabits.data

import android.content.Context
import androidx.room.withTransaction
import com.saiyanhabits.GameConfig
import com.saiyanhabits.domain.CardDef
import com.saiyanhabits.domain.PackKind
import com.saiyanhabits.domain.ShopRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.random.Random

/** What a shop purchase came to. */
sealed interface Purchase {
    data class Pack(val kind: PackKind, val cards: List<CardDef>) : Purchase
    data class NewSong(val song: Song) : Purchase
    data object TooPoor : Purchase
    data object NothingLeft : Purchase
}

/**
 * The Capsule Corp shop: card packs and songs, paid for in Zeni. The payment
 * and the goods go in one transaction, so you never pay for nothing.
 */
class ShopRepository(
    context: Context,
    private val db: AppDatabase,
    private val cards: CardRepository,
    private val zeni: ZeniRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val random: Random = Random.Default,
) {
    private val library = SongLibrary(context.applicationContext)
    private val songDao = db.songDao()

    /** Every song in the game, free or not. */
    val allSongs: List<Song> by lazy { library.songs() }

    /** The songs you can play: the free ones plus those bought. */
    val ownedSongs: Flow<List<Song>> = songDao.observeOwned().map { bought -> allSongs.filter { it.free || it.file in bought } }

    suspend fun ownedSongsNow(): List<Song> = ownedSongs.first()

    /** The songs for the background music: every song, bought or not. */
    val musicSongs: Flow<List<Song>> = kotlinx.coroutines.flow.flow { emit(allSongs) }

    fun price(kind: PackKind): Int = when (kind) {
        PackKind.STANDARD -> GameConfig.SHOP_PACK_STANDARD
        PackKind.EPIC -> GameConfig.SHOP_PACK_EPIC
    }

    suspend fun buyPack(kind: PackKind): Purchase {
        val book = cards.book()
        if (book.packCards.isEmpty()) return Purchase.NothingLeft
        return db.withTransaction {
            val price = price(kind)
            if (!ShopRules.canAfford(zeni.balanceNow(), price)) return@withTransaction Purchase.TooPoor
            val owned = cards.ownedNow()
            val got = when (kind) {
                PackKind.STANDARD -> ShopRules.standardPack(book, random)
                PackKind.EPIC -> ShopRules.epicPack(book, owned, random)
            }
            zeni.add(-price, SOURCE, kind.title)
            cards.give(got)
            Purchase.Pack(kind, got)
        }
    }

    suspend fun buySong(): Purchase = db.withTransaction {
        val owned = allSongs.filter { it.free }.map { it.file }.toSet() + songDao.owned()
        val file = ShopRules.randomSong(allSongs.map { it.file }, owned, random) ?: return@withTransaction Purchase.NothingLeft
        if (!ShopRules.canAfford(zeni.balanceNow(), GameConfig.SHOP_SONG)) return@withTransaction Purchase.TooPoor
        val song = allSongs.first { it.file == file }
        zeni.add(-GameConfig.SHOP_SONG, SOURCE, "Song: ${song.title}")
        songDao.insert(SongOwnedEntity(file, nowMillis()))
        Purchase.NewSong(song)
    }

    companion object {
        const val SOURCE = "SHOP"
    }
}
