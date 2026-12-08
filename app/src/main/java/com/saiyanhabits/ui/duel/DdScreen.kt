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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.saiyanhabits.domain.dd.Ask
import com.saiyanhabits.domain.dd.CardType
import com.saiyanhabits.domain.dd.DCard
import com.saiyanhabits.domain.dd.DdAi
import com.saiyanhabits.domain.dd.DdCards
import com.saiyanhabits.domain.dd.DdDecks
import com.saiyanhabits.domain.dd.DdEngine
import com.saiyanhabits.domain.dd.Game
import com.saiyanhabits.domain.dd.Mon
import com.saiyanhabits.domain.dd.Move
import com.saiyanhabits.domain.dd.Phase
import com.saiyanhabits.domain.dd.St
import com.saiyanhabits.domain.dd.SubKind
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.GoldLettering
import com.saiyanhabits.ui.components.OutlinedText
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** The card frame colour, by kind (monster kinds, spell, trap). */
fun frameColour(c: DCard): Color = when {
    c.type == CardType.SPELL -> Color(0xFF1D9E74)
    c.type == CardType.TRAP -> Color(0xFFB03A86)
    c.sub == SubKind.FUSION -> Color(0xFF7E57C2)
    c.sub == SubKind.EFFECT -> Color(0xFFD9772B)
    else -> Color(0xFFC9A227)
}

@Composable
private fun ddArt(name: String): ImageBitmap? {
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

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.tap(onClick: () -> Unit, onLong: () -> Unit): Modifier = combinedClickable(onClick = onClick, onLongClick = onLong)

/** A small card: art, name, and ATK/DEF for monsters. */
@Composable
private fun MiniCard(c: DCard, modifier: Modifier = Modifier, highlight: Boolean = false, atk: Int? = null) {
    val art = ddArt(c.art)
    Box(
        modifier
            .aspectRatio(0.7f)
            .clip(RoundedCornerShape(5.dp))
            .background(frameColour(c))
            .border(if (highlight) 3.dp else 1.dp, if (highlight) Color(0xFFFFEB3B) else Color(0xFF1A1A1A), RoundedCornerShape(5.dp))
            .padding(2.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Text(c.name, style = TextStyle(fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Color.Black), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF222222))) {
                art?.let { Image(it, null, contentScale = ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0f, -0.5f), modifier = Modifier.fillMaxSize()) }
            }
            if (c.type == CardType.MONSTER) {
                Text("${atk ?: c.atk}/${c.def}", style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color.Black), maxLines = 1)
            } else {
                Text(if (c.type == CardType.SPELL) "SPELL" else "TRAP", style = TextStyle(fontSize = 7.sp, fontWeight = FontWeight.Black, color = Color.White), maxLines = 1)
            }
        }
    }
}

/** The back of a card. */
@Composable
private fun CardBackSmall(modifier: Modifier = Modifier, highlight: Boolean = false) {
    Box(
        modifier
            .aspectRatio(0.7f)
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.radialGradient(listOf(Color(0xFFE8892B), Color(0xFF6B2E0E))))
            .border(if (highlight) 3.dp else 1.dp, if (highlight) Color(0xFFFFEB3B) else Color(0xFF1A1A1A), RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text("★", style = TextStyle(fontSize = 16.sp, color = Color(0xFFC62828)))
    }
}

/** One zone on the board. */
@Composable
private fun Zone(modifier: Modifier, highlight: Boolean, onClick: () -> Unit, onLong: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0x33000000))
            .border(1.dp, if (highlight) Color(0xFFFFEB3B) else Color(0x55FFFFFF), RoundedCornerShape(5.dp))
            .tap(onClick, onLong),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun MonsterInZone(g: Game, owner: Int, m: Mon, highlight: Boolean) {
    val shown = m.faceUp || owner == 0
    val inner = Modifier.fillMaxSize().graphicsLayer { if (!m.attackPos) { rotationZ = 90f; scaleX = 0.72f; scaleY = 0.72f } }
    if (shown && m.faceUp) {
        MiniCard(m.card, inner, highlight, atk = DdEngine.atk(g, owner, m))
    } else if (shown) {
        // Your own face-down monster: dimmed so you know it's hidden.
        Box(inner) {
            MiniCard(m.card, Modifier.fillMaxSize(), highlight)
            Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        }
    } else {
        CardBackSmall(inner, highlight)
    }
}

