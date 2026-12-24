package com.jarvis.ai.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import com.jarvis.ai.model.CallActionResult

/**
 * Initiates confirmed phone calls safely with duplicate-call protection.
 * Falls back to ACTION_DIAL when CALL_PHONE permission is not granted.
 */
class SmartCallManager(
    private val context: Context,
    private val permissionManager: PermissionManager
) {
    private var lastCallTimestampMs: Long = 0L
    private var lastCalledNumber: String? = null

    fun initiateCall(contactName: String, phoneNumber: String, directCallPreferred: Boolean): CallActionResult {
        val cleanNumber = phoneNumber.replace(Regex("[^+0-9]"), "")
        if (cleanNumber.isEmpty()) {
            return CallActionResult.Failed("The selected contact does not have a valid phone number.")
        }

        // Prevent accidental repeated calls within a 5-second window
        val now = SystemClock.elapsedRealtime()
        if (cleanNumber == lastCalledNumber && (now - lastCallTimestampMs) < DUPLICATE_CALL_GUARD_MS) {
            return CallActionResult.Failed("Call to $contactName was already initiated a moment ago.")
        }

        val telUri = Uri.parse("tel:$cleanNumber")

        if (directCallPreferred && permissionManager.hasCallPermission()) {
            return try {
                val callIntent = Intent(Intent.ACTION_CALL, telUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(callIntent)
                lastCallTimestampMs = now
                lastCalledNumber = cleanNumber
                CallActionResult.DirectCallStarted(contactName, phoneNumber)
            } catch (e: SecurityException) {
                openDialerFallback(contactName, phoneNumber, telUri, "Direct call permission denied; opened dialer instead.")
            } catch (e: Exception) {
                CallActionResult.Failed("Could not place call to $contactName: ${e.localizedMessage}")
            }
        }

        val reason = if (!directCallPreferred) {
            "Opened native dialer for your confirmation."
        } else {
            "CALL_PHONE permission is not granted; opened native dialer instead."
        }
        return openDialerFallback(contactName, phoneNumber, telUri, reason)
    }

    private fun openDialerFallback(
        contactName: String,
        displayNumber: String,
        telUri: Uri,
        reason: String
    ): CallActionResult {
        return try {
            val dialIntent = Intent(Intent.ACTION_DIAL, telUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            lastCallTimestampMs = SystemClock.elapsedRealtime()
            lastCalledNumber = telUri.schemeSpecificPart
            CallActionResult.DialerOpened(contactName, displayNumber, reason)
        } catch (e: Exception) {
            CallActionResult.Failed("Unable to open the phone dialer: ${e.localizedMessage}")
        }
    }

    companion object {
        private const val DUPLICATE_CALL_GUARD_MS = 5_000L
    }
}
