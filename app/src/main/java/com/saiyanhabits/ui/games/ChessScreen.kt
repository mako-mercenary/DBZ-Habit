package com.saiyanhabits.ui.games

import com.saiyanhabits.R
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.saiyanhabits.GameConfig
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.art.ArtKey
import com.saiyanhabits.data.PlayResult
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.MiniGame
import com.saiyanhabits.domain.games.ChessAi
import com.saiyanhabits.domain.games.ChessGame
import com.saiyanhabits.domain.games.ChessLevel
import com.saiyanhabits.domain.games.ChessPayout
import com.saiyanhabits.domain.games.ChessPerformance
import com.saiyanhabits.domain.games.ChessResult
import com.saiyanhabits.domain.games.ChessRewards
import com.saiyanhabits.domain.games.Move
import com.saiyanhabits.domain.games.Piece
import com.saiyanhabits.domain.games.Position
import com.saiyanhabits.domain.games.fileOf
import com.saiyanhabits.domain.games.rankOf
import com.saiyanhabits.domain.games.squareName
import com.saiyanhabits.sound.LocalSoundPlayer
import com.saiyanhabits.sound.SoundKey
import com.saiyanhabits.ui.components.ChoiceTile
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.MentorPortrait
import com.saiyanhabits.ui.components.OutlinedText
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private fun prefs(context: Context) = context.getSharedPreferences("chess", Context.MODE_PRIVATE)

private const val ZENI_SOURCE = "CHESS"

/** How many of each piece a side starts with, by kind. */
private val StartCount = intArrayOf(0, 8, 2, 2, 2, 1, 1)
private val PieceValue = intArrayOf(0, 1, 3, 3, 5, 9, 0)

