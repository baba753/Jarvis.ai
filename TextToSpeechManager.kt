package com.jarvis.ai.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

/**
 * Strictly male-only JARVIS voice engine supporting:
 * - Authentic Pakistani Urdu (ur-PK)
 * - Clear Hindi (hi-IN)
 * - Sophisticated British English (en-GB)
 *
 * Uses Gemini Neural TTS (/api/jarvis-tts) locked strictly to the deep baritone
 * male voice ('Charon'). On-device Android fallback NEVER selects a female voice:
 * if no verified male pack is installed for Urdu/Hindi locally, it stays on a
 * verified male en-GB voice or notifies the user instead of speaking in a female voice.
 */
class TextToSpeechManager(
    private val context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onVoiceSelected: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var tts: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isReady: Boolean = false
    private var speechRate: Float = 1.06f
    private var speechPitch: Float = 0.78f
    private val lockedMaleVoice = "Charon"
    private var neuralCooldownUntilMs: Long = 0L
    private val femaleTokens = listOf(
        "female", "woman", "girl", "samantha", "victoria", "karen", "moira",
        "tessa", "fiona", "veena", "lekha", "heera", "kalpana", "neerja", "swara",
        "zira", "aria", "jenny", "sara", "maya", "gba", "gbc", "gbf", "hi-in-x-hie",
        "hi-in-x-hif", "ur-pk-x-urf", "ur-pk-x-urc", "en-gb-x-gba", "en-gb-x-gbc",
        "en-gb-x-gbf", "en-gb-x-rjs"
    )
    private val explicitMaleTokens = listOf(
        "male", "gbd", "gbb", "gbe", "daniel", "george", "oliver", "arthur", "david", "mark",
        "alex", "ryan", "thomas", "james", "william", "harry", "charlie", "lewis",
        "hi-in-x-hid", "hi-in-x-hia", "ur-pk-x-urb", "salman", "asad", "uzair", "bilal",
        "rishi", "ravi", "prabhat", "madhur", "hemant", "rahul"
    )
    private var preferredBritishMaleVoice: Voice? = null
    private var preferredUrduMaleVoice: Voice? = null
    private var preferredHindiMaleVoice: Voice? = null
    private var pendingMessage: Pair<String, Locale>? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                selectPreferredMaleVoices()
                tts?.setSpeechRate(speechRate)
                tts?.setPitch(speechPitch)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingChanged(true)
                    }

                    override fun onDone(utteranceId: String?) {
                        onSpeakingChanged(false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeakingChanged(false)
                    }
                })
                pendingMessage?.let { (text, locale) ->
                    pendingMessage = null
                    speakLocalMaleOnly(text, locale)
                }
            }
        }
    }

    private fun isVerifiedMale(voice: Voice): Boolean {
        val lower = voice.name.lowercase(Locale.US)
        if (femaleTokens.any { lower.contains(it) }) return false
        return explicitMaleTokens.any { lower.contains(it) }
    }

    private fun selectPreferredMaleVoices() {
        val engine = tts ?: return
        val voices = engine.voices?.toList().orEmpty()

        preferredBritishMaleVoice = voices
            .filter { it.locale.language == "en" && it.locale.country == "GB" && isVerifiedMale(it) }
            .sortedWith(compareByDescending<Voice> { it.quality }.thenByDescending { it.isNetworkConnectionRequired })
            .firstOrNull()

        preferredUrduMaleVoice = voices
            .filter { it.locale.language == "ur" && isVerifiedMale(it) }
            .sortedByDescending { it.quality }
            .firstOrNull()

        preferredHindiMaleVoice = voices
            .filter { it.locale.language == "hi" && isVerifiedMale(it) }
            .sortedByDescending { it.quality }
            .firstOrNull()

        val label = buildString {
            append("Male Only · Charon")
            if (preferredBritishMaleVoice != null) append(" · en-GB male ready")
            if (preferredUrduMaleVoice != null) append(" · ur-PK male ready")
            if (preferredHindiMaleVoice != null) append(" · hi-IN male ready")
        }
        onVoiceSelected(label)
    }

    fun updateProsody(speed: Float, pitch: Float, @Suppress("UNUSED_PARAMETER") neuralVoice: String = lockedMaleVoice) {
        speechRate = speed.coerceIn(0.75f, 1.40f)
        // Strictly baritone deep male register only
        speechPitch = pitch.coerceIn(0.65f, 0.86f)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
    }

    fun speak(
        text: String,
        locale: Locale = Locale.UK,
        backendChatUrl: String = ""
    ) {
        if (text.isBlank()) return
        val ttsEndpoint = deriveTtsUrl(backendChatUrl)
        if (ttsEndpoint != null && System.currentTimeMillis() >= neuralCooldownUntilMs) {
            scope.launch {
                val played = tryPlayNeuralTts(text, locale, ttsEndpoint)
                if (!played) {
                    speakLocalMaleOnly(text, locale)
                }
            }
            return
        }
        speakLocalMaleOnly(text, locale)
    }

    private fun deriveTtsUrl(chatUrl: String): String? {
        val trimmed = chatUrl.trim()
        if (!trimmed.startsWith("http")) return null
        return when {
            trimmed.endsWith("/api/jarvis-chat") -> trimmed.removeSuffix("/api/jarvis-chat") + "/api/jarvis-tts"
            trimmed.endsWith("/api/jarvis-tts") -> trimmed
            else -> null
        }
    }

    private suspend fun tryPlayNeuralTts(text: String, locale: Locale, endpoint: String): Boolean {
        val wavFile = withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val langCode = when {
                    text.any { it in '\u0900'..'\u097F' } || locale.language == "hi" -> "hi"
                    text.any { it in '\u0600'..'\u06FF' } || locale.language == "ur" -> "ur"
                    locale.country == "GB" -> "en"
                    else -> "mixed"
                }
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4_000
                    readTimeout = 10_500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                val payload = JSONObject().apply {
                    put("text", text)
                    put("language", langCode)
                    put("voice", lockedMaleVoice)
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
                if (conn.responseCode == 429) {
                    neuralCooldownUntilMs = System.currentTimeMillis() + 3 * 60 * 1000L
                    return@withContext null
                }
                if (conn.responseCode !in 200..299) return@withContext null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val base64 = JSONObject(body).optString("audioBase64")
                if (base64.isBlank()) return@withContext null
                val outFile = File(appContext.cacheDir, "jarvis_male_reply.wav")
                outFile.writeBytes(Base64.decode(base64, Base64.DEFAULT))
                outFile
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
        } ?: return false

        return try {
            stopMediaPlayer()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(wavFile.absolutePath)
                setOnPreparedListener {
                    onSpeakingChanged(true)
                    it.start()
                }
                setOnCompletionListener {
                    onSpeakingChanged(false)
                }
                setOnErrorListener { _, _, _ ->
                    // Fall back immediately to local male voice so JARVIS never stays silent
                    speakLocalMaleOnly(text, locale)
                    true
                }
                prepareAsync()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Strict male-only local fallback: never falls back to a default OS female voice,
     * and never feeds Urdu/Hindi script into an English voice (which causes silence).
     */
    private fun speakLocalMaleOnly(text: String, locale: Locale) {
        if (!isReady) {
            pendingMessage = text to locale
            return
        }
        val engine = tts ?: return
        val hasUrdu = text.any { it in '\u0600'..'\u06FF' }
        val hasHindi = text.any { it in '\u0900'..'\u097F' }

        val matchingLocaleMale: Voice? = when {
            hasHindi || locale.language == "hi" -> preferredHindiMaleVoice
            hasUrdu || locale.language == "ur" -> preferredUrduMaleVoice
            else -> preferredBritishMaleVoice
        }

        val chosenMaleVoice: Voice? = matchingLocaleMale ?: preferredBritishMaleVoice
        if (chosenMaleVoice == null) {
            onSpeakingChanged(false)
            onVoiceSelected("Male pack missing offline — configure /api/jarvis-tts URL for Charon male voice")
            return
        }

        val spokenText = if (matchingLocaleMale != null || (!hasUrdu && !hasHindi)) {
            text
        } else {
            "At your service, sir. Your reply is ready on screen."
        }

        engine.voice = chosenMaleVoice
        engine.setSpeechRate(speechRate)
        engine.setPitch(speechPitch)
        val result = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        if (result == TextToSpeech.ERROR) {
            // One fast retry in case the engine queue just recovered
            val retry = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
            if (retry == TextToSpeech.ERROR) {
                onSpeakingChanged(false)
            }
        }
    }

    private fun stopMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun stop() {
        stopMediaPlayer()
        tts?.stop()
        onSpeakingChanged(false)
    }

    fun shutdown() {
        stopMediaPlayer()
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
