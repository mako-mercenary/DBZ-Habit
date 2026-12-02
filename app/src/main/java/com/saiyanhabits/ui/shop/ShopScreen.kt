package com.saiyanhabits.ui.shop

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanhabits.GameConfig
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.Purchase
import com.saiyanhabits.data.Song
import com.saiyanhabits.domain.CardDef
import com.saiyanhabits.domain.MiniJson
import com.saiyanhabits.domain.PackKind
import com.saiyanhabits.ui.cards.NewCardsDialog
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.GoldLettering
import com.saiyanhabits.ui.components.OutlinedText
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** A picture from the app's assets, loaded off the main thread. Null until loaded or if missing. */
@Composable
private fun assetImage(path: String): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            try {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }
    return image
}

/** Bulma's lines in the shop, from assets/dialogue/shop.json. */
private class ShopLines(private val lines: Map<String, List<String>>) {
    fun pick(key: String): String = lines[key]?.randomOrNull() ?: ""

    companion object {
        fun load(context: android.content.Context): ShopLines = try {
            val text = context.assets.open("dialogue/shop.json").bufferedReader().use { it.readText() }
            val map = MiniJson.parse(text) as Map<*, *>
            ShopLines(map.entries.associate { (k, v) -> k.toString() to (v as List<*>).map { it.toString() } })
        } catch (_: Exception) {
            ShopLines(emptyMap())
        }
    }
}

private val PanelEdge = Color(0xFFFF9F1C)
private val PanelFill = Brush.verticalGradient(listOf(Color(0xF0151230), Color(0xF00B0A1C)))

