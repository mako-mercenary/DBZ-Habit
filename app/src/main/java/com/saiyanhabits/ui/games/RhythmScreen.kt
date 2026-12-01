package com.saiyanhabits.ui.games

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanhabits.GameConfig
import com.saiyanhabits.R
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.PlayResult
import com.saiyanhabits.data.Song
import com.saiyanhabits.data.SongLibrary
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.MiniGame
import com.saiyanhabits.domain.games.ChartMaker
import com.saiyanhabits.domain.games.Judgement
import com.saiyanhabits.domain.games.Note
import com.saiyanhabits.domain.games.RhythmLevel
import com.saiyanhabits.domain.games.RhythmRun
import com.saiyanhabits.domain.games.RhythmScoring
import com.saiyanhabits.ui.components.ChoiceTile
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.GoldLettering
import com.saiyanhabits.ui.components.MentorPortrait
import com.saiyanhabits.ui.components.MeterBar
import com.saiyanhabits.ui.components.OutlinedText
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/** Lane colours, left to right: blue, green, yellow, red. */
private val LaneColors = listOf(Color(0xFF2F8CFF), Color(0xFF3DDC5A), Color(0xFFFFD21F), Color(0xFFFF3B3B))

private enum class Step { PICK, CALIBRATE, LOADING, PLAYING, RESULT }

/** What a finished song came to. */
private data class RunOutcome(
    val score: Long,
    val judged: Map<Judgement, Int>,
    val bestStreak: Int,
    val hits: Int,
    val total: Int,
    val collapsed: Boolean,
)

/** Vegeta's push-up poses, from the owner's art in assets/games/rhythm. Null where a picture is missing. */
private class PushUpArt(
    val room: ImageBitmap?,
    val down: ImageBitmap?,
    val half: ImageBitmap?,
    val up: ImageBitmap?,
    val struggle: ImageBitmap?,
    val ssDown: ImageBitmap?,
    val ssUp: ImageBitmap?,
)

