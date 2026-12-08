package com.saiyanhabits.ui.duel

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanhabits.R
import com.saiyanhabits.domain.duel.CapsuleFind
import com.saiyanhabits.domain.dd.CardType
import com.saiyanhabits.domain.dd.DCard
import com.saiyanhabits.domain.dd.DdCards
import com.saiyanhabits.domain.dd.DdDecks
import com.saiyanhabits.domain.dd.DdEngine
import com.saiyanhabits.domain.dd.SubKind
import com.saiyanhabits.domain.duel.NodeKind
import com.saiyanhabits.domain.duel.Rival
import com.saiyanhabits.domain.duel.RoadEvent
import com.saiyanhabits.domain.duel.RoadRules
import com.saiyanhabits.domain.duel.RoadRun
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.GoldLettering
import com.saiyanhabits.ui.components.OutlinedText
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** The run in progress, kept while the app is open. */
object RoadSession {
    var run: RoadRun? = null
}

/** What the road screen is showing on top of the map. */
private sealed interface RoadStep {
    data object Map : RoadStep
    data class Duel(val kind: NodeKind, val enemy: String, val art: String, val rival: Rival? = null, val prize: Int? = null) : RoadStep
    data class Reward(val zeni: Int, val choices: List<DCard>, val note: String) : RoadStep
    data class Shop(val offers: List<DCard>) : RoadStep
    data object Rest : RoadStep
    data class Event(val event: RoadEvent) : RoadStep
    data class Message(val title: String, val text: String) : RoadStep
    data object Deck : RoadStep
}

private fun nodeGlyph(kind: NodeKind): String = when (kind) {
    NodeKind.START -> "🏁"
    NodeKind.FIGHT -> "⚔️"
    NodeKind.ELITE -> "💀"
    NodeKind.CAPSULE -> "💊"
    NodeKind.SHOP -> "🛒"
    NodeKind.REST -> "⛺"
    NodeKind.EVENT -> "❓"
    NodeKind.DRAGON_BALL -> "★"
    NodeKind.BOSS -> "👑"
}

private fun nodeColour(kind: NodeKind): Color = when (kind) {
    NodeKind.FIGHT -> Color(0xFF5C6BC0)
    NodeKind.ELITE -> Color(0xFF8E24AA)
    NodeKind.CAPSULE -> Color(0xFFECEFF1)
    NodeKind.SHOP -> Color(0xFF26A69A)
    NodeKind.REST -> Color(0xFF66BB6A)
    NodeKind.EVENT -> Color(0xFFFFB300)
    NodeKind.DRAGON_BALL -> Color(0xFFFF8F00)
    NodeKind.BOSS -> Color(0xFFD32F2F)
    NodeKind.START -> Color(0xFF90A4AE)
}

@Composable
private fun cardArt(name: String): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            listOf("webp", "png").firstNotNullOfOrNull { ext ->
                try {
                    context.assets.open("cards/art/$name.$ext").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 }) }?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
    return image
}

@Composable
private fun Token(art: String, ring: Color, size: Int) {
    val img = cardArt(art)
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color(0xFF222222)).border(3.dp, ring, CircleShape)) {
        img?.let { Image(it, null, contentScale = ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0f, -0.6f), modifier = Modifier.fillMaxSize()) }
    }
}

