package com.saiyanhabits.ui.cards

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanhabits.GameConfig
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.Entry
import com.saiyanhabits.domain.CardBook
import com.saiyanhabits.domain.CardDef
import com.saiyanhabits.domain.Challenger
import com.saiyanhabits.domain.RoundReward
import com.saiyanhabits.domain.TournamentRules
import com.saiyanhabits.domain.TournamentRun
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.GoldLettering
import com.saiyanhabits.ui.components.OutlinedText
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.launch

/** The tournament panel on the Card Battle hub: entries left, the next fee, and enter or carry on. */
@Composable
internal fun TournamentHubPanel(enabled: Boolean, onOpen: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val repo = app.tournamentRepository
    val used by remember { repo.entriesToday() }.collectAsStateWithLifecycle(initialValue = 0)
    val active by repo.active.collectAsStateWithLifecycle(initialValue = null)
    val titles by repo.titles.collectAsStateWithLifecycle(initialValue = 0)
    val fee = TournamentRules.fee(used)
    val left = GameConfig.TOURNAMENT_FEES.size - used
    DbzPanel(style = if (active != null) PanelStyle.Selected else PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TabLabel("Tournament")
            Text(
                "Eight fighters, three rounds. Every round you win pays a card and/or ${GameConfig.TOURNAMENT_ROUND_ZENI_MIN}-${GameConfig.TOURNAMENT_ROUND_ZENI_MAX} Zeni; " +
                    "the champion gets a pack and ${GameConfig.TOURNAMENT_CHAMPION_ZENI} Zeni. No cards are lost.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
            )
            Text(
                "Entries left today: $left of ${GameConfig.TOURNAMENT_FEES.size}" + (if (titles > 0) "  ·  Titles won: $titles" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = SaiyanColors.Gold,
            )
            DbzPrimaryButton(onClick = onOpen, enabled = enabled && (active != null || fee != null), modifier = Modifier.fillMaxWidth()) {
                Text(
                    when {
                        active != null -> "Continue: ${TournamentRun.ROUND_NAMES.getOrElse(active!!.second.round) { "" }}"
                        fee == null -> "No entries left today"
                        fee == 0 -> "Enter (free)"
                        else -> "Enter ($fee Zeni)"
                    },
                )
            }
        }
    }
}

/** The bracket: who's still in, your next opponent, and the fight button. Enters a new tournament if none is running. */
@Composable
internal fun TournamentScreen(book: CardBook, onFight: (Challenger, Long) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val app = context.applicationContext as SaiyanApp
    val repo = app.tournamentRepository
    val scope = rememberCoroutineScope()
    val active by repo.active.collectAsStateWithLifecycle(initialValue = null)
    val used by remember { repo.entriesToday() }.collectAsStateWithLifecycle(initialValue = 0)
    var problem by remember { mutableStateOf<String?>(null) }
    val announcer = remember { repo.line("announcer") }
    SubScreen(title = "Tournament", onBack = onBack) {
        val current = active
        if (current == null) {
            val fee = TournamentRules.fee(used)
            Text(announcer, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                "You and seven challengers drawn from every card in the game. Quarter-final (easy or medium), semi-final (hard), final (very hard). Lose and you're out; no cards change hands.",
                style = MaterialTheme.typography.bodyMedium,
                color = SaiyanColors.TextDim,
            )
            problem?.let { Text(it, color = SaiyanColors.Danger) }
            DbzPrimaryButton(
                onClick = {
                    scope.launch {
                        problem = when (repo.enter()) {
                            is Entry.Started -> null
                            Entry.TooPoor -> "Not enough Zeni for the entry fee."
                            Entry.NoneLeft -> "That's all three entries for today."
                        }
                    }
                },
                enabled = fee != null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (fee == null) "No entries left today" else if (fee == 0) "Enter (free)" else "Enter ($fee Zeni)") }
            return@SubScreen
        }
        val (id, run) = current
        val opponent = run.opponentSlot?.let { s -> run.cardOf(s)?.let { book.card(it) } }
        OutlinedText(
            TournamentRun.ROUND_NAMES.getOrElse(run.round) { "Final" }.uppercase(),
            TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic),
            fill = GoldLettering,
            outlineWidth = 4.dp,
        )
        Bracket(book, run)
        if (opponent != null) {
            DbzPanel(style = PanelStyle.Orange, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CardFace(opponent, null, modifier = Modifier.width(72.dp).aspectRatio(0.8f), showName = false)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TabLabel("Next opponent")
                        Text(opponent.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            TournamentRules.difficulty(run.round, kotlin.random.Random(opponent.id.hashCode() + run.round)).label,
                            style = MaterialTheme.typography.bodySmall,
                            color = SaiyanColors.Gold,
                        )
                    }
                }
            }
            DbzPrimaryButton(
                onClick = { scope.launch { repo.challenger(run)?.let { onFight(it, id) } } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Fight ${opponent.name}") }
        }
        DbzSecondaryButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to the hub (the bracket waits)") }
        Spacer(Modifier.height(8.dp))
    }
}