/** The Capsule Corp shop: Bulma behind the counter, card packs and songs for Zeni. */
@Composable
fun ShopScreen(onOpenLibrary: () -> Unit = {}) {
    val context = LocalContext.current
    val app = context.applicationContext as SaiyanApp
    val shop = app.shopRepository
    val scope = rememberCoroutineScope()
    val lines = remember { ShopLines.load(context) }
    val balance by app.zeniRepository.balance.collectAsState(initial = 0L)
    val owned by shop.ownedSongs.collectAsState(initial = emptyList())
    var say by remember { mutableStateOf(lines.pick("greet")) }
    var cheerUntil by remember { mutableLongStateOf(0L) }
    var confirm by remember { mutableStateOf<PackKind?>(null) }
    var confirmSong by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<PackKind?>(null) }
    var opened by remember { mutableStateOf<Pair<PackKind, List<CardDef>>?>(null) }
    var bursting by remember { mutableStateOf<PackKind?>(null) }
    var newSong by remember { mutableStateOf<Song?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun cheer() {
        cheerUntil = System.currentTimeMillis() + 2500
    }

    fun handle(p: Purchase) {
        when (p) {
            is Purchase.Pack -> {
                cheer()
                say = lines.pick(if (p.kind == PackKind.EPIC) "epic" else "pack")
                bursting = p.kind
                opened = p.kind to p.cards
            }
            is Purchase.NewSong -> {
                cheer()
                say = lines.pick("song")
                newSong = p.song
            }
            Purchase.TooPoor -> say = lines.pick("poor")
            Purchase.NothingLeft -> say = lines.pick("all_songs")
        }
    }

    // Opening a pack: a burst of light, then the cards turn over.
    val burstKind = bursting
    if (burstKind != null) {
        PackBurst(burstKind) { bursting = null }
        return
    }
    opened?.let { (kind, cards) ->
        NewCardsDialog(kind.title + "!", cards, onDone = { opened = null })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1440), Color(0xFF1A0B33))))
            .verticalScroll(rememberScrollState()),
    ) {
        ShopHeader(balance = balance, say = say, cheering = System.currentTimeMillis() < cheerUntil, cheerUntil = cheerUntil)

        // Card packs.
        ShopSection("CARD PACKS", "Collect cards for Card Battle. Every pack holds 5.") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                PackKind.entries.forEach { kind ->
                    PackTile(
                        kind = kind,
                        price = shop.price(kind),
                        onBuy = { confirm = kind },
                        onInfo = { info = kind },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Songs.
        val total = shop.allSongs.size
        ShopSection("SONG TRACKS", "New music for Vegeta's gravity room. Each one is a surprise.") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MysterySongRow(
                    ownedCount = owned.size,
                    total = total,
                    onBuy = { if (owned.size >= total) say = lines.pick("all_songs") else confirmSong = true },
                )
                Text("YOUR SONGS", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = SaiyanColors.Gold))
                SongPreviews(owned)
            }
        }
        // Books.
        ShopSection("BOOKS", "Written by people you know. Three new ones a day.") {
            com.saiyanhabits.ui.books.BookStall(onOpenLibrary = onOpenLibrary, onMessage = { say = it })
        }
        Spacer(Modifier.height(16.dp))
    }

    confirm?.let { kind ->
        val price = shop.price(kind)
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Buy a ${kind.title}?") },
            text = { Text("${kind.blurb}\n\nCosts ${fmt(price)} Zeni. You have ${fmt(balance)}.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    confirm = null
                    busy = true
                    scope.launch {
                        handle(shop.buyPack(kind))
                        busy = false
                    }
                }) { Text("Buy") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Not now") } },
        )
    }
    if (confirmSong) {
        AlertDialog(
            onDismissRequest = { confirmSong = false },
            title = { Text("Buy a mystery song?") },
            text = { Text("Unlocks a random song you don't have yet, for Vegeta's game and the background music.\n\nCosts ${fmt(GameConfig.SHOP_SONG)} Zeni. You have ${fmt(balance)}.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    confirmSong = false
                    busy = true
                    scope.launch {
                        handle(shop.buySong())
                        busy = false
                    }
                }) { Text("Buy") }
            },
            dismissButton = { TextButton(onClick = { confirmSong = false }) { Text("Not now") } },
        )
    }
    info?.let { kind ->
        AlertDialog(
            onDismissRequest = { info = null },
            title = { Text(kind.title) },
            text = {
                Text(
                    kind.blurb + "\n\nDaily pack odds: common 60%, rare 28%, epic 10%, legendary 2%. " +
                        "Signature and bond cards are never in packs. Duplicates are kept.",
                )
            },
            confirmButton = { TextButton(onClick = { info = null }) { Text("Got it") } },
        )
    }
    newSong?.let { s ->
        AlertDialog(
            onDismissRequest = { newSong = null },
            title = { Text("New song unlocked!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    assetImage(s.thumbPath)?.let {
                        Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
                    }
                    Text(s.title, style = MaterialTheme.typography.titleLarge)
                    Text("It's in Vegeta's game now.")
                }
            },
            confirmButton = { TextButton(onClick = { newSong = null }) { Text("Nice!") } },
        )
    }
}

private fun fmt(n: Number): String = String.format(Locale.US, "%,d", n.toLong())

