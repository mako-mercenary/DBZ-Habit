package com.saiyanhabits.ui.games

import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.art.ArtKey
import com.saiyanhabits.domain.games.Piece
import com.saiyanhabits.ui.components.OutlinedText
import kotlin.math.abs
import kotlin.random.Random

/** One character on a chess board: who stands in for a piece. */
data class ChessCharacter(
    val name: String,
    /** Shown on the token until a portrait is supplied. */
    val initials: String,
    /** The token's fill, top to bottom, until a portrait is supplied. */
    val colors: List<Color>,
    val art: ArtKey,
)

/**
 * A themed chess set: the board's look and who the pieces are. White is
 * always the good side (you), black the villains (Roshi plays them).
 */
data class ChessTheme(
    val id: String,
    val title: String,
    val goodTeam: String,
    val badTeam: String,
    /** Light squares, two tones for the texture. */
    val light: Color,
    val lightSpeck: Color,
    val dark: Color,
    val darkSpeck: Color,
    val coordinates: Color,
    /** The token rings: good side and bad side, light edge to dark edge. */
    val goodRing: List<Color>,
    val badRing: List<Color>,
    /** The painted backdrop when no picture is supplied: sky top to horizon, then the ground. */
    val sky: List<Color>,
    val mesas: Color,
    val ground: Color,
    val backdrop: ArtKey,
    /** By piece kind, 1 (pawn) to 6 (king). */
    val good: Map<Int, ChessCharacter>,
    val bad: Map<Int, ChessCharacter>,
) {
    fun character(piece: Int): ChessCharacter = (if (piece > 0) good else bad).getValue(abs(piece))
}

object ChessThemes {
    val SAIYAN = ChessTheme(
        id = "saiyan",
        title = "Saiyan Saga",
        goodTeam = "Z Fighters",
        badTeam = "Saiyan invaders",
        // Muted desert stone: calm enough that the figurines stand out on both.
        light = Color(0xFFEDE2CC),
        lightSpeck = Color(0xFFD9C8A8),
        dark = Color(0xFFAD8E70),
        darkSpeck = Color(0xFF977859),
        coordinates = Color(0xCC3A1A08),
        goodRing = listOf(Color(0xFFFFF0A0), Color(0xFFF5B800), Color(0xFFB06A00)),
        badRing = listOf(Color(0xFFFF8A80), Color(0xFFD32F2F), Color(0xFF5A0000)),
        sky = listOf(Color(0xFF2A0F2E), Color(0xFF8A2A1C), Color(0xFFF08A2C)),
        mesas = Color(0xFF4A1E12),
        ground = Color(0xFF2B140B),
        backdrop = ArtKey.CHESS_SAIYAN_BACKDROP,
        good = mapOf(
            Piece.KING to ChessCharacter("Goku", "GO", listOf(Color(0xFFFF9A3C), Color(0xFFE2580B)), ArtKey.CHESS_GOKU),
            Piece.QUEEN to ChessCharacter("Piccolo", "PI", listOf(Color(0xFF7FCB5A), Color(0xFF3F7A2A)), ArtKey.CHESS_PICCOLO),
            Piece.ROOK to ChessCharacter("Tien", "TI", listOf(Color(0xFFA5D66E), Color(0xFF4E7D27)), ArtKey.CHESS_TIEN),
            Piece.BISHOP to ChessCharacter("Krillin", "KR", listOf(Color(0xFFFFC06B), Color(0xFFD9791A)), ArtKey.CHESS_KRILLIN),
            Piece.KNIGHT to ChessCharacter("Gohan", "GH", listOf(Color(0xFFB07ADB), Color(0xFF5E2B8C)), ArtKey.CHESS_GOHAN),
            Piece.PAWN to ChessCharacter("Yamcha", "YA", listOf(Color(0xFFFFB38A), Color(0xFFD0602E)), ArtKey.CHESS_YAMCHA),
        ),
        bad = mapOf(
            Piece.KING to ChessCharacter("Vegeta", "VE", listOf(Color(0xFF5C6BC0), Color(0xFF1A237E)), ArtKey.CHESS_VEGETA),
            Piece.QUEEN to ChessCharacter("Nappa", "NA", listOf(Color(0xFF8D6E63), Color(0xFF3E2723)), ArtKey.CHESS_NAPPA),
            Piece.ROOK to ChessCharacter("Great Ape", "GA", listOf(Color(0xFF8B5A3C), Color(0xFF3B2116)), ArtKey.CHESS_GREAT_APE),
            Piece.BISHOP to ChessCharacter("Raditz", "RA", listOf(Color(0xFF616161), Color(0xFF1C1C1C)), ArtKey.CHESS_RADITZ),
            Piece.KNIGHT to ChessCharacter("Space pod", "PO", listOf(Color(0xFFCFD8DC), Color(0xFF607D8B)), ArtKey.CHESS_POD),
            Piece.PAWN to ChessCharacter("Saibaman", "SA", listOf(Color(0xFF8BC34A), Color(0xFF2E5E14)), ArtKey.CHESS_SAIBAMAN),
        ),
    )

