package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.automation.AutomationLiveState
import com.example.data.local.AssistantLanguage
import com.example.data.local.JarvisPreferences
import com.example.data.local.MemoryItemEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.UsageMetricEntity
import com.example.network.TermuxScripts
import com.example.ui.components.JarvisCard
import com.example.ui.components.JarvisTopHeader
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.JarvisWorkspaceFile
import java.io.File

@Composable
fun FileManagerScreen(
    files: List<JarvisWorkspaceFile>,
    onRefresh: () -> Unit,
    onDeleteFile: (File) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<File?>(null) }

    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = ObsidianElevated,
            title = { Text("Delete File?", color = ChampagneGold) },
            text = { Text("Permanently remove ${pendingDelete?.name} from Jarvis workspace?", color = TextPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete?.let(onDeleteFile)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonStop, contentColor = TextPrimary)
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDelete = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            JarvisTopHeader(
                title = "File Manager",
                subtitle = "Photos, MP4 Videos, Thumbnails & Voiceovers",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = onRefresh, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Files", tint = ChampagneGold)
                    }
                }
            )
        }

        if (files.isEmpty()) {
            item {
                JarvisCard {
                    Text(
                        text = "No exported files yet. Edit a photo in Photo Studio or render a video in Video Creator to manage outputs here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        items(files, key = { it.file.absolutePath }) { item ->
            JarvisCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                        Text(item.file.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("${item.sizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Row {
                        IconButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    item.file
                                )
                                val mime = when (item.category) {
                                    "Video" -> "video/mp4"
                                    "Voiceover" -> "audio/wav"
                                    else -> "image/*"
                                }
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = mime
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share ${item.file.name}"))
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share File", tint = ChampagneGold)
                        }
                        IconButton(
                            onClick = { pendingDelete = item.file },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete File", tint = CrimsonStop)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MemoryScreen(
    memories: List<MemoryItemEntity>,
    projects: List<ProjectEntity>,
    onAddMemory: (String, String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onClearChatHistory: () -> Unit,
    onBack: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("PREFERENCE") }
    var confirmClearChat by remember { mutableStateOf(false) }

    if (confirmClearChat) {
        AlertDialog(
            onDismissRequest = { confirmClearChat = false },
            containerColor = ObsidianElevated,
            title = { Text("Delete Conversation History?", color = ChampagneGold) },
            text = { Text("This deletes all saved chat history from local SQLite storage.", color = TextPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearChatHistory()
                        confirmClearChat = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonStop, contentColor = TextPrimary)
                ) { Text("Delete All") }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmClearChat = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            JarvisTopHeader(
                title = "Memory & Projects",
                subtitle = "Local SQLite Storage • View & Delete Anytime",
                onBack = onBack
            )
        }

        item {
            JarvisCard {
                Text("SAVE USER-APPROVED MEMORY", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Channel Style, Preferred Greeting)") },
                    modifier = Modifier.fillMaxWidth().testTag("memory_title_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Detail for Jarvis to remember") },
                    modifier = Modifier.fillMaxWidth().testTag("memory_content_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onAddMemory(category, title, content)
                            title = ""
                            content = ""
                        },
                        enabled = title.isNotBlank() && content.isNotBlank(),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("add_memory_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Memory")
                    }
                    OutlinedButton(
                        onClick = { confirmClearChat = true },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        border = BorderStroke(1.dp, CrimsonStop)
                    ) {
                        Text("Clear Chat", color = CrimsonStop)
                    }
                }
            }
        }

        item {
            Text("APPROVED MEMORIES (${memories.size})", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
        }

        items(memories, key = { "mem_${it.id}" }) { mem ->
            JarvisCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mem.category, style = MaterialTheme.typography.labelSmall, color = ImperialGold)
                        Text(mem.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(mem.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    IconButton(onClick = { onDeleteMemory(mem.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Memory", tint = CrimsonStop)
                    }
                }
            }
        }

        item {
            Text("ONGOING & COMPLETED PROJECTS (${projects.size})", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
        }

        items(projects, key = { "proj_${it.id}" }) { proj ->
            JarvisCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${proj.category} • ${proj.status}", style = MaterialTheme.typography.labelSmall, color = EmeraldReady)
                        Text(proj.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(proj.details, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    IconButton(onClick = { onDeleteProject(proj.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Project", tint = CrimsonStop)
                    }
                }
            }
        }
    }
}

@Composable
fun ApiSettingsScreen(
    preferences: JarvisPreferences,
    usageMetrics: List<UsageMetricEntity>,
    termuxHealthMessage: String?,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSetTtsRate: (Float) -> Unit,
    onSetOfflineFirst: (Boolean) -> Unit,
    onSetRequireConfirm: (Boolean) -> Unit,
    onSaveTermuxUrl: (String) -> Unit,
    onTestTermux: () -> Unit,
    onSaveYouTubeToken: (String, String) -> Unit,
    onClearYouTubeToken: () -> Unit,
    onClearUsageStats: () -> Unit,
    onBack: () -> Unit
) {
    var termuxUrl by remember(preferences.termuxServerUrl) { mutableStateOf(preferences.termuxServerUrl) }
    var ytToken by remember(preferences.youtubeAccessToken) { mutableStateOf(preferences.youtubeAccessToken) }
    var ytChannel by remember(preferences.youtubeChannelName) { mutableStateOf(preferences.youtubeChannelName) }
    val clipboard = LocalClipboardManager.current

    val localRuns = usageMetrics.count { it.operationType.startsWith("LOCAL_") }
    val cloudTextRuns = usageMetrics.count { it.operationType == "CLOUD_TEXT" }
    val cloudImageRuns = usageMetrics.count { it.operationType == "CLOUD_IMAGE" }
    val totalTokens = usageMetrics.sumOf { it.estimatedTokens }
    val totalCostUsd = usageMetrics.sumOf { it.estimatedCostUsd }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            JarvisTopHeader(
                title = "API Settings & Cost Estimator",
                subtitle = "Low-Cost Local First • Firebase AI Logic • Termux",
                onBack = onBack
            )
        }

        item {
            JarvisCard {
                Text("VOICE & OFFLINE-FIRST PREFERENCES", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(8.dp))
                LanguageSelectorRow(selected = preferences.voiceLanguage, onSelect = onSelectLanguage)
                Spacer(modifier = Modifier.height(10.dp))
                Text("TTS Speech Speed (${"%.2f".format(preferences.ttsSpeechRate)}x)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(
                    value = preferences.ttsSpeechRate,
                    onValueChange = onSetTtsRate,
                    valueRange = 0.7f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ImperialGold)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline-First Mode", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("Prefer free local speech, filters & commands only", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = preferences.offlineFirstMode,
                        onCheckedChange = onSetOfflineFirst,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = ImperialGold)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require Confirmation", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("Ask before opening apps, messaging, or public uploads", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = preferences.requireConfirmation,
                        onCheckedChange = onSetRequireConfirm,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = ImperialGold)
                    )
                }
            }
        }

        item {
            JarvisCard(borderColor = HoloCyan.copy(alpha = 0.5f)) {
                Text("USAGE & COST ESTIMATE", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Free Local Ops (Speech/Filters/MP4): $localRuns", style = MaterialTheme.typography.bodyMedium, color = EmeraldReady)
                Text("Cloud Gemini Text Calls: $cloudTextRuns (~$totalTokens tokens)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text("Cloud AI Image Calls: $cloudImageRuns", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text("Estimated Blaze Cost: $${"%.4f".format(totalCostUsd)} USD", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Note: Firebase AI Logic text models (gemini-4-hydrogen / gemini-3.5-flash-lite) include a free quota tier via App Check (no API key needed). AI image generation (gemini-nano-banana-2.1) requires a Firebase Blaze pay-as-you-go project.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onClearUsageStats) {
                    Text("Reset Usage Counter", color = TextSecondary)
                }
            }
        }

        item {
            JarvisCard {
                Text("TERMUX PYTHON BACKEND SETUP", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = termuxUrl,
                    onValueChange = { termuxUrl = it },
                    label = { Text("Local Termux URL") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveTermuxUrl(termuxUrl)
                            onTestTermux()
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                    ) { Text("Save & Ping") }
                    OutlinedButton(
                        onClick = {
                            val bundle = "# 1) requirements.txt\n${TermuxScripts.requirementsTxt}\n\n# 2) server.py\n${TermuxScripts.serverPy}\n\n# 3) setup_termux.sh\n${TermuxScripts.setupTermuxSh}"
                            clipboard.setText(AnnotatedString(bundle))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = ChampagneGold)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Scripts", color = ChampagneGold)
                    }
                }
                termuxHealthMessage?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(color = ObsidianBlack, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ObsidianBorder)) {
                    Text(
                        text = TermuxScripts.setupTermuxSh,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        item {
            JarvisCard {
                Text("YOUTUBE OAUTH ACCESS TOKEN (OPTIONAL)", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Never enter your Google password. Paste a scoped OAuth 2.0 Bearer token (youtube.upload) if you want direct API uploads.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = ytChannel,
                    onValueChange = { ytChannel = it },
                    label = { Text("Channel Label") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = ytToken,
                    onValueChange = { ytToken = it },
                    label = { Text("OAuth 2.0 Bearer Token") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveYouTubeToken(ytToken, ytChannel) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                    ) { Text("Save Token") }
                    OutlinedButton(onClick = onClearYouTubeToken, modifier = Modifier.weight(1f)) {
                        Text("Clear", color = CrimsonStop)
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionManagerScreen(
    automationState: AutomationLiveState,
    onOpenSettingsSection: (String) -> Unit,
    onInstallTtsPack: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var notifGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        micGranted = it
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifGranted = it
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            JarvisTopHeader(
                title = "Permission Manager",
                subtitle = "Explicit Least-Privilege Privacy Controls",
                onBack = onBack
            )
        }

        item {
            PermissionRowCard(
                title = "Microphone (RECORD_AUDIO)",
                description = "Used only when you tap Speak or Voice Orb. Never records secretly in the background.",
                granted = micGranted,
                actionLabel = if (micGranted) "Granted" else "Allow Mic",
                onAction = { if (!micGranted) micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
        }

        item {
            PermissionRowCard(
                title = "Accessibility Service",
                description = "Required for reading visible non-password text and user-approved taps across apps.",
                granted = automationState.isServiceConnected,
                actionLabel = if (automationState.isServiceConnected) "Connected (Configure)" else "Enable in Settings",
                onAction = { onOpenSettingsSection("accessibility") }
            )
        }

        item {
            PermissionRowCard(
                title = "Notifications (POST_NOTIFICATIONS)",
                description = "Used to alert you when video renders or automation tasks complete.",
                granted = notifGranted,
                actionLabel = if (notifGranted) "Granted" else "Allow Alerts",
                onAction = {
                    if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onOpenSettingsSection("notifications")
                    }
                }
            )
        }

        item {
            JarvisCard {
                Text("MEDIA PRIVACY & VOICE PACKS", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Jarvis uses Android's zero-permission Photo Picker so it never requests broad storage permissions. Install offline Bengali/Hindi TTS packs for free local voiceover.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onInstallTtsPack,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                ) {
                    Text("Install / Manage Offline Voice Packs", color = ChampagneGold)
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    JarvisCard(borderColor = if (granted) EmeraldReady.copy(alpha = 0.6f) else ObsidianBorder) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (granted) EmeraldReady else ChampagneGold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAction,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
        ) {
            Text(actionLabel, color = if (granted) EmeraldReady else ChampagneGold)
        }
    }
}
