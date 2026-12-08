package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.automation.AutomationLiveState
import com.example.automation.PhoneAutomationManager
import com.example.ui.components.JarvisCard
import com.example.ui.components.JarvisTopHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PhoneAutomationScreen(
    automationState: AutomationLiveState,
    automationManager: PhoneAutomationManager,
    termuxHealthMessage: String?,
    onOpenSettingsSection: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
    onReadScreen: () -> Unit,
    onTapText: (String) -> Unit,
    onTypeText: (String) -> Unit,
    onStopAutomation: () -> Unit,
    onResumeAutomation: () -> Unit,
    onTestTermux: () -> Unit,
    onBack: () -> Unit
) {
    var tapTarget by remember { mutableStateOf("") }
    var inputPayload by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            JarvisTopHeader(
                title = "Phone Automation",
                subtitle = "Accessibility Service • Safe Controls • Termux",
                onBack = onBack
            )
        }

        item {
            JarvisCard(
                borderColor = if (automationState.isServiceConnected) EmeraldReady else ImperialGold
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (automationState.isServiceConnected) "Accessibility Service Connected" else "Accessibility Service Off",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (automationState.isServiceConnected) EmeraldReady else ChampagneGold
                        )
                        Text(
                            text = "Status: ${automationState.currentStatusText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    if (automationState.isEmergencyStopped) {
                        Button(
                            onClick = onResumeAutomation,
                            modifier = Modifier.testTag("automation_resume_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldReady, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Text("Resume")
                        }
                    } else {
                        Button(
                            onClick = onStopAutomation,
                            modifier = Modifier.testTag("automation_stop_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonStop, contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Filled.StopCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("STOP")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Security Guarantee: Jarvis never reads password fields, never bypasses biometrics/locks, and only acts on your explicit request.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onOpenSettingsSection("accessibility") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("open_accessibility_settings_btn"),
                    border = BorderStroke(1.dp, ImperialGold)
                ) {
                    Icon(Icons.Filled.AccessibilityNew, contentDescription = null, tint = ChampagneGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Android Accessibility Settings", color = ChampagneGold)
                }
            }
        }

        item {
            JarvisCard {
                Text("OPEN SUPPORTED APPS", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(10.dp))
                automationManager.supportedApps.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { target ->
                            val installed = automationManager.isAppInstalled(target.packageName)
                            OutlinedButton(
                                onClick = { onLaunchApp(target.packageName) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("launch_${target.id}_btn"),
                                border = BorderStroke(1.dp, if (installed) ImperialGold else ObsidianBorder)
                            ) {
                                Icon(Icons.Filled.Launch, contentDescription = null, tint = ChampagneGold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = target.displayName,
                                    color = if (installed) TextPrimary else TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            JarvisCard {
                Text("QUICK PHONE SETTINGS", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("wifi" to "Wi-Fi", "bluetooth" to "Bluetooth", "tts" to "TTS Voices").forEach { (key, label) ->
                        OutlinedButton(
                            onClick = { onOpenSettingsSection(key) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("settings_${key}_btn")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = HoloCyan)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(label, color = TextPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        item {
            JarvisCard {
                Text("ACCESSIBILITY ACTIONS & SCREEN READER", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onReadScreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("read_screen_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Read Visible Screen Safely")
                }

                if (automationState.lastCapturedLines.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = ObsidianBlack,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Captured Text (${automationState.activePackageName}):", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                            Spacer(modifier = Modifier.height(4.dp))
                            automationState.lastCapturedLines.take(8).forEach { line ->
                                Text("• $line", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tapTarget,
                        onValueChange = { tapTarget = it },
                        label = { Text("Button text to tap") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ImperialGold,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Button(
                        onClick = { onTapText(tapTarget) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("tap_node_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                    ) {
                        Text("Tap")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inputPayload,
                        onValueChange = { inputPayload = it },
                        label = { Text("Text to enter in focused field") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ImperialGold,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Button(
                        onClick = { onTypeText(inputPayload) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("type_node_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                    ) {
                        Text("Type")
                    }
                }
            }
        }

        item {
            JarvisCard {
                Text("TERMUX COMPANION BRIDGE", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Termux runs Python & FFmpeg locally on port 8765. Native Android control stays inside this APK.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onTestTermux,
                        modifier = Modifier.weight(1f).testTag("ping_termux_btn"),
                        border = BorderStroke(1.dp, HoloCyan)
                    ) {
                        Icon(Icons.Filled.Terminal, contentDescription = null, tint = HoloCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ping Server", color = HoloCyan)
                    }
                    OutlinedButton(
                        onClick = { onLaunchApp("com.termux") },
                        modifier = Modifier.weight(1f).testTag("open_termux_btn"),
                        border = BorderStroke(1.dp, ImperialGold)
                    ) {
                        Text("Open Termux", color = ChampagneGold)
                    }
                }
                termuxHealthMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
fun WhatsAppAssistantScreen(
    automationState: AutomationLiveState,
    draftText: String,
    isDrafting: Boolean,
    onUpdateDraft: (String) -> Unit,
    onDraftWithAi: (String, String) -> Unit,
    onSendAuthorized: (String) -> Unit,
    onShareMedia: (Uri, String) -> Unit,
    onBack: () -> Unit
) {
    var incomingContext by remember { mutableStateOf("") }
    var replyGoal by remember { mutableStateOf("") }
    var phoneDigits by remember { mutableStateOf("") }
    var showSendConfirm by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onShareMedia(uri, "image/*")
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onShareMedia(uri, "video/*")
        }
    }

    if (showSendConfirm) {
        AlertDialog(
            onDismissRequest = { showSendConfirm = false },
            containerColor = ObsidianCard,
            title = { Text("Authorize WhatsApp Send", color = ChampagneGold) },
            text = {
                Text(
                    "Send this drafted message via WhatsApp?\n\n\"$draftText\"",
                    color = TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSendConfirm = false
                        onSendAuthorized(phoneDigits)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    Text("Authorize & Open WhatsApp")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showSendConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            JarvisTopHeader(
                title = "WhatsApp Assistant",
                subtitle = "Authorized Message Drafting & Media Share",
                onBack = onBack
            )
        }

        item {
            JarvisCard {
                Text("ACCESSIBLE WHATSAPP NOTIFICATIONS", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                Spacer(modifier = Modifier.height(8.dp))
                val waNotifs = automationState.recentNotifications.filter { it.contains("WhatsApp") }
                if (waNotifs.isEmpty()) {
                    Text(
                        text = "No accessible WhatsApp notifications captured yet. Enable Jarvis Accessibility Service to view incoming notification summaries.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    waNotifs.take(5).forEach { notif ->
                        Surface(
                            color = ObsidianBlack,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(notif, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = { incomingContext = notif }) {
                                    Text("Reply", color = ChampagneGold, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            JarvisCard {
                Text("AI VOICE / TEXT REPLY DRAFTER", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = incomingContext,
                    onValueChange = { incomingContext = it },
                    label = { Text("Received message / context (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = replyGoal,
                    onValueChange = { replyGoal = it },
                    label = { Text("What should Jarvis write? (e.g., বলো আমি ৫ মিনিটে কল করছি)") },
                    modifier = Modifier.fillMaxWidth().testTag("whatsapp_goal_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onDraftWithAi(incomingContext, replyGoal) },
                    enabled = !isDrafting && replyGoal.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("whatsapp_draft_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    if (isDrafting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Draft Reply in Selected Language")
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draftText,
                    onValueChange = onUpdateDraft,
                    label = { Text("Editable Draft Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("whatsapp_draft_editor"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HoloCyan,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = phoneDigits,
                    onValueChange = { phoneDigits = it },
                    label = { Text("Recipient phone with country code (optional, e.g. 9198...)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showSendConfirm = true },
                    enabled = draftText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("whatsapp_authorize_send_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldReady, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Authorize & Send in WhatsApp")
                }
            }
        }

        item {
            JarvisCard {
                Text("SHARE SELECTED PHOTO OR VIDEO", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("wa_share_photo_btn"),
                        border = BorderStroke(1.dp, ImperialGold)
                    ) {
                        Icon(Icons.Filled.PermMedia, contentDescription = null, tint = ChampagneGold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo", color = ChampagneGold)
                    }
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("wa_share_video_btn"),
                        border = BorderStroke(1.dp, HoloCyan)
                    ) {
                        Icon(Icons.Filled.PermMedia, contentDescription = null, tint = HoloCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Video", color = HoloCyan)
                    }
                }
            }
        }
    }
}