@Composable
private fun StInZone(owner: Int, st: St, highlight: Boolean) {
    when {
        st.faceUp -> MiniCard(st.card, Modifier.fillMaxSize(), highlight)
        owner == 0 -> Box(Modifier.fillMaxSize()) {
            MiniCard(st.card, Modifier.fillMaxSize(), highlight)
            Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        }
        else -> CardBackSmall(Modifier.fillMaxSize(), highlight)
    }
}

/** A card up close, with its full text. */
@Composable
fun DdCardDetail(c: DCard, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(c.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniCard(c, Modifier.width(150.dp).align(Alignment.CenterHorizontally))
                if (c.type == CardType.MONSTER) {
                    Text("${c.attribute}  " + "★".repeat(c.level), color = SaiyanColors.Gold, fontWeight = FontWeight.Bold)
                }
                Text(c.typeLine, fontWeight = FontWeight.Bold)
                Text(c.text)
                if (c.type == CardType.MONSTER) Text("ATK ${c.atk} / DEF ${c.def}", fontWeight = FontWeight.Black)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

/** What a tap on a card can lead to: a list of legal moves, labelled. */
private data class Choice(val label: String, val moves: List<Move>, val targetMode: Boolean = false)

private fun hasTarget(m: Move): Boolean = (m is Move.Activate && m.target != null) || (m is Move.Attack && m.target != null) || (m is Move.Summon && m.tributes.isNotEmpty())

/**
 * A Dragon Duel on screen, from [initial] to the end. You are side 0; the
 * computer plays side 1. [onEnd] gets the finished duel.
 */
@Composable
fun DdBoard(
    initial: Game,
    title: String,
    quitText: String,
    onQuit: () -> Unit,
    onEnd: (Game) -> Unit,
    opponentName: String = "Opponent",
) {
    val random = remember { Random(System.nanoTime()) }
    var g by remember { mutableStateOf(initial) }
    var menu by remember { mutableStateOf<List<Choice>?>(null) }
    var picking by remember { mutableStateOf<List<Move>?>(null) }
    var detail by remember { mutableStateOf<DCard?>(null) }
    var quitting by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    var readCard by remember { mutableStateOf<DCard?>(null) }
    var showLog by remember { mutableStateOf(false) }
    /** Tribute Summons waiting for you to tap the monsters to tribute. */
    var tributing by remember { mutableStateOf<List<Move.Summon>?>(null) }
    var tributes by remember { mutableStateOf(setOf<Int>()) }
    BackHandler { quitting = true }

    fun play(m: Move) {
        g = DdEngine.apply(g, m, random)
        menu = null
        picking = null
        tributing = null
        tributes = emptySet()
    }

    /** Taps on your monsters while choosing tributes. */
    fun toggleTribute(uid: Int) {
        val options = tributing ?: return
        tributes = if (uid in tributes) tributes - uid else tributes + uid
        val need = options.first().tributes.size
        if (tributes.size == need) options.firstOrNull { it.tributes.toSet() == tributes }?.let(::play) ?: run { tributes = emptySet() }
    }
    val tributable = tributing.orEmpty().flatMap { it.tributes }.toSet()

    LaunchedEffect(g.over) {
        if (g.over) {
            delay(1200)
            onEnd(g)
        }
    }
    // The computer's decisions, one at a time.
    LaunchedEffect(g) {
        if (g.over || g.decider != 1) return@LaunchedEffect
        delay(650)
        val m = withContext(Dispatchers.Default) { DdAi.choose(g, random) }
        g = DdEngine.apply(g, m, random)
    }

    val legal = remember(g) { if (g.decider == 0 && g.pending == null) DdEngine.moves(g) else emptyList() }
    val pickUids: Map<Int, Move> = remember(picking) {
        picking.orEmpty().mapNotNull { m ->
            when (m) {
                is Move.Activate -> m.target?.let { it to m }
                is Move.Attack -> m.target?.let { it to m }
                is Move.Summon -> m.tributes.lastOrNull()?.let { it to m }
                else -> null
            }
        }.toMap()
    }

    fun tapHand(i: Int) {
        val ms = legal.filter { (it is Move.Summon && it.hand == i) || (it is Move.SetCard && it.hand == i) || (it is Move.Activate && it.hand == i) }
        if (ms.isEmpty()) { detail = g.p[0].hand[i]; return }
        val out = ArrayList<Choice>()
        val summons = ms.filterIsInstance<Move.Summon>()
        summons.filter { !it.set }.takeIf { it.isNotEmpty() }?.let { out += Choice(if (it.first().tributes.isEmpty()) "Summon" else "Tribute Summon", it, it.first().tributes.isNotEmpty()) }
        summons.filter { it.set }.takeIf { it.isNotEmpty() }?.let { out += Choice("Set (face-down Defense)", it, it.first().tributes.isNotEmpty()) }
        ms.filterIsInstance<Move.Activate>().takeIf { it.isNotEmpty() }?.let { out += Choice("Activate", it, it.first().target != null) }
        ms.filterIsInstance<Move.SetCard>().firstOrNull()?.let { out += Choice("Set", listOf(it)) }
        out += Choice("Read card", emptyList())
        menu = out
        readCard = g.p[0].hand[i]
    }

    fun tapMine(uid: Int) {
        val ms = legal.filter {
            (it is Move.FlipSummon && it.uid == uid) || (it is Move.ChangePos && it.uid == uid) ||
                (it is Move.Activate && (it.monUid == uid || it.stUid == uid)) || (it is Move.Attack && it.attacker == uid)
        }
        val card = DdEngine.findMon(g, uid)?.second?.card ?: DdEngine.findSt(g, uid)?.second?.card
        if (ms.isEmpty()) { card?.let { detail = it }; return }
        val out = ArrayList<Choice>()
        ms.filterIsInstance<Move.Attack>().takeIf { it.isNotEmpty() }?.let { atk ->
            atk.firstOrNull { it.target == null }?.let { out += Choice("Attack directly", listOf(it)) }
            atk.filter { it.target != null }.takeIf { it.isNotEmpty() }?.let { out += Choice("Attack a monster", it, true) }
        }
        ms.filterIsInstance<Move.FlipSummon>().firstOrNull()?.let { out += Choice("Flip Summon", listOf(it)) }
        ms.filterIsInstance<Move.ChangePos>().firstOrNull()?.let { out += Choice("Change position", listOf(it)) }
        ms.filterIsInstance<Move.Activate>().takeIf { it.isNotEmpty() }?.let { out += Choice("Activate", it, it.first().target != null) }
        out += Choice("Read card", emptyList())
        menu = out
        readCard = card
    }

    val me = g.p[0]
    val foe = g.p[1]
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2B1240), Color(0xFF14223F), Color(0xFF102C1A))))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { quitting = true }) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = Color.White) }
            OutlinedText(title, TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black), fill = GoldLettering, outlineWidth = 3.dp, modifier = Modifier.weight(1f))
            TextButton(onClick = { help = true }) { Text("Rules", color = Color.White) }
        }
        // Opponent's line.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text("$opponentName  LP ${foe.lp}", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color(0xFFFF8A80)))
            Spacer(Modifier.weight(1f))
            Text("Hand ${foe.hand.size} · Deck ${foe.deck.size} · GY ${foe.gy.size}", style = TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f)))
        }
        // Opponent's spell/trap row (top), then monsters.
        BoardRow { i ->
            val st = foe.sts.getOrNull(4 - i)
            Zone(Modifier.weight(1f), highlight = st != null && st.uid in pickUids, onClick = { st?.let { s -> pickUids[s.uid]?.let(::play) ?: run { if (s.faceUp) detail = s.card } } }, onLong = { st?.let { if (it.faceUp) detail = it.card } }) {
                st?.let { StInZone(1, it, it.uid in pickUids) }
            }
        }
        BoardRow { i ->
            val m = foe.mons.getOrNull(4 - i)
            Zone(Modifier.weight(1f), highlight = m != null && m.uid in pickUids, onClick = { m?.let { x -> pickUids[x.uid]?.let(::play) ?: run { if (x.faceUp) detail = x.card } } }, onLong = { m?.let { if (it.faceUp) detail = it.card } }) {
                m?.let { MonsterInZone(g, 1, it, it.uid in pickUids) }
            }
        }
        // Middle: field spells, phase and what just happened.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            listOfNotNull(foe.field, me.field).forEach { f ->
                Box(Modifier.width(30.dp).tap({ pickUids[f.uid]?.let(::play) ?: run { detail = f.card } }, { detail = f.card })) { MiniCard(f.card, Modifier.fillMaxWidth(), highlight = f.uid in pickUids) }
                Spacer(Modifier.width(4.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        g.over -> if (g.winner == 0) "You win!" else "$opponentName wins"
                        g.decider == 1 -> "$opponentName is thinking…"
                        g.turn == 0 -> "Your turn · ${phaseName(g.phase)}"
                        else -> "$opponentName's turn"
                    },
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = SaiyanColors.Gold),
                )
                Text(
                    g.log.takeLast(2).joinToString("  ·  ") + "  (tap for the log)",
                    style = TextStyle(fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f)),
                    maxLines = 2,
                    modifier = Modifier.tap({ showLog = true }, { showLog = true }),
                )
            }
        }
        // Your monsters, then your spell/trap row.
        BoardRow { i ->
            val m = me.mons[i]
            val lit = m != null && (m.uid in pickUids || (m.uid in tributable && m.uid !in tributes))
            Zone(Modifier.weight(1f), highlight = lit || (m != null && m.uid in tributes), onClick = {
                m?.let { x ->
                    when {
                        tributing != null -> if (x.uid in tributable) toggleTribute(x.uid)
                        else -> pickUids[x.uid]?.let(::play) ?: tapMine(x.uid)
                    }
                }
            }, onLong = { m?.let { detail = it.card } }) {
                m?.let { MonsterInZone(g, 0, it, lit) }
            }
        }
        BoardRow { i ->
            val st = me.sts[i]
            Zone(Modifier.weight(1f), highlight = false, onClick = { st?.let { tapMine(it.uid) } }, onLong = { st?.let { detail = it.card } }) {
                st?.let { StInZone(0, it, false) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text("You  LP ${me.lp}", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color(0xFF90CAF9)))
            Spacer(Modifier.weight(1f))
            Text("Deck ${me.deck.size} · GY ${me.gy.size} · Extra ${me.extra.size}", style = TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f)))
        }
        // Your hand.
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            me.hand.forEachIndexed { i, c ->
                val usable = legal.any { (it is Move.Summon && it.hand == i) || (it is Move.SetCard && it.hand == i) || (it is Move.Activate && it.hand == i) }
                Box(Modifier.width(62.dp).tap({ tapHand(i) }, { detail = c })) {
                    MiniCard(c, Modifier.fillMaxWidth(), highlight = usable && g.decider == 0)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        val canAct = g.decider == 0 && g.pending == null && !g.over
        if (tributing != null) {
            Text("Tap ${tributing!!.first().tributes.size} of your monsters to tribute.", style = TextStyle(fontSize = 12.sp, color = SaiyanColors.Gold, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
        }
        if (picking != null) {
            Text("Tap a highlighted card.", style = TextStyle(fontSize = 12.sp, color = SaiyanColors.Gold, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            when {
                picking != null || tributing != null -> DbzSecondaryButton(onClick = { picking = null; tributing = null; tributes = emptySet() }, modifier = Modifier.weight(1f)) { Text("Cancel") }
                canAct && g.phase == Phase.MAIN1 && Move.ToBattle in legal -> {
                    DbzPrimaryButton(onClick = { play(Move.ToBattle) }, modifier = Modifier.weight(1f)) { Text("Battle") }
                    DbzSecondaryButton(onClick = { play(Move.EndTurn) }, modifier = Modifier.weight(1f)) { Text("End turn") }
                }
                canAct && g.phase == Phase.BATTLE -> {
                    DbzPrimaryButton(onClick = { play(Move.ToMain2) }, modifier = Modifier.weight(1f)) { Text("Main Phase 2") }
                    DbzSecondaryButton(onClick = { play(Move.EndTurn) }, modifier = Modifier.weight(1f)) { Text("End turn") }
                }
                canAct -> DbzSecondaryButton(onClick = { play(Move.EndTurn) }, modifier = Modifier.weight(1f)) { Text("End turn") }
                else -> Text(" ", modifier = Modifier.height(48.dp))
            }
        }
    }

    // A tapped card's options.
    menu?.let { choices ->
        AlertDialog(
            onDismissRequest = { menu = null },
            title = { Text(readCard?.name ?: "") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    readCard?.let { Text(it.typeLine, style = MaterialTheme.typography.bodySmall) }
                    choices.forEach { ch ->
                        DbzSecondaryButton(onClick = {
                            when {
                                ch.moves.isEmpty() -> { detail = readCard; menu = null }
                                ch.moves.size == 1 -> play(ch.moves.first())
                                ch.moves.first() is Move.Summon -> { tributing = ch.moves.filterIsInstance<Move.Summon>(); tributes = emptySet(); menu = null }
                                ch.targetMode -> { picking = ch.moves; menu = null }
                                else -> play(ch.moves.first())
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(ch.label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { menu = null }) { Text("Close") } },
        )
    }
    // Questions from the engine (targets, cards, traps, discards).
    val pd = g.pending
    if (pd != null && pd.player == 0 && !g.over) {
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text(
                    when (pd.ask) {
                        Ask.RESPOND -> "Your chance to respond"
                        Ask.TARGET -> "Choose a target"
                        Ask.CARD -> "Choose a card"
                        Ask.DISCARD -> "Too many cards"
                    },
                )
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(pd.prompt)
                    pd.options.forEachIndexed { i, o ->
                        DbzSecondaryButton(onClick = { play(Move.Choose(i)) }, modifier = Modifier.fillMaxWidth()) { Text(o.label) }
                    }
                }
            },
            confirmButton = {
                if (pd.canPass) TextButton(onClick = { play(Move.Choose(-1)) }) { Text(if (pd.ask == Ask.RESPOND) "Don't activate" else "Skip") }
            },
        )
    }
    detail?.let { DdCardDetail(it) { detail = null } }
    if (showLog) {
        AlertDialog(
            onDismissRequest = { showLog = false },
            title = { Text("Duel log") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    g.log.asReversed().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = { TextButton(onClick = { showLog = false }) { Text("Close") } },
        )
    }
    if (help) DdHelp { help = false }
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

private fun phaseName(p: Phase) = when (p) {
    Phase.MAIN1 -> "Main Phase 1"
    Phase.BATTLE -> "Battle Phase"
    Phase.MAIN2 -> "Main Phase 2"
}

@Composable
private fun BoardRow(cell: @Composable androidx.compose.foundation.layout.RowScope.(Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        for (i in 0 until DdEngine.ZONES) cell(i)
    }
}

@Composable
private fun DdHelp(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dragon Duel rules") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bring your opponent's LP from ${DdEngine.LP} to 0. You lose if you must draw from an empty deck.")
                Text("Turn: Draw Phase (the first player skips it), Standby, Main Phase 1, Battle Phase, Main Phase 2, End Phase. Hand limit ${DdEngine.HAND_LIMIT}.")
                Text("Once per turn you can Normal Summon or Set one monster. Level 5–6 needs 1 Tribute, Level 7+ needs 2. Set monsters are face-down in Defense Position; Flip Summon them on a later turn.")
                Text("Each Attack Position monster can attack once in the Battle Phase (not on the first turn of the duel). Attack vs Attack: the weaker is destroyed and its controller takes the difference. Attack vs Defense: the defender is destroyed if ATK is higher, with no damage (unless the attacker pierces); if DEF is higher the attacker's controller takes the difference. No monsters? Attack directly.")
                Text("Spells: Normal (once), Quick-Play (can be set and used on the opponent's attack), Continuous and Field (stay on the field), Equip (attach to a monster).")
                Text("Traps are set first and can be activated from the next turn: when attacked, when the opponent summons, or (Counter Traps) when they activate a spell.")
                Text("Fusion monsters wait in the Extra Deck and are summoned with Fusion Dance or Potara Earrings, using the listed materials from your hand or field.")
                Text("Tap a card for what it can do; long-press to read it.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
    )
}

/** A practice duel against the computer, with random decks. */
@Composable
fun DdQuickScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val pool by produceState<List<DCard>?>(null) {
        value = withContext(Dispatchers.IO) { DdCards.parse(context.assets.open("duel/dd_cards.json").bufferedReader().use { it.readText() }) }
    }
    val p = pool ?: return
    var game by remember { mutableIntStateOf(0) }
    var ended by remember { mutableStateOf<Boolean?>(null) }
    androidx.compose.runtime.key(game) {
        val random = remember { Random(System.nanoTime()) }
        val start = remember { DdEngine.start(DdDecks.random(p, random), DdDecks.random(p, random), if (random.nextBoolean()) 0 else 1, random) }
        DdBoard(start, "DRAGON DUEL", "Practice duels: nothing is won or lost.", onQuit = onBack, onEnd = { ended = it.winner == 0 })
    }
    ended?.let { won ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (won) "You win!" else "Defeated") },
            text = { Text(if (won) "Their LP is gone. Well dueled." else "Your LP hit zero. Shuffle up and go again.") },
            confirmButton = { TextButton(onClick = { ended = null; game++ }) { Text("New duel") } },
            dismissButton = { TextButton(onClick = onBack) { Text("Back") } },
        )
    }
}
