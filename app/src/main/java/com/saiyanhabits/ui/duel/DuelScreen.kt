package com.saiyanhabits.ui.duel

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanhabits.R
import com.saiyanhabits.domain.duel.DuelAction
import com.saiyanhabits.domain.duel.DuelAi
import com.saiyanhabits.domain.duel.DuelCard
import com.saiyanhabits.domain.duel.DuelDecks
import com.saiyanhabits.domain.duel.DuelKind
import com.saiyanhabits.domain.duel.DuelRules
import com.saiyanhabits.domain.duel.DuelState
import com.saiyanhabits.domain.duel.Keyword
import com.saiyanhabits.domain.duel.Unit as Fighter
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.GoldLettering
import com.saiyanhabits.ui.components.OutlinedText
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

private fun kindColour(kind: DuelKind): Color = when (kind) {
    DuelKind.FIGHTER -> Color(0xFFE07A1F)
    DuelKind.TECHNIQUE -> Color(0xFF2F8CFF)
    DuelKind.COUNTER -> Color(0xFF9B4DFF)
    DuelKind.TRANSFORM -> Color(0xFFFFC107)
}

/** The card's picture, borrowed from the Triple Triad art. */
@Composable
private fun duelArt(name: String): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            listOf("webp", "png").firstNotNullOfOrNull { ext ->
                try {
                    context.assets.open("cards/art/$name.$ext").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
    return image
}

/** What a card does, in words. */
fun duelText(c: DuelCard): String = when (c.kind) {
    DuelKind.FIGHTER -> (c.keywords.joinToString(", ") { it.label }).ifBlank { c.flavour }
    DuelKind.TECHNIQUE -> c.flavour
    DuelKind.COUNTER -> c.flavour
    DuelKind.TRANSFORM -> "On a ${c.tags.firstOrNull() ?: ""} fighter: ${c.flavour}"
}

/** A duel card in the hand or the detail view. */
@Composable
private fun DuelCardFace(card: DuelCard, modifier: Modifier = Modifier, selected: Boolean = false, playable: Boolean = true) {
    val art = duelArt(card.art)
    val frame = kindColour(card.kind)
    Box(
        modifier
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF14102A))
            .border(if (selected) 3.dp else 2.dp, if (selected) Color(0xFFFFEB3B) else frame, RoundedCornerShape(8.dp)),
    ) {
        art?.let { Image(it, null, contentScale = ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0f, -0.5f), modifier = Modifier.fillMaxSize()) }
        if (!playable) Box(Modifier.fillMaxSize().background(Color(0x88000000)))
        // Cost.
        Box(
            Modifier.align(Alignment.TopStart).padding(3.dp).size(22.dp).background(Color(0xFF1565C0), CircleShape).border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("${card.cost}", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.White)) }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000)))).padding(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(card.name, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (card.kind == DuelKind.FIGHTER) {
                Text("⚔${card.power}  ♥${card.hp}", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFFFFE082)))
            } else {
                Text(card.kind.name.lowercase().replaceFirstChar { it.uppercase() }, style = TextStyle(fontSize = 9.sp, color = frame))
            }
        }
    }
}