/** The shop room, Bulma behind the counter, her speech bubble and your Zeni. */
@Composable
private fun ShopHeader(balance: Long, say: String, cheering: Boolean, cheerUntil: Long) {
    val room = assetImage("shop/shop_bg.webp")
    val idle = assetImage("shop/shop_bulma_idle.webp")
    val cheer = assetImage("shop/shop_bulma_cheer.webp")
    val coin = assetImage("shop/shop_zeni_coin.webp")
    // Back to the idle pose once the cheer is over.
    var cheerNow by remember(cheerUntil) { mutableStateOf(cheering) }
    LaunchedEffect(cheerUntil) {
        val left = cheerUntil - System.currentTimeMillis()
        if (left > 0) {
            cheerNow = true
            delay(left)
        }
        cheerNow = false
    }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(cheerUntil) {
        if (cheerUntil > 0) {
            hop.snapTo(0f)
            hop.animateTo(1f, tween(220))
            hop.animateTo(0f, tween(260))
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1080f / 900f)) {
        val w = maxWidth
        val h = maxHeight
        room?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        // Bulma: 700 x 760 art, her arms on the counter (about 87% of the way down the room).
        val bulma = if (cheerNow) cheer ?: idle else idle
        bulma?.let {
            val bw = w * 0.52f
            val bh = bw * (760f / 700f)
            Image(
                it,
                contentDescription = "Bulma",
                modifier = Modifier
                    .offset(x = w * 0.13f, y = h * 0.867f - bh)
                    .size(bw, bh)
                    .graphicsLayer { translationY = -hop.value * 14.dp.toPx() },
            )
        }
        // Zeni, top right.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 8.dp, end = 10.dp)
                .background(Color(0xE60B0A1C), RoundedCornerShape(50))
                .border(2.dp, Brush.verticalGradient(listOf(Color(0xFFFFE680), Color(0xFFE89B00))), RoundedCornerShape(50))
                .padding(start = 4.dp, end = 14.dp, top = 3.dp, bottom = 3.dp),
        ) {
            coin?.let { Image(it, null, Modifier.size(26.dp)) }
            Spacer(Modifier.width(6.dp))
            OutlinedText(fmt(balance), TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic), fill = GoldLettering, outlineWidth = 3.dp)
        }
        // Title, top left.
        Column(Modifier.statusBarsPadding().padding(start = 12.dp, top = 6.dp)) {
            OutlinedText("CAPSULE CORP", TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic), outlineWidth = 3.dp)
            OutlinedText("SHOP", TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic), fill = GoldLettering, outlineWidth = 4.dp)
        }
        // Her speech bubble, over the shelves.
        if (say.isNotBlank()) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = h * 0.36f)
                    .padding(end = 10.dp)
                    .width(w * 0.42f)
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .border(2.5.dp, Color(0xFF14102A), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(say, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = Color(0xFF14102A)))
            }
        }
    }
}

/** A glowing panel with a slanted heading, as in the mock-up. */
@Composable
private fun ShopSection(title: String, caption: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .fillMaxWidth()
            .background(PanelFill, RoundedCornerShape(14.dp))
            .border(2.dp, Brush.verticalGradient(listOf(Color(0xFFFFC25A), PanelEdge, Color(0xFF9A4A00))), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedText(title, TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic), outlineWidth = 3.dp)
            Spacer(Modifier.width(10.dp))
            Text(caption, style = TextStyle(fontSize = 11.sp, fontStyle = FontStyle.Italic, color = Color.White.copy(alpha = 0.85f)))
        }
        content()
    }
}

/** A Zeni price on a dark pill with the coin. */
@Composable
private fun PricePill(price: Int, modifier: Modifier = Modifier) {
    val coin = assetImage("shop/shop_zeni_coin.webp")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(Color(0xFF0B0A14), RoundedCornerShape(50))
            .border(1.5.dp, Color(0xFFFFC107), RoundedCornerShape(50))
            .padding(start = 3.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
    ) {
        coin?.let { Image(it, null, Modifier.size(22.dp)) }
        Spacer(Modifier.width(5.dp))
        Text(fmt(price), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color.White))
    }
}

@Composable
private fun PackTile(kind: PackKind, price: Int, onBuy: () -> Unit, onInfo: () -> Unit, modifier: Modifier = Modifier) {
    val art = assetImage(if (kind == PackKind.EPIC) "shop/shop_pack_epic.webp" else "shop/shop_pack_standard.webp")
    val glow = if (kind == PackKind.EPIC) Color(0xFFB04DFF) else Color(0xFFFF8A1F)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(600f / 840f)
                .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), Color.Transparent)))
                .clickable(onClick = onBuy),
        ) {
            art?.let { Image(it, kind.title, modifier = Modifier.fillMaxSize()) }
            // Info, bottom right of the pack.
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .background(Color(0xFF14102A), CircleShape)
                    .border(1.5.dp, Color.White, CircleShape)
                    .clickable(onClick = onInfo),
                contentAlignment = Alignment.Center,
            ) {
                Text("i", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = Color.White))
            }
        }
        OutlinedText(kind.title.uppercase(), TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic), fill = GoldLettering, outlineWidth = 3.dp)
        PricePill(price, Modifier.clickable(onClick = onBuy))
    }
}