private fun loadArt(context: android.content.Context): PushUpArt {
    fun load(name: String): ImageBitmap? = try {
        context.assets.open("games/rhythm/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
    return PushUpArt(
        load("rhythm_bg"), load("rhythm_vegeta_down"), load("rhythm_vegeta_half"), load("rhythm_vegeta_up"),
        load("rhythm_vegeta_struggle"), load("rhythm_vegeta_ss_down"), load("rhythm_vegeta_ss_up"),
    )
}

/**
 * Vegeta's game: push-ups to your music in the gravity room. Once a day, an
 * official run (a song and gravity picked for the day) pays Zeni and bond;
 * after that, play any song for fun.
 */
@Composable
fun RhythmScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as SaiyanApp
    val library = remember { SongLibrary(context) }
    val ownedSongs by app.shopRepository.ownedSongs.collectAsState(initial = null)
    val songs = ownedSongs.orEmpty()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now().toEpochDay() }
    val official = remember(songs.size) { RhythmRun.officialRun(songs.size, today) }
    var officialDone by remember { mutableStateOf<Boolean?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) { officialDone = app.zeniRepository.paidToday(ZENI_SOURCE) }
    var step by remember { mutableStateOf(Step.PICK) }
    var song by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(songs) { if (song == null) song = songs.firstOrNull() }
    var level by remember { mutableStateOf(RhythmLevel.NORMAL) }
    var isOfficial by remember { mutableStateOf(false) }
    var loading by remember { mutableFloatStateOf(0f) }
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    var outcome by remember { mutableStateOf<RunOutcome?>(null) }
    var result by remember { mutableStateOf<PlayResult?>(null) }
    var zeniEarned by remember { mutableIntStateOf(0) }
    var previousBest by remember { mutableStateOf<Long?>(null) }
    val dialogue by produceState<com.saiyanhabits.domain.MentorDialogue?>(null) { value = app.dialogue.all()[Mentor.VEGETA] }
    val plays by remember { app.gameRepository.plays(MiniGame.RHYTHM) }.collectAsState(initial = emptyList())
    val art by produceState<PushUpArt?>(null) { value = withContext(Dispatchers.IO) { loadArt(context) } }
    val balance by app.zeniRepository.balance.collectAsState(initial = 0L)

    fun bestFor(s: Song, l: RhythmLevel): Long? = plays.filter { RhythmRun.isPlayOf(it.detail, s.file, l) }.maxOfOrNull { it.score }
    fun bestGrade(s: Song, l: RhythmLevel): String? =
        plays.filter { RhythmRun.isPlayOf(it.detail, s.file, l) }.mapNotNull { RhythmRun.accuracyOf(it.detail) }.maxOrNull()?.let { RhythmRun.grade(it) }
    val offsetMs by app.prefs.rhythmOffsetMs.collectAsState()

    fun load(s: Song, l: RhythmLevel, counts: Boolean) {
        song = s
        level = l
        isOfficial = counts
        step = Step.LOADING
        loading = 0f
        scope.launch {
            notes = ChartMaker.make(library.onsets(s) { loading = it }, l)
            step = Step.PLAYING
        }
    }

    when (step) {
        Step.PICK -> Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF2A0B33), Color(0xFF4A0E2A), Color(0xFF1A0B0B))))
                .statusBarsPadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = Color.White) }
                OutlinedText("GRAVITY ROOM", MaterialTheme.typography.titleLarge, outlineWidth = 4.dp, modifier = Modifier.weight(1f))
                OutlinedText(String.format(Locale.US, "%,d Zeni", balance), MaterialTheme.typography.titleSmall, fill = GoldLettering, outlineWidth = 3.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                MentorPortrait(Mentor.VEGETA, Modifier.size(64.dp))
                Text(dialogue?.game?.firstOrNull() ?: "", color = Color.White, modifier = Modifier.padding(start = 12.dp))
            }
            // The day's official run.
            val run = official
            if (run != null) {
                val runSong = songs[run.first]
                DbzPanel(style = if (officialDone == false) PanelStyle.Orange else PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TabLabel("Today's official run")
                        Text(runSong.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text("${run.second.title} · ${run.second.caption}", style = MaterialTheme.typography.bodyMedium, color = SaiyanColors.Gold)
                        if (officialDone == false) {
                            Text(
                                "Pays ${GameConfig.RHYTHM_RUN_ZENI} Zeni and ${GameConfig.RHYTHM_RUN_BOND_XP} bond with Vegeta, plus " +
                                    GameConfig.RHYTHM_ACCURACY_BONUS.joinToString(" / ") { "+${it.second}" } + " Zeni at " +
                                    GameConfig.RHYTHM_ACCURACY_BONUS.joinToString(" / ") { "${it.first}%" } + " of notes hit. Once a day.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                            DbzPrimaryButton(onClick = { load(runSong, run.second, counts = true) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Start the official run")
                            }
                        } else if (officialDone == true) {
                            Text("Done for today. Free play below is just for fun.", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                        }
                    }
                }
            }
            // Free play.
            TabLabel(if (officialDone == true) "Free play" else "Free play (after the official run)")
            if (ownedSongs != null && songs.isEmpty()) Text("No songs found in assets/music.", color = SaiyanColors.TextDim)
            val more = app.shopRepository.allSongs.size - songs.size
            if (ownedSongs != null && more > 0) {
                Text("$more more songs to find in the Capsule Corp shop.", color = SaiyanColors.Gold, style = MaterialTheme.typography.bodySmall)
            }
            songs.forEach { s ->
                ChoiceTile(
                    song == s,
                    { song = s },
                    s.title,
                    bestFor(s, level)?.let { best ->
                        "Best ${String.format(Locale.US, "%,d", best)}" + (bestGrade(s, level)?.let { "  ·  Grade $it" } ?: "")
                    } ?: "Not played yet",
                    Modifier.fillMaxWidth(),
                )
            }
            TabLabel("Gravity")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RhythmLevel.entries.forEach { l -> ChoiceTile(level == l, { level = l }, l.title, l.caption, Modifier.weight(1f)) }
            }
            Text(
                "Tap a lane's button as each orb reaches it. Every hit is a push-up; a miss and Vegeta hits the floor. " +
                    "Misses drain stamina. Fill the power meter with a streak and Vegeta goes Super Saiyan: double points for ${GameConfig.RHYTHM_POWER_SECONDS} seconds.",
                color = SaiyanColors.TextDim,
                style = MaterialTheme.typography.bodySmall,
            )
            DbzPrimaryButton(
                onClick = { song?.let { load(it, level, counts = false) } },
                enabled = song != null && officialDone == true,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (officialDone == true) "Play for fun" else "Do the official run first") }
            com.saiyanhabits.ui.components.DbzSecondaryButton(onClick = { step = Step.CALIBRATE }, modifier = Modifier.fillMaxWidth()) {
                Text("Calibrate timing (now ${offsetMs} ms)")
            }
            Spacer(Modifier.height(8.dp))
        }

        Step.CALIBRATE -> CalibrationScreen(
            current = offsetMs,
            onSave = { app.prefs.setRhythmOffsetMs(it); step = Step.PICK },
            onBack = { step = Step.PICK },
        )

        Step.LOADING -> Box(Modifier.fillMaxSize().background(Color(0xFF1A0B0B)), contentAlignment = Alignment.Center) {
            Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Setting the gravity...", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                MeterBar(loading, SaiyanColors.Danger)
            }
        }

        Step.PLAYING -> PushUpField(
            song = song!!,
            notes = notes,
            level = level,
            offsetMs = offsetMs,
            art = art,
            lines = dialogue?.game.orEmpty(),
            onQuit = { step = Step.PICK },
            onFinished = { o ->
                outcome = o
                step = Step.RESULT
                val playedSong = song!!
                val playedLevel = level
                val counts = isOfficial
                scope.launch {
                    previousBest = bestFor(playedSong, playedLevel)
                    zeniEarned = 0
                    if (o.hits > 0) {
                        result = app.gameRepository.record(
                            MiniGame.RHYTHM,
                            o.score,
                            RhythmRun.detail(playedSong.file, playedLevel, RhythmRun.accuracy(o.hits, o.total)),
                            bondXp = if (counts) GameConfig.RHYTHM_RUN_BOND_XP else 0,
                        )
                        if (counts && !app.zeniRepository.paidToday(ZENI_SOURCE)) {
                            val pct = RhythmRun.accuracy(o.hits, o.total)
                            zeniEarned = GameConfig.RHYTHM_RUN_ZENI + RhythmRun.bonus(pct)
                            app.zeniRepository.add(zeniEarned, ZENI_SOURCE, "${playedSong.title}, $pct%")
                        }
                    } else {
                        result = null
                    }
                    refresh++
                }
            },
        )

        Step.RESULT -> Box(
            Modifier.fillMaxSize().background(Color(0xFF1A0B0B)).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val o = outcome ?: return@Box
            val pct = RhythmRun.accuracy(o.hits, o.total)
            val good = !o.collapsed && pct >= 50
            val grade = RhythmRun.grade(pct)
            GameResultCard(
                game = MiniGame.RHYTHM,
                headline = when {
                    o.collapsed -> "Collapsed!"
                    pct >= 100 -> "Flawless!"
                    good -> "Survived!"
                    else -> "Crushed"
                },
                score = o.score,
                best = previousBest,
                result = result,
                onAgain = { step = Step.PICK },
                onDone = onBack,
                extra = {
                    OutlinedText(
                        "GRADE $grade",
                        TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic),
                        fill = if (grade == "S") GoldLettering else androidx.compose.ui.graphics.SolidColor(Color.White),
                        outlineWidth = 4.dp,
                    )
                    Text(
                        Judgement.entries.joinToString("  ·  ") { "${it.label} ${o.judged[it] ?: 0}" },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("${o.hits}/${o.total} notes ($pct%)  ·  Best streak ${o.bestStreak} push-ups", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    if (isOfficial) {
                        Text(
                            if (zeniEarned > 0) "+$zeniEarned Zeni (official run)" else "Official run: nothing hit, nothing earned.",
                            color = SaiyanColors.Gold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    } else {
                        Text("Free play: just for fun.", color = SaiyanColors.TextDim, style = MaterialTheme.typography.bodySmall)
                    }
                    Text((if (good) dialogue?.gameDone else dialogue?.gameLost)?.randomOrNull() ?: "", color = Color.White.copy(alpha = 0.9f))
                },
            )
        }
    }
}

