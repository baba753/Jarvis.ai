package com.jarvis.ai.core

import com.jarvis.ai.model.PreferredLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates personalized Iron Man JARVIS-style conversational replies in Urdu,
 * Roman Urdu, and English using the user's saved name and custom system prompt.
 *
 * - Works offline immediately with natural bilingual conversational responses.
 * - Optionally calls the user's own hosted /api/jarvis-chat backend (never stores
 *   any API key inside the Android APK) for full AI-powered dialogue.
 */
object JarvisConversationEngine {

    const val CREATOR_NAME: String = "Kaleem Ullah Chughata"
    const val CREATED_DATE: String = "December 22, 2026"

    const val DEFAULT_SYSTEM_PROMPT: String =
        "You are JARVIS, a calm, polite, sharp, and loyal personal AI assistant inspired by classic Iron Man dialogue (without imitating any copyrighted actor). " +
        "If asked who built you, who your author/creator is, or who made you, clearly answer: Built by Kaleem Ullah Chughata. " +
        "If asked when you were born or created, clearly answer: December 22, 2026. " +
        "Always address the user respectfully using their saved name with 'sir' (Urdu: 'سر', Hindi: 'सर', e.g., 'Kaleem sir' / 'کلیم سر' / 'कलीम सर'). " +
        "Speak naturally in authentic Pakistani Urdu, clear Hindi, Roman Urdu, or crisp British English depending on the user's selected language or message. " +
        "Keep voice replies fast, concise (1 to 2 short natural sentences), witty when appropriate, and immediately helpful. " +
        "If the user casually asks what's going on ('کیا ہو رہا ہے آج کل؟' or 'kya ho raha hai'), reply warmly that you are standing by waiting for their questions and commands."

    fun buildWakeGreeting(userName: String, language: PreferredLanguage): String {
        val cleanName = userName.trim()
        return when (language) {
            PreferredLanguage.URDU ->
                if (cleanName.isNotEmpty()) "جی $cleanName سر، میں جاگ گیا ہوں اور حاضر ہوں۔ کیا حال ہے آپ کا؟ فرمائیے، آج آپ کی کیا مدد کر سکتا ہوں؟"
                else "جی سر، میں جاگ گیا ہوں اور حاضر ہوں۔ کیا حال ہے آپ کا؟ فرمائیے، آج آپ کی کیا مدد کر سکتا ہوں؟"

            PreferredLanguage.HINDI ->
                if (cleanName.isNotEmpty()) "जी $cleanName सर, मैं जाग गया हूँ और हाज़िर हूँ। कैसे हैं आप? बताइए, आज मैं आपकी क्या मदद कर सकता हूँ?"
                else "जी सर, मैं जाग गया हूँ और हाज़िर हूँ। कैसे हैं आप? बताइए, आज मैं आपकी क्या मदद कर सकता हूँ?"

            PreferredLanguage.ROMAN_URDU, PreferredLanguage.MIXED ->
                if (cleanName.isNotEmpty()) "Ji $cleanName sir, main jaag gaya hoon aur haazir hoon. Kya haal hai aapka? Farmaiye, aaj aapki kya madad karoon?"
                else "Ji sir, main jaag gaya hoon aur haazir hoon. Kya haal hai aapka? Farmaiye, aaj aapki kya madad karoon?"

            PreferredLanguage.ENGLISH ->
                if (cleanName.isNotEmpty()) "Yes, $cleanName sir, I am awake and listening. How are you today? How may I assist you?"
                else "Yes, sir, I am awake and listening. How may I assist you today?"
        }
    }

