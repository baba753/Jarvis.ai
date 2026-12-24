package com.jarvis.ai.core

import com.jarvis.ai.model.MusicControlAction
import com.jarvis.ai.model.ParsedCommand
import com.jarvis.ai.model.PreferredLanguage

/**
 * Parses bilingual Urdu, Roman Urdu, English, and mixed commands into structured intents:
 * - App launching
 * - Contact calling & number lookup
 * - Music & playlist search + media playback controls
 * - Confirmation & disambiguation responses
 */
object CommandParser {

    private val affirmativeSet = setOf(
        "yes", "yeah", "yep", "sure", "ok", "okay", "confirm", "call", "go ahead",
        "haan", "han", "jee", "ji", "ji haan", "theek hai", "bilkul", "laga do", "kar do"
    )

    private val negativeSet = setOf(
        "no", "nope", "cancel", "stop", "abort", "dont", "do not", "never mind",
        "nahi", "na", "mat karo", "rehne do", "cancel karo"
    )

    private val optionWordToIndex = mapOf(
        "1" to 0, "one" to 0, "first" to 0, "pehla" to 0, "pehle" to 0,
        "2" to 1, "two" to 1, "second" to 1, "dusra" to 1, "doosra" to 1,
        "3" to 2, "three" to 2, "third" to 2, "teesra" to 2,
        "4" to 3, "four" to 3, "fourth" to 3, "chautha" to 3
    )

    fun parse(
        rawInput: String,
        awaitingSelection: Boolean = false,
        awaitingConfirmation: Boolean = false
    ): ParsedCommand {
        val normalized = TextNormalizer.normalize(rawInput)
        val stripped = TextNormalizer.stripWakeWord(normalized)

        if (stripped.isEmpty()) {
            return ParsedCommand.Unknown(rawInput)
        }

        if (awaitingConfirmation) {
            if (affirmativeSet.any { stripped == it || stripped.startsWith("$it ") }) {
                return ParsedCommand.ConfirmYes(rawInput)
            }
            if (negativeSet.any { stripped == it || stripped.startsWith("$it ") }) {
                return ParsedCommand.ConfirmNo(rawInput)
            }
        }

        if (awaitingSelection) {
            if (negativeSet.any { stripped == it }) return ParsedCommand.ConfirmNo(rawInput)
            optionWordToIndex[stripped]?.let { return ParsedCommand.SelectOption(it, rawInput) }
            val numberMatch = Regex("\\b(number\\s*)?([1-4])\\b").find(stripped)
            if (numberMatch != null) {
                val idx = numberMatch.groupValues[2].toIntOrNull()?.minus(1)
                if (idx != null && idx >= 0) return ParsedCommand.SelectOption(idx, rawInput)
            }
        }

        // Dynamic language switching: "Urdu mein baat karo", "Hindi mein baat karo", "speak English"
        parseLanguageSwitch(stripped, rawInput)?.let { return it }

        // Music transport controls: pause, stop, resume, next, previous
        parseMusicControl(stripped, rawInput)?.let { return it }

        // Music / playlist search: "play my playlist", "play Punjabi music on Spotify", "romantic songs chalao"
        parsePlayMusic(stripped, rawInput)?.let { return it }

        // WhatsApp contact chat: "WhatsApp pe Ali ko kholo", "open Ali on WhatsApp", "Ali ka WhatsApp chat kholo"
        val invalidContactWords = setOf(
            "app", "business", "kholo", "khol", "open", "chalao", "chala",
            "start", "launch", "karo", "do", "please", "dikhao", "nikalo"
        )
        val whatsappPatterns = listOf(
            Regex("^whatsapp\\s+(?:pe|par|per|mein|me|on|in)\\s+(.+?)(?:\\s+(?:ko|ka|ki|ke))?(?:\\s+(?:chat|message|dm))?(?:\\s+(?:kholo|khol do|open karo|open|chalao|dikhao|nikalo))?$"),
            Regex("^(?:open|show|find|chat with|message|text)\\s+(.+?)\\s+(?:on|in|pe|par)\\s+whatsapp$"),
            Regex("^(.+?)\\s+(?:ka|ki|ke)\\s+whatsapp(?:\\s+(?:chat|message|number|account))?(?:\\s+(?:kholo|khol do|open karo|open|dikhao|chalao))?$"),
            Regex("^(.+?)\\s+ko\\s+whatsapp(?:\\s+(?:message|chat))?(?:\\s+(?:karo|kholo|open karo|open|bhejo))?$")
        )
        for (pattern in whatsappPatterns) {
            val match = pattern.find(stripped)
            if (match != null) {
                val target = cleanEntity(match.groupValues[1])
                    .replace(Regex("\\s+(?:chat|message|account|contact|ko|ka|ki|ke)$"), "")
                    .trim()
                if (target.isNotEmpty() && target !in invalidContactWords) {
                    return ParsedCommand.OpenWhatsAppChat(target, rawInput)
                }
            }
        }

        // Lookup contact number: "Ali ka mobile number batao"
        val lookupPatterns = listOf(
            Regex("^(.+?)\\s+(?:ka|ki|ke)\\s+(?:mobile\\s+|phone\\s+)?number\\s+(?:batao|bata|dikhao|do)$"),
            Regex("^(?:tell me|what is|show|find)\\s+(.+?)(?:s|'s)?\\s+(?:mobile\\s+|phone\\s+)?number$"),
            Regex("^(?:number batao)\\s+(.+)$")
        )
        for (pattern in lookupPatterns) {
            val match = pattern.find(stripped)
            if (match != null) {
                val target = cleanEntity(match.groupValues[1])
                if (target.isNotEmpty()) return ParsedCommand.LookupNumber(target, rawInput)
            }
        }

        // Call contact: "Ali ko call karo", "Abu ko phone lagao"
        val callPatterns = listOf(
            Regex("^(?:mere|mera|meri)?\\s*(.+?)\\s+ko\\s+(?:call|phone|ring|dial)\\s*(?:karo|lagao|laga do|mila do|milao|kar do|do)?$"),
            Regex("^(?:call|phone|dial|ring)\\s+(?:to\\s+)?(?:my\\s+|mere\\s+|mera\\s+)?(.+)$"),
            Regex("^(?:call|phone)\\s+lagao\\s+(.+)$")
        )
        for (pattern in callPatterns) {
            val match = pattern.find(stripped)
            if (match != null) {
                val target = cleanEntity(match.groupValues[1])
                if (target.isNotEmpty()) return ParsedCommand.CallContact(target, rawInput)
            }
        }

        // Open app: "YouTube Music kholo", "WhatsApp kholo", "Instagram chalao"
        val openPatterns = listOf(
            Regex("^(.+?)\\s+(?:kholo|khol do|open karo|open|chalao|chala do|launch karo|launch|start karo|start)$"),
            Regex("^(?:open|launch|start|run|kholo|chalao)\\s+(?:the\\s+|app\\s+)?(.+)$")
        )
        for (pattern in openPatterns) {
            val match = pattern.find(stripped)
            if (match != null) {
                val target = cleanEntity(match.groupValues[1])
                if (target.isNotEmpty()) return ParsedCommand.OpenApp(target, rawInput)
            }
        }

        return ParsedCommand.Unknown(rawInput)
    }