/** The one song on sale: a random one you don't have. */
@Composable
private fun MysterySongRow(ownedCount: Int, total: Int, onBuy: () -> Unit) {
    val disc = assetImage("shop/shop_song_mystery.webp")
    val allOwned = ownedCount >= total
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(Color(0xFF2A1A5A), Color(0xFF151230))), RoundedCornerShape(12.dp))
            .border(1.5.dp, Color(0xFF6C5BD8), RoundedCornerShape(12.dp))
            .padding(8.dp),
    ) {
        disc?.let { Image(it, null, Modifier.size(64.dp)) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(if (allOwned) "All songs found!" else "Mystery track", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = Color.White))
            Text("$ownedCount of $total songs owned", style = TextStyle(fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f)))
        }
        if (!allOwned) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PricePill(GameConfig.SHOP_SONG)
                DbzPrimaryButton(onClick = onBuy) { Text("BUY", fontWeight = FontWeight.Black) }
            }
        }
    }
}

/** Your songs, each with its picture and a short preview. */
@Composable
private fun SongPreviews(songs: List<Song>) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf<String?>(null) }
    val player = remember { MediaPlayer() }
    val app = context.applicationContext as SaiyanApp
    DisposableEffect(Unit) {
        onDispose {
            player.release()
            app.music.hold(false)
        }
    }
    LaunchedEffect(playing) { app.music.hold(playing != null) }
    LaunchedEffect(playing) {
        val file = playing ?: run {
            if (player.isPlaying) player.stop()
            return@LaunchedEffect
        }
        val song = songs.firstOrNull { it.file == file } ?: return@LaunchedEffect
        try {
            player.reset()
            context.assets.openFd(song.assetPath).use { fd -> player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            player.prepare()
            // Start a little way in, past any quiet intro.
            player.seekTo((player.duration * 0.2).toInt())
            player.start()
            delay(GameConfig.SHOP_PREVIEW_MS)
            player.pause()
        } catch (_: Exception) {
        }
        playing = null
    }
    songs.forEach { s ->
        val thumb = assetImage(s.thumbPath)
        val on = playing == s.file
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF151230), RoundedCornerShape(12.dp))
                .border(1.dp, if (on) Color(0xFFFFC107) else Color(0xFF3A3360), RoundedCornerShape(12.dp))
                .clickable { playing = if (on) null else s.file }
                .padding(6.dp),
        ) {
            Box(Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF2A2350))) {
                thumb?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(34.dp).background(Color(0x33FFFFFF), CircleShape).border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (on) "■" else "▶", style = TextStyle(fontSize = 14.sp, color = Color.White))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = Color.White))
                Text(if (on) "Playing preview…" else if (s.free) "Free song" else "Owned", style = TextStyle(fontSize = 11.sp, color = SaiyanColors.Gold))
            }
        }
    }
}

/** The moment a pack opens: the pack shakes, then a burst of light. */
@Composable
private fun PackBurst(kind: PackKind, onDone: () -> Unit) {
    val pack = assetImage(if (kind == PackKind.EPIC) "shop/shop_pack_epic.webp" else "shop/shop_pack_standard.webp")
    val burst = assetImage("shop/shop_pack_burst.webp")
    val shake = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        repeat(4) {
            shake.animateTo(1f, tween(50))
            shake.animateTo(-1f, tween(70))
        }
        shake.animateTo(0f, tween(40))
        flash.animateTo(1f, tween(380))
        delay(150)
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1F5C), Color(0xFF3B1060)))),
        contentAlignment = Alignment.Center,
    ) {
        burst?.let {
            Image(
                it,
                null,
                Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
                    alpha = flash.value
                    scaleX = 0.5f + flash.value * 1.3f
                    scaleY = 0.5f + flash.value * 1.3f
                    rotationZ = flash.value * 25f
                },
            )
        }
        pack?.let {
            Image(
                it,
                kind.title,
                Modifier.fillMaxWidth(0.55f).aspectRatio(600f / 840f).graphicsLayer {
                    rotationZ = shake.value * 6f
                    alpha = 1f - flash.value
                    scaleX = 1f + flash.value * 0.3f
                    scaleY = 1f + flash.value * 0.3f
                },
            )
        }
    }
}