/** Dragon Road: a run across one region, from the start to the boss. */
@Composable
fun RoadScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val pool by produceState<List<DCard>?>(null) {
        value = withContext(Dispatchers.IO) { DdCards.parse(context.assets.open("duel/dd_cards.json").bufferedReader().use { it.readText() }) }
    }
    val p = pool ?: return
    val random = remember { Random(System.nanoTime()) }
    var run by remember { mutableStateOf(RoadSession.run ?: RoadRules.newRun(DdDecks.random(p, random), random)) }
    fun update(r: RoadRun) {
        run = r
        RoadSession.run = r
    }
    if (RoadSession.run == null) RoadSession.run = run
    var step by remember { mutableStateOf<RoadStep>(RoadStep.Map) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var leaving by remember { mutableStateOf(false) }
    var training by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }

    fun finishRun() {
        RoadSession.run = null
        onBack()
    }

    /** After landing (or being caught): what happens here. */
    fun arrive(r: RoadRun) {
        update(r)
        RoadRules.rivalHere(r)?.let { rival ->
            step = RoadStep.Duel(NodeKind.ELITE, rival.name, rival.art, rival = rival)
            return
        }
        val node = r.map.nodes[r.at]
        if (r.at in r.cleared && node.kind != NodeKind.BOSS) {
            step = RoadStep.Map
            return
        }
        val done = r.copy(cleared = r.cleared + r.at)
        when (node.kind) {
            NodeKind.FIGHT -> step = RoadStep.Duel(NodeKind.FIGHT, listOf("Saibamen", "Frieza Soldiers", "Red Ribbon Army", "Pilaf's Gang").random(random), listOf("saibaman", "frieza_soldier", "red_ribbon_soldier", "pilaf").random(random))
            NodeKind.ELITE -> step = RoadStep.Duel(NodeKind.ELITE, listOf("Captain Ginyu", "Zarbon", "Dodoria", "General Blue").random(random), listOf("captain_ginyu", "zarbon", "dodoria", "general_blue").random(random))
            NodeKind.BOSS -> step = RoadStep.Duel(NodeKind.BOSS, RoadRules.BOSS.name, RoadRules.BOSS.art)
            NodeKind.CAPSULE -> {
                update(done)
                step = when (val f = RoadRules.openCapsule(p, random)) {
                    is CapsuleFind.Zeni -> { update(done.copy(zeni = done.zeni + f.amount)); RoadStep.Message("Capsule!", "${f.amount} Zeni inside.") }
                    is CapsuleFind.Card -> { update(done.copy(deck = done.deck + f.card)); RoadStep.Message("Capsule!", "A card: ${f.card.name}. It joins your deck.") }
                    is CapsuleFind.Heal -> { update(RoadRules.heal(done, f.amount)); RoadStep.Message("Capsule!", "A first-aid kit: +${f.amount} LP.") }
                    is CapsuleFind.Trap -> { update(done.copy(life = maxOf(1, done.life - f.damage))); RoadStep.Message("It's a trap!", "The capsule explodes: -${f.damage} LP.") }
                }
            }
            NodeKind.SHOP -> { update(done); step = RoadStep.Shop(p.shuffled(random).take(3)) }
            NodeKind.REST -> { update(done); step = RoadStep.Rest }
            NodeKind.EVENT -> { update(done); step = RoadStep.Event(RoadRules.EVENTS.random(random)) }
            NodeKind.DRAGON_BALL -> {
                update(done.copy(dragonBalls = done.dragonBalls + 1))
                step = RoadStep.Message("A Dragon Ball!", "You found one. ${done.dragonBalls + 1} of 7. (Gather all seven across a full run for a wish.)")
            }
            NodeKind.START -> step = RoadStep.Map
        }
    }

    // Out of turns: once you're back on the map, the boss comes for you.
    androidx.compose.runtime.LaunchedEffect(step, run.turnsLeft) {
        if (step == RoadStep.Map && run.turnsLeft <= 0 && !run.won && !run.lost) {
            step = RoadStep.Message("Out of time", "${RoadRules.BOSS.name} has found you. No more running.")
        }
    }

    when (val s = step) {
        is RoadStep.Duel -> {
            val start = remember(s) {
                DdEngine.start(
                    run.deck, RoadRules.enemyDeck(p, s.kind, random), if (random.nextBoolean()) 0 else 1, random,
                    lpA = run.life, lpB = if (s.rival != null) RoadRules.RIVAL_LIFE else RoadRules.enemyLife(s.kind),
                )
            }
            DdBoard(
                initial = start,
                title = when {
                    s.kind == NodeKind.BOSS -> "BOSS"
                    s.rival != null -> "RIVAL"
                    s.kind == NodeKind.ELITE -> "ELITE"
                    else -> "FIGHT"
                },
                opponentName = s.enemy,
                quitText = "Running from a fight ends the run.",
                onQuit = { update(run.copy(lost = true)); step = RoadStep.Message("Run over", "You fled the fight. The road ends here.") },
                onEnd = { end ->
                    if (end.winner != 0) {
                        update(run.copy(life = 0, lost = true))
                        step = RoadStep.Message("Defeated", "${s.enemy} wins. The run is over: ${run.cleared.size - 1} spots cleared, ${run.dragonBalls} Dragon Balls found.")
                    } else {
                        val life = maxOf(1, end.p[0].lp)
                        var r = run.copy(life = minOf(run.maxLife, life), cleared = run.cleared + run.at)
                        if (s.rival != null) r = r.copy(rivals = r.rivals - s.rival)
                        update(r)
                        if (s.kind == NodeKind.BOSS) {
                            update(r.copy(won = true))
                            step = RoadStep.Message("Region cleared!", "${s.enemy} is beaten. You cleared the region with ${r.life} LP, ${r.zeni} Zeni and ${r.dragonBalls} Dragon Balls. (Full runs, with three regions, come next.)")
                        } else {
                            val zeni = s.prize ?: RoadRules.zeniFor(s.kind, random)
                            step = RoadStep.Reward(zeni, RoadRules.rewardChoices(p, rare = s.kind == NodeKind.ELITE || s.rival != null, random), "You beat ${s.enemy}.")
                        }
                    }
                },
            )
            return
        }
        else -> Unit
    }

    BackHandler { leaving = true }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF1E3A14))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header: life, Zeni, Dragon Balls, turns, deck.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            IconButton(onClick = { leaving = true }) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = Color.White) }
            OutlinedText("DRAGON ROAD", TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Black), fill = GoldLettering, outlineWidth = 3.dp, modifier = Modifier.weight(1f))
            TextButton(onClick = { step = RoadStep.Deck }) { Text("Deck ${run.deck.size}", color = Color.White) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Text("LP ${run.life}", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFFFF8A80)))
            Text("Z ${run.zeni}", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFFFFE082)))
            Text("★ ${run.dragonBalls}/7", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFFFFB74D)))
            Spacer(Modifier.weight(1f))
            Box(Modifier.background(Color(0xCC5D1010), RoundedCornerShape(8.dp)).border(2.dp, Color(0xFFFFC107), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 2.dp)) {
                Text("${run.turnsLeft}", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color(0xFF90CAF9)))
            }
        }
        // The map.
        val dests = picked?.let { RoadRules.destinations(run, run.moves[it]).toSet() }.orEmpty()
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(8.dp)) {
            val w = maxWidth
            val h = maxHeight
            Canvas(Modifier.fillMaxSize()) {
                // Grass with a few darker patches.
                drawRect(Brush.verticalGradient(listOf(Color(0xFF6FBF3A), Color(0xFF4E9A2A), Color(0xFF3E8A24))))
                val patches = Random(run.map.nodes.size * 31 + run.map.edges.size)
                repeat(14) {
                    drawCircle(Color(0x22000000), radius = size.minDimension * (0.05f + patches.nextFloat() * 0.08f), center = Offset(patches.nextFloat() * size.width, patches.nextFloat() * size.height))
                }
                // Paths: glowing green lines.
                for ((a, b) in run.map.edges) {
                    val na = run.map.nodes[a]
                    val nb = run.map.nodes[b]
                    val pa = Offset(na.x * size.width, na.y * size.height)
                    val pb = Offset(nb.x * size.width, nb.y * size.height)
                    drawLine(Color(0x5539FF6A), pa, pb, strokeWidth = 14f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF4CFF7A), pa, pb, strokeWidth = 5f, cap = StrokeCap.Round)
                }
            }
            // Spots.
            for (n in run.map.nodes) {
                val cleared = n.id in run.cleared && n.kind != NodeKind.BOSS
                val target = n.id in dests
                val sizeDp = if (n.kind == NodeKind.BOSS) 46 else 34
                Box(
                    Modifier
                        .offset(w * n.x - (sizeDp / 2).dp, h * n.y - (sizeDp / 2).dp)
                        .size(sizeDp.dp)
                        .clip(CircleShape)
                        .background(if (cleared) Color(0xFF7D8B70) else nodeColour(n.kind))
                        .border(if (target) 4.dp else 2.dp, if (target) Color(0xFFFFEB3B) else Color(0xFF1B1B1B), CircleShape)
                        .clickable(enabled = target) {
                            val card = picked ?: return@clickable
                            picked = null
                            arrive(RoadRules.move(run, card, n.id, random))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (cleared) "·" else nodeGlyph(n.kind),
                        style = TextStyle(fontSize = if (n.kind == NodeKind.BOSS) 22.sp else 16.sp, color = if (n.kind == NodeKind.DRAGON_BALL) Color(0xFFD32F2F) else Color.Black, fontWeight = FontWeight.Black),
                    )
                }
            }
            // Rivals and you.
            for (r in run.rivals) {
                val n = run.map.nodes[r.at]
                Box(Modifier.offset(w * n.x - 4.dp, h * n.y - 38.dp)) { Token(r.art, Color(0xFFE53935), 30) }
            }
            val me = run.map.nodes[run.at]
            Box(Modifier.offset(w * me.x - 22.dp, h * me.y - 46.dp)) { Token("goku_saiyan_saga", Color(0xFF42A5F5), 36) }
        }
        // Movement cards.
        Text(
            if (picked == null) "Pick a movement card, then a glowing spot." else "Tap a glowing spot ${run.moves[picked!!]} steps away.",
            style = TextStyle(fontSize = 12.sp, color = Color.White, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            run.moves.forEachIndexed { i, steps ->
                val on = picked == i
                Box(
                    Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF1E88E5), Color(0xFF0D47A1))))
                        .border(if (on) 3.dp else 1.5.dp, if (on) Color(0xFFFFEB3B) else Color.White, RoundedCornerShape(10.dp))
                        .clickable { picked = if (on) null else i },
                    contentAlignment = Alignment.Center,
                ) {
                    OutlinedText("$steps", TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black), fill = GoldLettering, outlineWidth = 3.dp)
                }
            }
        }
    }

    // Overlays on the map.
    when (val s = step) {
        is RoadStep.Reward -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Victory!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${s.note} +${s.zeni} Zeni. Take one card for your deck:")
                    s.choices.forEach { c ->
                        DbzSecondaryButton(onClick = {
                            update(run.copy(zeni = run.zeni + s.zeni, deck = run.deck + c))
                            step = RoadStep.Map
                        }, modifier = Modifier.fillMaxWidth()) { Text("${c.name} · ${cardSummary(c)}") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { update(run.copy(zeni = run.zeni + s.zeni)); step = RoadStep.Map }) { Text("Skip the card") } },
        )
        is RoadStep.Shop -> AlertDialog(
            onDismissRequest = { step = RoadStep.Map },
            title = { Text("Bulma's travelling shop") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("You have ${run.zeni} Zeni.", color = SaiyanColors.Gold)
                    s.offers.forEach { c ->
                        val price = RoadRules.cardPrice(c)
                        DbzSecondaryButton(
                            onClick = { update(run.copy(zeni = run.zeni - price, deck = run.deck + c)); step = RoadStep.Shop(s.offers - c) },
                            enabled = run.zeni >= price,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("${c.name} · $price Z") }
                    }
                    DbzSecondaryButton(
                        onClick = { update(RoadRules.heal(run.copy(zeni = run.zeni - RoadRules.HEAL_PRICE), RoadRules.HEAL_AMOUNT)) },
                        enabled = run.zeni >= RoadRules.HEAL_PRICE && run.life < run.maxLife,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Heal ${RoadRules.HEAL_AMOUNT} · ${RoadRules.HEAL_PRICE} Z") }
                    DbzSecondaryButton(
                        onClick = { step = RoadStep.Deck; removing = true },
                        enabled = run.zeni >= RoadRules.REMOVE_PRICE && run.deck.count { it.sub != SubKind.FUSION } > 30,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Drop a card from your deck · ${RoadRules.REMOVE_PRICE} Z") }
                }
            },
            confirmButton = { TextButton(onClick = { step = RoadStep.Map }) { Text("Leave") } },
        )
        RoadStep.Rest -> AlertDialog(
            onDismissRequest = {},
            title = { Text("A quiet camp") },
            text = { Text("Rest to recover ${RoadRules.REST_HEAL} LP, or train one monster: +300 ATK and DEF for the rest of the run.") },
            confirmButton = { TextButton(onClick = { update(RoadRules.heal(run, RoadRules.REST_HEAL)); step = RoadStep.Map }) { Text("Rest") } },
            dismissButton = { TextButton(onClick = { training = true; step = RoadStep.Deck }) { Text("Train") } },
        )
        is RoadStep.Event -> {
            val e = s.event
            AlertDialog(
                onDismissRequest = {},
                icon = { Token(e.art, Color(0xFFFFB300), 56) },
                title = { Text(e.who) },
                text = { Text(e.text) },
                confirmButton = { TextButton(onClick = { step = eventYes(e, run, p, random, ::update) }) { Text(e.yes) } },
                dismissButton = { TextButton(onClick = { step = eventNo(e, run, ::update) }) { Text(e.no) } },
            )
        }
        is RoadStep.Message -> AlertDialog(
            onDismissRequest = {},
            title = { Text(s.title) },
            text = { Text(s.text) },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        run.won || run.lost -> finishRun()
                        s.title == "Out of time" -> step = RoadStep.Duel(NodeKind.BOSS, RoadRules.BOSS.name, RoadRules.BOSS.art)
                        else -> step = RoadStep.Map
                    }
                }) { Text(if (run.won || run.lost) "Back to Card Battle" else "OK") }
            },
        )
        RoadStep.Deck -> DeckDialog(
            deck = run.deck,
            mode = when {
                training -> "train"
                removing -> "remove"
                else -> "view"
            },
            onPick = { i ->
                val c = run.deck[i]
                if (training) {
                    update(run.copy(deck = run.deck.toMutableList().also { it[i] = RoadRules.train(c) }))
                } else if (removing) {
                    update(run.copy(zeni = run.zeni - RoadRules.REMOVE_PRICE, deck = run.deck.toMutableList().also { it.removeAt(i) }))
                }
                training = false
                removing = false
                step = RoadStep.Map
            },
            onClose = {
                if (training) update(RoadRules.heal(run, RoadRules.REST_HEAL))
                training = false
                removing = false
                step = RoadStep.Map
            },
        )
        else -> Unit
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text("Leave the road?") },
            text = { Text("Your run is kept while the app stays open. Pick it up from Card Battle.") },
            confirmButton = { TextButton(onClick = onBack) { Text("Leave for now") } },
            dismissButton = { TextButton(onClick = { leaving = false; finishRun() }) { Text("Abandon run") } },
        )
    }
}

