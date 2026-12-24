package com.jarvis.ai.core

import kotlin.math.max
import kotlin.math.min

/**
 * Normalizes Urdu script, Roman Urdu spellings, and English pronunciations
 * for deterministic matching against installed apps and device contacts.
 */
object TextNormalizer {

    private val urduToLatin = mapOf(
        "واٹس ایپ" to "whatsapp",
        "واٹساپ" to "whatsapp",
        "فیس بک" to "facebook",
        "انسٹاگرام" to "instagram",
        "انسٹا گرام" to "instagram",
        "یوٹیوب" to "youtube",
        "یو ٹیوب" to "youtube",
        "جی میل" to "gmail",
        "کروم" to "chrome",
        "پلے اسٹور" to "play store",
        "سیٹنگز" to "settings",
        "سیٹنگ" to "settings",
        "کیمرہ" to "camera",
        "گوگل میپس" to "google maps",
        "میپس" to "maps",
        "کھولو" to "kholo",
        "اوپن کرو" to "open karo",
        "چلاؤ" to "chalao",
        "کال کرو" to "call karo",
        "فون لگاؤ" to "phone lagao",
        "فون کرو" to "phone karo",
        "نمبر بتاؤ" to "number batao",
        "ابو" to "abu",
        "امی" to "ammi",
        "بھائی" to "bhai",
        "علی" to "ali",
        "احمد" to "ahmed",
        "محمد" to "muhammad",
        "ہاں" to "haan",
        "جی" to "yes",
        "نہیں" to "no",
        "منسوخ" to "cancel",
        "یوٹیوب میوزک" to "youtube music",
        "اسپاٹیفائی" to "spotify",
        "میوزک" to "music",
        "گانا" to "gana",
        "گانے" to "gane",
        "اگلا" to "agla",
        "پچھلا" to "pichla",
        "پلے لسٹ" to "playlist",
        "بند کرو" to "band karo",
        "روکو" to "pause",
        "پنجابی" to "punjabi",
        "رومانٹک" to "romantic",
        "اردو" to "urdu",
        "ہندی" to "hindi",
        "انگلش" to "english",
        "انگریزی" to "english",
        "بات کرو" to "baat karo",
        "پر" to "par",
        "میں" to "mein",
        "کا" to "ka",
        "کو" to "ko",
        "چیٹ" to "chat",
        "میسج" to "message",
        "پیغام" to "message",
        "پب جی" to "pubg",
        "فری فائر" to "free fire",
        "گیم" to "game",
        "हिंदी" to "hindi",
        "उर्दू" to "urdu",
        "बात करो" to "baat karo",
        "हे जार्विस" to "hey jarvis",
        "हेजार्विस" to "hey jarvis",
        "है जार्विस" to "hey jarvis",
        "हे जारविश" to "hey jarvis",
        "हे जार्वेस" to "hey jarvis",
        "जार्विस" to "jarvis",
        "जारविश" to "jarvis",
        "जार्वेस" to "jarvis",
        "जारविस" to "jarvis",
        "हे" to "hey",
        "ہیجارتس" to "hey jarvis",
        "ہی جارتس" to "hey jarvis",
        "ہے جارتس" to "hey jarvis",
        "ہیجارٹس" to "hey jarvis",
        "ہی جارٹس" to "hey jarvis",
        "ہیجارس" to "hey jarvis",
        "ہی جاروس" to "hey jarvis",
        "ہے جاروس" to "hey jarvis",
        "ہی جارویس" to "hey jarvis",
        "ہے جارویس" to "hey jarvis",
        "ہائے جاروس" to "hey jarvis",
        "ہائے جارویس" to "hey jarvis",
        "جارویس" to "jarvis",
        "جاروس" to "jarvis",
        "جارتس" to "jarvis",
        "جارٹس" to "jarvis",
        "جاروش" to "jarvis",
        "व्हाट्सएप" to "whatsapp",
        "पर" to "par",
        "खोलो" to "kholo"
    )

    private val phoneticMap = mapOf(
        "watsap" to "whatsapp",
        "watsapp" to "whatsapp",
        "whatsap" to "whatsapp",
        "whtsapp" to "whatsapp",
        "utube" to "youtube",
        "youtub" to "youtube",
        "insta" to "instagram",
        "fb" to "facebook",
        "facbook" to "facebook",
        "gmel" to "gmail",
        "playstore" to "play store",
        "gmaps" to "google maps",
        "kemra" to "camera",
        "camra" to "camera",
        "setting" to "settings",
        "abba" to "abu",
        "abbu" to "abu",
        "baba" to "abu",
        "papa" to "abu",
        "ami" to "ammi",
        "amma" to "ammi",
        "mama" to "ammi",
        "mohammad" to "muhammad",
        "mohammed" to "muhammad",
        "md" to "muhammad",
        "ahmad" to "ahmed",
        "bhaya" to "bhai",
        "bhiya" to "bhai"
    )

