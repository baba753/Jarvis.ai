package com.jarvis.ai.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jarvis.ai.JarvisApplication
import com.jarvis.ai.MainActivity
import com.jarvis.ai.core.PermissionManager
import com.jarvis.ai.data.PreferencesManager
import com.jarvis.ai.service.WakeWordService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles BOOT_COMPLETED / MY_PACKAGE_REPLACED recovery honestly.
 * On Android 10-13, starts the foreground service if permitted.
 * On Android 14+, if the OS throws ForegroundServiceStartNotAllowedException for
 * microphone services launched from boot, posts a one-tap notification to resume safely.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesManager(context).getSnapshot()
                val perms = PermissionManager(context)
                if (prefs.wakeWordEnabled && perms.hasMicPermission()) {
                    try {
                        WakeWordService.start(context)
                    } catch (_: Exception) {
                        postResumeNotification(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postResumeNotification(context: Context) {
        val openIntent = PendingIntent.getActivity(
            context,
            99,
            Intent(context, MainActivity::class.java).apply {
                putExtra(WakeWordService.EXTRA_WAKE_TRIGGERED, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, JarvisApplication.CHANNEL_BOOT_REMINDER)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Resume JARVIS listening")
            .setContentText("Device restarted. Tap here to re-enable Hey Jarvis foreground microphone listening.")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.notify(4110, notification)
    }
}