/** Roshi's game: chess on a themed board. You play the heroes (white); Roshi plays the villains. */
@Composable
fun ChessScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as SaiyanApp
    val sounds = LocalSoundPlayer.current
    val scope = rememberCoroutineScope()
    val saved = remember { prefs(context) }
    val theme = remember { ChessThemes.byId(saved.getString("theme", null)) }
    val art = rememberChessArt(theme)
    var level by remember { mutableStateOf(saved.getString("level", null)?.let { n -> ChessLevel.entries.firstOrNull { it.name == n } }) }
    var game by remember { mutableStateOf(saved.getString("moves", null)?.let { ChessGame.load(it) } ?: ChessGame.new()) }
    var hints by remember { mutableIntStateOf(saved.getInt("hints", 0)) }
    var takeBacks by remember { mutableIntStateOf(saved.getInt("takebacks", 0)) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var thinking by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<Move?>(null) }
    var promoting by remember { mutableStateOf<List<Move>?>(null) }
    var say by remember { mutableStateOf<String?>(null) }
    var resigned by remember { mutableStateOf(false) }
    var recorded by remember { mutableStateOf(false) }
    var playResult by remember { mutableStateOf<PlayResult?>(null) }
    var payout by remember { mutableStateOf<ChessPayout?>(null) }
    var zeniPaid by remember { mutableStateOf<Int?>(null) }
    var paidToday by remember { mutableIntStateOf(0) }
    var wins by remember { mutableStateOf(0L) }
    var confirmResign by remember { mutableStateOf(false) }
    val dialogue by produceState<com.saiyanhabits.domain.MentorDialogue?>(null) { value = app.dialogue.all()[Mentor.ROSHI] }

    LaunchedEffect(Unit) { paidToday = app.zeniRepository.timesPaidToday(ZENI_SOURCE) }

    fun save() = saved.edit {
        putString("moves", game.save())
        putString("level", level?.name)
        putInt("hints", hints)
        putInt("takebacks", takeBacks)
        putString("theme", theme.id)
    }

    fun clearSave() = saved.edit { remove("moves"); remove("level"); remove("hints"); remove("takebacks") }

    val result = if (resigned) ChessResult.BLACK_WINS else game.result
    val over = result != ChessResult.ONGOING

    // Roshi replies on a background thread.
    LaunchedEffect(game, level) {
        val lvl = level ?: return@LaunchedEffect
        if (game.position.whiteToMove || game.result != ChessResult.ONGOING || resigned) return@LaunchedEffect
        thinking = true
        val move = withContext(Dispatchers.Default) { ChessAi.choose(game.position, lvl, Random(System.nanoTime())) }
        thinking = false
        if (move != null) {
            val capture = game.position[move.to] != 0
            game = game.play(move)
            save()
            if (capture) sounds?.play(SoundKey.BOSS_HIT, 0.5f)
            if (Random.nextFloat() < 0.25f) say = dialogue?.game?.drop(2)?.randomOrNull()
        }
    }

    // When a game ends: record it once, pay out and say something.
    LaunchedEffect(over) {
        val lvl = level
        if (!over || recorded || lvl == null) return@LaunchedEffect
        recorded = true
        val won = result == ChessResult.WHITE_WINS
        val drawn = result != ChessResult.WHITE_WINS && result != ChessResult.BLACK_WINS
        say = when {
            won -> dialogue?.gameDone?.randomOrNull()
            drawn -> "A draw! Ho ho, we're too evenly matched."
            resigned -> "Pulling back to fight another day? Ho ho, even Goku knew when to retreat."
            else -> dialogue?.gameLost?.randomOrNull()
        }
        if (won) sounds?.play(SoundKey.VICTORY)
        val earned = ChessRewards.payout(
            ChessPerformance(
                level = lvl,
                result = result,
                resigned = resigned,
                captured = ChessRewards.captured(game.position),
                yourMoves = (game.moves.size + 1) / 2,
                hints = hints,
                takeBacks = takeBacks,
            ),
        )
        payout = earned
        val before = app.zeniRepository.timesPaidToday(ZENI_SOURCE)
        zeniPaid = if (earned.total > 0 && before < GameConfig.CHESS_PAID_GAMES_PER_DAY) {
            app.zeniRepository.add(earned.total, ZENI_SOURCE, "${lvl.title}: ${result.name}")
            earned.total
        } else {
            0
        }
        paidToday = app.zeniRepository.timesPaidToday(ZENI_SOURCE)
        clearSave()
        playResult = app.gameRepository.record(MiniGame.CHESS, if (won) 1 else 0, "${lvl.name}:${result.name}")
        wins = app.gameRepository.bests.first()[MiniGame.CHESS] ?: 0
    }

    fun newGame(chosen: ChessLevel) {
        level = chosen
        game = ChessGame.new()
        selected = null
        hint = null
        hints = 0
        takeBacks = 0
        resigned = false
        recorded = false
        playResult = null
        payout = null
        zeniPaid = null
        say = dialogue?.game?.firstOrNull()
        save()
    }

    fun castleLine(kingSq: Int, rookSq: Int): String {
        val king = theme.character(game.position[kingSq]).name
        val rook = theme.character(game.position[rookSq]).name
        return "Ho ho! $king ducks in behind $rook. Safety first, that's how you live to be my age."
    }

    fun tap(sq: Int) {
        if (over || thinking || !game.position.whiteToMove) return
        hint = null
        val piece = game.position[sq]
        val from = selected
        if (from != null) {
            // King picked up, then its own rook tapped: castle that way.
            game.position.castleToward(from, sq)?.let { castle ->
                say = castleLine(from, sq)
                game = game.play(castle)
                selected = null
                save()
                sounds?.play(SoundKey.CHECK_OFF, 0.4f)
                return
            }
            val moves = game.position.legalMoves().filter { it.from == from && it.to == sq }
            when {
                moves.size > 1 -> { promoting = moves; return }
                moves.size == 1 -> {
                    val capture = piece != 0
                    game.position.rookHop(moves.single())?.let { (rookSq, _) -> say = castleLine(from, rookSq) }
                    game = game.play(moves.single())
                    selected = null
                    save()
                    sounds?.play(if (capture) SoundKey.BOSS_HIT else SoundKey.CHECK_OFF, 0.4f)
                    return
                }
            }
        }
        selected = if (piece > 0) sq else null
    }

    fun takeBack() {
        // Back to your previous turn: your move and Roshi's reply.
        val back = if (game.position.whiteToMove) 2 else 1
        if (game.moves.size >= back) {
            game = game.takeBack(back)
            takeBacks++
            selected = null
            hint = null
            save()
        }
    }

    fun askHint() {
        scope.launch {
            thinking = true
            hint = withContext(Dispatchers.Default) { ChessAi.hint(game.position) }
            thinking = false
            hints++
            save()
            say = hint?.let {
                val who = theme.character(game.position[it.from]).name
                "Hmm. Try $who from ${squareName(it.from)} to ${squareName(it.to)}."
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        ChessBackdrop(theme, art, dim = level != null)
        SubScreen(
            title = "Chess with Roshi",
            onBack = onBack,
            bottomBar = {
                if (level != null && !over) {
                    ChessActionBar(
                        canResign = !thinking,
                        canHint = !thinking && game.position.whiteToMove,
                        canTakeBack = !thinking && game.moves.size >= 2,
                        onResign = { confirmResign = true },
                        onHint = ::askHint,
                        onTakeBack = ::takeBack,
                    )
                }
            },
        ) {
            val chosen = level
            if (chosen == null) {
                LevelPicker(theme, art, dialogue?.game?.firstOrNull(), paidToday, onPick = ::newGame)
                return@SubScreen
            }

            RoshiBubble(
                chosen,
                when {
                    thinking -> "Hmm, let me think..."
                    over -> say ?: "Good game!"
                    game.position.inCheck() && game.position.whiteToMove -> "Check! ${theme.character(Piece.KING).name} is under attack."
                    else -> say ?: if (game.position.whiteToMove) "Your move." else "..."
                },
            )

            PlayerStrip(theme, art, good = false, game = game, active = !game.position.whiteToMove && !over)
            // Edge to edge, like a real board on the table.
            ThemedBoard(
                theme, art, game, selected, hint,
                onTap = ::tap,
                modifier = Modifier.requiredWidth(LocalConfiguration.current.screenWidthDp.dp),
            )
            PlayerStrip(theme, art, good = true, game = game, active = game.position.whiteToMove && !over)

            if (over) {
                ResultPanel(
                    theme = theme,
                    result = result,
                    resigned = resigned,
                    say = say,
                    wins = wins,
                    playResult = playResult,
                    payout = payout,
                    zeniPaid = zeniPaid,
                    paidToday = paidToday,
                    onDone = onBack,
                    onNew = { level = null },
                )
            } else {
                val castleRooks = castleRooks(game.position, selected)
                Text(
                    if (castleRooks.isNotEmpty()) {
                        val rooks = castleRooks.joinToString(" or ") { "the ${theme.character(game.position[it]).name} on ${squareName(it)}" }
                        "To castle, tap $rooks (or the dot two squares from the king)."
                    } else if (hints + takeBacks == 0) {
                        "No hints or take-backs so far: a clean win pays +${GameConfig.CHESS_CLEAN_BONUS_PERCENT}%."
                    } else {
                        "Hints or take-backs used, so no clean-game bonus this time."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SaiyanColors.TextDim,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    promoting?.let { options ->
        AlertDialog(
            onDismissRequest = { promoting = null },
            title = { Text("Promote to") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.sortedByDescending { it.promotion }.forEach { move ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                game = game.play(move)
                                promoting = null
                                selected = null
                                save()
                            },
                        ) {
                            ChessToken(move.promotion, theme, art, 56.dp)
                            Text(theme.character(move.promotion).name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { promoting = null }) { Text("Cancel") } },
        )
    }

    if (confirmResign) {
        AlertDialog(
            onDismissRequest = { confirmResign = false },
            title = { Text("Resign this game?") },
            text = { Text("The ${theme.badTeam} take the win. You still get Zeni for the villains you've defeated.") },
            confirmButton = { TextButton(onClick = { resigned = true; confirmResign = false }) { Text("Resign", color = SaiyanColors.Danger) } },
            dismissButton = { TextButton(onClick = { confirmResign = false }) { Text("Keep playing") } },
        )
    }
}

@Composable
private fun LevelPicker(theme: ChessTheme, art: Map<ArtKey, ImageBitmap>, line: String?, paidToday: Int, onPick: (ChessLevel) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MentorPortrait(Mentor.ROSHI, Modifier.size(72.dp))
        Text(line ?: "", color = Color.White, modifier = Modifier.padding(start = 14.dp))
    }
    DbzPanel(Modifier.fillMaxWidth(), style = PanelStyle.Orange) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TabLabel(theme.title.uppercase() + " BOARD", red = true)
            Text(
                "You lead the ${theme.goodTeam} (white). Roshi takes the ${theme.badTeam} (black).",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
            CastRow(theme, art, good = true)
            CastRow(theme, art, good = false)
        }
    }
    TabLabel("How hard should Roshi try?")
    ChessLevel.entries.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { lvl ->
                ChoiceTile(false, { onPick(lvl) }, lvl.title, "${lvl.caption} · win ${GameConfig.CHESS_WIN_ZENI[lvl.ordinal]} Zeni", Modifier.weight(1f))
            }
        }
    }
    DbzPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Zeni for how you play", style = MaterialTheme.typography.titleSmall, color = SaiyanColors.Gold)
            Text(
                "• A win pays by Roshi's level; a draw pays a third.\n" +
                    "• No hints and no take-backs: +${GameConfig.CHESS_CLEAN_BONUS_PERCENT}%.\n" +
                    "• Checkmate within ${GameConfig.CHESS_QUICK_WIN_MOVES} moves: +${GameConfig.CHESS_QUICK_BONUS_PERCENT}%.\n" +
                    "• Every villain you defeat pays, even if you lose: pawn 1, knight or bishop 3, rook 5, queen 9, " +
                    "times ${GameConfig.CHESS_CAPTURE_ZENI_PERCENT.joinToString("/") { "${it}%" }} by level.\n" +
                    "• The first ${GameConfig.CHESS_PAID_GAMES_PER_DAY} finished games a day pay. Today: $paidToday of ${GameConfig.CHESS_PAID_GAMES_PER_DAY}.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
            )
        }
    }
    Text("Your game saves itself, so you can stop and come back.", color = SaiyanColors.TextDim)
}