/** A fighter on the field: picture, power and health, keywords, stun. */
@Composable
private fun FighterTile(u: Fighter?, mine: Boolean, highlight: Boolean, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val edge = when {
        highlight -> Color(0xFFFFEB3B)
        mine -> Color(0xFF42A5F5)
        else -> Color(0xFFEF5350)
    }
    Box(
        modifier
            .aspectRatio(0.8f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x55000000))
            .border(if (highlight) 3.dp else 1.5.dp, edge, RoundedCornerShape(8.dp))
            .duelClick(onClick, onLong),
        contentAlignment = Alignment.Center,
    ) {
        if (u == null) {
            Text(if (highlight) "Here" else "", color = Color(0xFFFFEB3B), fontWeight = FontWeight.Bold)
            return@Box
        }
        duelArt(u.card.art)?.let { Image(it, null, contentScale = ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0f, -0.5f), modifier = Modifier.fillMaxSize()) }
        if (!u.ready && mine) Box(Modifier.fillMaxSize().background(Color(0x66000000)))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xCC000000)).padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(u.card.name, style = TextStyle(fontSize = 9.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("⚔${u.power}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFFFFB74D)))
                Text("♥${u.hp}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, color = if (u.hp < u.maxHp) Color(0xFFFF8A80) else Color(0xFFA5D6A7)))
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(2.dp)) {
            if (u.shield) Badge("🛡")
            if (u.stunned) Badge("💫")
            u.keywords.filter { it != Keyword.BARRIER }.forEach { Badge(it.label.take(1)) }
        }
        if (!u.ready && mine) Text("zZ", modifier = Modifier.align(Alignment.TopStart).padding(3.dp), style = TextStyle(fontSize = 11.sp, color = Color.White))
    }
}

@Composable
private fun Badge(text: String) {
    Box(Modifier.padding(1.dp).background(Color(0xCC000000), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp)) {
        Text(text, style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.White))
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.duelClick(onClick: () -> Unit, onLong: () -> Unit): Modifier = this.combinedClickable(onClick = onClick, onLongClick = onLong)

/** A face-down counter slot. */
@Composable
private fun CounterSlot(card: DuelCard?, mine: Boolean, highlight: Boolean, onClick: () -> Unit, onLong: () -> Unit) {
    Box(
        Modifier
            .size(34.dp, 44.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (card != null) Color(0xFF4A2A7A) else Color(0x33000000))
            .border(if (highlight) 2.5.dp else 1.dp, if (highlight) Color(0xFFFFEB3B) else Color(0xFF9B4DFF), RoundedCornerShape(5.dp))
            .duelClick(onClick, onLong),
        contentAlignment = Alignment.Center,
    ) {
        if (card != null) Text(if (mine) card.name.take(3) else "?", style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White))
    }
}

@Composable
private fun KiBar(ki: Int, maxKi: Int, banked: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Ki ", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF90CAF9)))
        repeat(maxOf(ki, maxKi)) { i ->
            Box(Modifier.padding(1.dp).size(9.dp).background(if (i < ki) Color(0xFF42A5F5) else Color(0xFF263238), CircleShape))
        }
        Text(" $ki", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.White))
        if (banked > 0) Text("  +$banked next turn", style = TextStyle(fontSize = 10.sp, color = Color(0xFFFFE082)))
    }
}

/** Dragon Road: a quick duel against the computer with two random decks. */
@Composable
fun QuickDuelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val pool by produceState<List<DuelCard>?>(null) {
        value = withContext(Dispatchers.IO) {
            DuelDecks.parse(context.assets.open("duel/duel_cards.json").bufferedReader().use { it.readText() })
        }
    }
    val p = pool ?: return
    var game by remember { mutableIntStateOf(0) }
    var ended by remember { mutableStateOf<Boolean?>(null) }
    androidx.compose.runtime.key(game) {
        val random = remember { Random(System.nanoTime()) }
        val start = remember {
            DuelRules.start(DuelDecks.random(p, random), DuelDecks.random(p, random), if (random.nextBoolean()) 0 else 1, random)
        }
        DuelBoard(
            initial = start,
            title = "QUICK DUEL",
            quitText = "Quick duels are practice: nothing is won or lost.",
            onQuit = onBack,
            onEnd = { ended = it.winner == 0 },
        )
    }
    ended?.let { won ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (won) "You win!" else "Defeated") },
            text = { Text(if (won) "The opponent is down. Well fought." else "Your life hit zero. Shuffle up and go again.") },
            confirmButton = { TextButton(onClick = { ended = null; game++ }) { Text("New duel") } },
            dismissButton = { TextButton(onClick = onBack) { Text("Back") } },
        )
    }
}

/**
 * A duel on screen, from [initial] to the end. You are side 0. [onEnd] gets
 * the finished duel; [onQuit] runs if you leave (after [quitText] warns what that means).
 */
