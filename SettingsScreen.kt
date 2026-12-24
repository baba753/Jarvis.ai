package com.jarvis.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.core.DeviceCompatibilityHelper
import com.jarvis.ai.model.JarvisUiState
import com.jarvis.ai.model.MusicAppChoice
import com.jarvis.ai.model.PreferredLanguage
import com.jarvis.ai.ui.theme.JarvisAccent
import com.jarvis.ai.ui.theme.JarvisBorder
import com.jarvis.ai.ui.theme.JarvisSurface
import com.jarvis.ai.ui.theme.JarvisTextPrimary
import com.jarvis.ai.ui.theme.JarvisTextSecondary

@Composable
fun SettingsScreen(
    uiState: JarvisUiState,
    onBack: () -> Unit,
    onUserNameChange: (String) -> Unit,
    onSystemPromptChange: (String) -> Unit,
    onResetSystemPrompt: () -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleFloatingOverlay: (Boolean) -> Unit,
    onSelectNeuralVoice: (String) -> Unit,
    onAiEndpointUrlChange: (String) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleDirectCall: (Boolean) -> Unit,
    onToggleConfirmCall: (Boolean) -> Unit,
    onSelectLanguage: (PreferredLanguage) -> Unit,
    onSelectMusicApp: (MusicAppChoice) -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestCallPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onOpenOemAutostart: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val context = LocalContext.current
    val oemGuidance = remember(context) { DeviceCompatibilityHelper.getGuidance(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisTextPrimary)
            }
            Text("Settings & Permissions", color = JarvisTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        // Personalization & Speaking Prompt
        SettingSection("Your Name & JARVIS Speaking Prompt") {
            Text(
                text = "JARVIS greets and replies using your saved name (e.g., Kaleem sir / کلیم سر).",
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            OutlinedTextField(
                value = uiState.userName,
                onValueChange = onUserNameChange,
                label = { Text("Your Name (e.g., Kaleem / کلیم)", fontSize = 12.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisAccent,
                    unfocusedBorderColor = JarvisBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    focusedLabelColor = JarvisAccent,
                    unfocusedLabelColor = JarvisTextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = uiState.systemPrompt,
                onValueChange = onSystemPromptChange,
                label = { Text("JARVIS Speaking Prompt", fontSize = 12.sp) },
                minLines = 3,
                maxLines = 6,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisAccent,
                    unfocusedBorderColor = JarvisBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    focusedLabelColor = JarvisAccent,
                    unfocusedLabelColor = JarvisTextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = onResetSystemPrompt, modifier = Modifier.fillMaxWidth()) {
                Text("Reset Default JARVIS Prompt", color = JarvisTextSecondary, fontSize = 12.sp)
            }
            OutlinedTextField(
                value = uiState.aiEndpointUrl,
                onValueChange = onAiEndpointUrlChange,
                label = { Text("Optional Live AI Server URL (/api/jarvis-chat)", fontSize = 11.sp) },
                placeholder = { Text("https://your-host/api/jarvis-chat", fontSize = 11.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisAccent,
                    unfocusedBorderColor = JarvisBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    focusedLabelColor = JarvisAccent,
                    unfocusedLabelColor = JarvisTextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Leave URL blank for instant offline bilingual replies. Never embed API keys inside the Android APK.",
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }

        // Core toggles
        SettingSection("Voice & Calling Behavior") {
            ToggleRow(
                title = "Hey Jarvis background service",
                subtitle = "Runs continuously once allowed until you switch it off or uninstall. Shows Android's required mic notification.",
                checked = uiState.wakeWordEnabled,
                onCheckedChange = onToggleWakeWord
            )
            ToggleRow(
                title = "Hands-free background replies",
                subtitle = "Greets by name, answers questions, launches apps, and controls music without reopening the app screen.",
                checked = uiState.handsFreeBackgroundMode,
                onCheckedChange = onToggleHandsFree
            )
            ToggleRow(
                title = "Floating holographic ring overlay",
                subtitle = "Shows the glowing circular JARVIS ring over ANY screen when you say Hey Jarvis (requires Display Over Apps).",
                checked = uiState.floatingOverlayEnabled,
                onCheckedChange = onToggleFloatingOverlay
            )
            ToggleRow(
                title = "Confirm before calling",
                subtitle = "Strongly recommended so JARVIS never dials the wrong person.",
                checked = uiState.confirmBeforeCall,
                onCheckedChange = onToggleConfirmCall
            )
            ToggleRow(
                title = "Direct calling (ACTION_CALL)",
                subtitle = "Places calls directly when CALL_PHONE is granted. Otherwise opens native dialer.",
                checked = uiState.directCallEnabled,
                onCheckedChange = onToggleDirectCall
            )
        }

        // Voice Personality (Strictly Deep Male JARVIS Voice Only)
        SettingSection("Voice Personality (JARVIS Male Only)") {
            Text(
                text = uiState.activeVoiceName,
                color = JarvisAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Locked exclusively to deep calm male voice (Charon) for Urdu, Hindi, and English. No female voice is enabled.",
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Voice speed", color = JarvisTextPrimary, fontSize = 12.sp)
                    Text("${String.format("%.2f", uiState.voiceSpeed)}x", color = JarvisAccent, fontSize = 12.sp)
                }
                Slider(
                    value = uiState.voiceSpeed,
                    onValueChange = onVoiceSpeedChange,
                    valueRange = 0.75f..1.40f,
                    colors = SliderDefaults.colors(thumbColor = JarvisAccent, activeTrackColor = JarvisAccent)
                )
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Voice pitch (baritone)", color = JarvisTextPrimary, fontSize = 12.sp)
                    Text("${String.format("%.2f", uiState.voicePitch)}x", color = JarvisAccent, fontSize = 12.sp)
                }
                Slider(
                    value = uiState.voicePitch,
                    onValueChange = onVoicePitchChange,
                    valueRange = 0.65f..0.86f,
                    colors = SliderDefaults.colors(thumbColor = JarvisAccent, activeTrackColor = JarvisAccent)
                )
            }
            OutlinedButton(onClick = onTestVoice, modifier = Modifier.fillMaxWidth()) {
                val preview = if (uiState.userName.isNotBlank()) "Hey ${uiState.userName.trim()} sir" else "Yes, sir"
                Text("Test Greeting: \"$preview\"", color = JarvisAccent, fontSize = 12.sp)
            }
        }

        // Preferred Music App
        SettingSection("Default Music App") {
            MusicAppChoice.entries.forEach { choice ->
                OutlinedButton(
                    onClick = { onSelectMusicApp(choice) },
                    border = BorderStroke(1.dp, if (uiState.preferredMusicApp == choice) JarvisAccent else JarvisBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = choice.displayLabel,
                        color = if (uiState.preferredMusicApp == choice) JarvisAccent else JarvisTextPrimary
                    )
                }
            }
        }

        // Language selector
        SettingSection("Recognition Language") {
            PreferredLanguage.entries.forEach { lang ->
                OutlinedButton(
                    onClick = { onSelectLanguage(lang) },
                    border = BorderStroke(1.dp, if (uiState.preferredLanguage == lang) JarvisAccent else JarvisBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lang.displayLabel,
                        color = if (uiState.preferredLanguage == lang) JarvisAccent else JarvisTextPrimary
                    )
                }
            }
        }

        // Permissions status
        SettingSection("Android Permissions (All Android Phones)") {
            PermissionRow("Microphone (RECORD_AUDIO)", uiState.hasMicPermission)
            PermissionRow("Contacts (READ_CONTACTS)", uiState.hasContactsPermission)
            PermissionRow("Direct Call (CALL_PHONE)", uiState.hasCallPermission)
            PermissionRow("Notifications (POST_NOTIFICATIONS)", uiState.hasNotificationPermission)
            PermissionRow("Floating Ring (Display Over Apps)", uiState.hasOverlayPermission)
            PermissionRow("Battery Unrestricted", uiState.isBatteryUnrestricted)

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onRequestPermissions,
                colors = ButtonDefaults.buttonColors(containerColor = JarvisAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant Core Permissions", color = Color(0xFF06090F), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(onClick = onRequestOverlayPermission, modifier = Modifier.fillMaxWidth()) {
                Text("Allow Floating Ring Over Apps", color = JarvisAccent)
            }
            OutlinedButton(onClick = onRequestCallPermission, modifier = Modifier.fillMaxWidth()) {
                Text("Request CALL_PHONE Permission", color = JarvisTextPrimary)
            }
            OutlinedButton(onClick = onRequestBatteryExemption, modifier = Modifier.fillMaxWidth()) {
                Text("Set Battery to Unrestricted", color = JarvisTextPrimary)
            }
            OutlinedButton(onClick = onOpenAppSettings, modifier = Modifier.fillMaxWidth()) {
                Text("Open System App Settings", color = JarvisTextSecondary)
            }
        }

        // OEM Autostart & Background Guide
        SettingSection("Background Setup: ${oemGuidance.manufacturer} ${oemGuidance.model}") {
            Text(
                text = oemGuidance.steps,
                color = JarvisTextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            OutlinedButton(onClick = onOpenOemAutostart, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (oemGuidance.autoStartIntent != null) "Open ${oemGuidance.manufacturer} Autostart / Battery" else "Open App Settings",
                    color = JarvisAccent,
                    fontSize = 12.sp
                )
            }
        }

        Text(
            text = "Voice note: JARVIS prefers a calm British English (en-GB) male neural voice when installed in Google Speech Services & TTS, without imitating any copyrighted actor's voice. Privacy note: Android displays a green microphone indicator whenever background listening is active.",
            color = JarvisTextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun SettingSection(title: String, content: @Composable () -> Unit) {
    Surface(
        color = JarvisSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, JarvisBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = JarvisTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = JarvisTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = JarvisTextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = JarvisAccent)
        )
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = JarvisTextPrimary, fontSize = 12.sp)
        Text(
            text = if (granted) "Granted" else "Missing",
            color = if (granted) JarvisAccent else JarvisTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