private fun cardSummary(c: DCard): String = when (c.type) {
    CardType.MONSTER -> "Level ${c.level} · ${c.atk}/${c.def}" + if (c.sub == SubKind.EFFECT) " · effect" else ""
    else -> c.typeLine
}

private fun eventYes(e: RoadEvent, run: RoadRun, pool: List<DCard>, random: Random, update: (RoadRun) -> Unit): RoadStep = when (e.id) {
    "oolong" -> if (run.zeni < 20) RoadStep.Message("Oolong", "\"No Zeni, no capsule.\" He wanders off.") else {
        val card = pool.filter { it.sub != SubKind.FUSION && (it.type != CardType.MONSTER || it.level >= 5) }.random(random)
        update(run.copy(zeni = run.zeni - 20, deck = run.deck + card))
        RoadStep.Message("Oolong", "Inside: ${card.name}! It joins your deck.")
    }
    "korin" -> {
        val bean = pool.first { it.id == "senzu_bean" }
        update(run.copy(life = maxOf(1, run.life - 1000), deck = run.deck + bean))
        RoadStep.Message("Korin", "A long climb (-1000 LP). Korin hands you a Senzu Bean card.")
    }
    "roshi" -> {
        val fighters = run.deck.withIndex().filter { it.value.type == CardType.MONSTER && it.value.sub != SubKind.FUSION }
        if (fighters.isEmpty()) RoadStep.Message("Master Roshi", "\"No fighters to train? Then nap.\"") else {
            val pick = fighters.random(random)
            update(run.copy(life = maxOf(1, run.life - 500), deck = run.deck.toMutableList().also { it[pick.index] = RoadRules.train(pick.value) }))
            RoadStep.Message("Master Roshi", "Gruelling training (-500 LP). ${pick.value.name} is stronger: +300 ATK and DEF.")
        }
    }
    "baba" -> if (run.zeni < 15) RoadStep.Message("Fortuneteller Baba", "\"No payment, no prophecy.\"") else {
        update(run.copy(zeni = run.zeni - 15, turnsLeft = run.turnsLeft + 2))
        RoadStep.Message("Fortuneteller Baba", "The crystal ball flashes. +2 turns.")
    }
    "yamcha" -> RoadStep.Duel(NodeKind.FIGHT, "Yamcha", "yamcha_wolf_fang_fist", prize = 40)
    "bulma" -> {
        update(run.copy(zeni = run.zeni + 30, turnsLeft = run.turnsLeft - 1))
        RoadStep.Message("Bulma", "You get the car running (-1 turn). \"Thanks! Here, for your trouble.\" +30 Zeni.")
    }
    else -> RoadStep.Map
}