    val all = listOf(SAIYAN)

    fun byId(id: String?): ChessTheme = all.firstOrNull { it.id == id } ?: SAIYAN
}

/** The piece kinds' names, by kind. */
val PieceNames = listOf("", "pawn", "knight", "bishop", "rook", "queen", "king")

/** Filled chess glyphs, forced to text style so phones don't draw them as emoji. */
fun chessGlyph(kind: Int): String = "\u0000♟♞♝♜♛♚"[abs(kind)].toString() + "︎"

/** The theme's supplied portraits (and backdrop), loaded once; missing ones are absent. */
@Composable
fun rememberChessArt(theme: ChessTheme): Map<ArtKey, ImageBitmap> {
    val art = (LocalContext.current.applicationContext as SaiyanApp).art
    val version by art.version.collectAsStateWithLifecycle()
    val loaded by produceState(emptyMap<ArtKey, ImageBitmap>(), theme, version) {
        val keys = (theme.good.values + theme.bad.values).map { it.art } + theme.backdrop
        value = withContext(Dispatchers.Default) {
            keys.mapNotNull { k ->
                if (!art.has(k)) return@mapNotNull null
                val image = art.image(k) ?: return@mapNotNull null
                // Pieces are cropped to the figure, so each one fills its square.
                k to if (k == theme.backdrop) image else trimTransparent(image)
            }.toMap()
        }
    }
    return loaded
}

/** [image] cropped to its visible (not fully transparent) pixels; unchanged if there are none. */
private fun trimTransparent(image: ImageBitmap): ImageBitmap {
    val bitmap = image.asAndroidBitmap()
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    var left = w
    var right = -1
    var top = h
    var bottom = -1
    for (y in 0 until h) {
        val row = y * w
        for (x in 0 until w) {
            if ((pixels[row + x] ushr 24) > 16) {
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                bottom = y
            }
        }
    }
    if (right < left || bottom < top) return image
    if (left == 0 && top == 0 && right == w - 1 && bottom == h - 1) return image
    return android.graphics.Bitmap.createBitmap(bitmap, left, top, right - left + 1, bottom - top + 1).asImageBitmap()
}

/**
 * A piece as a round token: the side's ring (gold for the heroes, red for the
 * villains), the character's portrait or initials, and the chess symbol in a
 * badge so you can always tell what it moves like.
 */
@Composable
fun ChessToken(piece: Int, theme: ChessTheme, art: Map<ArtKey, ImageBitmap>, size: Dp, modifier: Modifier = Modifier, onBoard: Boolean = false) {
    val who = theme.character(piece)
    val good = piece > 0
    val ring = if (good) theme.goodRing else theme.badRing
    val portrait = art[who.art]
    if (portrait != null && onBoard) {
        // On the board a figurine stands on its square on its own, as large as fits, base down.
        Image(
            portrait,
            who.name,
            modifier.size(size).padding(start = size * 0.05f, end = size * 0.05f, top = size * 0.06f, bottom = size * 0.05f),
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
        )
        return
    }
    if (portrait != null) {
        // Elsewhere: a glow in the side's colour under its base, and the chess symbol.
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                drawOval(
                    Brush.radialGradient(listOf(ring[1].copy(alpha = 0.75f), ring[1].copy(alpha = 0f)), Offset(w / 2, h * 0.88f), w * 0.48f),
                    topLeft = Offset(w * 0.06f, h * 0.76f),
                    size = Size(w * 0.88f, h * 0.24f),
                )
            }
            Image(portrait, who.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.34f)
                    .background(if (good) Color(0xFF0B1F5C) else Color(0xFF2A0505), CircleShape)
                    .border(1.dp, ring[1], CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Text(
                    chessGlyph(piece),
                    color = if (good) Color(0xFFFFE27A) else Color(0xFFFF8A80),
                    fontSize = (size.value * 0.22f).sp,
                    lineHeight = (size.value * 0.23f).sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
                )
            }
        }
        return
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size * 0.86f)
                .shadow(4.dp, CircleShape)
                .background(Brush.linearGradient(ring), CircleShape)
                .padding(size * 0.06f)
                .clip(CircleShape)
                .background(Brush.verticalGradient(who.colors)),
            contentAlignment = Alignment.Center,
        ) {
            // A little shine, so the plain token reads as round.
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Color.White.copy(alpha = 0.22f), radius = this.size.minDimension * 0.42f, center = Offset(this.size.width * 0.38f, this.size.height * 0.3f))
            }
            OutlinedText(
                who.initials,
                MaterialTheme.typography.titleMedium.copy(fontSize = (size.value * 0.28f).sp, fontWeight = FontWeight.Black, lineHeight = (size.value * 0.3f).sp),
                outlineWidth = 2.dp,
            )
        }
        // The chess symbol, bottom right.
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .size(size * 0.42f)
                .background(if (good) Color(0xFF0B1F5C) else Color(0xFF2A0505), CircleShape)
                .border(1.5.dp, ring[1], CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Text(
                chessGlyph(piece),
                color = if (good) Color(0xFFFFE27A) else Color(0xFFFF8A80),
                fontSize = (size.value * 0.27f).sp,
                lineHeight = (size.value * 0.28f).sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
            )
        }
    }
}

