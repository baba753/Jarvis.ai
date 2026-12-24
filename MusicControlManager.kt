package com.jarvis.ai.core

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.view.KeyEvent
import com.jarvis.ai.model.InstalledAppInfo
import com.jarvis.ai.model.MusicActionResult
import com.jarvis.ai.model.MusicControlAction
import kotlinx.coroutines.delay

/**
 * Handles music & playlist search plus standard media transport controls across
 * YouTube Music, Spotify, and YouTube.
 *
 * IMPORTANT HONESTY CONTRACT:
 * - Never claims a track is actively playing unless AudioManager confirms music output.
 * - Never bypasses app subscriptions, DRM, or permissions.
 */
class MusicControlManager(
    private val context: Context,
    private val appLauncher: AppLauncherManager
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    suspend fun getSupportedMusicApps(): List<InstalledAppInfo> {
        val all = appLauncher.getAllLaunchableApps()
        val preferredPackages = listOf(
            PKG_YOUTUBE_MUSIC,
            PKG_SPOTIFY,
            PKG_YOUTUBE
        )
        return all.filter { app ->
            app.isEnabled && (
                app.packageName in preferredPackages ||
                    app.label.contains("music", ignoreCase = true) ||
                    app.label.contains("spotify", ignoreCase = true)
                )
        }.sortedBy { app ->
            val idx = preferredPackages.indexOf(app.packageName)
            if (idx == -1) 99 else idx
        }
    }

    fun playOrSearchInApp(app: InstalledAppInfo, query: String): MusicActionResult {
        if (!app.isEnabled) {
            return MusicActionResult.Failed("${app.label} is disabled on this device.")
        }

        val cleanQuery = query.trim().ifEmpty { "my playlist" }

        // 1. Standard Android media search intent (preferred for Spotify & YouTube Music)
        val mediaSearchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            setPackage(app.packageName)
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            if (mediaSearchIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mediaSearchIntent)
                return MusicActionResult.SearchOpened(
                    appLabel = app.label,
                    query = cleanQuery,
                    playbackVerified = false
                )
            }
        } catch (_: Exception) {
            // Fall through to app-specific search URI below
        }

        // 2. App-specific deep-link search fallback (no subscription bypass)
        val fallbackUri = when (app.packageName) {
            PKG_YOUTUBE_MUSIC -> Uri.parse("https://music.youtube.com/search?q=${Uri.encode(cleanQuery)}")
            PKG_YOUTUBE -> Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(cleanQuery)}")
            PKG_SPOTIFY -> Uri.parse("spotify:search:${Uri.encode(cleanQuery)}")
            else -> null
        }

        if (fallbackUri != null) {
            val viewIntent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                setPackage(app.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(viewIntent)
                return MusicActionResult.SearchOpened(
                    appLabel = app.label,
                    query = cleanQuery,
                    playbackVerified = false
                )
            } catch (_: Exception) {
                // Fall through to launching app directly
            }
        }

        val launched = appLauncher.launchApp(app)
        return launched.fold(
            onSuccess = {
                MusicActionResult.SearchOpened(
                    appLabel = app.label,
                    query = cleanQuery,
                    playbackVerified = false
                )
            },
            onFailure = { err ->
                MusicActionResult.Failed(err.message ?: "Could not open ${app.label}.")
            }
        )
    }

    suspend fun dispatchControl(action: MusicControlAction): MusicActionResult {
        val keyCode = when (action) {
            MusicControlAction.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
            MusicControlAction.RESUME -> KeyEvent.KEYCODE_MEDIA_PLAY
            MusicControlAction.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MusicControlAction.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            MusicControlAction.STOP -> KeyEvent.KEYCODE_MEDIA_STOP
        }

        return try {
            val eventTime = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
            delay(350L)
            val active = audioManager.isMusicActive
            val detail = when (action) {
                MusicControlAction.PAUSE -> if (!active) "Music paused." else "Sent pause command to active player."
                MusicControlAction.STOP -> if (!active) "Music stopped." else "Sent stop command to active player."
                MusicControlAction.RESUME -> if (active) "Playback resumed." else "Sent resume command. No active audio detected yet."
                MusicControlAction.NEXT -> if (active) "Skipped to the next track." else "Sent next-track command to the media session."
                MusicControlAction.PREVIOUS -> if (active) "Returned to the previous track." else "Sent previous-track command to the media session."
            }
            MusicActionResult.ControlDispatched(action, active, detail)
        } catch (e: Exception) {
            MusicActionResult.Failed("Unable to control playback: ${e.localizedMessage}")
        }
    }

    companion object {
        const val PKG_YOUTUBE_MUSIC = "com.google.android.apps.youtube.music"
        const val PKG_YOUTUBE = "com.google.android.youtube"
        const val PKG_SPOTIFY = "com.spotify.music"
    }
}
