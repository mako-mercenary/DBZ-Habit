package com.saiyanhabits.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicTest {

    private val owned = setOf("a.mp3", "b.mp3", "c.mp3")

    @Test
    fun offOrInAGameMeansSilence() {
        val s = MusicSettings(on = false, menuSongs = listOf("a.mp3"))
        assertEquals(emptyList<String>(), MusicRules.playlist(s, MusicArea.MENU, owned))
        assertEquals(emptyList<String>(), MusicRules.playlist(s.copy(on = true), MusicArea.NONE, owned))
    }

    @Test
    fun menuPlaysItsSongsThatAreStillOwned() {
        val s = MusicSettings(on = true, menuSongs = listOf("b.mp3", "z.mp3", "a.mp3"))
        assertEquals(listOf("b.mp3", "a.mp3"), MusicRules.playlist(s, MusicArea.MENU, owned))
    }

    @Test
    fun shopUsesItsOwnSongsOrFallsBackToTheMenu() {
        val s = MusicSettings(on = true, menuSongs = listOf("a.mp3"))
        assertEquals(listOf("a.mp3"), MusicRules.playlist(s, MusicArea.SHOP, owned))
        assertEquals(listOf("c.mp3"), MusicRules.playlist(s.copy(shopSongs = listOf("c.mp3")), MusicArea.SHOP, owned))
    }

    @Test
    fun oneSongRepeatsSeveralPlayInTurn() {
        assertEquals(0, MusicRules.next(0, 1))
        assertEquals(1, MusicRules.next(0, 3))
        assertEquals(0, MusicRules.next(2, 3))
    }
}
