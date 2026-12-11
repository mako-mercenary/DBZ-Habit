package com.saiyanhabits.domain.games

import com.saiyanhabits.GameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessRewardsTest {

    private fun perf(
        level: ChessLevel = ChessLevel.FOCUSED,
        result: ChessResult = ChessResult.WHITE_WINS,
        resigned: Boolean = false,
        captured: Int = 0,
        moves: Int = 50,
        hints: Int = 1,
        takeBacks: Int = 0,
    ) = ChessPerformance(level, result, resigned, captured, moves, hints, takeBacks)

    @Test
    fun `nothing is captured at the start`() {
        assertEquals(0, ChessRewards.captured(Position.start()))
    }

    @Test
    fun `captured counts black's missing pieces by value`() {
        // Black is missing its queen, a rook and two pawns.
        val p = Position.fromFen("1nb1kbnr/pppppp2/8/8/8/8/PPPPPPPP/RNBQKBNR w KQk - 0 1")
        assertEquals(9 + 5 + 2, ChessRewards.captured(p))
    }

    @Test
    fun `a win pays by level`() {
        ChessLevel.entries.forEach { lvl ->
            assertEquals(GameConfig.CHESS_WIN_ZENI[lvl.ordinal], ChessRewards.payout(perf(level = lvl)).total)
        }
    }

    @Test
    fun `a draw pays a third and a loss pays nothing`() {
        val win = GameConfig.CHESS_WIN_ZENI[ChessLevel.FOCUSED.ordinal]
        assertEquals(win / 3, ChessRewards.payout(perf(result = ChessResult.STALEMATE)).total)
        assertEquals(0, ChessRewards.payout(perf(result = ChessResult.BLACK_WINS)).total)
        assertEquals(0, ChessRewards.payout(perf(result = ChessResult.BLACK_WINS, resigned = true, hints = 0)).total)
    }

    @Test
    fun `a clean game and a quick win add bonuses`() {
        val win = GameConfig.CHESS_WIN_ZENI[ChessLevel.SERIOUS.ordinal]
        val payout = ChessRewards.payout(perf(level = ChessLevel.SERIOUS, hints = 0, takeBacks = 0, moves = GameConfig.CHESS_QUICK_WIN_MOVES))
        val expected = win + win * GameConfig.CHESS_CLEAN_BONUS_PERCENT / 100 + win * GameConfig.CHESS_QUICK_BONUS_PERCENT / 100
        assertEquals(expected, payout.total)
        assertEquals(3, payout.lines.size)
    }

    @Test
    fun `take-backs lose the clean bonus`() {
        val payout = ChessRewards.payout(perf(hints = 0, takeBacks = 1))
        assertTrue(payout.lines.none { it.label.startsWith("Clean") })
    }

    @Test
    fun `defeated villains pay even in a loss`() {
        val pct = GameConfig.CHESS_CAPTURE_ZENI_PERCENT[ChessLevel.FOCUSED.ordinal]
        val payout = ChessRewards.payout(perf(result = ChessResult.BLACK_WINS, captured = 20))
        assertEquals(20 * pct / 100, payout.total)
    }

    @Test
    fun `easier levels pay less per capture`() {
        val napping = ChessRewards.payout(perf(level = ChessLevel.NAPPING, result = ChessResult.BLACK_WINS, captured = 39)).total
        val serious = ChessRewards.payout(perf(level = ChessLevel.SERIOUS, result = ChessResult.BLACK_WINS, captured = 39)).total
        assertTrue(napping < serious)
    }
}
