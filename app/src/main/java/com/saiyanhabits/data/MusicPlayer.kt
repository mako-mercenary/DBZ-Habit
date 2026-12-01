package com.saiyanhabits.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.saiyanhabits.domain.MusicArea
import com.saiyanhabits.domain.MusicRules
import com.saiyanhabits.domain.MusicSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * The background music outside the games: follows where you are in the app,
 * the settings and the songs you own, and stops while the app is out of sight.
 */
class MusicPlayer(
    context: Context,
    scope: CoroutineScope,
    prefs: AppPrefs,
    shop: ShopRepository,
) {
    private val appContext = context.applicationContext
    private val area = MutableStateFlow(MusicArea.NONE)
    private val visible = MutableStateFlow(false)
    private val held = MutableStateFlow(false)

    private var player: MediaPlayer? = null
    private var playlist: List<String> = emptyList()
    private var index = 0
    private var volume = 0.5f

    init {
        scope.launch {
            combine(prefs.music, area, visible, held, shop.ownedSongs) { settings, where, shown, hold, owned ->
                State(settings, if (shown && !hold) where else MusicArea.NONE, owned.map { it.file }.toSet())
            }.collect { apply(it) }
        }
    }

    private data class State(val settings: MusicSettings, val area: MusicArea, val owned: Set<String>)

    /** Where you are now: the menu, the shop, or a game (no music). */
    fun setArea(where: MusicArea) {
        area.value = where
    }

    /** The app came into view or went out of it. */
    fun setVisible(shown: Boolean) {
        visible.value = shown
    }

    /** Pauses the music while something else plays (a song preview in the shop). */
    fun hold(on: Boolean) {
        held.value = on
    }

    private fun apply(state: State) {
        volume = state.settings.volume
        player?.setVolume(volume, volume)
        val wanted = MusicRules.playlist(state.settings, state.area, state.owned)
        if (wanted.isEmpty()) {
            stop()
            playlist = emptyList()
            return
        }
        if (wanted == playlist && player != null) {
            if (player?.isPlaying == false) player?.start()
            return
        }
        // Keep the current song going if it's still in the new list.
        val current = playlist.getOrNull(index)
        playlist = wanted
        index = wanted.indexOf(current).takeIf { it >= 0 } ?: 0
        if (current != null && current == wanted[index] && player != null) {
            if (player?.isPlaying == false) player?.start()
            return
        }
        play(wanted[index])
    }

    private fun play(file: String) {
        stop()
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            appContext.assets.openFd("music/$file").use { fd -> mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            mp.prepare()
            mp.setVolume(volume, volume)
            mp.setOnCompletionListener {
                if (playlist.isEmpty()) return@setOnCompletionListener
                index = MusicRules.next(index, playlist.size)
                play(playlist[index])
            }
            mp.start()
            player = mp
        } catch (e: Exception) {
            Log.w("Music", "Could not play $file: ${e.message}")
        }
    }

    private fun stop() {
        player?.release()
        player = null
    }
}
