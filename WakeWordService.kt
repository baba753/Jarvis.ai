package com.jarvis.ai.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import com.jarvis.ai.JarvisApplication
import com.jarvis.ai.MainActivity
import com.jarvis.ai.R
import com.jarvis.ai.core.AppLauncherManager
import com.jarvis.ai.core.CommandParser
import com.jarvis.ai.core.JarvisConversationEngine
import com.jarvis.ai.core.MusicControlManager
import com.jarvis.ai.core.PermissionManager
import com.jarvis.ai.core.TextNormalizer
import com.jarvis.ai.data.JarvisSettings
import com.jarvis.ai.data.PreferencesManager
import com.jarvis.ai.model.MusicActionResult
import com.jarvis.ai.model.ParsedCommand
import com.jarvis.ai.model.PreferredLanguage
import com.jarvis.ai.voice.TextToSpeechManager
import com.jarvis.ai.voice.VoiceRecognitionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Foreground microphone service for hands-free "Hey Jarvis" listening on ALL Android 8.0–15 phones.
 *
 * Once permissions and battery/autostart exemptions are granted by the user, JARVIS can respond,
 * greet by name, answer conversational questions, launch apps, and control music directly from
 * this service WITHOUT reopening the app — stopping only when the user turns it off or uninstalls.
 *
 * IMPORTANT ANDROID PLATFORM REALITY:
 * 1. Continuous listening displays a mandatory persistent notification (and green mic dot on Android 12+).
 * 2. On Xiaomi/Redmi/POCO, Oppo, Realme, Vivo, Huawei, Infinix, Tecno, and Samsung devices, OEM
 *    autostart / Unrestricted battery settings must be enabled for reliable background wake.
 * 3. Calling commands still open MainActivity so users safely verify contacts before dialing.
 */
class WakeWordService : Service() {

