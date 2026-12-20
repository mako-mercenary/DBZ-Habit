package com.saiyanhabits.domain

import com.saiyanhabits.GameConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class MiniGameRulesTest {

    @Test
    fun `games give bond XP up to the daily cap and no further`() {
        assertEquals(GameConfig.MINIGAME_BOND_XP_PER_PLAY, MiniGameRules.bondXp(0))
        var earned = 0
        repeat(10) { earned += MiniGameRules.bondXp(earned) }
        assertEquals(GameConfig.MINIGAME_DAILY_BOND_XP_CAP, earned)
        assertEquals(0, MiniGameRules.bondXp(GameConfig.MINIGAME_DAILY_BOND_XP_CAP + 5))
    }

    @Test
    fun `retired and set-aside games can't be opened`() {
        assertEquals(null, MiniGame.of(Mentor.GOKU))
        assertEquals(null, MiniGame.of(Mentor.BULMA))
        assertEquals(MiniGame.CHESS, MiniGame.of(Mentor.ROSHI))
        assertEquals(MiniGame.RHYTHM, MiniGame.of(Mentor.VEGETA))
        for (mentor in Mentor.entries) MiniGame.of(mentor)?.let { assertEquals(mentor, it.mentor) }
    }

    @Test
    fun `mentor pages offer games only while they're switched on, and meditation always`() {
        assertEquals(MiniGame.MEDITATION, MiniGame.onPage(Mentor.PICCOLO))
        assertEquals(true, MiniGame.canOpen(MiniGame.MEDITATION))
        assertEquals(false, MiniGame.canOpen(MiniGame.FISHING))
        assertEquals(false, MiniGame.canOpen(MiniGame.HOVER_BIKE))
        for (game in listOf(MiniGame.CHESS, MiniGame.RHYTHM)) {
            assertEquals(GameConfig.GAMES_OPEN, MiniGame.canOpen(game))
            assertEquals(if (GameConfig.GAMES_OPEN) game else null, MiniGame.onPage(game.mentor))
        }
    }
}
