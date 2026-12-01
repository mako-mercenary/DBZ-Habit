package com.saiyanhabits.data

import android.content.Context
import androidx.room.withTransaction
import com.saiyanhabits.GameConfig
import com.saiyanhabits.domain.CardCollecting
import com.saiyanhabits.domain.Challenger
import com.saiyanhabits.domain.MiniJson
import com.saiyanhabits.domain.RoundReward
import com.saiyanhabits.domain.ShopRules
import com.saiyanhabits.domain.TournamentRules
import com.saiyanhabits.domain.TournamentRun
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.random.Random

/** What happened when you tried to enter. */
sealed interface Entry {
    data class Started(val run: TournamentRun) : Entry
    data object TooPoor : Entry
    data object NoneLeft : Entry
}

/**
 * Card tournaments: three entries a day (the first free), a bracket of eight,
 * rewards for every round won and a pack and Zeni for the title. No cards
 * change hands, and tournament matches don't count towards the daily
 * challenger.
 */
class TournamentRepository(
    context: Context,
    private val db: AppDatabase,
    private val cards: CardRepository,
    private val zeni: ZeniRepository,
    private val today: () -> LocalDate = LocalDate::now,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val random: Random = Random.Default,
) {
    private val dao = db.tournamentDao()
    private val lines: Map<String, List<String>> = try {
        val text = context.applicationContext.assets.open("dialogue/tournament.json").bufferedReader().use { it.readText() }
        (MiniJson.parse(text) as Map<*, *>).entries.associate { (k, v) -> k.toString() to (v as List<*>).map { it.toString() } }
    } catch (_: Exception) {
        emptyMap()
    }

    fun line(key: String): String = lines[key]?.randomOrNull() ?: ""

    /** Entries used today. */
    fun entriesToday(): Flow<Int> = dao.observeCountOn(today().toEpochDay())

    /** Tournaments won, ever. */
    val titles: Flow<Int> = dao.observeTitles()

    /** The tournament in progress, if any. */
    val active: Flow<Pair<Long, TournamentRun>?> = dao.observeActive().map { it?.let { e -> e.id to e.toRun() } }

    suspend fun enter(): Entry = db.withTransaction {
        val fee = TournamentRules.fee(dao.countOn(today().toEpochDay())) ?: return@withTransaction Entry.NoneLeft
        if (!ShopRules.canAfford(zeni.balanceNow(), fee)) return@withTransaction Entry.TooPoor
        // Entering a new one ends one left unfinished.
        dao.active()?.let { dao.update(it.copy(status = TournamentRun.Status.OUT.name)) }
        val run = TournamentRules.draw(cards.book(), random)
        zeni.add(-fee, SOURCE, "Entry")
        dao.insert(TournamentEntity(0, today().toEpochDay(), run.entrants.joinToString(","), "", run.status.name, fee, nowMillis()))
        Entry.Started(run)
    }

    /** This round's challenger: the card in the opposite slot, playing at the round's difficulty. */
    suspend fun challenger(run: TournamentRun): Challenger? {
        val slot = run.opponentSlot ?: return null
        val card = cards.book().card(run.cardOf(slot) ?: return null) ?: return null
        return Challenger(
            id = "tournament:${card.id}",
            name = card.name,
            difficulty = TournamentRules.difficulty(run.round, Random(card.id.hashCode() + run.round)),
            signature = card.id,
            mentor = null,
            intro = listOf(line("intro")),
            win = listOf(line("win")),
            lose = listOf(line("lose")),
        )
    }

    /** The cards for a round's match: no stakes, nothing held. */
    suspend fun setUp(challenger: Challenger): CardMatchSetup {
        val book = cards.book()
        val deck = CardCollecting.challengerDeck(book, challenger, random)
        return CardMatchSetup(challenger, deck, CardCollecting.challengerHand(deck, emptyList(), challenger.signature), stakes = false)
    }

    /** You won the round: pay it, move the bracket on, and crown you if it was the final. */
    suspend fun winRound(id: Long): RoundReward? {
        // Habits first: rounds only pay Zeni once today's habits are done (cards are still won).
        val paid = cards.todayComplete()
        return winRoundPaying(id, paid)
    }

    private suspend fun winRoundPaying(id: Long, paid: Boolean): RoundReward? = db.withTransaction {
        val entity = dao.active()?.takeIf { it.id == id } ?: return@withTransaction null
        val book = cards.book()
        val run = TournamentRules.advance(entity.toRun(), book, random)
        val (rolled, cardWon) = TournamentRules.roundPays(random)
        val zeniWon = rolled?.takeIf { paid }
        val card = if (cardWon) CardCollecting.openPack(book, random).first() else null
        zeniWon?.let { zeni.add(it, SOURCE, "Round ${run.round}") }
        card?.let { cards.give(listOf(it)) }
        var pack = emptyList<com.saiyanhabits.domain.CardDef>()
        var champion = 0
        if (run.status == TournamentRun.Status.WON) {
            pack = ShopRules.standardPack(book, random)
            cards.give(pack)
            if (paid) {
                champion = GameConfig.TOURNAMENT_CHAMPION_ZENI
                zeni.add(champion, SOURCE, "Champion")
            }
        }
        dao.update(entity.copy(winners = TournamentRules.encodeWinners(run.winners), status = run.status.name))
        RoundReward(zeniWon ?: 0, card, pack, champion, unpaid = !paid && (rolled != null || run.status == TournamentRun.Status.WON))
    }

    /** You lost the round: you're out. */
    suspend fun loseRound(id: Long) {
        dao.active()?.takeIf { it.id == id }?.let { dao.update(it.copy(status = TournamentRun.Status.OUT.name)) }
    }

    private fun TournamentEntity.toRun() = TournamentRun(
        entrants = entrants.split(",").filter { it.isNotBlank() },
        winners = TournamentRules.decodeWinners(winners),
        status = TournamentRun.Status.valueOf(status),
    )

    companion object {
        const val SOURCE = "TOURNAMENT"
    }
}