private fun eventNo(e: RoadEvent, run: RoadRun, update: (RoadRun) -> Unit): RoadStep = when (e.id) {
    "roshi" -> {
        update(RoadRules.heal(run, 1500))
        RoadStep.Message("Master Roshi", "A long nap under the palm tree. +1500 LP.")
    }
    "yamcha" -> {
        update(run.copy(zeni = maxOf(0, run.zeni - 10)))
        RoadStep.Message("Yamcha", "You pay the toll. He seems almost disappointed.")
    }
    else -> RoadStep.Map
}

@Composable
private fun DeckDialog(deck: List<DCard>, mode: String, onPick: (Int) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text(
                when (mode) {
                    "train" -> "Train which fighter?"
                    "remove" -> "Drop which card?"
                    else -> "Your deck (${deck.size})"
                },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                deck.withIndex().sortedWith(compareBy({ it.value.type }, { it.value.level })).forEach { (i, c) ->
                    val can = (mode == "remove" && c.sub != SubKind.FUSION) || (mode == "train" && c.type == CardType.MONSTER && c.sub != SubKind.FUSION)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = can) { onPick(i) }
                            .padding(vertical = 4.dp),
                    ) {
                        Box(Modifier.size(22.dp).background(Color(0xFF1565C0), CircleShape), contentAlignment = Alignment.Center) {
                            Text(if (c.type == CardType.MONSTER) "${c.level}" else if (c.type == CardType.SPELL) "S" else "T", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.White))
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontWeight = FontWeight.Bold, color = if (mode != "view" && !can) Color.Gray else Color.Unspecified)
                            Text(cardSummary(c), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(if (mode == "train") "Rest instead" else "Close") } },
    )
}

/** The Card Battle hub panel for Dragon Road. */
@Composable
fun RoadEntryButtons(onRun: () -> Unit, onQuick: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DbzPrimaryButton(onClick = onRun, modifier = Modifier.weight(1f)) { Text(if (RoadSession.run != null) "Continue run" else "Start a run") }
        DbzSecondaryButton(onClick = onQuick, modifier = Modifier.weight(1f)) { Text("Quick duel") }
    }
}