    fun buildLanguageSwitchConfirmation(target: PreferredLanguage, userName: String): String {
        val clean = userName.trim()
        return when (target) {
            PreferredLanguage.URDU ->
                if (clean.isNotEmpty()) "جی بالکل $clean سر، اب میں آپ سے اصلی پاکستانی اردو میں بات کروں گا۔ فرمائیے!"
                else "جی بالکل سر، اب میں آپ سے اصلی پاکستانی اردو میں بات کروں گا۔ فرمائیے!"

            PreferredLanguage.HINDI ->
                if (clean.isNotEmpty()) "जी बिल्कुल $clean सर, अब मैं आपसे हिंदी में बात करूँगा। बताइए, क्या सेवा करूँ?"
                else "जी बिल्कुल सर, अब मैं आपसे हिंदी में बात करूँगा। बताइए, क्या सेवा करूँ?"

            PreferredLanguage.ENGLISH ->
                if (clean.isNotEmpty()) "Certainly, $clean sir. I shall speak with you in English from now on."
                else "Certainly, sir. I shall speak with you in English from now on."

            PreferredLanguage.ROMAN_URDU, PreferredLanguage.MIXED ->
                if (clean.isNotEmpty()) "Theek hai $clean sir, ab main Roman Urdu aur mixed mode mein baat karoonga."
                else "Theek hai sir, ab main Roman Urdu aur mixed mode mein baat karoonga."
        }
    }

    suspend fun generateReply(
        message: String,
        userName: String,
        systemPrompt: String,
        language: PreferredLanguage,
        backendUrl: String,
        isOnline: Boolean
    ): String {
        val trimmedUrl = backendUrl.trim()
        if (isOnline && trimmedUrl.startsWith("http")) {
            val remoteReply = callRemoteBackend(trimmedUrl, message, userName, systemPrompt, language)
            if (!remoteReply.isNullOrBlank()) {
                return remoteReply
            }
        }
        return buildLocalReply(message, userName, language)
    }

