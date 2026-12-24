package com.jarvis.ai.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Provides universal OEM background/autostart guidance across all Android brands
 * (Samsung, Xiaomi/Redmi/POCO, Oppo, Realme, Vivo, OnePlus, Huawei, Infinix/Tecno, Pixel).
 */
object DeviceCompatibilityHelper {

    data class OemGuidance(
        val manufacturer: String,
        val model: String,
        val steps: String,
        val autoStartIntent: Intent?
    )

    fun getGuidance(context: Context): OemGuidance {
        val brand = Build.MANUFACTURER.lowercase()
        val model = Build.MODEL.orEmpty()

        val (steps, candidateIntent) = when {
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") ->
                "Open Security -> Autostart -> enable JARVIS AI. Then set Battery saver to 'No restrictions' and lock JARVIS in Recents." to
                    Intent().setComponent(
                        ComponentName(
                            "com.miui.securitycenter",
                            "com.miui.permcenter.autostart.AutoStartManagementActivity"
                        )
                    )

            brand.contains("samsung") ->
                "Open Settings -> Apps -> JARVIS AI -> Battery -> Unrestricted. Also remove JARVIS from 'Sleeping apps' / 'Deep sleeping apps'." to
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }

            brand.contains("oppo") || brand.contains("realme") || brand.contains("oneplus") ->
                "Enable Auto-launch / Allow background activity in App Management -> JARVIS AI -> Battery usage." to
                    Intent().setComponent(
                        ComponentName(
                            "com.coloros.safecenter",
                            "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                        )
                    )

            brand.contains("vivo") || brand.contains("iqoo") ->
                "Open Settings -> Apps -> JARVIS AI -> Battery -> High background power consumption & enable Autostart." to
                    Intent().setComponent(
                        ComponentName(
                            "com.vivo.permissionmanager",
                            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                        )
                    )

            brand.contains("huawei") || brand.contains("honor") ->
                "Open Settings -> Battery -> App launch -> disable Manage automatically for JARVIS AI and enable Auto-launch + Run in background." to
                    Intent().setComponent(
                        ComponentName(
                            "com.huawei.systemmanager",
                            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                        )
                    )

            brand.contains("infinix") || brand.contains("tecno") || brand.contains("itel") ->
                "Open Phone Master -> Auto-start Management -> enable JARVIS AI and disable Power Marathon restrictions for this app." to
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }

            else ->
                "Set Battery usage to Unrestricted in App Settings so Android keeps the Hey Jarvis foreground service active." to
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
        }

        val safeIntent = candidateIntent.takeIf { intent ->
            try {
                intent.resolveActivity(context.packageManager) != null
            } catch (_: Exception) {
                false
            }
        }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return OemGuidance(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = model,
            steps = steps,
            autoStartIntent = safeIntent
        )
    }
}
