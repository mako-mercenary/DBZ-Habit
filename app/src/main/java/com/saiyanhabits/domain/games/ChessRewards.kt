package com.saiyanhabits.domain.games

import com.saiyanhabits.GameConfig
import kotlin.math.abs
import kotlin.math.roundToInt

/** One line of what a game paid, for the end-of-game panel. */
data class ZeniLine(val label: String, val zeni: Int)

/** What a finished game pays, line by line. */
data class ChessPayout(val lines: List<ZeniLine>) {
    val total: Int get() = lines.sumOf { it.zeni }
}

/** How you played, as far as the Zeni is concerned. */
data class ChessPerformance(
    val level: ChessLevel,
    val result: ChessResult,
    val resigned: Boolean,
    /** Points of black's pieces taken (pawn 1, knight or bishop 3, rook 5, queen 9). */
    val captured: Int,
    /** Your moves (white's) in the game. */
    val yourMoves: Int,
    val hints: Int,
    val takeBacks: Int,
)

/** The Zeni rules for chess. Pure, so they're easy to test. */
object ChessRewards {
    /** Piece values for counting what was taken. */
    private val Points = intArrayOf(0, 1, 3, 3, 5, 9, 0)

    /** What a full side starts with: 8 + 6 + 6 + 10 + 9. */
    const val FULL_SIDE = 39

    /** Points of black's pieces missing from [position], counting promoted pieces as still there. */
    fun captured(position: Position): Int {
        val left = (0 until 64).sumOf { sq -> position[sq].let { if (it < 0) Points[abs(it)] else 0 } }
        return (FULL_SIDE - left).coerceIn(0, FULL_SIDE)
    }

    fun payout(p: ChessPerformance): ChessPayout {
        val i = p.level.ordinal
        val won = p.result == ChessResult.WHITE_WINS && !p.resigned
        val drawn = !p.resigned && p.result != ChessResult.WHITE_WINS && p.result != ChessResult.BLACK_WINS && p.result != ChessResult.ONGOING
        val base = when {
            won -> GameConfig.CHESS_WIN_ZENI[i]
            drawn -> GameConfig.CHESS_WIN_ZENI[i] / 3
            else -> 0
        }
        val lines = mutableListOf<ZeniLine>()
        if (won) lines += ZeniLine("Win against ${p.level.title} Roshi", base)
        if (drawn) lines += ZeniLine("Draw against ${p.level.title} Roshi", base)
        val clean = p.hints == 0 && p.takeBacks == 0
        if (base > 0 && clean) lines += ZeniLine("Clean game: no hints or take-backs", percent(base, GameConfig.CHESS_CLEAN_BONUS_PERCENT))
        if (won && p.yourMoves <= GameConfig.CHESS_QUICK_WIN_MOVES) {
            lines += ZeniLine("Quick win: mate in ${p.yourMoves} moves", percent(base, GameConfig.CHESS_QUICK_BONUS_PERCENT))
        }
        val captureZeni = percent(p.captured, GameConfig.CHESS_CAPTURE_ZENI_PERCENT[i])
        if (captureZeni > 0) lines += ZeniLine("Villains defeated: ${p.captured} points of pieces", captureZeni)
        return ChessPayout(lines.filter { it.zeni > 0 })
    }

    private fun percent(value: Int, pct: Int): Int = (value * pct / 100.0).roundToInt()
}
