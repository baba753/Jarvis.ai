package com.jarvis.ai

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class JarvisApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val wakeChannel = NotificationChannel(
            CHANNEL_WAKE_SERVICE,
            getString(R.string.wake_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.wake_channel_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        val bootChannel = NotificationChannel(
            CHANNEL_BOOT_REMINDER,
            getString(R.string.boot_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.boot_channel_desc)
        }

        val wakeScreenChannel = NotificationChannel(
            CHANNEL_WAKE_SCREEN,
            "JARVIS Screen Wake",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Lights up the screen and displays the JARVIS holographic ring on Hey Jarvis."
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(false)
            setSound(null, null)
            setShowBadge(false)
        }

        manager.createNotificationChannel(wakeChannel)
        manager.createNotificationChannel(bootChannel)
        manager.createNotificationChannel(wakeScreenChannel)
    }

    companion object {
        const val CHANNEL_WAKE_SERVICE = "jarvis_wake_service_channel"
        const val CHANNEL_BOOT_REMINDER = "jarvis_boot_reminder_channel"
        const val CHANNEL_WAKE_SCREEN = "jarvis_wake_screen_channel"
    }
}