    private fun parseLanguageSwitch(stripped: String, raw: String): ParsedCommand.SwitchLanguage? {
        val hasTrigger = stripped.contains("baat karo") ||
            stripped.contains("speak in") ||
            stripped.contains("speak ") ||
            stripped.contains("talk in") ||
            stripped.contains("switch to") ||
            stripped.contains("mein bolo") ||
            stripped.contains("main bolo") ||
            stripped.contains("me bolo")
        if (!hasTrigger) return null

        return when {
            stripped.contains("roman urdu") || stripped.contains("mixed") ->
                ParsedCommand.SwitchLanguage(PreferredLanguage.MIXED, raw)
            stripped.contains("urdu") ->
                ParsedCommand.SwitchLanguage(PreferredLanguage.URDU, raw)
            stripped.contains("hindi") ->
                ParsedCommand.SwitchLanguage(PreferredLanguage.HINDI, raw)
            stripped.contains("english") ->
                ParsedCommand.SwitchLanguage(PreferredLanguage.ENGLISH, raw)
            else -> null
        }
    }

    private fun parseMusicControl(stripped: String, raw: String): ParsedCommand.MusicControl? {
        val nextPatterns = listOf(
            "agla gana", "agla song", "next song", "next track", "next music", "skip song", "skip track", "skip"
        )
        val prevPatterns = listOf(
            "pichla gana", "pichla song", "previous song", "previous track", "last song", "prev track"
        )
        val pausePatterns = listOf(
            "pause music", "pause song", "music pause", "music band karo", "music band", "gana band karo", "gana roko", "pause"
        )
        val stopPatterns = listOf(
            "stop music", "stop song", "music stop", "music khatam"
        )
        val resumePatterns = listOf(
            "resume music", "resume song", "music resume", "music chalao", "gana chalao", "continue music", "resume"
        )

        return when {
            nextPatterns.any { stripped.contains(it) } -> ParsedCommand.MusicControl(MusicControlAction.NEXT, raw)
            prevPatterns.any { stripped.anyContains(it) } -> ParsedCommand.MusicControl(MusicControlAction.PREVIOUS, raw)
            pausePatterns.any { stripped.contains(it) } -> ParsedCommand.MusicControl(MusicControlAction.PAUSE, raw)
            stopPatterns.any { stripped.contains(it) } -> ParsedCommand.MusicControl(MusicControlAction.STOP, raw)
            resumePatterns.any { stripped == it || stripped.startsWith("$it ") } ->
                ParsedCommand.MusicControl(MusicControlAction.RESUME, raw)
            else -> null
        }
    }

    private fun parsePlayMusic(stripped: String, raw: String): ParsedCommand.PlayMusic? {
        var working = stripped
        var appHint: String? = null

        val onAppMatch = Regex("\\s+(?:on|in|par|pe)\\s+(youtube music|spotify|youtube)$").find(working)
        if (onAppMatch != null) {
            appHint = onAppMatch.groupValues[1]
            working = working.removeRange(onAppMatch.range).trim()
        }

        val englishPlay = Regex("^(?:play|bajao|sunaao|sunao)\\s+(.+)$").find(working)
        if (englishPlay != null) {
            val query = englishPlay.groupValues[1].trim()
            if (query.isNotEmpty()) return ParsedCommand.PlayMusic(query, appHint, raw)
        }

        val urduPlay = Regex("^(.+?)\\s+(?:bajao|play karo|songs chalao|gane chalao|music chalao)$").find(working)
        if (urduPlay != null) {
            val query = urduPlay.groupValues[1].trim()
            if (query.isNotEmpty()) return ParsedCommand.PlayMusic(query, appHint, raw)
        }

        return null
    }

    private fun String.anyContains(sub: String): Boolean = this.contains(sub)

    private fun cleanEntity(value: String): String {
        return value
            .replace(Regex("^(please|zara|kindly|mere|mera|meri|my|the|is contact)\\s+"), "")
            .replace(Regex("\\s+(please|zara|app|application|ko)$"), "")
            .trim()
    }
}
