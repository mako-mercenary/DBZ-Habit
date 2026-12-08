package com.saiyanhabits.ui.cards

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanhabits.GameConfig
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.RandomBattle
import com.saiyanhabits.data.RandomOutcome
import com.saiyanhabits.domain.CardDef
import com.saiyanhabits.domain.Side
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors

/** The Random Battle panel on the Card Battle hub. */
@Composable
internal fun RandomBattlePanel(refresh: Int, enabled: Boolean, onDraw: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val wonToday by produceState<Boolean?>(null, refresh) { value = app.cardRepository.randomWonToday() }
    DbzPanel(style = PanelStyle.Orange, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TabLabel("Random Battle")
            Text(
                "Five of your cards, drawn at random, against a random opponent's five. Free to play. " +
                    "Win and you keep all five of theirs; lose and they take all five of yours, unless you pay " +
                    "${GameConfig.RANDOM_BATTLE_PROTECT_ZENI} Zeni to protect them. Play until you win, once a day.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
            )
            DbzPrimaryButton(onClick = onDraw, enabled = enabled && wonToday == false, modifier = Modifier.fillMaxWidth()) {
                Text(if (wonToday == true) "Won today. Back tomorrow." else "Draw a Random Battle")
            }
        }
    }
}

/** Before the fight: both hands, and the choice to protect yours. */
@Composable
internal fun RandomBattleIntro(battle: RandomBattle, onFight: (protect: Boolean) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val app = LocalContext.current.applicationContext as SaiyanApp
    val balance by app.zeniRepository.balance.collectAsStateWithLifecycle(initialValue = 0L)
    var protect by remember { mutableStateOf(false) }
    val price = GameConfig.RANDOM_BATTLE_PROTECT_ZENI
    SubScreen(title = "Random Battle", onBack = onBack) {
        Text("Against ${battle.setup.challenger.name} (${battle.setup.challenger.difficulty.label})", style = MaterialTheme.typography.titleLarge, color = Color.White)
        TabLabel("Their five: win them all")
        HandRow(battle.setup.hand, Side.OPPONENT)
        TabLabel("Your five: at stake")
        HandRow(battle.mine, Side.PLAYER)
        DbzPanel(style = if (protect) PanelStyle.Selected else PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .toggleable(value = protect, enabled = balance >= price || protect, onValueChange = { protect = it })
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Protect my cards ($price Zeni)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        if (balance >= price) "If you lose, you keep your five. Paid when the fight starts." else "You need $price Zeni.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SaiyanColors.TextDim,
                    )
                }
                Switch(checked = protect, onCheckedChange = null)
            }
        }
        Text("Leaving the match early counts as a loss.", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.Gold)
        DbzPrimaryButton(onClick = { onFight(protect) }, modifier = Modifier.fillMaxWidth()) { Text("Fight!") }
        DbzSecondaryButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HandRow(cards: List<CardDef>, owner: Side) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        cards.forEach { c ->
            Box(Modifier.weight(1f).aspectRatio(0.8f)) { CardFace(c, owner, modifier = Modifier.fillMaxSize(), showName = false) }
        }
    }
}

/** After the fight: what changed hands. */
@Composable
internal fun RandomBattleResult(battle: RandomBattle, outcome: RandomOutcome, collection: Map<String, Int>, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val title = when {
        outcome.won.isNotEmpty() -> "You win all five!"
        outcome.lost.isNotEmpty() -> "They take all five"
        outcome.protected && outcome.won.isEmpty() -> "Lost, but protected"
        else -> "Draw"
    }
    SubScreen(title = title, onBack = onDone) {
        when {
            outcome.won.isNotEmpty() -> {
                Text("“${battle.setup.challenger.win.first()}”", color = Color.White)
                Text("These are yours now:", style = MaterialTheme.typography.titleMedium, color = SaiyanColors.Gold)
                val badges = ownedBadges(outcome.won, collection)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    outcome.won.forEachIndexed { i, c ->
                        Box(Modifier.weight(1f).aspectRatio(0.8f)) {
                            CardFace(c, null, modifier = Modifier.fillMaxSize(), showName = false)
                            badges[i]?.let { (t, isNew) -> CountBadge(t, Modifier.align(Alignment.BottomEnd), color = if (isNew) Color(0xFF7CFF6B) else Color(0xFFFFC107)) }
                        }
                    }
                }
                Text("That's your Random Battle won for today.", color = SaiyanColors.TextDim)
            }
            outcome.lost.isNotEmpty() -> {
                Text("“${battle.setup.challenger.lose.first()}”", color = Color.White)
                Text("Gone from your collection:", style = MaterialTheme.typography.titleMedium, color = SaiyanColors.Danger)
                HandRow(outcome.lost, Side.OPPONENT)
                if (outcome.lost.size < battle.mine.size) {
                    Text("You kept the rest: a collection never drops below five cards.", color = SaiyanColors.TextDim)
                }
                Text("Draw another battle to try again.", color = SaiyanColors.TextDim)
            }
            outcome.protected -> Text("Your ${GameConfig.RANDOM_BATTLE_PROTECT_ZENI} Zeni kept all five safe. Draw another battle to try again.", color = Color.White)
            else -> Text("Nobody takes anything. Draw another battle and go again.", color = Color.White)
        }
        DbzPrimaryButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Back to the hub") }
    }
}