/** The bracket, round by round: each match with the one who went through in gold. */
@Composable
private fun Bracket(book: CardBook, run: TournamentRun) {
    val rounds = listOf((0 until TournamentRun.SLOTS).toList()) + run.winners
    rounds.take(TournamentRun.ROUNDS).forEachIndexed { r, alive ->
        val through = run.winners.getOrNull(r).orEmpty().toSet()
        Text(TournamentRun.ROUND_NAMES[r], style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, color = SaiyanColors.Gold))
        alive.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                pair.forEachIndexed { k, slot ->
                    if (k == 1) Text("vs", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.White))
                    EntrantChip(
                        name = if (slot == 0) "YOU" else book.card(run.cardOf(slot) ?: "")?.name ?: "?",
                        you = slot == 0,
                        state = when {
                            slot in through -> ChipState.THROUGH
                            through.isNotEmpty() -> ChipState.OUT
                            else -> ChipState.PENDING
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    if (run.round >= TournamentRun.ROUNDS) {
        Text("Champion: YOU", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, color = SaiyanColors.Gold))
    }
}

private enum class ChipState { PENDING, THROUGH, OUT }

@Composable
private fun EntrantChip(name: String, you: Boolean, state: ChipState, modifier: Modifier = Modifier) {
    val edge = when {
        state == ChipState.THROUGH -> Color(0xFFFFC107)
        you -> Color(0xFF42A5F5)
        else -> Color(0xFF4A4A60)
    }
    Box(
        modifier
            .background(if (you) Color(0xFF12306E) else Color(0xFF1A1830), RoundedCornerShape(8.dp))
            .border(1.5.dp, edge, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(
            name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = if (you || state == ChipState.THROUGH) FontWeight.Black else FontWeight.Medium,
                color = if (state == ChipState.OUT) Color.White.copy(alpha = 0.35f) else Color.White,
            ),
        )
    }
}

/** After a round won: what it paid, and on to the next round (or the trophy). */
@Composable
internal fun TournamentRoundWon(challenger: Challenger, reward: RoundReward, collection: Map<String, Int>, onNext: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val champion = reward.champion
    val line = remember { if (champion) app.tournamentRepository.line("champion") else "" }
    BackHandler(onBack = onNext)
    SubScreen(title = if (champion) "Champion!" else "Round won!", onBack = onNext) {
        if (champion) {
            OutlinedText(line, TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic), fill = GoldLettering, outlineWidth = 4.dp, maxLines = 3)
        } else {
            Text("“${challenger.win.first()}”", style = MaterialTheme.typography.bodyLarge, color = Color.White)
        }
        val zeni = reward.zeni + reward.championZeni
        if (zeni > 0) Text("+$zeni Zeni", style = MaterialTheme.typography.headlineSmall, color = SaiyanColors.Gold)
        if (reward.unpaid) {
            Text("No Zeni this time: wins pay once today's habits are done. Habits first!", style = MaterialTheme.typography.bodyMedium, color = SaiyanColors.Danger)
        }
        val cards = listOfNotNull(reward.card) + reward.pack
        if (cards.isNotEmpty()) {
            Text(if (champion) "The champion's pack:" else "A card for the win:", style = MaterialTheme.typography.titleMedium, color = Color.White)
            RevealGrid(cards, collection)
        }
        DbzPrimaryButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text(if (champion) "Back to the hub" else "To the next round") }
        Spacer(Modifier.height(8.dp))
    }
}

/** Out of the tournament. */
@Composable
internal fun TournamentOut(challenger: Challenger, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    SubScreen(title = "Knocked out", onBack = onDone) {
        Text("“${challenger.lose.first()}”", style = MaterialTheme.typography.bodyLarge, color = Color.White)
        Text("${challenger.name} goes through. You keep everything you won along the way.", style = MaterialTheme.typography.bodyMedium, color = SaiyanColors.TextDim)
        DbzPrimaryButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Back to the hub") }
    }
}

/** Cards just won, each with NEW or how many you now have. */
@Composable
private fun RevealGrid(cards: List<CardDef>, collection: Map<String, Int>) {
    val badges = ownedBadges(cards, collection)
    cards.indices.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            row.forEach { i ->
                Box(Modifier.weight(1f).aspectRatio(0.8f)) {
                    CardFace(cards[i], null, modifier = Modifier.fillMaxSize())
                    badges[i]?.let { (text, isNew) ->
                        CountBadge(text, Modifier.align(Alignment.BottomEnd).padding(bottom = 14.dp, end = 2.dp), color = if (isNew) Color(0xFF7CFF6B) else Color(0xFFFFC107))
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * Badges for cards just added to [collection]: "NEW" on the first copy of a
 * card you didn't have before, otherwise "xN" for how many you now own.
 */
internal fun ownedBadges(cards: List<CardDef>, collection: Map<String, Int>): List<Pair<String, Boolean>?> {
    val inThis = cards.groupingBy { it.id }.eachCount()
    val seen = HashMap<String, Int>()
    return cards.map { c ->
        val now = collection[c.id] ?: 0
        val before = now - (inThis[c.id] ?: 0)
        val k = seen.merge(c.id, 1, Int::plus)!!
        when {
            before <= 0 && k == 1 -> "NEW" to true
            now >= 2 -> "×$now" to false
            else -> null
        }
    }
}

/** For a card you might take (after a win): NEW if you don't have it, otherwise how many you have. */
internal fun ownedBadge(card: CardDef, collection: Map<String, Int>): Pair<String, Boolean> {
    val n = collection[card.id] ?: 0
    return if (n == 0) "NEW" to true else "×$n" to false
}