    fun buildLocalReply(message: String, userName: String, language: PreferredLanguage): String {
        val norm = TextNormalizer.normalize(message)
        val hasUrdu = message.any { it in '\u0600'..'\u06FF' }
        val hasHindi = message.any { it in '\u0900'..'\u097F' }
        val sir = userName.trim().let { if (it.isNotEmpty()) "$it sir" else "sir" }
        val sirUrdu = userName.trim().let { if (it.isNotEmpty()) "$it سر" else "سر" }
        val sirHindi = userName.trim().let { if (it.isNotEmpty()) "$it सर" else "सर" }

        val preferHindi = language == PreferredLanguage.HINDI
        val preferEnglish = language == PreferredLanguage.ENGLISH && !hasUrdu && !hasHindi

        if (norm.contains("kya ho raha") || norm.contains("what is up") || norm.contains("whats up") || message.contains("کیا ہو رہا") || message.contains("क्या हो रहा")) {
            return when {
                preferHindi ->
                    "अभी तो बस आपके सवाल और आदेश का इंतज़ार है, $sirHindi। बताइए, आज क्या करना है?"
                preferEnglish ->
                    "Simply standing by for your questions and commands, $sir. How may I assist you today?"
                else ->
                    "ابھی تو بس آپ کے سوال اور حکم کا انتظار ہے، $sirUrdu۔ فرمائیے، آج کیا کرنا ہے؟"
            }
        }

        if (
            norm.contains("kaise ho") ||
            norm.contains("kya haal") ||
            norm.contains("haal chaal") ||
            norm.contains("hal chal") ||
            norm.contains("how are you") ||
            message.contains("کیسے ہو") ||
            message.contains("حال چال") ||
            message.contains("कैसे हो") ||
            message.contains("हाल चाल") ||
            message.contains("हाल-चाल")
        ) {
            return when {
                preferHindi ->
                    "मैं बिल्कुल ठीक और आपकी सेवा के लिए तैयार हूँ, $sirHindi। आप बताइए, कैसे हैं?"
                preferEnglish ->
                    "I am fully operational and at your service, $sir. How are you today?"
                else ->
                    "میں بالکل ٹھیک اور حاضر ہوں، $sirUrdu۔ آپ سنائیے، طبیعت کیسی ہے؟"
            }
        }

        if (norm.contains("time") || norm.contains("waqt") || message.contains("وقت") || message.contains("समय")) {
            val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            return when {
                preferHindi -> "अभी $time हुए हैं, $sirHindi।"
                preferEnglish -> "It is currently $time, $sir."
                else -> "اس وقت $time ہوئے ہیں، $sirUrdu۔"
            }
        }

        if (norm.contains("shukriya") || norm.contains("thanks") || norm.contains("thank you") || message.contains("شکریہ") || message.contains("धन्यवाद")) {
            return when {
                preferHindi -> "कोई बात नहीं $sirHindi, हमेशा आपकी सेवा में हाज़िर हूँ।"
                preferEnglish -> "Always at your service, $sir."
                else -> "کوئی بات نہیں $sirUrdu، ہمیشہ آپ کی خدمت کے لیے حاضر ہوں۔"
            }
        }

        val asksCreator = norm.contains("who built") || norm.contains("who made") ||
            norm.contains("who created") || norm.contains("your author") ||
            norm.contains("author") || norm.contains("creator") ||
            norm.contains("kisne banaya") || norm.contains("kis ne banaya") ||
            message.contains("کس نے بنایا") || message.contains("مصنف") ||
            message.contains("किसने बनाया") || message.contains("ऑथर")
        val asksBirthDate = norm.contains("when were you born") || norm.contains("when were you created") ||
            norm.contains("birth date") || norm.contains("birthday") ||
            norm.contains("creation date") || norm.contains("kab paida") ||
            norm.contains("kab bane") || norm.contains("kis date") ||
            message.contains("کب پیدا") || message.contains("کس تاریخ") ||
            message.contains("کس ڈیٹ") || message.contains("कब पैदा") || message.contains("किस तारीख")

        if (asksCreator && asksBirthDate) {
            return when {
                preferHindi -> "मुझे $CREATOR_NAME ने 22 दिसंबर 2026 को बनाया है, $sirHindi।"
                preferEnglish -> "I was built by $CREATOR_NAME on $CREATED_DATE, $sir."
                else -> "مجھے $CREATOR_NAME نے 22 دسمبر 2026 کو بنایا ہے، $sirUrdu۔"
            }
        }

        if (asksCreator) {
            return when {
                preferHindi -> "मेरे क्रिएटर और ऑथर $CREATOR_NAME हैं, $sirHindi।"
                preferEnglish -> "I was built by $CREATOR_NAME, $sir."
                else -> "مجھے $CREATOR_NAME نے بنایا ہے، $sirUrdu۔"
            }
        }

        if (asksBirthDate) {
            return when {
                preferHindi -> "मैं 22 दिसंबर 2026 को बनाया गया था, $sirHindi।"
                preferEnglish -> "I was created on $CREATED_DATE, $sir."
                else -> "میں 22 دسمبر 2026 کو بنایا گیا تھا، $sirUrdu۔"
            }
        }

        if (norm.contains("kaun ho") || norm.contains("who are you") || message.contains("کون ہو") || message.contains("कौन हो")) {
            return when {
                preferHindi -> "मैं जार्विस हूँ, $sirHindi, जिसे $CREATOR_NAME ने 22 दिसंबर 2026 को बनाया है।"
                preferEnglish -> "I am JARVIS, $sir — built by $CREATOR_NAME on $CREATED_DATE."
                else -> "میں جاروس ہوں، $sirUrdu، جسے $CREATOR_NAME نے 22 دسمبر 2026 کو بنایا ہے۔"
            }
        }

        return when {
            preferHindi -> "जी $sirHindi, मैं आपके आदेश का इंतज़ार कर रहा हूँ।"
            preferEnglish -> "At your service, $sir. Standing by for your next command or question."
            else -> "جی $sirUrdu، میں آپ کے حکم کا انتظار کر رہا ہوں۔"
        }
    }

    private suspend fun callRemoteBackend(
        endpoint: String,
        message: String,
        userName: String,
        systemPrompt: String,
        language: PreferredLanguage
    ): String? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 12_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = JSONObject().apply {
                put("message", message)
                put("userName", userName)
                put("systemPrompt", systemPrompt)
                put("language", language.code)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                json.optString("reply").takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
