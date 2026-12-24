package com.jarvis.ai.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.jarvis.ai.model.InstalledAppInfo
import com.jarvis.ai.model.MatchCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Discovers ALL launchable installed applications via Android PackageManager
 * without hardcoding a limited static list of apps.
 */
class AppLauncherManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    suspend fun getAllLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolvedList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_DISABLED_COMPONENTS)
        }

        resolvedList
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(packageManager)?.toString()?.trim()
                if (label.isNullOrEmpty()) return@mapNotNull null
                val enabled = try {
                    packageManager.getApplicationInfo(pkg, 0).enabled
                } catch (_: Exception) {
                    false
                }
                InstalledAppInfo(
                    label = label,
                    packageName = pkg,
                    isEnabled = enabled,
                    aliases = buildAliases(label, pkg)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    suspend fun searchApps(query: String, limit: Int = 5): List<MatchCandidate<InstalledAppInfo>> {
        val normQuery = TextNormalizer.normalize(query)
        if (normQuery.isEmpty()) return emptyList()

        // Special system shortcut for Settings if OEM hides its launcher label
        val apps = getAllLaunchableApps()
        val scored = apps.mapNotNull { app ->
            val labelScore = TextNormalizer.similarity(normQuery, app.label)
            val aliasScore = app.aliases.maxOfOrNull { TextNormalizer.similarity(normQuery, it) } ?: 0.0
            val pkgPart = app.packageName.substringAfterLast('.')
            val pkgScore = TextNormalizer.similarity(normQuery, pkgPart) * 0.92
            val best = maxOf(labelScore, aliasScore, pkgScore)
            if (best >= 0.58) MatchCandidate(app, best) else null
        }

        return scored.sortedByDescending { it.score }.take(limit)
    }

    fun launchApp(app: InstalledAppInfo): Result<String> {
        if (!app.isEnabled) {
            return Result.failure(IllegalStateException("${app.label} is currently disabled on this device."))
        }

        // Direct Settings intent fallback guarantees reliable opening on Pixel devices
        if (app.packageName == "com.android.settings") {
            return try {
                val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                Result.success("Opening Settings.")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName)
            ?: return Result.failure(IllegalStateException("${app.label} has no launchable activity or is unavailable."))

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            context.startActivity(launchIntent)
            Result.success("Opening ${app.label}.")
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not open ${app.label}: ${e.localizedMessage}"))
        }
    }

    /**
     * Opens a specific contact's chat directly in WhatsApp (or WhatsApp Business if installed).
     * Handles Pakistani local 03XXXXXXXXX format automatically while preserving international codes.
     */
    fun openWhatsAppChat(phoneNumber: String, contactName: String): Result<String> {
        var digits = phoneNumber.filter { it.isDigit() }
        if (digits.startsWith("00")) {
            digits = digits.drop(2)
        } else if (digits.length == 11 && digits.startsWith("03")) {
            digits = "92${digits.drop(1)}"
        }
        if (digits.length < 7) {
            return Result.failure(IllegalArgumentException("$contactName's saved number is not valid for WhatsApp."))
        }

        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digits")
        val targetPackage = when {
            isPackageInstalled("com.whatsapp") -> "com.whatsapp"
            isPackageInstalled("com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> null
        }

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            if (targetPackage != null) setPackage(targetPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Result.success("Opening WhatsApp chat with $contactName.")
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("WhatsApp could not be opened for $contactName: ${e.localizedMessage}")
            )
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean = try {
        packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    private fun buildAliases(label: String, packageName: String): List<String> {
        val lower = label.lowercase()
        val extras = mutableListOf<String>()
        if (lower.contains("play store") || packageName == "com.android.vending") {
            extras.addAll(listOf("play store", "playstore", "store", "google play"))
        }
        if (lower.contains("maps") || packageName == "com.google.android.apps.maps") {
            extras.addAll(listOf("maps", "google maps", "map", "naqsha"))
        }
        if (lower.contains("whatsapp")) {
            extras.addAll(listOf("whatsapp", "watsap", "whats app"))
        }
        if (lower.contains("facebook") || packageName == "com.facebook.katana") {
            extras.addAll(listOf("facebook", "fb"))
        }
        if (lower.contains("instagram")) {
            extras.addAll(listOf("instagram", "insta"))
        }
        if (lower.contains("youtube")) {
            extras.addAll(listOf("youtube", "utube"))
        }
        if (lower.contains("camera") || packageName.contains("googlecamera")) {
            extras.addAll(listOf("camera", "kemra", "photo"))
        }
        // Popular games & regional apps for accurate voice matching
        if (lower.contains("pubg") || packageName.contains("tencent.ig") || packageName.contains("pubg")) {
            extras.addAll(listOf("pubg", "pubg mobile", "game"))
        }
        if (lower.contains("free fire") || packageName.contains("freefire")) {
            extras.addAll(listOf("free fire", "freefire", "ff", "game"))
        }
        if (lower.contains("call of duty") || packageName.contains("activision.callofduty")) {
            extras.addAll(listOf("cod", "call of duty", "game"))
        }
        if (lower.contains("ludo")) {
            extras.addAll(listOf("ludo", "ludo star", "game"))
        }
        if (lower.contains("clash")) {
            extras.addAll(listOf("clash of clans", "coc", "game"))
        }
        if (lower.contains("tiktok") || packageName.contains("musically")) {
            extras.addAll(listOf("tiktok", "tik tok"))
        }
        if (lower.contains("snapchat")) {
            extras.addAll(listOf("snapchat", "snap"))
        }
        return extras
    }
}