/** The six characters of one side, with what piece each one is. */
@Composable
private fun CastRow(theme: ChessTheme, art: Map<ArtKey, ImageBitmap>, good: Boolean) {
    Column {
        Text(
            (if (good) theme.goodTeam else theme.badTeam).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = if (good) SaiyanColors.Gold else Color(0xFFFFB3AE),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (kind in Piece.KING downTo Piece.PAWN) {
                val piece = if (good) kind else -kind
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    ChessToken(piece, theme, art, 44.dp)
                    Text(theme.character(piece).name, style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center, maxLines = 1)
                    Text(PieceNames[kind], style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFE3B0), maxLines = 1)
                }
            }
        }
    }
}

/** Roshi with a speech bubble, and the level he's playing at under his portrait. */
@Composable
private fun RoshiBubble(level: ChessLevel, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.BottomCenter) {
            MentorPortrait(Mentor.ROSHI, Modifier.padding(bottom = 10.dp).size(64.dp))
            Text(
                level.title,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0xE6241812), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        // The bubble's tail, pointing at Roshi.
        Canvas(Modifier.size(width = 10.dp, height = 18.dp)) {
            drawPath(
                Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(0f, size.height / 2)
                    lineTo(size.width, size.height)
                    close()
                },
                Color.White,
            )
        }
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .background(Color.White, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(text, color = Color(0xFF2A2420), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** One side, slim: who they are, whose turn it is, the enemies they've taken and their lead. */
@Composable
private fun PlayerStrip(theme: ChessTheme, art: Map<ArtKey, ImageBitmap>, good: Boolean, game: ChessGame, active: Boolean) {
    val position = game.position
    // What this side has taken: the other side's missing pieces.
    val taken = buildList {
        for (kind in Piece.QUEEN downTo Piece.PAWN) {
            val enemy = if (good) -kind else kind
            val left = (0 until 64).count { position[it] == enemy }
            repeat((StartCount[kind] - left).coerceAtLeast(0)) { add(enemy) }
        }
    }
    val takenPoints = taken.sumOf { PieceValue[abs(it)] }
    val lostPoints = run {
        var n = 0
        for (kind in Piece.QUEEN downTo Piece.PAWN) {
            val own = if (good) kind else -kind
            val left = (0 until 64).count { position[it] == own }
            n += (StartCount[kind] - left).coerceAtLeast(0) * PieceValue[kind]
        }
        n
    }
    val lead = takenPoints - lostPoints
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .background(if (good) Color(0x33FFC21A) else Color(0x33FF5A3C), RoundedCornerShape(8.dp))
                .border(2.dp, if (active) SaiyanColors.Gold else Color.Transparent, RoundedCornerShape(8.dp)),
        ) {
            ChessToken(if (good) Piece.KING else -Piece.KING, theme, art, 34.dp, onBoard = true)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (good) "${theme.goodTeam} (you)" else "${theme.badTeam} (Roshi)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (active) SaiyanColors.Gold else Color.White,
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(20.dp)) {
                if (taken.isEmpty()) {
                    Text(if (active) "To move" else "", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.TextDim)
                } else {
                    // Defeated enemies, overlapping a little.
                    Box(Modifier.height(20.dp).width((taken.size * 12 + 8).dp)) {
                        taken.forEachIndexed { i, p ->
                            ChessToken(p, theme, art, 20.dp, Modifier.offset(x = (i * 12).dp), onBoard = true)
                        }
                    }
                }
                if (lead > 0) Text("  +$lead", style = MaterialTheme.typography.labelLarge, color = SaiyanColors.Gold)
            }
        }
    }
}