@Composable
fun DuelBoard(
    initial: DuelState,
    title: String,
    quitText: String,
    onQuit: () -> Unit,
    onEnd: (DuelState) -> Unit,
    opponentName: String = "Opponent",
) {
    val random = remember { Random(System.nanoTime()) }
    var state by remember { mutableStateOf(initial) }
    LaunchedEffect(state.over) {
        if (state.over) {
            delay(900)
            onEnd(state)
        }
    }
    var selected by remember { mutableStateOf<Int?>(null) }
    var detail by remember { mutableStateOf<DuelCard?>(null) }
    var help by remember { mutableStateOf(false) }
    var quitting by remember { mutableStateOf(false) }
    BackHandler { quitting = true }

    fun act(a: DuelAction) {
        state = DuelRules.apply(state, a, random)
        selected = null
    }

    // The computer's turn, one move at a time so you can follow it.
    LaunchedEffect(state.turn, state.round, state.over) {
        if (state.over || state.turn != 1) return@LaunchedEffect
        delay(500)
        val moves = withContext(Dispatchers.Default) { DuelAi.turn(state, random) }
        for (m in moves) {
            state = DuelRules.apply(state, m, random)
            delay(if (m == DuelAction.Attack || m == DuelAction.Charge) 300 else 700)
        }
    }

    val legal = remember(state) { if (state.turn == 0) DuelRules.legal(state) else emptyList() }
    val sel = selected
    val selCard = sel?.let { state.sides[0].hand.getOrNull(it) }
    fun targetFor(predicate: (DuelAction) -> Boolean): DuelAction? = legal.firstOrNull { predicate(it) }

    val me = state.sides[0]
    val foe = state.sides[1]
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF3A0D0D), Color(0xFF1B1030), Color(0xFF0D1B3A))))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { quitting = true }) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = Color.White) }
            OutlinedText(title, TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Black), fill = GoldLettering, outlineWidth = 3.dp, modifier = Modifier.weight(1f))
            TextButton(onClick = { help = true }) { Text("Rules", color = Color.White) }
        }
        // Opponent.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("$opponentName  ♥${foe.life}", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFFFF8A80)))
            Spacer(Modifier.width(10.dp))
            Text("Hand ${foe.hand.size} · Deck ${foe.deck.size} · Ki ${foe.maxKi}", style = TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f)))
            Spacer(Modifier.weight(1f))
            foe.counters.forEach { c -> CounterSlot(c, mine = false, highlight = false, onClick = {}, onLong = {}); Spacer(Modifier.width(4.dp)) }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            for (lane in 0 until DuelRules.LANES) {
                val target = if (selCard != null) targetFor { it is DuelAction.PlayTechnique && it.hand == sel && it.lane == lane && selCard.effect in listOf("damage", "stun") } else null
                FighterTile(
                    foe.lanes[lane], mine = false, highlight = target != null, modifier = Modifier.weight(1f),
                    onClick = { target?.let(::act) }, onLong = { foe.lanes[lane]?.let { detail = it.card } },
                )
            }
        }
        // What just happened.
        Text(
            state.log.takeLast(2).joinToString("  ·  "),
            style = TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center),
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        )
        // You.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            for (lane in 0 until DuelRules.LANES) {
                val target = if (selCard != null) {
                    targetFor {
                        (it is DuelAction.PlayFighter && it.hand == sel && it.lane == lane) ||
                            (it is DuelAction.Transform && it.hand == sel && it.lane == lane) ||
                            (it is DuelAction.PlayTechnique && it.hand == sel && it.lane == lane && selCard.effect == "heal")
                    }
                } else {
                    null
                }
                FighterTile(
                    me.lanes[lane], mine = true, highlight = target != null, modifier = Modifier.weight(1f),
                    onClick = { target?.let(::act) }, onLong = { me.lanes[lane]?.let { detail = it.card } },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("You  ♥${me.life}", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFF90CAF9)))
            Spacer(Modifier.width(10.dp))
            KiBar(me.ki, me.maxKi, me.banked)
            Spacer(Modifier.weight(1f))
            me.counters.forEachIndexed { slot, c ->
                val target = if (selCard != null) targetFor { it is DuelAction.SetCounter && it.hand == sel && it.slot == slot } else null
                CounterSlot(c, mine = true, highlight = target != null, onClick = { target?.let(::act) }, onLong = { c?.let { detail = it } })
                Spacer(Modifier.width(4.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        // Your hand.
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            me.hand.forEachIndexed { i, c ->
                val playable = state.turn == 0 && legal.any { a ->
                    (a is DuelAction.PlayFighter && a.hand == i) || (a is DuelAction.PlayTechnique && a.hand == i) ||
                        (a is DuelAction.SetCounter && a.hand == i) || (a is DuelAction.Transform && a.hand == i)
                }
                DuelCardFace(
                    c,
                    Modifier.width(86.dp).duelClick(onClick = { if (playable) selected = if (selected == i) null else i }, onLong = { detail = c }),
                    selected = selected == i,
                    playable = playable,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        // A card that needs no target plays from here.
        val noTarget = if (selCard != null) targetFor { it is DuelAction.PlayTechnique && it.hand == sel && it.lane == -1 } else null
        Text(
            when {
                state.turn == 1 -> "Opponent's turn…"
                selCard == null -> "Tap a card to play it, or end your turn."
                noTarget != null -> duelText(selCard)
                selCard.kind == DuelKind.FIGHTER -> "Tap an empty lane on your side."
                selCard.kind == DuelKind.COUNTER -> "Tap an empty face-down slot."
                selCard.kind == DuelKind.TRANSFORM -> "Tap one of your ${selCard.tags.firstOrNull()} fighters."
                selCard.effect == "heal" -> "Tap a hurt fighter of yours."
                else -> "Tap an enemy fighter."
            },
            style = TextStyle(fontSize = 12.sp, color = SaiyanColors.Gold, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            if (noTarget != null) {
                DbzPrimaryButton(onClick = { act(noTarget) }, modifier = Modifier.weight(1f)) { Text("Use ${selCard!!.name}") }
            } else {
                DbzPrimaryButton(onClick = { act(DuelAction.Attack) }, enabled = state.turn == 0 && !state.over, modifier = Modifier.weight(1f)) { Text("Attack") }
                DbzSecondaryButton(onClick = { act(DuelAction.Charge) }, enabled = state.turn == 0 && !state.over, modifier = Modifier.weight(1f)) {
                    Text("Charge (+${DuelRules.CHARGE_KI} ki)")
                }
            }
        }
    }

    detail?.let { c ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(c.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DuelCardFace(c, Modifier.width(140.dp).align(Alignment.CenterHorizontally))
                    Text("Cost ${c.cost} ki · ${c.kind.name.lowercase()}" + if (c.kind == DuelKind.FIGHTER) " · ${c.power} power, ${c.hp} health" else "")
                    c.keywords.forEach { Text("${it.label}: ${it.help}", style = MaterialTheme.typography.bodySmall) }
                    if (c.flavour.isNotBlank()) Text(c.flavour, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { detail = null }) { Text("Close") } },
        )
    }
    if (help) DuelHelp(onDismiss = { help = false })
    if (quitting) {
        AlertDialog(
            onDismissRequest = { quitting = false },
            title = { Text("Leave the duel?") },
            text = { Text(quitText) },
            confirmButton = { TextButton(onClick = onQuit) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { quitting = false }) { Text("Keep playing") } },
        )
    }
}

@Composable
private fun DuelHelp(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dragon Road duels") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Knock the opponent's life from ${DuelRules.LIFE} to 0.")
                Text("Ki: you get 1 more ki every turn (up to ${DuelRules.MAX_KI}). Cards cost ki, shown in the blue circle.")
                Text("Fighters go in your three lanes. They can attack from your next turn (Rush: straight away).")
                Text("Attack: every ready fighter hits the enemy fighter opposite, which strikes back. An empty lane opposite means the hit goes to the opponent's life.")
                Text("Charge: skip attacking this turn for +${DuelRules.CHARGE_KI} ki next turn. Good before a big card.")
                Text("Techniques are one-off moves. Counters go face down and trigger on the opponent's turn. Transformations power up a fighter of the right kind.")
                Keyword.entries.forEach { Text("${it.label}: ${it.help}", style = MaterialTheme.typography.bodySmall) }
                Text("Long-press any card to read it.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
    )
}
