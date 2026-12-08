package com.saiyanhabits.data

import android.content.Context
import androidx.core.content.edit
import com.saiyanhabits.GameConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The app's own switches, kept on the phone. Not part of an export. */
class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _eveningNudge = MutableStateFlow(prefs.getBoolean(KEY_NUDGE_ON, true))
    private val _eveningNudgeMinutes = MutableStateFlow(
        prefs.getInt(KEY_NUDGE_MINUTES, GameConfig.EVENING_NUDGE_DEFAULT_MINUTES),
    )
    private val _sound = MutableStateFlow(prefs.getBoolean(KEY_SOUND_ON, true))
    private val _callsRing = MutableStateFlow(prefs.getBoolean(KEY_CALLS_RING, true))
    private val _music = MutableStateFlow(
        com.saiyanhabits.domain.MusicSettings(
            on = prefs.getBoolean(KEY_MUSIC_ON, false),
            volume = prefs.getFloat(KEY_MUSIC_VOLUME, 0.5f),
            menuSongs = prefs.getString(KEY_MUSIC_MENU, "").orEmpty().split("|").filter { it.isNotBlank() },
            shopSongs = prefs.getString(KEY_MUSIC_SHOP, "").orEmpty().split("|").filter { it.isNotBlank() },
        ),
    )

    private val _kids = MutableStateFlow(
        com.saiyanhabits.domain.KidsRules.decode(prefs.getString(KEY_KIDS, null) ?: defaultKids()),
    )

    /** The owner's children, for Bulma's age-matched ideas. */
    val kids: StateFlow<List<com.saiyanhabits.domain.Kid>> = _kids

    fun setKids(kids: List<com.saiyanhabits.domain.Kid>) {
        prefs.edit { putString(KEY_KIDS, com.saiyanhabits.domain.KidsRules.encode(kids)) }
        _kids.value = kids
    }

    /** Until they're set: a 1-year-old and a 3-year-old, as of the day the app first asked. */
    private fun defaultKids(): String {
        val now = java.time.YearMonth.now()
        val kids = listOf(
            com.saiyanhabits.domain.Kid("Little one", now.year - 1, now.monthValue),
            com.saiyanhabits.domain.Kid("Big brother", now.year - 3, now.monthValue),
        )
        val text = com.saiyanhabits.domain.KidsRules.encode(kids)
        prefs.edit { putString(KEY_KIDS, text) }
        return text
    }

    private val _favouriteHand = MutableStateFlow(prefs.getString(KEY_FAVOURITE_HAND, "").orEmpty().split(",").filter { it.isNotBlank() })

    /** Your favourite five cards (ids, a repeat for each copy), picked for you when choosing a hand. */
    val favouriteHand: StateFlow<List<String>> = _favouriteHand

    fun setFavouriteHand(ids: List<String>) {
        prefs.edit { putString(KEY_FAVOURITE_HAND, ids.joinToString(",")) }
        _favouriteHand.value = ids
    }

    private val _rhythmOffset = MutableStateFlow(prefs.getInt(KEY_RHYTHM_OFFSET, 0))

    /** The rhythm game's audio delay from calibration, in ms: how late the phone's sound reaches you. */
    val rhythmOffsetMs: StateFlow<Int> = _rhythmOffset

    fun setRhythmOffsetMs(ms: Int) {
        prefs.edit { putInt(KEY_RHYTHM_OFFSET, ms) }
        _rhythmOffset.value = ms
    }

    /** Background music: on or off, volume, and the songs for the menu and the shop. */
    val music: StateFlow<com.saiyanhabits.domain.MusicSettings> = _music

    fun setMusic(settings: com.saiyanhabits.domain.MusicSettings) {
        prefs.edit {
            putBoolean(KEY_MUSIC_ON, settings.on)
            putFloat(KEY_MUSIC_VOLUME, settings.volume)
            putString(KEY_MUSIC_MENU, settings.menuSongs.joinToString("|"))
            putString(KEY_MUSIC_SHOP, settings.shopSongs.joinToString("|"))
        }
        _music.value = settings
    }

    /** True when a mentor rings once a day. */
    val callsRing: StateFlow<Boolean> = _callsRing

    fun setCallsRing(on: Boolean) {
        prefs.edit { putBoolean(KEY_CALLS_RING, on) }
        _callsRing.value = on
    }

    /** True when the evening nudge is on. */
    val eveningNudge: StateFlow<Boolean> = _eveningNudge

    /** When the evening nudge comes, in minutes after midnight. */
    val eveningNudgeMinutes: StateFlow<Int> = _eveningNudgeMinutes

    /** True when sound effects play. */
    val sound: StateFlow<Boolean> = _sound

    fun setEveningNudge(on: Boolean) {
        prefs.edit { putBoolean(KEY_NUDGE_ON, on) }
        _eveningNudge.value = on
    }

    fun setEveningNudgeMinutes(minutes: Int) {
        prefs.edit { putInt(KEY_NUDGE_MINUTES, minutes) }
        _eveningNudgeMinutes.value = minutes
    }

    fun setSound(on: Boolean) {
        prefs.edit { putBoolean(KEY_SOUND_ON, on) }
        _sound.value = on
    }

    private companion object {
        const val KEY_NUDGE_ON = "evening_nudge"
        const val KEY_NUDGE_MINUTES = "evening_nudge_minutes"
        const val KEY_SOUND_ON = "sound"
        const val KEY_CALLS_RING = "calls_ring"
        const val KEY_KIDS = "kids"
        const val KEY_FAVOURITE_HAND = "favourite_hand"
        const val KEY_RHYTHM_OFFSET = "rhythm_offset_ms"
        const val KEY_MUSIC_ON = "music_on"
        const val KEY_MUSIC_VOLUME = "music_volume"
        const val KEY_MUSIC_MENU = "music_menu"
        const val KEY_MUSIC_SHOP = "music_shop"
    }
}