    private lateinit var permissionManager: PermissionManager
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var appLauncher: AppLauncherManager
    private lateinit var musicManager: MusicControlManager
    private lateinit var audioManager: AudioManager
    private var ttsManager: TextToSpeechManager? = null
    private var voiceManager: VoiceRecognitionManager? = null
    private var partialWakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null
    private var isPaused = false
    private var isRunning = false
    private var awaitingFollowUp = false
    private var isSpeakingGreeting = false
    private var wakeHandledForCycle = false
    private var currentLocaleTag = "en-PK"
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val handler = Handler(Looper.getMainLooper())

    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                isPaused = true
                awaitingFollowUp = false
                voiceManager?.stopListening()
                updateNotification(paused = true)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (isRunning && isPaused) {
                    isPaused = false
                    updateNotification(paused = false)
                    scheduleRestart(600L)
                }
            }
        }
    }

    private var audioFocusRequest: AudioFocusRequest? = null

    override fun onCreate() {
        super.onCreate()
        permissionManager = PermissionManager(this)
        preferencesManager = PreferencesManager(this)
        appLauncher = AppLauncherManager(this)
        musicManager = MusicControlManager(this, appLauncher)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        ttsManager = TextToSpeechManager(
            context = this,
            onSpeakingChanged = { speaking ->
                if (!speaking && isSpeakingGreeting) {
                    isSpeakingGreeting = false
                    if (isRunning && !isPaused) {
                        // Resume listening immediately right AFTER every spoken word completes
                        scheduleRestart(240L)
                    }
                }
            },
            onVoiceSelected = { /* Background service uses system/neural voice silently */ }
        )

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        partialWakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "JARVIS:WakeWordPartialLock"
        ).apply {
            setReferenceCounted(false)
        }
        @Suppress("DEPRECATION")
        screenWakeLock = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP or
                PowerManager.ON_AFTER_RELEASE,
            "JARVIS:ScreenWakeLock"
        ).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServiceCleanly()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                isPaused = true
                awaitingFollowUp = false
                voiceManager?.stopListening()
                updateNotification(paused = true)
                return START_STICKY
            }
            ACTION_RESUME -> {
                isPaused = false
                updateNotification(paused = false)
                scheduleRestart(300L)
                return START_STICKY
            }
        }

        if (!permissionManager.hasMicPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForeground(paused = false)
        isRunning = true
        isPaused = false
        acquireAudioFocus()
        // Timed wake lock window avoids draining battery indefinitely
        partialWakeLock?.acquire(10 * 60 * 1000L)
        ensureRecognizer()
        startListeningCycle()

        return START_STICKY
    }

    private fun promoteToForeground(paused: Boolean) {
        val notification = buildNotification(paused)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureRecognizer() {
        if (voiceManager != null) return
        voiceManager = VoiceRecognitionManager(
            context = this,
            onReady = {
                wakeHandledForCycle = false
            },
            onRmsChanged = { /* No background UI updates needed while idle */ },
            onPartialResult = { /* Handled via full candidate list below */ },
            onFinalResult = { /* Handled via full candidate list below */ },
            onErrorMessage = { code, _ ->
                if (!isRunning || isPaused || isSpeakingGreeting) return@VoiceRecognitionManager
                if (awaitingFollowUp) {
                    awaitingFollowUp = false
                }
                val delayMs = when (code) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        stopServiceCleanly()
                        return@VoiceRecognitionManager
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_SERVER -> 1_400L
                    SpeechRecognizer.ERROR_AUDIO -> 1_100L
                    else -> 420L
                }
                scheduleRestart(delayMs)
            },
            onPartialResultsList = { candidates ->
                if (awaitingFollowUp || isSpeakingGreeting || wakeHandledForCycle) {
                    return@VoiceRecognitionManager
                }
                // Only wake early on a standalone wake phrase so inline commands like
                // "Hey Jarvis WhatsApp kholo" finish cleanly in onResultsList.
                val wakeHit = candidates.firstOrNull { cand ->
                    TextNormalizer.containsWakeWord(cand) &&
                        TextNormalizer.stripWakeWord(TextNormalizer.normalize(cand)).isBlank()
                }
                if (wakeHit != null) {
                    wakeHandledForCycle = true
                    handleWakeWordDetected(wakeHit)
                }
            },
            onResultsList = { candidates ->
                if (isSpeakingGreeting) return@VoiceRecognitionManager
                if (awaitingFollowUp) {
                    awaitingFollowUp = false
                    val chosen = candidates.firstOrNull().orEmpty()
                    if (chosen.isNotBlank()) {
                        serviceScope.launch {
                            val settings = preferencesManager.getSnapshot()
                            currentLocaleTag = settings.preferredLanguage.recognitionLocale
                            handleBackgroundCommand(chosen, settings)
                        }
                    } else if (isRunning && !isPaused) {
                        scheduleRestart(320L)
                    }
                    return@VoiceRecognitionManager
                }

                if (wakeHandledForCycle) {
                    wakeHandledForCycle = false
                    return@VoiceRecognitionManager
                }

                val wakeHit = candidates.firstOrNull { TextNormalizer.containsWakeWord(it) }
                if (wakeHit != null) {
                    wakeHandledForCycle = true
                    handleWakeWordDetected(wakeHit)
                } else if (isRunning && !isPaused) {
                    scheduleRestart(360L)
                }
            }
        )
    }

    private fun handleWakeWordDetected(transcript: String) {
        voiceManager?.stopListening()
        val trailingCommand = TextNormalizer.stripWakeWord(TextNormalizer.normalize(transcript))

        serviceScope.launch {
            val settings = preferencesManager.getSnapshot()
            if (settings.micMuted) {
                isPaused = true
                updateNotification(paused = true)
                return@launch
            }
            ttsManager?.updateProsody(settings.voiceSpeed, settings.voicePitch, settings.neuralVoiceName)

            val greetingPreview = JarvisConversationEngine.buildWakeGreeting(
                userName = settings.userName,
                language = settings.preferredLanguage
            )
            // Turn the screen ON and show the rotating circular holographic ring wherever Android allows
            wakeScreenAndShowRing(
                settings = settings,
                caption = greetingPreview,
                inlineCommand = trailingCommand.ifBlank { null }
            )

            if (!settings.handsFreeBackgroundMode) {
                launchMainActivity(wakeTriggered = true, inlineCommand = trailingCommand.ifBlank { null })
                scheduleRestart(2_200L)
                return@launch
            }

            if (trailingCommand.isNotBlank()) {
                handleBackgroundCommand(trailingCommand, settings)
                return@launch
            }

            awaitingFollowUp = true
            isSpeakingGreeting = true
            speakInBackground(greetingPreview, settings)
            // Generous safety fallback so mic NEVER interrupts JARVIS mid-sentence;
            // onSpeakingChanged(false) triggers instant resume as soon as TTS finishes.
            scheduleRestart(9_500L)
        }
    }

    /**
     * Automatically lights up the display on "Hey Jarvis" and brings up the glowing
     * circular holographic ring via overlay and/or full-screen intent notification.
     * Never bypasses PIN/biometric lock-screen security.
     */
    private fun wakeScreenAndShowRing(
        settings: JarvisSettings,
        caption: String,
        inlineCommand: String?
    ) {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val screenWasOffOrLocked = !pm.isInteractive || km.isKeyguardLocked

        // Timed wake lock (12s max) turns the display on safely without draining battery
        runCatching {
            if (screenWakeLock?.isHeld == true) screenWakeLock?.release()
            screenWakeLock?.acquire(12_000L)
        }

        if (settings.floatingOverlayEnabled && permissionManager.hasOverlayPermission()) {
            JarvisOverlayService.show(this, "LISTENING...", caption, 8_000L)
        }

        if (screenWasOffOrLocked) {
            postFullScreenWakeNotification(caption, inlineCommand)
        }
    }

    private fun postFullScreenWakeNotification(caption: String, inlineCommand: String?) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val wakeIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_WAKE_TRIGGERED, true)
            if (!inlineCommand.isNullOrBlank()) putExtra(EXTRA_INLINE_COMMAND, inlineCommand)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            4112,
            wakeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, JarvisApplication.CHANNEL_WAKE_SCREEN)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("J.A.R.V.I.S · Listening")
            .setContentText(caption)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(9_000L)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .build()

        runCatching { manager.notify(WAKE_SCREEN_NOTIFICATION_ID, notif) }
    }

    private suspend fun handleBackgroundCommand(rawText: String, settings: JarvisSettings) {
        when (val cmd = CommandParser.parse(rawText, awaitingSelection = false, awaitingConfirmation = false)) {
            is ParsedCommand.SwitchLanguage -> {
                preferencesManager.setPreferredLanguage(cmd.language)
                val updatedSettings = settings.copy(preferredLanguage = cmd.language)
                val confirmMsg = JarvisConversationEngine.buildLanguageSwitchConfirmation(cmd.language, settings.userName)
                if (settings.floatingOverlayEnabled && permissionManager.hasOverlayPermission()) {
                    JarvisOverlayService.show(this, "SPEAKING...", confirmMsg, 5_500L)
                }
                speakAndResume(confirmMsg, updatedSettings, 2_200L)
            }

            is ParsedCommand.OpenApp -> {
                val matches = appLauncher.searchApps(cmd.query, limit = 4)
                if (matches.size == 1 || (matches.size > 1 && matches[0].score >= 0.86)) {
                    val app = matches.first().item
                    val launched = appLauncher.launchApp(app)
                    val msg = launched.getOrElse { it.message ?: "Could not open ${app.label}." }
                    speakAndResume(msg, settings, 1_800L)
                } else {
                    launchMainActivity(wakeTriggered = false, inlineCommand = rawText)
                    scheduleRestart(2_500L)
                }
            }

            is ParsedCommand.MusicControl -> {
                val result = musicManager.dispatchControl(cmd.action)
                val msg = when (result) {
                    is MusicActionResult.ControlDispatched -> result.detail
                    is MusicActionResult.Failed -> result.message
                    is MusicActionResult.SearchOpened -> "Opened ${result.appLabel}."
                }
                speakAndResume(msg, settings, 1_600L)
            }

            is ParsedCommand.PlayMusic -> {
                val supported = musicManager.getSupportedMusicApps()
                val preferredPkg = settings.preferredMusicApp.packageName
                val hintNorm = cmd.appHint?.let { TextNormalizer.normalize(it) }
                val target = supported.firstOrNull { app ->
                    hintNorm != null && TextNormalizer.normalize(app.label).contains(hintNorm)
                } ?: preferredPkg?.let { pkg -> supported.firstOrNull { it.packageName == pkg } }
                    ?: supported.singleOrNull()

                if (target != null) {
                    val res = musicManager.playOrSearchInApp(target, cmd.query)
                    val msg = when (res) {
                        is MusicActionResult.SearchOpened -> "Opening ${res.appLabel} for ${res.query}."
                        is MusicActionResult.Failed -> res.message
                        is MusicActionResult.ControlDispatched -> res.detail
                    }
                    speakAndResume(msg, settings, 2_000L)
                } else {
                    launchMainActivity(wakeTriggered = false, inlineCommand = rawText)
                    scheduleRestart(2_500L)
                }
            }

            is ParsedCommand.CallContact, is ParsedCommand.LookupNumber, is ParsedCommand.OpenWhatsAppChat -> {
                launchMainActivity(wakeTriggered = false, inlineCommand = rawText)
                scheduleRestart(2_500L)
            }

            is ParsedCommand.Unknown -> {
                if (settings.floatingOverlayEnabled && permissionManager.hasOverlayPermission()) {
                    JarvisOverlayService.show(this, "PROCESSING...", rawText, 6_000L)
                }
                val reply = JarvisConversationEngine.generateReply(
                    message = rawText,
                    userName = settings.userName,
                    systemPrompt = settings.systemPrompt,
                    language = settings.preferredLanguage,
                    backendUrl = settings.aiEndpointUrl,
                    isOnline = permissionManager.isNetworkAvailable()
                )
                if (settings.floatingOverlayEnabled && permissionManager.hasOverlayPermission()) {
                    JarvisOverlayService.show(this, "SPEAKING...", reply, 6_500L)
                }
                speakAndResume(reply, settings, 2_800L)
            }

            else -> {
                scheduleRestart(400L)
            }
        }
    }

    private fun launchMainActivity(wakeTriggered: Boolean, inlineCommand: String?) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (wakeTriggered) putExtra(EXTRA_WAKE_TRIGGERED, true)
            if (!inlineCommand.isNullOrBlank()) putExtra(EXTRA_INLINE_COMMAND, inlineCommand)
        }
        startActivity(launchIntent)
    }

    private fun speakInBackground(text: String, settings: JarvisSettings) {
        val locale = when {
            text.any { it in '\u0900'..'\u097F' } || settings.preferredLanguage == PreferredLanguage.HINDI ->
                Locale("hi", "IN")
            text.any { it in '\u0600'..'\u06FF' } || settings.preferredLanguage == PreferredLanguage.URDU ->
                Locale("ur", "PK")
            else -> Locale.UK
        }
        ttsManager?.speak(text, locale, settings.aiEndpointUrl)
    }

    private fun speakAndResume(text: String, settings: JarvisSettings, fallbackDelayMs: Long) {
        isSpeakingGreeting = true
        speakInBackground(text, settings)
        scheduleRestart(fallbackDelayMs.coerceAtLeast(8_500L))
    }

    private fun startListeningCycle() {
        if (!isRunning || isPaused || isSpeakingGreeting) return
        val offline = !permissionManager.isNetworkAvailable()
        serviceScope.launch {
            val settings = runCatching { preferencesManager.getSnapshot() }.getOrNull()
            if (settings != null) {
                currentLocaleTag = settings.preferredLanguage.recognitionLocale
            }
            if (isRunning && !isPaused && !isSpeakingGreeting) {
                voiceManager?.startListening(languageTag = currentLocaleTag, preferOffline = offline)
            }
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ startListeningCycle() }, delayMs)
    }

    private fun acquireAudioFocus() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        audioFocusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun buildNotification(paused: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val speakNowIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_WAKE_TRIGGERED, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, WakeWordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resumeIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, WakeWordService::class.java).apply { action = ACTION_RESUME },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, JarvisApplication.CHANNEL_WAKE_SERVICE)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(
                getString(if (paused) R.string.notif_paused_title else R.string.notif_listening_title)
            )
            .setContentText(
                getString(if (paused) R.string.notif_paused_text else R.string.notif_listening_text)
            )
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.notif_action_command), speakNowIntent)

        if (paused) {
            builder.addAction(0, getString(R.string.notif_action_resume), resumeIntent)
        }
        builder.addAction(0, getString(R.string.notif_action_stop), stopIntent)

        return builder.build()
    }

    private fun updateNotification(paused: Boolean) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(paused))
    }

    private fun stopServiceCleanly() {
        isRunning = false
        awaitingFollowUp = false
        isSpeakingGreeting = false
        handler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        voiceManager?.destroy()
        voiceManager = null
        ttsManager?.shutdown()
        ttsManager = null
        audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        partialWakeLock?.takeIf { it.isHeld }?.release()
        screenWakeLock?.takeIf { it.isHeld }?.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopServiceCleanly()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val NOTIFICATION_ID = 4109
        const val WAKE_SCREEN_NOTIFICATION_ID = 4110
        const val ACTION_START = "com.jarvis.ai.action.START_WAKE"
        const val ACTION_STOP = "com.jarvis.ai.action.STOP_WAKE"
        const val ACTION_PAUSE = "com.jarvis.ai.action.PAUSE_WAKE"
        const val ACTION_RESUME = "com.jarvis.ai.action.RESUME_WAKE"
        const val EXTRA_WAKE_TRIGGERED = "extra_wake_triggered"
        const val EXTRA_INLINE_COMMAND = "extra_inline_command"

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply { action = ACTION_START }
            context.startForegroundService(intent)
        }

        fun pause(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply { action = ACTION_PAUSE }
            runCatching { context.startService(intent) }
        }

        fun resume(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply { action = ACTION_RESUME }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