/** The bar along the bottom: icon buttons for resign, hint and take back. */
@Composable
private fun ChessActionBar(
    canResign: Boolean,
    canHint: Boolean,
    canTakeBack: Boolean,
    onResign: () -> Unit,
    onHint: () -> Unit,
    onTakeBack: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xF2140D09))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        ActionItem(R.drawable.ic_flag, "Resign", canResign, onResign)
        ActionItem(R.drawable.ic_hint, "Hint", canHint, onHint)
        ActionItem(R.drawable.ic_undo, "Take back", canTakeBack, onTakeBack)
    }
}

@Composable
private fun RowScope.ActionItem(icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    val tint = Color(0xFFD8CFC4).copy(alpha = if (enabled) 1f else 0.35f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Text(label, color = tint, style = MaterialTheme.typography.labelLarge)
    }
}

/** With the king picked up: the corner rooks it can castle toward right now. */
private fun castleRooks(position: Position, selected: Int?): List<Int> =
    selected?.let { s -> listOf(s + 3, s - 4).filter { it in 0..63 && position.castleToward(s, it) != null } }.orEmpty()

/**
 * The board, laid out like a classic phone chess app: edge to edge, calm
 * stone squares, coordinates tucked in the corners, the last move and the
 * picked-up piece tinted, dots where it can go and rings round what it can
 * take. Pieces slide, and a burst marks a capture.
 */