private const val ZENI_SOURCE = "RHYTHM"

/** Where the highway sits on screen, as shares of the height and width. */
private const val FAR_Y = 0.43f
private const val HIT_Y = 0.86f
private const val FAR_W = 0.30f
private const val NEAR_W = 0.98f

/** The highway's width (share of the screen) at height share [y]. */
private fun widthAt(y: Float): Float = FAR_W + (NEAR_W - FAR_W) * ((y - FAR_Y) / (HIT_Y - FAR_Y))

/** Height share of a note [p] of the way from the far end (0) to the buttons (1): slow far away, fast up close. */
private fun noteY(p: Float): Float = FAR_Y + (HIT_Y - FAR_Y) * (p * p * 0.55f + p * 0.45f)

/** The gravity room: the highway leads to Vegeta, who does a push-up for every note hit. */
@Composable
private fun PushUpField(
    song: Song,
    notes: List<Note>,
    level: RhythmLevel,
    offsetMs: Int,
    art: PushUpArt?,
    lines: List<String>,
    onQuit: () -> Unit,
    onFinished: (RunOutcome) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val travelMs = when (level) {
        RhythmLevel.EASY -> 1800L
        RhythmLevel.NORMAL -> 1450L
        RhythmLevel.HARD -> 1150L
    }
    var songMs by remember { mutableLongStateOf(-travelMs) }
    val judged = remember { HashMap<Int, Judgement>() }
    var score by remember { mutableLongStateOf(0L) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var hits by remember { mutableIntStateOf(0) }
    var stamina by remember { mutableIntStateOf(100) }
    var power by remember { mutableFloatStateOf(0f) }
    var ssUntil by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var flash by remember { mutableStateOf<Pair<Judgement, Long>?>(null) }
    val laneFlash = remember { LongArray(RhythmScoring.LANES) { Long.MIN_VALUE } }
    val sparkAt = remember { LongArray(RhythmScoring.LANES) { Long.MIN_VALUE } }
    var pushAt by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var struggleUntil by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var say by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    val player = remember {
        MediaPlayer().apply {
            context.assets.openFd(song.assetPath).use { fd -> setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            prepare()
        }
    }
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            player.release()
        }
    }
    val superSaiyan = songMs < ssUntil

    fun end(collapsed: Boolean) {
        if (finished) return
        finished = true
        if (player.isPlaying) player.pause()
        onFinished(RunOutcome(score, judged.values.groupingBy { it }.eachCount(), bestStreak, hits, notes.size, collapsed))
    }

    fun register(j: Judgement, lane: Int) {
        if (j == Judgement.MISS) {
            if (streak >= 10) say = lines.getOrNull(6)
            streak = 0
            struggleUntil = songMs + 650
            stamina = RhythmRun.stamina(stamina, hit = false)
            if (!superSaiyan) power = RhythmRun.power(power, hit = false)
            if (stamina <= 0) end(collapsed = true)
        } else {
            streak++
            hits++
            bestStreak = maxOf(bestStreak, streak)
            val double = if (songMs < ssUntil) 2 else 1
            score += j.points.toLong() * RhythmScoring.multiplier(streak) * double
            stamina = RhythmRun.stamina(stamina, hit = true)
            if (songMs >= ssUntil) {
                power = RhythmRun.power(power, hit = true)
                // A full meter turns him Super Saiyan straight away.
                if (power >= 1f) {
                    ssUntil = songMs + GameConfig.RHYTHM_POWER_SECONDS * 1000L
                    power = 0f
                    say = lines.getOrNull(5)
                }
            }
            pushAt = songMs
            sparkAt[lane] = songMs
            when (streak) {
                10 -> say = lines.getOrNull(3)
                50 -> say = lines.getOrNull(4)
                100 -> say = lines.getOrNull(5)
            }
        }
        flash = j to songMs
    }

    // A short count-in, then the song; the clock follows the player.
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        var started = false
        var lastPos = 0L
        var lastPosAt = 0L
        while (!finished) {
            val now = withFrameNanos { it }
            if (!started) {
                songMs = -travelMs + (now - start) / 1_000_000
                if (songMs >= 0) {
                    player.start()
                    started = true
                    lastPosAt = now
                }
            } else {
                val pos = player.currentPosition.toLong()
                if (pos != lastPos) {
                    lastPos = pos
                    lastPosAt = now
                }
                // What you hear lags the player by the phone's audio delay (from calibration).
                songMs = lastPos + (if (player.isPlaying) (now - lastPosAt) / 1_000_000 else 0) - offsetMs
            }
            notes.forEachIndexed { i, note ->
                if (i !in judged && songMs - note.timeMs > Judgement.GOOD.windowMs) {
                    judged[i] = Judgement.MISS
                    register(Judgement.MISS, note.lane)
                }
            }
            val lastNote = notes.lastOrNull()?.timeMs ?: 0
            if (started && (!player.isPlaying && songMs > 0 || songMs > lastNote + 2500)) end(collapsed = false)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF14060F))) {
        val density = LocalDensity.current
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        // The room.
        art?.room?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) }

        // Vegeta, at the far end of the highway: the pose follows the last hit or miss.
        val sinceHit = songMs - pushAt
        val pose = when {
            songMs < struggleUntil -> art?.struggle
            sinceHit in 0..70 -> if (superSaiyan) art?.ssDown else art?.half
            sinceHit in 71..200 -> if (superSaiyan) art?.ssUp else art?.up
            sinceHit in 201..270 -> if (superSaiyan) art?.ssUp else art?.half
            else -> if (superSaiyan) art?.ssDown else art?.down
        } ?: art?.down
        pose?.let {
            val spriteW = wPx * 0.92f
            val spriteH = spriteW * it.height / it.width
            val bottom = hPx * FAR_Y + spriteH * 0.03f
            Image(
                it,
                contentDescription = "Vegeta",
                modifier = Modifier
                    .offset(with(density) { ((wPx - spriteW) / 2).toDp() }, with(density) { (bottom - spriteH).toDp() })
                    .size(with(density) { spriteW.toDp() }, with(density) { spriteH.toDp() }),
            )
        }

        // The highway, the orbs and the buttons.
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(notes) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val near = NEAR_W * size.width
                        val left = (size.width - near) / 2
                        val lane = ((down.position.x - left) / near * RhythmScoring.LANES).toInt().coerceIn(0, RhythmScoring.LANES - 1)
                        laneFlash[lane] = songMs
                        val target = notes.indices
                            .filter { it !in judged && notes[it].lane == lane }
                            .minByOrNull { abs(notes[it].timeMs - songMs) }
                        if (target != null) {
                            val j = RhythmScoring.judge(songMs - notes[target].timeMs)
                            if (j != Judgement.MISS) {
                                judged[target] = j
                                register(j, lane)
                            }
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val yFar = h * FAR_Y
            val yHit = h * HIT_Y
            fun edgeX(yShare: Float, t: Float): Float {
                val width = widthAt(yShare) * w
                return (w - width) / 2 + width * t
            }
            // The road, past the buttons to the bottom of the screen.
            val bottomShare = 1.02f
            val road = Path().apply {
                moveTo(edgeX(FAR_Y, 0f), yFar)
                lineTo(edgeX(FAR_Y, 1f), yFar)
                lineTo(edgeX(bottomShare, 1f), h * bottomShare)
                lineTo(edgeX(bottomShare, 0f), h * bottomShare)
                close()
            }
            drawPath(road, Brush.verticalGradient(listOf(Color(0xF0101018), Color(0xF5050508)), startY = yFar, endY = h))
            // Glowing edges, orange like charged ki; brighter in Super Saiyan.
            val glow = if (superSaiyan) Color(0xFFFFE066) else Color(0xFFFF8A1F)
            for ((t, k) in listOf(0f to -1f, 1f to 1f)) {
                for (layer in 3 downTo 1) {
                    drawLine(
                        glow.copy(alpha = 0.18f * (4 - layer)),
                        Offset(edgeX(FAR_Y, t) + k * layer * 2, yFar),
                        Offset(edgeX(bottomShare, t) + k * layer * 6, h * bottomShare),
                        strokeWidth = layer * 6f,
                    )
                }
                drawLine(glow, Offset(edgeX(FAR_Y, t), yFar), Offset(edgeX(bottomShare, t), h * bottomShare), strokeWidth = 4f)
            }
            // Lane lines.
            for (i in 1 until RhythmScoring.LANES) {
                val t = i.toFloat() / RhythmScoring.LANES
                drawLine(Color(0x88C8C8D8), Offset(edgeX(FAR_Y, t), yFar), Offset(edgeX(bottomShare, t), h * bottomShare), strokeWidth = 2f)
            }
            // Beat lines sliding towards you.
            val beat = 500L
            for (k in 0..6) {
                val p = (((songMs % beat) + beat) % beat).toFloat() / beat / 3f + k / 3f
                if (p in 0f..1f) {
                    val y = noteY(p) * h
                    drawLine(Color(0x22FFFFFF), Offset(edgeX(noteY(p), 0f), y), Offset(edgeX(noteY(p), 1f), y), strokeWidth = 1.5f)
                }
            }
            // A lane lights up when tapped.
            for (lane in 0 until RhythmScoring.LANES) {
                val since = songMs - laneFlash[lane]
                if (since in 0..140) {
                    val a = (1f - since / 140f) * 0.35f
                    val t0 = lane.toFloat() / RhythmScoring.LANES
                    val t1 = (lane + 1f) / RhythmScoring.LANES
                    val lanePath = Path().apply {
                        moveTo(edgeX(FAR_Y, t0), yFar)
                        lineTo(edgeX(FAR_Y, t1), yFar)
                        lineTo(edgeX(HIT_Y, t1), yHit)
                        lineTo(edgeX(HIT_Y, t0), yHit)
                        close()
                    }
                    drawPath(lanePath, Brush.verticalGradient(listOf(Color.Transparent, LaneColors[lane].copy(alpha = a)), startY = yFar, endY = yHit))
                }
            }
            // The orbs.
            notes.forEachIndexed { i, note ->
                if (i in judged) return@forEachIndexed
                val untilHit = note.timeMs - songMs
                if (untilHit > travelMs || untilHit < -Judgement.GOOD.windowMs) return@forEachIndexed
                val p = 1f - untilHit.toFloat() / travelMs
                val ys = noteY(p.coerceAtMost(1.05f))
                val laneW = widthAt(ys) * w / RhythmScoring.LANES
                val x = edgeX(ys, (note.lane + 0.5f) / RhythmScoring.LANES)
                val y = ys * h
                val r = laneW * 0.30f
                val c = LaneColors[note.lane]
                drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.45f), Color.Transparent), Offset(x, y), r * 2.1f), r * 2.1f, Offset(x, y))
                drawOval(
                    Brush.radialGradient(listOf(Color.White, c, c.copy(alpha = 0.85f)), Offset(x, y - r * 0.2f), r * 1.2f),
                    Offset(x - r, y - r * 0.62f),
                    Size(r * 2, r * 1.24f),
                )
            }
            // The buttons.
            for (lane in 0 until RhythmScoring.LANES) {
                val laneW = widthAt(HIT_Y) * w / RhythmScoring.LANES
                val x = edgeX(HIT_Y, (lane + 0.5f) / RhythmScoring.LANES)
                val rx = laneW * 0.44f
                val ry = rx * 0.42f
                val c = LaneColors[lane]
                val pressed = songMs - laneFlash[lane] in 0..120
                drawOval(Color(0xFF1A1A22), Offset(x - rx * 1.08f, yHit - ry * 1.08f), Size(rx * 2.16f, ry * 2.16f))
                drawOval(Color(0xFF9A9AA8), Offset(x - rx * 1.08f, yHit - ry * 1.08f), Size(rx * 2.16f, ry * 2.16f), style = Stroke(3f))
                drawOval(
                    Brush.radialGradient(listOf(if (pressed) Color.White else c.copy(alpha = 0.25f), c.copy(alpha = if (pressed) 0.9f else 0.35f)), Offset(x, yHit), rx),
                    Offset(x - rx * 0.86f, yHit - ry * 0.86f),
                    Size(rx * 1.72f, ry * 1.72f),
                )
                drawOval(c, Offset(x - rx, yHit - ry), Size(rx * 2, ry * 2), style = Stroke(if (pressed) 9f else 6f))
                // A burst of sparks on a hit.
                val since = songMs - sparkAt[lane]
                if (since in 0..380) {
                    val q = since / 380f
                    val a = 1f - q
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), c.copy(alpha = a * 0.6f), Color.Transparent), Offset(x, yHit - ry), rx * (0.8f + q)), rx * (0.8f + q), Offset(x, yHit - ry))
                    for (k in 0 until 10) {
                        val ang = Math.toRadians(-90.0 + (k - 4.5) * 17).toFloat()
                        val len = rx * (0.6f + 1.4f * q)
                        drawLine(
                            c.copy(alpha = a),
                            Offset(x + kotlin.math.cos(ang) * len * 0.4f, yHit - ry + kotlin.math.sin(ang) * len * 0.4f),
                            Offset(x + kotlin.math.cos(ang) * len, yHit - ry + kotlin.math.sin(ang) * len),
                            strokeWidth = 4f,
                        )
                    }
                }
            }
        }

        // Score, top left.
        Row(
            Modifier.statusBarsPadding().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onQuit) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Quit", tint = Color.White) }
            Box(
                Modifier
                    .background(Brush.horizontalGradient(listOf(Color(0xEE0D0A14), Color(0xCC1A0E22))), CutCornerShape(topEnd = 18.dp, bottomEnd = 0.dp))
                    .border(2.dp, Color(0xFFFF9F1C), CutCornerShape(topEnd = 18.dp))
                    .padding(horizontal = 18.dp, vertical = 4.dp),
            ) {
                OutlinedText(String.format(Locale.US, "%,d", score), TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic), fill = GoldLettering, outlineWidth = 3.dp)
            }
        }

        // Gravity and push-ups, top right.
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 6.dp)
                .background(Brush.horizontalGradient(listOf(Color(0x55000000), Color(0xCC0D0A14))))
                .padding(start = 18.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.End,
        ) {
            OutlinedText(
                "GRAVITY ${RhythmScoring.gravity(streak)}X",
                TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic),
                outlineWidth = 3.dp,
            )
            Text(
                "Push-ups $streak  ·  ×${RhythmScoring.multiplier(streak) * if (superSaiyan) 2 else 1}",
                style = TextStyle(fontSize = 15.sp, fontStyle = FontStyle.Italic, color = Color.White),
            )
        }

        // The power meter, left: fills with the streak, then drains while Super Saiyan lasts.
        val meterFull = superSaiyan
        val shownPower = if (superSaiyan) ((ssUntil - songMs).toFloat() / (GameConfig.RHYTHM_POWER_SECONDS * 1000)).coerceIn(0f, 1f) else power
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .offset(y = (-40).dp)
                .padding(start = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OutlinedText(
                "★",
                TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black),
                fill = if (meterFull || superSaiyan) GoldLettering else androidx.compose.ui.graphics.SolidColor(Color(0xFF3A3A44)),
                outlineWidth = 3.dp,
            )
            Box(
                Modifier
                    .size(22.dp, 150.dp)
                    .background(Color(0xCC0D0A14), RoundedCornerShape(6.dp))
                    .border(2.dp, if (meterFull) Color(0xFFFFE066) else Color(0xFF8A8A96), RoundedCornerShape(6.dp))
                    .padding(3.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxSize(shownPower.coerceAtLeast(0.001f))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFB300))), RoundedCornerShape(4.dp)),
                )
            }
        }

        // Stamina, right.
        Row(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(y = (-40).dp)
                .padding(end = 6.dp)
                .background(Brush.horizontalGradient(listOf(Color(0xCC1B2250), Color(0xEE0D0A14))), CutCornerShape(topStart = 16.dp, bottomStart = 4.dp))
                .border(1.5.dp, Color(0xFF6C7BFF), CutCornerShape(topStart = 16.dp, bottomStart = 4.dp))
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MentorPortrait(Mentor.VEGETA, Modifier.size(38.dp))
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("STAMINA", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = Color.White))
                Text("$stamina%", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = Color.White))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val segments = 6
                    for (k in 0 until segments) {
                        val on = stamina > k * 100 / segments
                        val c = when {
                            stamina > 50 -> Color(0xFF4CE65A)
                            stamina > 25 -> Color(0xFFFFC21F)
                            else -> Color(0xFFFF4040)
                        }
                        Box(Modifier.size(9.dp, 8.dp).background(if (on) c else Color(0xFF2A2A33)))
                    }
                }
            }
        }

        // How the last tap landed.
        flash?.let { (j, at) ->
            if (songMs - at < 450) {
                OutlinedText(
                    if (j == Judgement.MISS) "MISS" else j.label.uppercase() + "!",
                    TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic),
                    fill = if (j == Judgement.MISS) androidx.compose.ui.graphics.SolidColor(SaiyanColors.Danger) else GoldLettering,
                    outlineWidth = 4.dp,
                    modifier = Modifier.align(Alignment.Center).offset(y = 40.dp),
                )
            }
        }
        if (superSaiyan) {
            OutlinedText(
                "SUPER SAIYAN ×2",
                TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic),
                fill = GoldLettering,
                outlineWidth = 3.dp,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
            )
        }
        say?.let { line ->
            LaunchedEffect(line) {
                kotlinx.coroutines.delay(2500)
                say = null
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 92.dp, start = 24.dp, end = 24.dp)
                    .background(Color(0xCC1A0B0B), RoundedCornerShape(14.dp))
                    .padding(8.dp),
            ) {
                MentorPortrait(Mentor.VEGETA, Modifier.size(32.dp))
                Text(line, color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/**
 * Timing calibration: beeps on a steady beat; tap along. The median of how
 * late the taps land is the phone's audio delay, which the game then allows for.
 */
@Composable
private fun CalibrationScreen(current: Int, onSave: (Int) -> Unit, onBack: () -> Unit) {
    val beatMs = 600L
    val lead = 3
    val counted = 12
    var running by remember { mutableStateOf(false) }
    var startNanos by remember { mutableLongStateOf(0L) }
    val taps = remember { mutableListOf<Long>() }
    var tapCount by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<Int?>(null) }
    var beat by remember { mutableIntStateOf(-1) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val tone = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 90)
        try {
            taps.clear()
            tapCount = 0
            startNanos = System.nanoTime()
            for (i in 0 until lead + counted) {
                val due = startNanos + i * beatMs * 1_000_000
                kotlinx.coroutines.delay(((due - System.nanoTime()) / 1_000_000).coerceAtLeast(0))
                beat = i
                tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 60)
            }
            kotlinx.coroutines.delay(beatMs)
            val beats = (lead until lead + counted).map { it * beatMs }
            result = RhythmRun.calibrate(beats, taps.filter { it >= (lead * beatMs) - beatMs / 2 })
        } finally {
            tone.release()
            running = false
            beat = -1
        }
    }
    BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A0B33), Color(0xFF1A0B0B))))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = Color.White) }
            OutlinedText("TIMING", MaterialTheme.typography.titleLarge, outlineWidth = 4.dp)
        }
        Text(
            "Some phones play sound a little late. Turn the volume up, press Start, and tap the big button exactly on each beep. " +
                "The first $lead beeps are a count-in. Now: ${current} ms.",
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
        )
        val pulse = beat >= 0
        Box(
            Modifier
                .size(200.dp)
                .background(if (pulse && beat % 2 == 0) Color(0xFFFF8A1F) else Color(0xFF3A2A55), CircleShape)
                .border(4.dp, Color(0xFFFFC107), CircleShape)
                .pointerInput(running) {
                    awaitEachGesture {
                        awaitFirstDown()
                        if (running) {
                            taps += (System.nanoTime() - startNanos) / 1_000_000
                            tapCount++
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            OutlinedText(
                when {
                    !running -> "TAP"
                    beat < lead -> "${lead - beat}"
                    else -> "TAP!"
                },
                TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Black),
                outlineWidth = 4.dp,
            )
        }
        Text(if (running) "Taps: $tapCount" else "", color = SaiyanColors.Gold)
        if (!running) {
            DbzPrimaryButton(onClick = { result = null; running = true }, modifier = Modifier.fillMaxWidth()) { Text(if (result == null) "Start" else "Try again") }
        }
        result?.let { r ->
            Text("Your phone's delay: about $r ms.", color = Color.White, style = MaterialTheme.typography.titleMedium)
            DbzPrimaryButton(onClick = { onSave(r) }, modifier = Modifier.fillMaxWidth()) { Text("Use $r ms") }
        }
        if (!running && result == null && tapCount in 1..4) Text("Not enough taps. Tap on every beep.", color = SaiyanColors.Danger)
        com.saiyanhabits.ui.components.DbzSecondaryButton(onClick = { onSave(0) }, modifier = Modifier.fillMaxWidth()) { Text("Reset to 0 ms") }
    }
}
