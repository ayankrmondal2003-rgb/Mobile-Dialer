package com.ayan.dialer.ui.recordings

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException

/** Plays one recording at a time, out loud; stops when the screen goes away. */
@Stable
class RecordingPlayer {
    /** The file playing now, or null. */
    var playing: File? by mutableStateOf(null)
        private set
    private var player: MediaPlayer? = null

    /** Plays [file], or stops it if it is the one playing. */
    fun toggle(file: File) {
        val same = playing == file
        stop()
        if (same) return
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            p.setDataSource(file.path)
            p.setOnCompletionListener { stop() }
            p.prepare()
            p.start()
            player = p
            playing = file
        } catch (_: IOException) {
            p.release()
        } catch (_: RuntimeException) {
            p.release()
        }
    }

    fun stop() {
        player?.release()
        player = null
        playing = null
    }
}

@Composable
fun rememberRecordingPlayer(): RecordingPlayer {
    val player = remember { RecordingPlayer() }
    DisposableEffect(player) { onDispose { player.stop() } }
    return player
}