@Composable
private fun ThemedBoard(
    theme: ChessTheme,
    art: Map<ArtKey, ImageBitmap>,
    game: ChessGame,
    selected: Int?,
    hint: Move?,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position = game.position
    val targets = remember(position, selected) {
        selected?.let { s -> position.legalMoves().filter { it.from == s }.map { it.to }.toSet() }.orEmpty()
    }
    val castleRooks = remember(position, selected) { castleRooks(position, selected) }
    val last = game.moves.lastOrNull()
    val checkedKing = if (position.inCheck()) position.kingSquare(position.whiteToMove) else -1
    val measurer = rememberTextMeasurer()

    // Slide the piece that just moved, and burst where it took something. Only going forwards.
    val slide = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) }
    var seenMoves by remember { mutableIntStateOf(game.moves.size) }
    var burstSquare by remember { mutableIntStateOf(-1) }
    var rookHop by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(game.moves.size) {
        val forward = game.moves.size > seenMoves
        seenMoves = game.moves.size
        if (!forward || last == null) {
            slide.snapTo(1f)
            return@LaunchedEffect
        }
        val before = game.takeBack(1).position
        rookHop = before.rookHop(last)
        val moved = before[last.from]
        val took = before[last.to] != 0 || (abs(moved) == Piece.PAWN && fileOf(last.from) != fileOf(last.to))
        if (took) {
            burstSquare = last.to
            launch { burst.snapTo(0f); burst.animateTo(1f, tween(520, easing = LinearEasing)) }
        }
        slide.snapTo(0f)
        slide.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
    }
    val pulse by rememberInfiniteTransition(label = "check").animateFloat(
        0.45f, 0.9f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "check",
    )

    Box(modifier.aspectRatio(1f)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val cell = maxWidth / 8
            Canvas(Modifier.fillMaxSize()) {
                val c = size.width / 8
                fun corner(sq: Int) = Offset(fileOf(sq) * c, (7 - rankOf(sq)) * c)
                for (sq in 0 until 64) paintRockSquare(theme, sq, corner(sq), c)
                // The last move and the picked-up piece: a warm yellow tint.
                if (last != null) {
                    for (sq in listOf(last.from, last.to)) drawRect(Color(0x73F2D94E), corner(sq), Size(c, c))
                }
                if (hint != null) {
                    for (sq in listOf(hint.from, hint.to)) drawRect(Color(0x8072C95A), corner(sq), Size(c, c))
                }
                selected?.let { sq -> drawRect(Color(0xA6F2D94E), corner(sq), Size(c, c)) }
                if (checkedKing >= 0) {
                    val center = corner(checkedKing) + Offset(c / 2, c / 2)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFF3B30).copy(alpha = pulse), Color.Transparent), center, c * 0.75f), c * 0.75f, center)
                }
                // Coordinates in the corners of the edge squares, in the other square colour.
                fun ink(sq: Int) = if ((rankOf(sq) + fileOf(sq)) % 2 == 1) theme.dark else theme.light
                val inset = 3.dp.toPx()
                for (f in 0..7) {
                    val m = measurer.measure("${'a' + f}", TextStyle(color = ink(f), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    drawText(m, topLeft = Offset(f * c + c - m.size.width - inset, 8 * c - m.size.height - 1.dp.toPx()))
                }
                for (r in 0..7) {
                    val m = measurer.measure("${r + 1}", TextStyle(color = ink(r * 8), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    drawText(m, topLeft = Offset(inset, (7 - r) * c + 1.dp.toPx()))
                }
            }

            // The pieces.
            for (sq in 0 until 64) {
                val piece = position[sq]
                if (piece == 0) continue
                // The piece that moved slides in from where it was; when castling, so does the rook.
                val hop = rookHop
                val cameFrom = when {
                    slide.value >= 1f || last == null -> -1
                    sq == last.to -> last.from
                    hop != null && sq == hop.second -> hop.first
                    else -> -1
                }
                val dx = if (cameFrom >= 0) (fileOf(cameFrom) - fileOf(sq)) * (1 - slide.value) else 0f
                val dy = if (cameFrom >= 0) (rankOf(sq) - rankOf(cameFrom)) * (1 - slide.value) else 0f
                ChessToken(
                    piece,
                    theme,
                    art,
                    cell,
                    Modifier.offset {
                        val px = cell.roundToPx()
                        IntOffset(((fileOf(sq) + dx) * px).roundToInt(), (((7 - rankOf(sq)) + dy) * px).roundToInt())
                    },
                    onBoard = true,
                )
            }

            // Where the selected piece can go, and the capture burst.
            Canvas(Modifier.fillMaxSize()) {
                val c = size.width / 8
                // Rooks the king can castle toward: a gold ring.
                for (sq in castleRooks) {
                    val center = Offset(fileOf(sq) * c + c / 2, (7 - rankOf(sq)) * c + c / 2)
                    drawCircle(Color(0xD9FFB300), c * 0.44f, center, style = Stroke(c * 0.08f))
                }
                // Where the picked-up piece can go: a soft dot, or a ring round what it can take.
                for (sq in targets) {
                    val center = Offset(fileOf(sq) * c + c / 2, (7 - rankOf(sq)) * c + c / 2)
                    if (position[sq] != 0) {
                        drawCircle(Color(0x47000000), c * 0.44f, center, style = Stroke(c * 0.08f))
                    } else {
                        drawCircle(Color(0x38000000), c * 0.16f, center)
                    }
                }
                if (burstSquare >= 0 && burst.value < 1f) {
                    val center = Offset(fileOf(burstSquare) * c + c / 2, (7 - rankOf(burstSquare)) * c + c / 2)
                    val t = burst.value
                    drawCircle(Color(0xFFFFF59D).copy(alpha = (1 - t) * 0.9f), c * (0.2f + t * 0.9f), center, style = Stroke(c * 0.12f * (1 - t) + 1f))
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = (1 - t)), Color(0x00FFB300)), center, c * (0.3f + t * 0.5f)), c * (0.3f + t * 0.5f), center)
                }
            }

            // Tap targets, one per square, with what's on it for screen readers.
            for (sq in 0 until 64) {
                val piece = position[sq]
                Box(
                    Modifier
                        .offset(x = cell * fileOf(sq), y = cell * (7 - rankOf(sq)))
                        .size(cell)
                        .semantics {
                            contentDescription = squareName(sq) + if (piece != 0) {
                                " ${theme.character(piece).name}, ${if (piece > 0) "your" else "Roshi's"} ${PieceNames[abs(piece)]}"
                            } else {
                                ""
                            }
                        }
                        .clickable { onTap(sq) },
                )
            }
        }
    }
}