/** Behind the chess screen: the supplied backdrop, or a painted wasteland at dusk. */
@Composable
fun ChessBackdrop(theme: ChessTheme, art: Map<ArtKey, ImageBitmap>, modifier: Modifier = Modifier, dim: Boolean = false) {
    val picture = art[theme.backdrop]
    Box(modifier.fillMaxSize()) {
        if (picture != null) {
            Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Canvas(Modifier.fillMaxSize()) { paintWasteland(theme) }
        }
        val scrim = if (dim) listOf(Color(0xCC0A0604), Color(0xB30A0604), Color(0xE60A0604)) else listOf(Color(0x99000000), Color(0x44000000), Color(0xAA000000))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(scrim)))
    }
}

private fun DrawScope.paintWasteland(theme: ChessTheme) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.42f
    drawRect(Brush.verticalGradient(theme.sky, endY = horizon), size = Size(w, horizon))
    // A low sun on the horizon.
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE0A0), Color(0x00FFB050)), Offset(w * 0.7f, horizon), w * 0.35f), w * 0.35f, Offset(w * 0.7f, horizon))
    // Mesas against the sky.
    val rnd = Random(7)
    val path = Path().apply {
        moveTo(0f, horizon)
        var x = 0f
        while (x < w) {
            val width = w * (0.08f + rnd.nextFloat() * 0.14f)
            val top = horizon - h * (0.03f + rnd.nextFloat() * 0.09f)
            val slope = width * 0.15f
            lineTo(x + slope, top)
            lineTo(x + width - slope, top)
            lineTo(x + width, horizon)
            x += width + w * rnd.nextFloat() * 0.06f
            lineTo(x, horizon)
        }
        lineTo(w, horizon)
        close()
    }
    drawPath(path, theme.mesas)
    drawRect(Brush.verticalGradient(listOf(theme.mesas, theme.ground), startY = horizon, endY = h), Offset(0f, horizon), Size(w, h - horizon))
    // Craters from the fight.
    repeat(9) {
        val cx = rnd.nextFloat() * w
        val cy = horizon + (0.08f + rnd.nextFloat() * 0.85f) * (h - horizon)
        val r = w * (0.03f + rnd.nextFloat() * 0.07f) * (cy / h)
        drawOval(Color(0x55000000), Offset(cx - r * 1.6f, cy - r * 0.5f), Size(r * 3.2f, r))
        drawArc(Color(0x33FFB070), 180f, 180f, false, Offset(cx - r * 1.6f, cy - r * 0.5f), Size(r * 3.2f, r), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
    }
}

/** One square of rock: its base colour, speckles and the odd crack, the same every time for the same square. */
fun DrawScope.paintRockSquare(theme: ChessTheme, sq: Int, topLeft: Offset, cell: Float) {
    val light = (sq / 8 + sq % 8) % 2 == 1
    val base = if (light) theme.light else theme.dark
    val speck = if (light) theme.lightSpeck else theme.darkSpeck
    drawRect(base, topLeft, Size(cell, cell))
    // A soft inset edge, like a set-in tile.
    val inset = cell * 0.035f
    drawRect(
        Color.White.copy(alpha = if (light) 0.35f else 0.14f),
        Offset(topLeft.x + inset, topLeft.y + inset),
        Size(cell - 2 * inset, cell - 2 * inset),
        style = androidx.compose.ui.graphics.drawscope.Stroke(cell * 0.02f),
    )
    val rnd = Random(sq * 7919 + 13)
    repeat(8) {
        val r = cell * (0.012f + rnd.nextFloat() * 0.022f)
        drawCircle(speck.copy(alpha = 0.35f), r, Offset(topLeft.x + rnd.nextFloat() * cell, topLeft.y + rnd.nextFloat() * cell))
    }
    if (rnd.nextFloat() < 0.35f) {
        var x = topLeft.x + rnd.nextFloat() * cell
        var y = topLeft.y + rnd.nextFloat() * cell * 0.3f
        repeat(3) {
            val nx = (x + (rnd.nextFloat() - 0.5f) * cell * 0.4f).coerceIn(topLeft.x, topLeft.x + cell)
            val ny = (y + cell * (0.15f + rnd.nextFloat() * 0.2f)).coerceAtMost(topLeft.y + cell)
            drawLine(speck.copy(alpha = 0.45f), Offset(x, y), Offset(nx, ny), strokeWidth = cell * 0.01f, cap = StrokeCap.Round)
            x = nx
            y = ny
        }
    }
}