    private val sortedUrduToLatin = urduToLatin.entries.sortedByDescending { it.key.length }

    fun normalize(raw: String): String {
        var text = raw.lowercase().trim()
        sortedUrduToLatin.forEach { (urdu, latin) ->
            text = text.replace(urdu, " $latin ")
        }
        text = text.replace(Regex("[.,!?;:\"'`’“”()\\[\\]{}\\-]+"), " ")
        text = text.replace(Regex("\\s+"), " ").trim()
        val mapped = text.split(" ").filter { it.isNotBlank() }.map { token ->
            phoneticMap[token] ?: token
        }
        return mapped.joinToString(" ")
    }

    private val wakePrefixRegex = Regex("^(hey|hay|he|hi|hie|ok|okay|hello|oy|oye|a|ai|ae|ay)$", RegexOption.IGNORE_CASE)
    private val wakeScriptRegex = Regex("جاروس|جارویس|جارتس|جارٹس|ہیجارتس|ہی\\s*جار(?:ت|ٹ|و|وی)?س|ہے\\s*جار(?:ت|ٹ|و|وی)?س|जार्विस|जारविश")
    private val wakeExactTokens = setOf(
        "jarvis", "jarves", "jarvish", "jarwis", "jarviz", "jarviss",
        "jartis", "jarthis", "jartus", "jarvice", "jarvisss",
        "jervis", "jerviz", "charvis", "garvis", "jharvis",
        "jarbas", "jarbis", "heyjarvis", "hayjarvis", "hejarvis", "hijarvis", "okjarvis"
    )

    private fun isWakeToken(token: String): Boolean {
        val t = token.lowercase().trim()
        if (t.isEmpty()) return false
        if (t in wakeExactTokens) return true
        val strippedCompound = t.replace(Regex("^(hey|hay|he|hi|ok|okay)"), "")
        if (strippedCompound.length in 5..9 && levenshtein(strippedCompound, "jarvis") <= 2) {
            return true
        }
        return t.length in 5..8 && Regex("^[jgc]").containsMatchIn(t) && levenshtein(t, "jarvis") <= 2
    }

    fun stripWakeWord(normalized: String): String {
        val tokens = normalized.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        if (tokens.size >= 2 && wakePrefixRegex.matches(tokens[0]) && isWakeToken(tokens[1])) {
            return tokens.drop(2).joinToString(" ").trim()
        }
        if (isWakeToken(tokens[0])) {
            return tokens.drop(1).joinToString(" ").trim()
        }
        return normalized
            .replace(Regex("^(hey|hay|he|hi|ok|okay|hello|oy|oye)?\\s*(jarvis|jarves|jarvish|jarwis|jarviz|jartis|جاروس|جارویس|ہیجارتس)\\s*"), "")
            .trim()
    }

    fun containsWakeWord(raw: String): Boolean {
        if (raw.isBlank()) return false
        if (wakeScriptRegex.containsMatchIn(raw)) return true
        val norm = normalize(raw)
        if (norm.isBlank()) return false
        val tokens = norm.split(Regex("\\s+")).filter { it.isNotBlank() }
        for (i in tokens.indices) {
            if (isWakeToken(tokens[i])) return true
            if (i + 1 < tokens.size && wakePrefixRegex.matches(tokens[i])) {
                val joined = "${tokens[i]}${tokens[i + 1]}"
                if (isWakeToken(joined) || isWakeToken(tokens[i + 1])) return true
                if (i + 2 < tokens.size && isWakeToken("${tokens[i + 1]}${tokens[i + 2]}")) return true
            }
        }
        return false
    }

    fun similarity(a: String, b: String): Double {
        val normA = normalize(a)
        val normB = normalize(b)
        if (normA.isEmpty() || normB.isEmpty()) return 0.0
        if (normA == normB) return 1.0
        if (normB.contains(normA) || normA.contains(normB)) {
            val ratio = min(normA.length, normB.length).toDouble() / max(normA.length, normB.length).toDouble()
            return 0.78 + ratio * 0.2
        }
        val dist = levenshtein(normA, normB)
        return 1.0 - dist.toDouble() / max(normA.length, normB.length).toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }
}
