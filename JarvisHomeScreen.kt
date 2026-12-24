package com.jarvis.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.model.AssistantState
import com.jarvis.ai.model.ContactEntry
import com.jarvis.ai.model.InstalledAppInfo
import com.jarvis.ai.model.JarvisUiState
import com.jarvis.ai.model.PhoneNumberEntry
import com.jarvis.ai.ui.components.JarvisOrbVisualizer
import com.jarvis.ai.ui.theme.JarvisAccent
import com.jarvis.ai.ui.theme.JarvisBorder
import com.jarvis.ai.ui.theme.JarvisError
import com.jarvis.ai.ui.theme.JarvisSurface
import com.jarvis.ai.ui.theme.JarvisSurfaceElevated
import com.jarvis.ai.ui.theme.JarvisTextPrimary
import com.jarvis.ai.ui.theme.JarvisTextSecondary
import com.jarvis.ai.ui.theme.JarvisWarning

@Composable
fun JarvisHomeScreen(
    uiState: JarvisUiState,
    onMicTap: () -> Unit,
    onToggleMicMute: () -> Unit,
    onSubmitText: (String) -> Unit,
    onSelectApp: (InstalledAppInfo) -> Unit,
    onSelectMusicApp: (InstalledAppInfo) -> Unit,
    onSelectContact: (ContactEntry) -> Unit,
    onSelectNumber: (PhoneNumberEntry) -> Unit,
    onConfirmCall: () -> Unit,
    onCancel: () -> Unit,
    onOpenSettings: () -> Unit,
    onReplayStartup: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    var manualInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Clean Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "J.A.R.V.I.S",
                    color = Color(0xFF7DD3FC),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )
                val ownerTag = if (uiState.userName.isNotBlank()) " · ${uiState.userName.trim()} sir" else ""
                Text(
                    text = "${uiState.installedAppsCount} apps · ${uiState.contactsCount} contacts$ownerTag · ${uiState.assistantState.displayTag}",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onReplayStartup) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Replay Startup HUD",
                        tint = Color(0xFF38BDF8)
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Open Settings",
                        tint = JarvisTextPrimary
                    )
                }
            }
        }

        // Scrollable 4-View Holographic Command Deck + Live Orb + Conversation
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Central JARVIS Holographic Arc Visualizer
            item(key = "orb") {
                JarvisOrbVisualizer(
                    state = uiState.assistantState,
                    audioLevel = uiState.audioLevel,
                    onTap = onMicTap,
                    micMuted = uiState.isMicMuted
                )
            }

            if (uiState.transcript.isNotBlank()) {
                item(key = "transcript") {
                    Text(
                        text = "“${uiState.transcript}”",
                        color = JarvisAccent,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            item(key = "response") {
                Text(
                    text = uiState.responseText,
                    color = JarvisTextPrimary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            // 4 Simultaneous Holographic Feature Views (2x2 Grid)
            item(key = "quad_views") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HudQuadCard(
                            title = "01 · VOICE",
                            icon = Icons.Rounded.Mic,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Voice: Male Only (Charon)",
                                color = Color(0xFF7DD3FC),
                                fontSize = 11.sp
                            )
                            QuickActionChip(label = "Wake & Greet") { onMicTap() }
                            QuickActionChip(
                                label = if (uiState.hasOverlayPermission) "Overlay ON" else "Enable Ring"
                            ) { onOpenSettings() }
                        }

                        HudQuadCard(
                            title = "02 · LANGUAGE",
                            icon = Icons.Rounded.Translate,
                            modifier = Modifier.weight(1f)
                        ) {
                            QuickActionChip(label = "اردو (Urdu)") {
                                onSubmitText("جاروس ہم سے اردو میں بات کرو")
                            }
                            QuickActionChip(label = "हिंदी (Hindi)") {
                                onSubmitText("जार्विस हमसे हिंदी में बात करो")
                            }
                            QuickActionChip(label = "English (UK)") {
                                onSubmitText("Jarvis speak in English")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HudQuadCard(
                            title = "03 · APPS & CALL",
                            icon = Icons.Rounded.Apps,
                            modifier = Modifier.weight(1f)
                        ) {
                            QuickActionChip(label = "WhatsApp") { onSubmitText("WhatsApp kholo") }
                            QuickActionChip(label = "WhatsApp Chat") { onSubmitText("WhatsApp pe Bhai ko kholo") }
                            QuickActionChip(label = "Games / Apps") { onSubmitText("PUBG kholo") }
                        }

                        HudQuadCard(
                            title = "04 · MUSIC",
                            icon = Icons.Rounded.MusicNote,
                            modifier = Modifier.weight(1f)
                        ) {
                            QuickActionChip(label = "Play Playlist") {
                                onSubmitText("Jarvis, play my playlist.")
                            }
                            QuickActionChip(label = "Next Track") {
                                onSubmitText("Jarvis, agla gana chalao.")
                            }
                            QuickActionChip(label = "Stop Music") {
                                onSubmitText("Jarvis, music band karo.")
                            }
                        }
                    }
                }
            }

            // Contextual Actions (Permissions, Disambiguation, Call Confirmation)
            if (uiState.assistantState == AssistantState.PERMISSION_REQUIRED) {
                item(key = "perm") {
                    Button(
                        onClick = onRequestPermissions,
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Grant Required Permissions",
                            color = Color(0xFF06090F),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (uiState.assistantState == AssistantState.CONFIRMING_CALL &&
                uiState.pendingContact != null && uiState.pendingNumber != null
            ) {
                item(key = "confirm_call") {
                    Surface(
                        color = JarvisSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, JarvisWarning.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Confirm call to ${uiState.pendingContact.displayName}",
                                color = JarvisTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${uiState.pendingNumber.typeLabel} · ${uiState.pendingNumber.number}",
                                color = JarvisTextSecondary,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                                    Text("Cancel", color = JarvisTextPrimary)
                                }
                                Button(
                                    onClick = onConfirmCall,
                                    colors = ButtonDefaults.buttonColors(containerColor = JarvisAccent),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "Confirm Call",
                                        color = Color(0xFF06090F),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.assistantState == AssistantState.DISAMBIGUATING_APP && uiState.appCandidates.isNotEmpty()) {
                item(key = "disambig_app") {
                    CandidateSection(title = "Select app to open", onCancel = onCancel) {
                        uiState.appCandidates.forEach { app ->
                            OutlinedButton(
                                onClick = { onSelectApp(app) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "${app.label} (${app.packageName.substringAfterLast('.')})",
                                    color = JarvisTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.assistantState == AssistantState.DISAMBIGUATING_MUSIC_APP && uiState.musicAppCandidates.isNotEmpty()) {
                item(key = "disambig_music") {
                    CandidateSection(title = "Choose music app", onCancel = onCancel) {
                        uiState.musicAppCandidates.forEach { app ->
                            OutlinedButton(
                                onClick = { onSelectMusicApp(app) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(app.label, color = JarvisTextPrimary)
                            }
                        }
                    }
                }
            }

            if (uiState.assistantState == AssistantState.DISAMBIGUATING_CONTACT && uiState.contactCandidates.isNotEmpty()) {
                item(key = "disambig_contact") {
                    CandidateSection(title = "Select matching contact", onCancel = onCancel) {
                        uiState.contactCandidates.forEach { contact ->
                            OutlinedButton(
                                onClick = { onSelectContact(contact) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "${contact.displayName} · ${contact.numbers.firstOrNull()?.number.orEmpty()}",
                                    color = JarvisTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.assistantState == AssistantState.DISAMBIGUATING_NUMBER && uiState.pendingContact != null) {
                item(key = "disambig_number") {
                    CandidateSection(title = "Choose phone number", onCancel = onCancel) {
                        uiState.pendingContact.numbers.forEach { number ->
                            OutlinedButton(
                                onClick = { onSelectNumber(number) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "${number.typeLabel} · ${number.number}",
                                    color = JarvisTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Recent conversation log
            items(uiState.history.reversed().take(6), key = { it.id }) { entry ->
                Surface(
                    color = if (entry.fromUser) JarvisSurfaceElevated else JarvisSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, JarvisBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (entry.fromUser) "You" else "JARVIS",
                            color = if (entry.fromUser) JarvisTextSecondary else JarvisAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = entry.text, color = JarvisTextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Manual text command bar with dedicated Mic On/Off button to ignore background voices
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (uiState.isMicMuted) Color(0xFF2B111A) else Color(0xFF0A2233),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (uiState.isMicMuted) Color(0xFFF43F5E).copy(alpha = 0.7f) else JarvisAccent.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onToggleMicMute() }
            ) {
                Icon(
                    imageVector = if (uiState.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (uiState.isMicMuted) "Turn mic on" else "Turn mic off",
                    tint = if (uiState.isMicMuted) Color(0xFFFDA4AF) else JarvisAccent,
                    modifier = Modifier.padding(12.dp)
                )
            }
            OutlinedTextField(
                value = manualInput,
                onValueChange = { manualInput = it },
                placeholder = {
                    Text(
                        if (uiState.isMicMuted) "Mic OFF — type or tap Mic..." else "WhatsApp, game, contact...",
                        color = JarvisTextSecondary,
                        fontSize = 12.sp
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisAccent,
                    unfocusedBorderColor = JarvisBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    val trimmed = manualInput.trim()
                    if (trimmed.isNotEmpty()) {
                        onSubmitText(trimmed)
                        manualInput = ""
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Send,
                    contentDescription = "Send command",
                    tint = if (manualInput.isNotBlank()) JarvisAccent else JarvisTextSecondary
                )
            }
        }
        if (uiState.isMicMuted) {
            Text(
                text = "Mic OFF — background voices ignored",
                color = Color(0xFFFDA4AF),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun HudQuadCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        color = Color(0xFF060D1A),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF22D3EE),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = title,
                    color = Color(0xFF7DD3FC),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
            content()
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xFF0B1628),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            color = JarvisTextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CandidateSection(
    title: String,
    onCancel: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = JarvisSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, JarvisBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    color = JarvisTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    "Cancel",
                    color = JarvisError,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { onCancel() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            content()
        }
    }
}
