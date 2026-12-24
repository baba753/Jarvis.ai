package com.jarvis.ai.model

import com.jarvis.ai.core.JarvisConversationEngine

enum class AssistantState(val displayTag: String) {
    SLEEPING("SLEEPING..."),
    IDLE("READY"),
    WAKE_LISTENING("READY"),
    LISTENING("LISTENING..."),
    THINKING("PROCESSING..."),
    PROCESSING("PROCESSING..."),
    SPEAKING("SPEAKING..."),
    DISAMBIGUATING_APP("PROCESSING..."),
    DISAMBIGUATING_MUSIC_APP("PROCESSING..."),
    DISAMBIGUATING_CONTACT("PROCESSING..."),
    DISAMBIGUATING_NUMBER("PROCESSING..."),
    CONFIRMING_CALL("PROCESSING..."),
    PERMISSION_REQUIRED("PERMISSION NEEDED"),
    ERROR("STANDBY")
}

enum class PreferredLanguage(val code: String, val displayLabel: String, val recognitionLocale: String) {
    MIXED("mixed", "Mixed (Urdu + Hindi + English)", "en-PK"),
    URDU("ur", "Pakistani Urdu (اردو)", "ur-PK"),
    HINDI("hi", "Hindi (हिन्दी)", "hi-IN"),
    ENGLISH("en", "English (British Accent)", "en-GB"),
    ROMAN_URDU("roman-ur", "Roman Urdu", "en-PK")
}

enum class MusicAppChoice(val code: String, val displayLabel: String, val packageName: String?) {
    ASK("ask", "Ask every time", null),
    YOUTUBE_MUSIC("yt_music", "YouTube Music", "com.google.android.apps.youtube.music"),
    SPOTIFY("spotify", "Spotify", "com.spotify.music"),
    YOUTUBE("youtube", "YouTube", "com.google.android.youtube")
}

enum class MusicControlAction {
    PAUSE,
    RESUME,
    NEXT,
    PREVIOUS,
    STOP
}

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val isEnabled: Boolean,
    val aliases: List<String> = emptyList()
)

data class PhoneNumberEntry(
    val number: String,
    val normalizedNumber: String,
    val typeLabel: String,
    val isPrimary: Boolean = false
)

data class ContactEntry(
    val id: String,
    val displayName: String,
    val nickname: String? = null,
    val numbers: List<PhoneNumberEntry>
)

enum class PendingContactAction {
    CALL,
    WHATSAPP_CHAT
}

sealed interface ParsedCommand {
    data class OpenApp(val query: String, val raw: String) : ParsedCommand
    data class OpenWhatsAppChat(val query: String, val raw: String) : ParsedCommand
    data class CallContact(val query: String, val raw: String) : ParsedCommand
    data class LookupNumber(val query: String, val raw: String) : ParsedCommand
    data class PlayMusic(val query: String, val appHint: String? = null, val raw: String) : ParsedCommand
    data class MusicControl(val action: MusicControlAction, val raw: String) : ParsedCommand
    data class SwitchLanguage(val language: PreferredLanguage, val raw: String) : ParsedCommand
    data class ConfirmYes(val raw: String) : ParsedCommand
    data class ConfirmNo(val raw: String) : ParsedCommand
    data class SelectOption(val index: Int, val raw: String) : ParsedCommand
    data class Unknown(val raw: String) : ParsedCommand
}

data class MatchCandidate<T>(
    val item: T,
    val score: Double
)

sealed interface CallActionResult {
    data class DirectCallStarted(val contactName: String, val number: String) : CallActionResult
    data class DialerOpened(val contactName: String, val number: String, val reason: String) : CallActionResult
    data class Failed(val message: String) : CallActionResult
}

sealed interface MusicActionResult {
    data class SearchOpened(val appLabel: String, val query: String, val playbackVerified: Boolean) : MusicActionResult
    data class ControlDispatched(val action: MusicControlAction, val isMusicActiveNow: Boolean, val detail: String) : MusicActionResult
    data class Failed(val message: String) : MusicActionResult
}

data class ConversationEntry(
    val id: Long = System.nanoTime(),
    val fromUser: Boolean,
    val text: String,
    val tag: String? = null
)

data class JarvisUiState(
    val assistantState: AssistantState = AssistantState.SLEEPING,
    val transcript: String = "",
    val responseText: String = "Standing by. Say Hey Jarvis or tap the core to begin.",
    val audioLevel: Float = 0f,
    val userName: String = "",
    val systemPrompt: String = JarvisConversationEngine.DEFAULT_SYSTEM_PROMPT,
    val handsFreeBackgroundMode: Boolean = true,
    val floatingOverlayEnabled: Boolean = true,
    val neuralVoiceName: String = "Charon",
    val aiEndpointUrl: String = "",
    val wakeWordEnabled: Boolean = true,
    val directCallEnabled: Boolean = false,
    val confirmBeforeCall: Boolean = true,
    val preferredLanguage: PreferredLanguage = PreferredLanguage.MIXED,
    val preferredMusicApp: MusicAppChoice = MusicAppChoice.ASK,
    val voiceSpeed: Float = 1.06f,
    val voicePitch: Float = 0.78f,
    val activeVoiceName: String = "JARVIS Deep Male Only (Charon)",
    val isNetworkAvailable: Boolean = true,
    val installedAppsCount: Int = 0,
    val contactsCount: Int = 0,
    val hasMicPermission: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val hasCallPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val isBatteryUnrestricted: Boolean = false,
    val appCandidates: List<InstalledAppInfo> = emptyList(),
    val musicAppCandidates: List<InstalledAppInfo> = emptyList(),
    val pendingMusicQuery: String? = null,
    val contactCandidates: List<ContactEntry> = emptyList(),
    val pendingContact: ContactEntry? = null,
    val pendingNumber: PhoneNumberEntry? = null,
    val pendingInfoContact: ContactEntry? = null,
    val pendingContactAction: PendingContactAction = PendingContactAction.CALL,
    val isMicMuted: Boolean = false,
    val lastError: String? = null,
    val history: List<ConversationEntry> = emptyList()
)
