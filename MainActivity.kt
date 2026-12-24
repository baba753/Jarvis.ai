package com.jarvis.ai

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jarvis.ai.core.DeviceCompatibilityHelper
import com.jarvis.ai.service.WakeWordService
import com.jarvis.ai.ui.components.JarvisStartupOverlay
import com.jarvis.ai.voice.StartupAudioPlayer
import com.jarvis.ai.ui.screens.JarvisHomeScreen
import com.jarvis.ai.ui.screens.SettingsScreen
import com.jarvis.ai.ui.theme.JarvisBackground
import com.jarvis.ai.ui.theme.JarvisTheme
import com.jarvis.ai.viewmodel.JarvisViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: JarvisViewModel by viewModels()

    private val corePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshEnvironment()
    }

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshEnvironment()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Wake display on wake-word activation ONLY where Android permits it.
        // Never dismisses or bypasses lock-screen PIN/biometric authentication.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        enableEdgeToEdge()
        handleWakeIntent(intent)

        setContent {
            JarvisTheme {
                val uiState by viewModel.uiState.collectAsState()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val openedByWake = intent?.getBooleanExtra(WakeWordService.EXTRA_WAKE_TRIGGERED, false) == true ||
                    !intent?.getStringExtra(WakeWordService.EXTRA_INLINE_COMMAND).isNullOrBlank()
                var showStartup by rememberSaveable { mutableStateOf(!openedByWake) }
                androidx.compose.runtime.LaunchedEffect(showStartup) {
                    if (showStartup) {
                        StartupAudioPlayer.play(this@MainActivity)
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = JarvisBackground
                ) { innerPadding ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showSettings) {
                            SettingsScreen(
                                uiState = uiState,
                                onBack = { showSettings = false },
                                onUserNameChange = { viewModel.setUserName(it) },
                                onSystemPromptChange = { viewModel.setSystemPrompt(it) },
                                onResetSystemPrompt = { viewModel.resetSystemPrompt() },
                                onToggleHandsFree = { viewModel.setHandsFreeBackgroundMode(it) },
                                onToggleFloatingOverlay = { viewModel.setFloatingOverlayEnabled(it) },
                                onSelectNeuralVoice = { viewModel.setNeuralVoiceName(it) },
                                onAiEndpointUrlChange = { viewModel.setAiEndpointUrl(it) },
                                onToggleWakeWord = { viewModel.setWakeWordEnabled(it) },
                                onToggleDirectCall = { viewModel.setDirectCallEnabled(it) },
                                onToggleConfirmCall = { viewModel.setConfirmBeforeCall(it) },
                                onSelectLanguage = { viewModel.setPreferredLanguage(it) },
                                onSelectMusicApp = { viewModel.setPreferredMusicApp(it) },
                                onVoiceSpeedChange = { viewModel.setVoiceSpeed(it) },
                                onVoicePitchChange = { viewModel.setVoicePitch(it) },
                                onTestVoice = { viewModel.testVoiceGreeting() },
                                onRequestPermissions = {
                                    corePermissionLauncher.launch(
                                        viewModel.permissionManager.requiredCorePermissions()
                                    )
                                },
                                onRequestCallPermission = {
                                    callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                                },
                                onRequestOverlayPermission = {
                                    startActivity(viewModel.permissionManager.requestOverlayPermissionIntent())
                                },
                                onRequestBatteryExemption = {
                                    startActivity(viewModel.permissionManager.requestIgnoreBatteryOptimizationIntent())
                                },
                                onOpenOemAutostart = {
                                    val guidance = DeviceCompatibilityHelper.getGuidance(this@MainActivity)
                                    val target = guidance.autoStartIntent
                                        ?: viewModel.permissionManager.openAppSettingsIntent()
                                    runCatching { startActivity(target) }
                                        .onFailure { startActivity(viewModel.permissionManager.openAppSettingsIntent()) }
                                },
                                onOpenAppSettings = {
                                    startActivity(viewModel.permissionManager.openAppSettingsIntent())
                                }
                            )
                        } else {
                            JarvisHomeScreen(
                                uiState = uiState,
                                onMicTap = { viewModel.startVoiceListening() },
                                onToggleMicMute = { viewModel.toggleMicMute() },
                                onSubmitText = { viewModel.processCommand(it) },
                                onSelectApp = { viewModel.launchSelectedApp(it) },
                                onSelectMusicApp = { viewModel.selectMusicApp(it) },
                                onSelectContact = { viewModel.selectContactForCall(it) },
                                onSelectNumber = { viewModel.selectNumberForCall(it) },
                                onConfirmCall = { viewModel.confirmPendingCall() },
                                onCancel = { viewModel.cancelPendingAction() },
                                onOpenSettings = { showSettings = true },
                                onReplayStartup = { showStartup = true },
                                onRequestPermissions = {
                                    corePermissionLauncher.launch(
                                        viewModel.permissionManager.requiredCorePermissions()
                                    )
                                }
                            )
                        }

                        if (showStartup) {
                            JarvisStartupOverlay(
                                onFinished = { showStartup = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWakeIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshEnvironment()
    }

    override fun onDestroy() {
        StartupAudioPlayer.stop()
        super.onDestroy()
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent == null) return
        val inlineCommand = intent.getStringExtra(WakeWordService.EXTRA_INLINE_COMMAND)
        if (!inlineCommand.isNullOrBlank()) {
            viewModel.processCommand(inlineCommand)
            return
        }
        if (intent.getBooleanExtra(WakeWordService.EXTRA_WAKE_TRIGGERED, false)) {
            viewModel.onWakeActivated()
        }
    }
}
