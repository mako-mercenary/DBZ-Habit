package com.saiyanhabits.domain

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The small line files (shop, meditation) parse and have every line set the app asks for. */
class LineFilesTest {

    private fun keys(name: String): Map<*, *> = MiniJson.parse(File("src/main/assets/dialogue/$name").readText()) as Map<*, *>

    private fun check(name: String, needed: List<String>) {
        val map = keys(name)
        for (k in needed) assertTrue("$name: $k", (map[k] as? List<*>)?.isNotEmpty() == true)
    }

    @Test
    fun shopLines() = check("shop.json", listOf("greet", "pack", "epic", "song", "poor", "all_songs"))

    @Test
    fun tournamentLines() = check("tournament.json", listOf("announcer", "intro", "win", "lose", "champion"))

    @Test
    fun meditationLines() = check("meditation.json", listOf("card", "notify", "done"))
}