@Composable
private fun ResultPanel(
    theme: ChessTheme,
    result: ChessResult,
    resigned: Boolean,
    say: String?,
    wins: Long,
    playResult: PlayResult?,
    payout: ChessPayout?,
    zeniPaid: Int?,
    paidToday: Int,
    onDone: () -> Unit,
    onNew: () -> Unit,
) {
    DbzPanel(Modifier.fillMaxWidth(), style = PanelStyle.Orange) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedText(
                when (result) {
                    ChessResult.WHITE_WINS -> "THE ${theme.goodTeam.uppercase()} WIN!"
                    ChessResult.BLACK_WINS -> if (resigned) "YOU RESIGNED" else "THE ${theme.badTeam.uppercase()} WIN"
                    else -> "DRAW"
                },
                MaterialTheme.typography.headlineSmall,
                outlineWidth = 4.dp,
            )
            Text(
                when (result) {
                    ChessResult.WHITE_WINS -> "${theme.character(-Piece.KING).name} is checkmated. " + (say ?: "")
                    ChessResult.BLACK_WINS -> if (resigned) say ?: "" else "${theme.character(Piece.KING).name} is checkmated. " + (say ?: "")
                    ChessResult.STALEMATE -> "Stalemate: no legal moves, but no check."
                    ChessResult.FIFTY_MOVES -> "Fifty moves without a capture or pawn move."
                    ChessResult.REPETITION -> "The same position three times."
                    ChessResult.NO_MATERIAL -> "Neither side can mate any more."
                    else -> say ?: ""
                },
                color = Color.White,
            )
            payout?.let { p ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0x55000000), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (p.lines.isEmpty()) {
                        Text("No Zeni this time. Defeat some villains, or win, to earn it.", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    }
                    p.lines.forEach { line ->
                        Row {
                            Text(line.label, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("+${line.zeni}", color = SaiyanColors.Gold, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    if (p.total > 0) {
                        Row {
                            Text("Total", color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text("${p.total} Zeni", color = SaiyanColors.Gold, style = MaterialTheme.typography.titleMedium)
                        }
                        if (zeniPaid == 0) {
                            Text(
                                "You've had today's ${GameConfig.CHESS_PAID_GAMES_PER_DAY} paid games, so this one was for fun. Back tomorrow!",
                                color = Color(0xFFFFE3B0),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else if (zeniPaid != null) {
                            Text("Paid game $paidToday of ${GameConfig.CHESS_PAID_GAMES_PER_DAY} today.", color = Color(0xFFFFE3B0), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Text("Wins against Roshi: $wins", color = SaiyanColors.Gold)
            playResult?.let { r ->
                Text(if (r.bondXp > 0) "+${r.bondXp} bond XP with Roshi" else "No more bond XP from games with Roshi today.", color = Color.White)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DbzSecondaryButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Done") }
                DbzPrimaryButton(onClick = onNew, modifier = Modifier.weight(1f)) { Text("New game") }
            }
        }
    }
}
