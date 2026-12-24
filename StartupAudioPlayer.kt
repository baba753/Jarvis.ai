package com.jarvis.ai.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.jarvis.ai.R

/**
 * Plays the bundled deep British male JARVIS startup intro (res/raw/jarvis_startup.mp3)
 * when the app opens or when the user taps "Replay Startup".
 *
 * Kept outside Compose overlay composition so the full introduction can finish cleanly
 * as the 2-stage boot ring opens into the 4-view holographic dashboard.
 */
object StartupAudioPlayer {

    private var player: MediaPlayer? = null

    fun play(context: Context) {
        stop()
        try {
            val mp = MediaPlayer.create(
                context.applicationContext,
                R.raw.jarvis_startup
            ) ?: return

            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .build()
            )
            mp.setOnCompletionListener { completed ->
                if (player === completed) {
                    player = null
                }
                completed.release()
            }
            mp.setOnErrorListener { failed, _, _ ->
                if (player === failed) {
                    player = null
                }
                failed.release()
                true
            }
            player = mp
            mp.start()
        } catch (_: Exception) {
            stop()
        }
    }

    fun stop() {
        val current = player
        player = null
        try {
            current?.stop()
        } catch (_: Exception) {
            // Ignore IllegalStateException if not yet started
        }
        try {
            current?.release()
        } catch (_: Exception) {
            // Ignore release races
        }
    }
}
