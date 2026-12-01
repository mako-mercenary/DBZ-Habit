package com.saiyanhabits.domain

/** Where in the app you are, for the background music. */
enum class MusicArea { MENU, SHOP, NONE }

/** Background music settings. Off by default. */
data class MusicSettings(
    val on: Boolean = false,
    /** 0 to 1. */
    val volume: Float = 0.5f,
    /** Song files for the main menu: one repeats, several play in turn. */
    val menuSongs: List<String> = emptyList(),
    /** Song files for the shop; empty means the same as the menu. */
    val shopSongs: List<String> = emptyList(),
)

/** Which songs play where. No app state, so it can be tested. */
object MusicRules {

    /** The songs to play in [area]: the chosen ones you still own, in order. Empty when off or in a game. */
    fun playlist(settings: MusicSettings, area: MusicArea, owned: Set<String>): List<String> {
        if (!settings.on) return emptyList()
        val menu = settings.menuSongs.filter { it in owned }
        return when (area) {
            MusicArea.NONE -> emptyList()
            MusicArea.MENU -> menu
            MusicArea.SHOP -> settings.shopSongs.filter { it in owned }.ifEmpty { menu }
        }
    }

    /** The song after [index]: the same one again if it's the only one, otherwise the next in turn. */
    fun next(index: Int, size: Int): Int = if (size <= 0) 0 else (index + 1) % size
}
