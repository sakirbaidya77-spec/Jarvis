package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.automation.AutomationLiveState
import com.example.data.local.AssistantLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.local.JarvisPreferences
import com.example.data.local.ProjectEntity
import com.example.data.local.UsageMetricEntity
import com.example.ui.components.AnimatedJarvisAvatar
import com.example.ui.components.JarvisCard
import com.example.ui.components.JarvisTopHeader
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.theme.BronzeGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiResponseState
import com.example.voice.VoiceEngineState

data class ModuleTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun HomeDashboardScreen(
    preferences: JarvisPreferences,
    voiceState: VoiceEngineState,
    automationState: AutomationLiveState,
    projects: List<ProjectEntity>,
    usageMetrics: List<UsageMetricEntity>,
    onNavigate: (String) -> Unit,
    onQuickPrompt: (String) -> Unit,
    onStartVoice: () -> Unit
) {
    val modules = remember {
        listOf(
            ModuleTile("voice", "Live Voice", "বাংলা • हिन्दी • EN", Icons.Filled.Mic, "tile_voice"),
            ModuleTile("chat", "Text Chat", "Context + Vision", Icons.AutoMirrored.Filled.Chat, "tile_chat"),
            ModuleTile("automation", "Phone Control", "Accessibility + Termux", Icons.Filled.TouchApp, "tile_automation"),
            ModuleTile("whatsapp", "WhatsApp", "Draft & Share", Icons.Filled.SmartToy, "tile_whatsapp"),
            ModuleTile("photo", "Photo Studio", "Filters + AI Edit", Icons.Filled.Brush, "tile_photo"),
            ModuleTile("video", "Video Creator", "Shorts & 16:9 MP4", Icons.Filled.MovieCreation, "tile_video"),
            ModuleTile("youtube", "YouTube Studio", "SEO + Upload", Icons.Filled.PlayCircle, "tile_youtube"),
            ModuleTile("files", "File Manager", "Exports & Scripts", Icons.Filled.Folder, "tile_files"),
            ModuleTile("memory", "Memory", "SQLite Projects", Icons.Filled.Memory, "tile_memory"),
            ModuleTile("settings", "API & Cost", "Offline + Termux", Icons.Filled.Settings, "tile_settings"),
            ModuleTile("permissions", "Permissions", "Safety & Access", Icons.Filled.Security, "tile_permissions")
        )
    }

    val quickPrompts = remember {
        listOf(
            "Jarvis, open WhatsApp",
            "একটি ইসলামিক ইতিহাসের ভিডিও বানাও",
            "Create a luxury gold embroidery design",
            "Summarize my ongoing projects"
        )
    }

    val localOpsCount = usageMetrics.count { it.operationType.startsWith("LOCAL_") }
    val cloudCostUsd = usageMetrics.sumOf { it.estimatedCostUsd }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            JarvisCard(
                borderColor = ImperialGold.copy(alpha = 0.65f),
                containerColor = ObsidianCard
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedJarvisAvatar(
                        size = 112.dp,
                        isListening = voiceState.isListening,
                        isSpeaking = voiceState.isSpeaking
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "JARVIS AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ChampagneGold
                        )
                        Text(
                            text = "Personal Android Agent • ${preferences.voiceLanguage.nativeLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = GoldContainer,
                                border = BorderStroke(1.dp, BronzeGold)
                            ) {
                                Text(
                                    text = if (preferences.offlineFirstMode) "OFFLINE-FIRST" else "HYBRID AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianElevated,
                                border = BorderStroke(1.dp, ObsidianBorder)
                            ) {
                                Text(
                                    text = if (automationState.isServiceConnected) "AUTO ON" else "AUTO OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (automationState.isServiceConnected) EmeraldReady else TextMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onStartVoice()
                            onNavigate("voice")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_speak_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ImperialGold,
                            contentColor = ObsidianBlack
                        )
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Speak to Jarvis")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Speak Now", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onNavigate("chat") },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_chat_button"),
                        border = BorderStroke(1.dp, ImperialGold)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open Text Chat", tint = ChampagneGold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Text Chat", color = ChampagneGold)
                    }
                }
            }
        }

        item {
            Text(
                text = "QUICK VOICE & TASK COMMANDS",
                style = MaterialTheme.typography.labelMedium,
                color = ImperialGold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { prompt ->
                    AssistChip(
                        onClick = {
                            onQuickPrompt(prompt)
                            onNavigate("chat")
                        },
                        label = {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(containerColor = ObsidianCard),
                        border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = ObsidianBorder),
                        modifier = Modifier.testTag("quick_prompt_chip")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JarvisCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("settings") }
                ) {
                    Text("LOCAL OPS (FREE)", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("$localOpsCount runs", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("Est. Cloud: $${"%.4f".format(cloudCostUsd)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                JarvisCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("memory") }
                ) {
                    Text("PROJECTS", style = MaterialTheme.typography.labelSmall, color = ImperialGold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${projects.size} saved", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = projects.firstOrNull()?.title ?: "No active project",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item {
            Text(
                text = "ALL JARVIS MODULES",
                style = MaterialTheme.typography.labelMedium,
                color = ImperialGold
            )
        }

        val chunked = modules.chunked(2)
        items(chunked) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { tile ->
                    JarvisCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tile.tag),
                        onClick = { onNavigate(tile.route) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GoldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tile.icon, contentDescription = tile.title, tint = ChampagneGold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(tile.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            tile.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun LiveVoiceScreen(
    preferences: JarvisPreferences,
    voiceState: VoiceEngineState,
    aiState: AiResponseState,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onStartListening: () -> Unit,
    onStopOrInterrupt: () -> Unit,
    onInstallTtsPack: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) onStartListening()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        JarvisTopHeader(
            title = "Live Voice Assistant",
            subtitle = "Real-time Bengali • Hindi • English",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            LanguageSelectorRow(
                selected = preferences.voiceLanguage,
                onSelect = onSelectLanguage
            )

            AnimatedJarvisAvatar(
                size = 210.dp,
                isListening = voiceState.isListening,
                isSpeaking = voiceState.isSpeaking
            )

            // Live RMS Voice Waveform Bar
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LinearProgressIndicator(
                    progress = { if (voiceState.isListening) voiceState.rmsLevel.coerceAtLeast(0.08f) else 0f },
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(6.dp)
                        .clip(CircleShape),
                    color = HoloCyan,
                    trackColor = ObsidianElevated
                )
                Spacer(modifier = Modifier.height(10.dp))

                val statusTitle = when {
                    voiceState.isListening -> "Listening (${preferences.voiceLanguage.nativeLabel})..."
                    aiState is AiResponseState.Loading -> "Thinking..."
                    voiceState.isSpeaking -> "Speaking — Tap Interrupt anytime"
                    else -> "Tap Mic to Speak"
                }
                Text(statusTitle, style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            }

            JarvisCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ObsidianBorder
            ) {
                if (voiceState.partialText.isNotBlank()) {
                    Text("You:", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                    Text(voiceState.partialText, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                when (aiState) {
                    is AiResponseState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ChampagneGold, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Planning response...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    is AiResponseState.Streaming -> {
                        Text("Jarvis:", style = MaterialTheme.typography.labelSmall, color = ImperialGold)
                        Text(aiState.partialText, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    }
                    is AiResponseState.Success -> {
                        Text("Jarvis:", style = MaterialTheme.typography.labelSmall, color = ImperialGold)
                        Text(aiState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    }
                    is AiResponseState.Error -> {
                        Text(aiState.message, style = MaterialTheme.typography.bodyMedium, color = CrimsonStop)
                    }
                    AiResponseState.Idle -> {
                        Text(
                            text = "Try saying in Bengali or English: \"হোয়াটসঅ্যাপ খোলো\" or \"Create a story video\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                voiceState.lastError?.let { err ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(err, style = MaterialTheme.typography.labelSmall, color = CrimsonStop)
                }
                if (!voiceState.isSelectedLanguageTtsAvailable) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onInstallTtsPack,
                        modifier = Modifier.testTag("install_tts_pack_button")
                    ) {
                        Text("Download ${preferences.voiceLanguage.label} Voice Pack", color = ChampagneGold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = {
                        if (voiceState.isListening) {
                            onStopOrInterrupt()
                        } else if (hasMicPermission) {
                            onStartListening()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("voice_orb_button"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (voiceState.isListening) HoloCyan else ImperialGold,
                        contentColor = ObsidianBlack
                    )
                ) {
                    Icon(
                        imageVector = if (voiceState.isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (voiceState.isListening) "Stop Listening" else "Start Voice Input",
                        modifier = Modifier.size(34.dp)
                    )
                }

                if (voiceState.isSpeaking) {
                    Spacer(modifier = Modifier.width(16.dp))
                    OutlinedButton(
                        onClick = onStopOrInterrupt,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tts_interrupt_button"),
                        border = BorderStroke(1.dp, CrimsonStop)
                    ) {
                        Icon(Icons.Filled.VolumeOff, contentDescription = "Mute Jarvis", tint = CrimsonStop)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Interrupt", color = CrimsonStop)
                    }
                }
            }
        }
    }
}

@Composable
fun TextChatScreen(
    messages: List<ChatMessageEntity>,
    aiState: AiResponseState,
    preferences: JarvisPreferences,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSendMessage: (String, Uri?) -> Unit,
    onClearChat: () -> Unit,
    onBack: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) attachedUri = uri
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        JarvisTopHeader(
            title = "Text Chat & Vision",
            subtitle = "Context-aware SQLite history",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_chat_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear Chat History", tint = TextSecondary)
                }
            }
        )

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            LanguageSelectorRow(selected = preferences.voiceLanguage, onSelect = onSelectLanguage)
        }
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    JarvisCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ChampagneGold)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Ask anything in বাংলা, हिन्दी, or English, or attach an image for analysis.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isUser) GoldContainer else ObsidianCard,
                        border = BorderStroke(
                            1.dp,
                            if (isUser) ImperialGold.copy(alpha = 0.6f) else ObsidianBorder
                        ),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isUser) "You" else "Jarvis AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) ChampagneGold else HoloCyan
                            )
                            if (!msg.attachmentUri.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                AsyncImage(
                                    model = Uri.parse(msg.attachmentUri),
                                    contentDescription = "Attached Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            if (aiState is AiResponseState.Streaming) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, HoloCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Jarvis AI (streaming...)", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(aiState.partialText, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
            } else if (aiState is AiResponseState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ChampagneGold, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Jarvis is thinking...", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            } else if (aiState is AiResponseState.Error) {
                item {
                    Text(aiState.message, style = MaterialTheme.typography.bodyMedium, color = CrimsonStop)
                }
            }
        }

        if (attachedUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = attachedUri,
                    contentDescription = "Selected Attachment",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Image attached", style = MaterialTheme.typography.labelSmall, color = ChampagneGold, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { attachedUri = null }) {
                    Text("Remove", color = TextSecondary)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("chat_attach_photo_button")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Attach Photo", tint = ChampagneGold)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask Jarvis in বাংলা / हिन्दी / EN...", color = TextMuted) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ImperialGold,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    val toSend = inputText
                    val uri = attachedUri
                    inputText = ""
                    attachedUri = null
                    onSendMessage(toSend, uri)
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_send_button"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = ImperialGold,
                    contentColor = ObsidianBlack
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Message")
            }
        }
    }
}
