package com.jarvis.ai.viewmodel

import android.app.Application
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.ai.core.AppLauncherManager
import com.jarvis.ai.core.CommandParser
import com.jarvis.ai.core.ContactSearchManager
import com.jarvis.ai.core.JarvisConversationEngine
import com.jarvis.ai.core.MusicControlManager
import com.jarvis.ai.core.PermissionManager
import com.jarvis.ai.core.SmartCallManager
import com.jarvis.ai.core.TextNormalizer
import com.jarvis.ai.data.PreferencesManager
import com.jarvis.ai.model.AssistantState
import com.jarvis.ai.model.CallActionResult
import com.jarvis.ai.model.ContactEntry
import com.jarvis.ai.model.ConversationEntry
import com.jarvis.ai.model.InstalledAppInfo
import com.jarvis.ai.model.JarvisUiState
import com.jarvis.ai.model.MusicActionResult
import com.jarvis.ai.model.MusicAppChoice
import com.jarvis.ai.model.MusicControlAction
import com.jarvis.ai.model.ParsedCommand
import com.jarvis.ai.model.PendingContactAction
import com.jarvis.ai.model.PhoneNumberEntry
import com.jarvis.ai.model.PreferredLanguage
import com.jarvis.ai.service.WakeWordService
import com.jarvis.ai.voice.TextToSpeechManager
import com.jarvis.ai.voice.VoiceRecognitionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val permissionManager = PermissionManager(appContext)
    private val preferencesManager = PreferencesManager(appContext)
    private val appLauncher = AppLauncherManager(appContext)
    private val musicManager = MusicControlManager(appContext, appLauncher)
    private val contactSearch = ContactSearchManager(appContext)
    private val callManager = SmartCallManager(appContext, permissionManager)

    private val _uiState = MutableStateFlow(JarvisUiState())
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private var listenAfterSpeech = false

    private val ttsManager = TextToSpeechManager(
        context = appContext,
        onSpeakingChanged = { speaking ->
            var shouldStartListening = false
            _uiState.update { state ->
                val lockedPromptState = state.assistantState in setOf(
                    AssistantState.CONFIRMING_CALL,
                    AssistantState.DISAMBIGUATING_APP,
                    AssistantState.DISAMBIGUATING_MUSIC_APP,
                    AssistantState.DISAMBIGUATING_CONTACT,
                    AssistantState.DISAMBIGUATING_NUMBER
                )
                if (speaking && !lockedPromptState) {
                    state.copy(assistantState = AssistantState.SPEAKING)
                } else if (!speaking && state.assistantState == AssistantState.SPEAKING) {
                    if (listenAfterSpeech) {
                        listenAfterSpeech = false
                        shouldStartListening = true
                    }
                    state.copy(
                        assistantState = if (state.wakeWordEnabled) AssistantState.WAKE_LISTENING else AssistantState.SLEEPING
                    )
                } else {
                    state
                }
            }
            if (shouldStartListening && !_uiState.value.isMicMuted) {
                startVoiceListening()
            }
        },
        onVoiceSelected = { label ->
            _uiState.update { it.copy(activeVoiceName = label) }
        }
    )

    private val voiceManager = VoiceRecognitionManager(
        context = appContext,
        onReady = {
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.LISTENING,
                    transcript = "",
                    lastError = null
                )
            }
        },
        onRmsChanged = { level ->
            _uiState.update { it.copy(audioLevel = level) }
        },
        onPartialResult = { partial ->
            _uiState.update { it.copy(transcript = partial) }
        },
        onFinalResult = { /* Handled via onResultsList below to catch Hey Jarvis across all 5 candidates */ },
        onErrorMessage = { code, message ->
            if (code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.PERMISSION_REQUIRED,
                        hasMicPermission = false,
                        responseText = "Microphone permission is required for voice commands. Grant it or type commands below.",
                        lastError = message
                    )
                }
            } else {
                handleError(message)
            }
        },
        onResultsList = { candidates ->
            val wakeHit = candidates.firstOrNull { TextNormalizer.containsWakeWord(it) }
            val chosen = wakeHit ?: candidates.firstOrNull().orEmpty()
            if (chosen.isBlank()) {
                handleError("I did not catch any command. Please try again.")
            } else {
                processCommand(chosen)
            }
        }
    )

    init {
        viewModelScope.launch {
            preferencesManager.settingsFlow.collect { settings ->
                ttsManager.updateProsody(settings.voiceSpeed, settings.voicePitch, settings.neuralVoiceName)
                _uiState.update {
                    it.copy(
                        userName = settings.userName,
                        systemPrompt = settings.systemPrompt,
                        handsFreeBackgroundMode = settings.handsFreeBackgroundMode,
                        floatingOverlayEnabled = settings.floatingOverlayEnabled,
                        neuralVoiceName = settings.neuralVoiceName,
                        aiEndpointUrl = settings.aiEndpointUrl,
                        wakeWordEnabled = settings.wakeWordEnabled,
                        directCallEnabled = settings.directCallEnabled,
                        confirmBeforeCall = settings.confirmBeforeCall,
                        preferredLanguage = settings.preferredLanguage,
                        preferredMusicApp = settings.preferredMusicApp,
                        voiceSpeed = settings.voiceSpeed,
                        voicePitch = settings.voicePitch,
                        isMicMuted = settings.micMuted
                    )
                }
            }
        }
        refreshEnvironment()
    }

    fun refreshEnvironment() {
        val hasMic = permissionManager.hasMicPermission()
        val hasContacts = permissionManager.hasContactsPermission()
        val hasCall = permissionManager.hasCallPermission()
        val hasNotif = permissionManager.hasNotificationPermission()
        val hasOverlay = permissionManager.hasOverlayPermission()
        val batteryOk = permissionManager.isBatteryOptimizationIgnored()
        val online = permissionManager.isNetworkAvailable()

        _uiState.update {
            it.copy(
                hasMicPermission = hasMic,
                hasContactsPermission = hasContacts,
                hasCallPermission = hasCall,
                hasNotificationPermission = hasNotif,
                hasOverlayPermission = hasOverlay,
                isBatteryUnrestricted = batteryOk,
                isNetworkAvailable = online
            )
        }

        viewModelScope.launch {
            val appsCount = appLauncher.getAllLaunchableApps().size
            val contactsCount = if (hasContacts) contactSearch.loadAllContacts().size else 0
            _uiState.update { it.copy(installedAppsCount = appsCount, contactsCount = contactsCount) }
        }

        // Automatically activate hands-free wake-word service once mic permission is granted (unless user muted mic)
        if (hasMic && _uiState.value.wakeWordEnabled && !_uiState.value.isMicMuted) {
            runCatching { WakeWordService.start(appContext) }
        }
    }

    fun onWakeActivated() {
        val state = _uiState.value
        val greeting = JarvisConversationEngine.buildWakeGreeting(
            userName = state.userName,
            language = state.preferredLanguage
        )
        appendHistory(fromUser = false, text = greeting, tag = "Wake greeting")
        _uiState.update {
            it.copy(
                assistantState = AssistantState.SPEAKING,
                responseText = greeting
            )
        }
        val locale = when {
            greeting.any { it in '\u0900'..'\u097F' } || state.preferredLanguage == PreferredLanguage.HINDI ->
                Locale("hi", "IN")
            greeting.any { it in '\u0600'..'\u06FF' } || state.preferredLanguage == PreferredLanguage.URDU ->
                Locale("ur", "PK")
            else -> Locale.UK
        }
        // Wait for the full greeting voice to finish before opening the microphone
        listenAfterSpeech = true
        ttsManager.speak(greeting, locale, state.aiEndpointUrl)
    }

    fun startVoiceListening() {
        refreshEnvironment()
        if (_uiState.value.isMicMuted) {
            viewModelScope.launch {
                preferencesManager.setMicMuted(false)
                WakeWordService.resume(appContext)
            }
        }
        if (!permissionManager.hasMicPermission()) {
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.PERMISSION_REQUIRED,
                    responseText = "Microphone access was denied. Enable it in Settings or enter your command manually."
                )
            }
            return
        }
        val langTag = _uiState.value.preferredLanguage.recognitionLocale
        val preferOffline = !permissionManager.isNetworkAvailable()
        voiceManager.startListening(languageTag = langTag, preferOffline = preferOffline)
    }

    fun toggleMicMute() {
        val nextMuted = !_uiState.value.isMicMuted
        _uiState.update { it.copy(isMicMuted = nextMuted, audioLevel = 0f) }
        viewModelScope.launch {
            preferencesManager.setMicMuted(nextMuted)
            if (nextMuted) {
                voiceManager.stopListening()
                WakeWordService.pause(appContext)
                _uiState.update {
                    it.copy(
                        assistantState = if (it.assistantState == AssistantState.SPEAKING) {
                            AssistantState.SPEAKING
                        } else {
                            AssistantState.IDLE
                        },
                        responseText = "Mic OFF — background voices ignored. JARVIS is still active and ready for commands."
                    )
                }
            } else {
                if (permissionManager.hasMicPermission() && _uiState.value.wakeWordEnabled) {
                    WakeWordService.resume(appContext)
                }
                _uiState.update {
                    it.copy(
                        assistantState = if (it.wakeWordEnabled) AssistantState.WAKE_LISTENING else AssistantState.IDLE,
                        responseText = "Mic ON — listening for your voice now, sir."
                    )
                }
            }
        }
    }

    fun stopVoiceListening() {
        voiceManager.stopListening()
        _uiState.update {
            it.copy(
                audioLevel = 0f,
                assistantState = if (it.wakeWordEnabled) AssistantState.WAKE_LISTENING else AssistantState.SLEEPING
            )
        }
    }

    fun processCommand(rawText: String) {
        val current = _uiState.value
        val awaitingSelection = current.assistantState in setOf(
            AssistantState.DISAMBIGUATING_APP,
            AssistantState.DISAMBIGUATING_MUSIC_APP,
            AssistantState.DISAMBIGUATING_CONTACT,
            AssistantState.DISAMBIGUATING_NUMBER
        )
        val awaitingConfirmation = current.assistantState == AssistantState.CONFIRMING_CALL

        appendHistory(fromUser = true, text = rawText)
        _uiState.update {
            it.copy(
                transcript = rawText,
                assistantState = AssistantState.PROCESSING,
                lastError = null
            )
        }

        viewModelScope.launch {
            when (val cmd = CommandParser.parse(rawText, awaitingSelection, awaitingConfirmation)) {
                is ParsedCommand.ConfirmYes -> confirmPendingCall()
                is ParsedCommand.ConfirmNo -> cancelPendingAction()
                is ParsedCommand.SelectOption -> handleOptionSelection(cmd.index)
                is ParsedCommand.SwitchLanguage -> {
                    preferencesManager.setPreferredLanguage(cmd.language)
                    val msg = JarvisConversationEngine.buildLanguageSwitchConfirmation(
                        cmd.language,
                        _uiState.value.userName
                    )
                    _uiState.update { it.copy(preferredLanguage = cmd.language) }
                    respond(msg, AssistantState.SLEEPING, tag = "Language switched")
                }
                is ParsedCommand.OpenApp -> handleOpenApp(cmd.query)
                is ParsedCommand.OpenWhatsAppChat -> handleOpenWhatsAppChat(cmd.query)
                is ParsedCommand.CallContact -> handleCallContact(cmd.query)
                is ParsedCommand.LookupNumber -> handleLookupNumber(cmd.query)
                is ParsedCommand.PlayMusic -> handlePlayMusic(cmd.query, cmd.appHint)
                is ParsedCommand.MusicControl -> handleMusicControl(cmd.action)
                is ParsedCommand.Unknown -> {
                    val state = _uiState.value
                    val reply = JarvisConversationEngine.generateReply(
                        message = cmd.raw,
                        userName = state.userName,
                        systemPrompt = state.systemPrompt,
                        language = state.preferredLanguage,
                        backendUrl = state.aiEndpointUrl,
                        isOnline = permissionManager.isNetworkAvailable()
                    )
                    respond(reply, AssistantState.SLEEPING, tag = "Conversation")
                }
            }
        }
    }

    private suspend fun handlePlayMusic(query: String, appHint: String?) {
        val supportedApps = musicManager.getSupportedMusicApps()
        if (supportedApps.isEmpty()) {
            respond("No supported music apps such as YouTube Music, Spotify, or YouTube were found.", AssistantState.ERROR)
            return
        }

        val hintNorm = appHint?.let { TextNormalizer.normalize(it) }
        val chosenFromHint = hintNorm?.let { hint ->
            supportedApps.firstOrNull { app ->
                TextNormalizer.normalize(app.label).contains(hint) ||
                    (hint == "youtube music" && app.packageName == MusicControlManager.PKG_YOUTUBE_MUSIC) ||
                    (hint == "spotify" && app.packageName == MusicControlManager.PKG_SPOTIFY) ||
                    (hint == "youtube" && app.packageName == MusicControlManager.PKG_YOUTUBE)
            }
        }

        if (chosenFromHint != null) {
            executeMusicSearch(chosenFromHint, query)
            return
        }

        val preferredPkg = _uiState.value.preferredMusicApp.packageName
        val chosenFromPref = preferredPkg?.let { pkg -> supportedApps.firstOrNull { it.packageName == pkg } }
        if (chosenFromPref != null) {
            executeMusicSearch(chosenFromPref, query)
            return
        }

        if (supportedApps.size == 1) {
            executeMusicSearch(supportedApps.first(), query)
            return
        }

        val options = supportedApps.mapIndexed { idx, app -> "${idx + 1}: ${app.label}" }.joinToString(", ")
        _uiState.update {
            it.copy(
                assistantState = AssistantState.DISAMBIGUATING_MUSIC_APP,
                musicAppCandidates = supportedApps,
                pendingMusicQuery = query,
                appCandidates = emptyList(),
                contactCandidates = emptyList()
            )
        }
        respond("Which music app would you like to use for '$query'? $options", AssistantState.DISAMBIGUATING_MUSIC_APP)
    }

    fun selectMusicApp(app: InstalledAppInfo) {
        val query = _uiState.value.pendingMusicQuery ?: "my playlist"
        executeMusicSearch(app, query)
    }

    private fun executeMusicSearch(app: InstalledAppInfo, query: String) {
        _uiState.update { it.copy(musicAppCandidates = emptyList(), pendingMusicQuery = null) }
        when (val result = musicManager.playOrSearchInApp(app, query)) {
            is MusicActionResult.SearchOpened -> {
                val honestyNote = "Opened search for '${result.query}' in ${result.appLabel}. Playback will begin once the app starts audio."
                respond(honestyNote, AssistantState.SLEEPING, tag = "Music app opened")
            }
            is MusicActionResult.Failed -> respond(result.message, AssistantState.ERROR)
            is MusicActionResult.ControlDispatched -> respond(result.detail, AssistantState.SLEEPING)
        }
    }

    private suspend fun handleMusicControl(action: MusicControlAction) {
        when (val result = musicManager.dispatchControl(action)) {
            is MusicActionResult.ControlDispatched -> respond(result.detail, AssistantState.SLEEPING, tag = "Media control")
            is MusicActionResult.Failed -> respond(result.message, AssistantState.ERROR)
            is MusicActionResult.SearchOpened -> respond("Opened ${result.appLabel}.", AssistantState.SLEEPING)
        }
    }

    private suspend fun handleOpenApp(query: String) {
        val matches = appLauncher.searchApps(query, limit = 4)
        when {
            matches.isEmpty() -> {
                // If user asked a general question or conversational phrase, answer it instead of showing an app error
                val state = _uiState.value
                val reply = JarvisConversationEngine.generateReply(
                    message = state.transcript.ifBlank { query },
                    userName = state.userName,
                    systemPrompt = state.systemPrompt,
                    language = state.preferredLanguage,
                    backendUrl = state.aiEndpointUrl,
                    isOnline = permissionManager.isNetworkAvailable()
                )
                respond(reply, AssistantState.SLEEPING, tag = "Conversation")
            }
            matches.size == 1 || (matches[0].score >= 0.86 && matches[0].score - matches.getOrNull(1)?.score.orZero() >= 0.14) -> {
                launchSelectedApp(matches[0].item)
            }
            else -> {
                val names = matches.mapIndexed { idx, m -> "${idx + 1}: ${m.item.label}" }.joinToString(", ")
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.DISAMBIGUATING_APP,
                        appCandidates = matches.map { m -> m.item },
                        contactCandidates = emptyList()
                    )
                }
                respond("Multiple apps match '$query'. Which one should I open? $names", AssistantState.DISAMBIGUATING_APP)
            }
        }
    }

    fun launchSelectedApp(app: InstalledAppInfo) {
        val result = appLauncher.launchApp(app)
        _uiState.update { it.copy(appCandidates = emptyList()) }
        result.fold(
            onSuccess = { msg -> respond(msg, AssistantState.SLEEPING, tag = "App launched") },
            onFailure = { err -> respond(err.message ?: "Unable to launch ${app.label}.", AssistantState.ERROR) }
        )
    }

    private suspend fun handleOpenWhatsAppChat(query: String) {
        if (!permissionManager.hasContactsPermission()) {
            _uiState.update { it.copy(assistantState = AssistantState.PERMISSION_REQUIRED) }
            respond("Please grant Contacts permission so JARVIS can open WhatsApp chats by contact name.", AssistantState.PERMISSION_REQUIRED)
            return
        }

        val matches = contactSearch.searchContacts(query, limit = 5)
        when {
            matches.isEmpty() -> {
                respond("No saved contact matched '$query' for WhatsApp.", AssistantState.ERROR)
            }
            matches.size > 1 && (matches[0].score < 0.96 || matches[1].score >= 0.82) -> {
                val names = matches.mapIndexed { i, c -> "${i + 1}: ${c.item.displayName}" }.joinToString(", ")
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.DISAMBIGUATING_CONTACT,
                        contactCandidates = matches.map { m -> m.item },
                        pendingContactAction = PendingContactAction.WHATSAPP_CHAT,
                        pendingInfoContact = null
                    )
                }
                respond("Multiple contacts match '$query'. Which one should I open on WhatsApp? $names", AssistantState.DISAMBIGUATING_CONTACT)
            }
            else -> {
                _uiState.update { it.copy(pendingContactAction = PendingContactAction.WHATSAPP_CHAT) }
                selectContactForCall(matches[0].item)
            }
        }
    }

    private suspend fun handleCallContact(query: String) {
        if (!permissionManager.hasContactsPermission()) {
            _uiState.update { it.copy(assistantState = AssistantState.PERMISSION_REQUIRED) }
            respond("Please grant Contacts permission so JARVIS can search your saved contacts.", AssistantState.PERMISSION_REQUIRED)
            return
        }

        val matches = contactSearch.searchContacts(query, limit = 5)
        when {
            matches.isEmpty() -> {
                respond("No saved contact matched '$query'.", AssistantState.ERROR)
            }
            matches.size > 1 && (matches[0].score < 0.96 || matches[1].score >= 0.82) -> {
                val names = matches.mapIndexed { i, c -> "${i + 1}: ${c.item.displayName}" }.joinToString(", ")
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.DISAMBIGUATING_CONTACT,
                        contactCandidates = matches.map { m -> m.item },
                        pendingContactAction = PendingContactAction.CALL,
                        pendingInfoContact = null
                    )
                }
                respond("I found multiple contacts matching '$query'. Which one do you want to call? $names", AssistantState.DISAMBIGUATING_CONTACT)
            }
            else -> {
                _uiState.update { it.copy(pendingContactAction = PendingContactAction.CALL) }
                selectContactForCall(matches[0].item)
            }
        }
    }

    private suspend fun handleLookupNumber(query: String) {
        if (!permissionManager.hasContactsPermission()) {
            respond("Please grant Contacts permission to read phone numbers.", AssistantState.PERMISSION_REQUIRED)
            return
        }
        val matches = contactSearch.searchContacts(query, limit = 3)
        if (matches.isEmpty()) {
            respond("No saved contact matched '$query'.", AssistantState.ERROR)
            return
        }
        val contact = matches.first().item
        val formatted = contact.numbers.joinToString("; ") { "${it.typeLabel}: ${it.number}" }
        _uiState.update { it.copy(pendingInfoContact = contact) }
        respond("${contact.displayName}'s saved numbers: $formatted", AssistantState.SLEEPING, tag = "Number lookup")
    }

    fun selectContactForCall(contact: ContactEntry) {
        if (contact.numbers.isEmpty()) {
            respond("${contact.displayName} has no phone number saved.", AssistantState.ERROR)
            return
        }
        if (contact.numbers.size > 1) {
            val isWa = _uiState.value.pendingContactAction == PendingContactAction.WHATSAPP_CHAT
            val options = contact.numbers.mapIndexed { i, n -> "${i + 1}: ${n.typeLabel} ${n.number}" }.joinToString(", ")
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.DISAMBIGUATING_NUMBER,
                    contactCandidates = emptyList(),
                    pendingContact = contact
                )
            }
            respond(
                "${contact.displayName} has multiple numbers. Which one should I use${if (isWa) " for WhatsApp" else ""}? $options",
                AssistantState.DISAMBIGUATING_NUMBER
            )
            return
        }
        if (_uiState.value.pendingContactAction == PendingContactAction.WHATSAPP_CHAT) {
            launchWhatsAppForContact(contact, contact.numbers.first())
            return
        }
        prepareCallConfirmation(contact, contact.numbers.first())
    }

    fun selectNumberForCall(number: PhoneNumberEntry) {
        val contact = _uiState.value.pendingContact ?: return
        if (_uiState.value.pendingContactAction == PendingContactAction.WHATSAPP_CHAT) {
            launchWhatsAppForContact(contact, number)
            return
        }
        prepareCallConfirmation(contact, number)
    }

    private fun launchWhatsAppForContact(contact: ContactEntry, number: PhoneNumberEntry) {
        val res = appLauncher.openWhatsAppChat(number.number, contact.displayName)
        _uiState.update {
            it.copy(
                pendingContact = null,
                pendingNumber = null,
                contactCandidates = emptyList(),
                pendingContactAction = PendingContactAction.CALL
            )
        }
        res.fold(
            onSuccess = { msg -> respond(msg, AssistantState.SLEEPING, tag = "WhatsApp chat") },
            onFailure = { err -> respond(err.message ?: "Could not open WhatsApp.", AssistantState.ERROR) }
        )
    }

    private fun prepareCallConfirmation(contact: ContactEntry, number: PhoneNumberEntry) {
        _uiState.update {
            it.copy(
                pendingContact = contact,
                pendingNumber = number,
                contactCandidates = emptyList(),
                pendingContactAction = PendingContactAction.CALL
            )
        }
        if (_uiState.value.confirmBeforeCall) {
            respond(
                "Confirm call to ${contact.displayName} (${number.typeLabel}: ${number.number})? Say Yes or tap Confirm Call.",
                AssistantState.CONFIRMING_CALL
            )
        } else {
            confirmPendingCall()
        }
    }

    fun confirmPendingCall() {
        val contact = _uiState.value.pendingContact ?: return
        val number = _uiState.value.pendingNumber ?: return
        val result = callManager.initiateCall(
            contactName = contact.displayName,
            phoneNumber = number.number,
            directCallPreferred = _uiState.value.directCallEnabled
        )
        _uiState.update { it.copy(pendingContact = null, pendingNumber = null) }

        when (result) {
            is CallActionResult.DirectCallStarted ->
                respond("Calling ${result.contactName} at ${result.number}.", AssistantState.SLEEPING, tag = "Call initiated")
            is CallActionResult.DialerOpened ->
                respond("${result.reason} Ready to call ${result.contactName} (${result.number}).", AssistantState.SLEEPING, tag = "Dialer opened")
            is CallActionResult.Failed ->
                respond(result.message, AssistantState.ERROR)
        }
    }

    fun cancelPendingAction() {
        _uiState.update {
            it.copy(
                appCandidates = emptyList(),
                musicAppCandidates = emptyList(),
                pendingMusicQuery = null,
                contactCandidates = emptyList(),
                pendingContact = null,
                pendingNumber = null
            )
        }
        respond("Cancelled. I am standing by, sir.", AssistantState.SLEEPING)
    }

    private fun handleOptionSelection(index: Int) {
        val state = _uiState.value
        when (state.assistantState) {
            AssistantState.DISAMBIGUATING_APP -> state.appCandidates.getOrNull(index)?.let(::launchSelectedApp)
            AssistantState.DISAMBIGUATING_MUSIC_APP -> state.musicAppCandidates.getOrNull(index)?.let(::selectMusicApp)
            AssistantState.DISAMBIGUATING_CONTACT -> state.contactCandidates.getOrNull(index)?.let(::selectContactForCall)
            AssistantState.DISAMBIGUATING_NUMBER -> state.pendingContact?.numbers?.getOrNull(index)?.let(::selectNumberForCall)
            else -> Unit
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setWakeWordEnabled(enabled)
            if (enabled && permissionManager.hasMicPermission()) {
                WakeWordService.start(appContext)
                respond("Background Hey Jarvis listening enabled.", AssistantState.WAKE_LISTENING)
            } else {
                WakeWordService.stop(appContext)
                if (enabled && !permissionManager.hasMicPermission()) {
                    respond("Grant microphone permission before enabling Hey Jarvis background listening.", AssistantState.PERMISSION_REQUIRED)
                } else {
                    respond("Background listening stopped.", AssistantState.SLEEPING)
                }
            }
        }
    }

    fun setDirectCallEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDirectCallEnabled(enabled) }
    }

    fun setConfirmBeforeCall(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setConfirmBeforeCall(enabled) }
    }

    fun setPreferredLanguage(language: PreferredLanguage) {
        viewModelScope.launch { preferencesManager.setPreferredLanguage(language) }
    }

    fun setPreferredMusicApp(choice: MusicAppChoice) {
        viewModelScope.launch { preferencesManager.setPreferredMusicApp(choice) }
    }

    fun setUserName(name: String) {
        viewModelScope.launch { preferencesManager.setUserName(name) }
    }

    fun setSystemPrompt(prompt: String) {
        viewModelScope.launch { preferencesManager.setSystemPrompt(prompt) }
    }

    fun resetSystemPrompt() {
        viewModelScope.launch { preferencesManager.setSystemPrompt(JarvisConversationEngine.DEFAULT_SYSTEM_PROMPT) }
    }

    fun setHandsFreeBackgroundMode(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setHandsFreeBackgroundMode(enabled) }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setFloatingOverlayEnabled(enabled) }
    }

    fun setNeuralVoiceName(voice: String) {
        viewModelScope.launch { preferencesManager.setNeuralVoiceName(voice) }
    }

    fun setAiEndpointUrl(url: String) {
        viewModelScope.launch { preferencesManager.setAiEndpointUrl(url) }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch { preferencesManager.setVoiceSpeed(speed) }
    }

    fun setVoicePitch(pitch: Float) {
        viewModelScope.launch { preferencesManager.setVoicePitch(pitch) }
    }

    fun testVoiceGreeting() {
        val state = _uiState.value
        val greeting = JarvisConversationEngine.buildWakeGreeting(
            userName = state.userName,
            language = state.preferredLanguage
        )
        respond(greeting, AssistantState.SLEEPING, tag = "Voice test")
    }

    private fun respond(text: String, nextState: AssistantState, tag: String? = null) {
        appendHistory(fromUser = false, text = text, tag = tag)
        _uiState.update {
            it.copy(
                responseText = text,
                assistantState = nextState,
                lastError = if (nextState == AssistantState.ERROR) text else null
            )
        }
        val state = _uiState.value
        val locale = when {
            text.any { it in '\u0900'..'\u097F' } || state.preferredLanguage == PreferredLanguage.HINDI ->
                Locale("hi", "IN")
            text.any { it in '\u0600'..'\u06FF' } || state.preferredLanguage == PreferredLanguage.URDU ->
                Locale("ur", "PK")
            else -> Locale.UK
        }
        ttsManager.speak(text, locale, state.aiEndpointUrl)
    }

    private fun handleError(message: String) {
        respond(message, AssistantState.ERROR)
    }

    private fun appendHistory(fromUser: Boolean, text: String, tag: String? = null) {
        _uiState.update { state ->
            val updated = (state.history + ConversationEntry(fromUser = fromUser, text = text, tag = tag)).takeLast(24)
            state.copy(history = updated)
        }
    }

    private fun Double?.orZero(): Double = this ?: 0.0

    override fun onCleared() {
        voiceManager.destroy()
        ttsManager.shutdown()
        super.onCleared()
    }
}
