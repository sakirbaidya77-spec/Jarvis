package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.media.LocalVideoRenderer
import com.example.media.PhotoAdjustments
import com.example.ui.components.JarvisCard
import com.example.ui.components.JarvisTopHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.PhotoStudioState
import com.example.viewmodel.VideoStudioState
import com.example.viewmodel.YouTubeStudioState

@Composable
fun PhotoStudioScreen(
    state: PhotoStudioState,
    onPickPhoto: (Uri) -> Unit,
    onUpdateAdjustments: (PhotoAdjustments) -> Unit,
    onApplyAiEdit: (String) -> Unit,
    onSaveToGallery: () -> Unit,
    onBack: () -> Unit
) {
    var aiPrompt by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickPhoto(uri)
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
                title = "AI Photo Editing Studio",
                subtitle = "Offline Filters + AI Embroidery & Product Studio",
                onBack = onBack
            )
        }

        item {
            JarvisCard {
                if (state.previewBitmap != null) {
                    Image(
                        bitmap = state.previewBitmap.asImageBitmap(),
                        contentDescription = "Edited Photo Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianBlack)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(42.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Pick a photo or generate an embroidery design", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("pick_photo_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                    OutlinedButton(
                        onClick = onSaveToGallery,
                        enabled = state.previewBitmap != null,
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("save_photo_btn"),
                        border = BorderStroke(1.dp, EmeraldReady)
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = EmeraldReady)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Gallery", color = EmeraldReady)
                    }
                }
                state.statusMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = EmeraldReady)
                }
                state.errorMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = CrimsonStop)
                }
            }
        }

        if (state.sourceBitmap != null) {
            item {
                JarvisCard {
                    Text("LOCAL OFFLINE ADJUSTMENTS (FREE)", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Brightness (${state.adjustments.brightness.toInt()})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Slider(
                        value = state.adjustments.brightness,
                        onValueChange = { onUpdateAdjustments(state.adjustments.copy(brightness = it)) },
                        valueRange = -80f..80f,
                        colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ImperialGold)
                    )
                    Text("Contrast (${"%.2f".format(state.adjustments.contrast)})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Slider(
                        value = state.adjustments.contrast,
                        onValueChange = { onUpdateAdjustments(state.adjustments.copy(contrast = it)) },
                        valueRange = 0.6f..1.8f,
                        colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ImperialGold)
                    )
                    Text("Saturation (${"%.2f".format(state.adjustments.saturation)})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Slider(
                        value = state.adjustments.saturation,
                        onValueChange = { onUpdateAdjustments(state.adjustments.copy(saturation = it)) },
                        valueRange = 0f..1.8f,
                        colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ImperialGold)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Embroidery & Fabric Detail Boost", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Switch(
                            checked = state.adjustments.embroideryBoost,
                            onCheckedChange = { onUpdateAdjustments(state.adjustments.copy(embroideryBoost = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = ImperialGold)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Luxury Gold Studio Frame", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Switch(
                            checked = state.adjustments.studioFrame,
                            onCheckedChange = { onUpdateAdjustments(state.adjustments.copy(studioFrame = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = ImperialGold)
                        )
                    }
                }
            }
        }

        item {
            JarvisCard {
                Text("AI STUDIO EDIT & EMBROIDERY DESIGN", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Preserves original faces & garment embroidery unless you explicitly ask to modify them. (Requires Blaze plan for cloud image synthesis.)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = aiPrompt,
                    onValueChange = { aiPrompt = it },
                    label = { Text("Instruction (e.g., Clean white studio background, luxury gold embroidery)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("photo_ai_prompt_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onApplyAiEdit(aiPrompt) },
                    enabled = !state.isProcessingAi && aiPrompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("photo_ai_run_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    if (state.isProcessingAi) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Synthesizing (30-60s)...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Run AI Studio Edit / Generate")
                    }
                }
            }
        }
    }
}

@Composable
fun VideoCreatorScreen(
    state: VideoStudioState,
    onGeneratePlan: (String, Boolean) -> Unit,
    onAttachScenePhoto: (Int, Uri) -> Unit,
    onRenderMp4: () -> Unit,
    onSendToYouTube: () -> Unit,
    onBack: () -> Unit
) {
    var topic by remember { mutableStateOf("") }
    var isShorts by remember { mutableStateOf(true) }
    var pendingSceneNum by remember { mutableStateOf<Int?>(null) }
    val clipboard = LocalClipboardManager.current

    val scenePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val sn = pendingSceneNum
        if (uri != null && sn != null) {
            onAttachScenePhoto(sn, uri)
        }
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
                title = "AI Video Creator",
                subtitle = "Script, Storyboard, Subtitles, Voiceover & MP4",
                onBack = onBack
            )
        }

        item {
            JarvisCard {
                Text("FORMAT & STORY TOPIC", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isShorts,
                        onClick = { isShorts = true },
                        label = { Text("YouTube Shorts (9:16)") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GoldContainer, selectedLabelColor = ChampagneGold)
                    )
                    FilterChip(
                        selected = !isShorts,
                        onClick = { isShorts = false },
                        label = { Text("Standard (16:9)") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GoldContainer, selectedLabelColor = ChampagneGold)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Story or topic (e.g., Islamic history: Golden Age of Baghdad)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("video_topic_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onGeneratePlan(topic, isShorts) },
                    enabled = !state.isGeneratingPlan && topic.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("generate_video_plan_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    if (state.isGeneratingPlan) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Script & Storyboard")
                }
                state.errorMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = CrimsonStop)
                }
            }
        }

        state.plan?.let { plan ->
            item {
                JarvisCard(borderColor = ImperialGold.copy(alpha = 0.6f)) {
                    Text(plan.title, style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Full Narration Script:", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                    Text(plan.script, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(plan.hashtags.joinToString(" "), style = MaterialTheme.typography.labelSmall, color = ImperialGold)
                }
            }

            items(plan.scenes, key = { it.sceneNumber }) { scene ->
                JarvisCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Scene ${scene.sceneNumber} (${scene.durationSec}s)", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                        OutlinedButton(
                            onClick = {
                                pendingSceneNum = scene.sceneNumber
                                scenePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Text(
                                text = if (state.sceneImages.containsKey(scene.sceneNumber)) "Image Attached" else "Attach Photo",
                                color = HoloCyan,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Visual: ${scene.visualPrompt}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Subtitle: ${scene.subtitle}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
            }

            item {
                JarvisCard {
                    Text("ON-DEVICE VIDEO EXPORT (FREE LOCAL RENDER)", style = MaterialTheme.typography.labelMedium, color = EmeraldReady)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (state.isRenderingVideo) {
                        LinearProgressIndicator(
                            progress = { state.renderProgress },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = ImperialGold,
                            trackColor = ObsidianElevated
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(state.renderStatus, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Button(
                        onClick = onRenderMp4,
                        enabled = !state.isRenderingVideo,
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("render_mp4_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Filled.Movie, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Render MP4 Video, Voiceover WAV & Thumbnail")
                    }

                    state.renderedVideoFile?.let { file ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Ready: ${file.name} (${file.length() / 1024} KB)", style = MaterialTheme.typography.labelSmall, color = EmeraldReady)
                        state.thumbnailFile?.let { t ->
                            Text("Thumbnail: ${t.name}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onSendToYouTube,
                            modifier = Modifier.fillMaxWidth().testTag("send_to_yt_studio_btn"),
                            border = BorderStroke(1.dp, ImperialGold)
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = ChampagneGold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open in YouTube Studio", color = ChampagneGold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val ffmpegCmd = LocalVideoRenderer.buildTermuxFfmpegCommand(plan)
                    Surface(
                        color = ObsidianBlack,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Termux FFmpeg Audio/BGM Mix Command", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(ffmpegCmd)) }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = ChampagneGold, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                }
                            }
                            Text(ffmpegCmd, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YouTubeStudioScreen(
    state: YouTubeStudioState,
    hasOAuthToken: Boolean,
    channelName: String,
    onGenerateMetadata: (String) -> Unit,
    onUploadResumable: (String, String?) -> Unit,
    onOpenInYouTubeApp: () -> Unit,
    onGoToSettings: () -> Unit,
    onBack: () -> Unit
) {
    var topicInput by remember { mutableStateOf("") }
    var privacyStatus by remember { mutableStateOf("private") }
    var scheduleIso by remember { mutableStateOf("") }
    var showPublicConfirm by remember { mutableStateOf(false) }

    if (showPublicConfirm) {
        AlertDialog(
            onDismissRequest = { showPublicConfirm = false },
            containerColor = ObsidianElevated,
            title = { Text("Confirm Public YouTube Upload", color = ChampagneGold) },
            text = {
                Text(
                    "This will upload and publish your video as PUBLIC on YouTube. Are you sure you want to proceed?",
                    color = TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPublicConfirm = false
                        onUploadResumable(privacyStatus, scheduleIso.ifBlank { null })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    Text("Confirm & Upload")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPublicConfirm = false }) {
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
                title = "YouTube Studio",
                subtitle = "SEO Titles, Hashtags, Thumbnails & OAuth Upload",
                onBack = onBack
            )
        }

        item {
            JarvisCard {
                Text("OAUTH ACCOUNT CONNECTION", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (hasOAuthToken) {
                        "Connected OAuth Session${if (channelName.isNotBlank()) " ($channelName)" else ""}. Passwords are never stored."
                    } else {
                        "No OAuth Bearer token configured. You can add an official OAuth token in API Settings for direct Data API v3 upload, or use the official YouTube App share flow below."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onGoToSettings, modifier = Modifier.testTag("yt_configure_oauth_btn")) {
                    Text("Configure OAuth in API Settings", color = ChampagneGold)
                }
            }
        }

        item {
            JarvisCard {
                Text("AI TITLE, DESCRIPTION & HASHTAGS", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = topicInput,
                    onValueChange = { topicInput = it },
                    label = { Text("Describe your video for YouTube SEO") },
                    modifier = Modifier.fillMaxWidth().testTag("yt_topic_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onGenerateMetadata(topicInput) },
                    enabled = !state.isGeneratingMeta && topicInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("yt_generate_meta_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    if (state.isGeneratingMeta) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Title, Description & Hashtags")
                }

                state.metadata?.let { meta ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Title: ${meta.title}", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(meta.description, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(meta.hashtags.joinToString(" "), style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Thumbnail Headline: ${meta.thumbnailHeadline}", style = MaterialTheme.typography.labelSmall, color = ImperialGold)
                }
            }
        }

        item {
            JarvisCard {
                Text("UPLOAD & SCHEDULE VIDEO", style = MaterialTheme.typography.labelMedium, color = ImperialGold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Selected MP4: ${state.selectedVideoFile?.name ?: "None (render a video in Video Creator first)"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("private", "unlisted", "public").forEach { mode ->
                        FilterChip(
                            selected = privacyStatus == mode,
                            onClick = { privacyStatus = mode },
                            label = { Text(mode.uppercase()) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GoldContainer, selectedLabelColor = ChampagneGold)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = scheduleIso,
                    onValueChange = { scheduleIso = it },
                    label = { Text("Optional Schedule UTC (e.g. 2026-12-10T14:00:00Z)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ImperialGold,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                if (state.isUploading) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { state.uploadProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = EmeraldReady
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (privacyStatus == "public") {
                            showPublicConfirm = true
                        } else {
                            onUploadResumable(privacyStatus, scheduleIso.ifBlank { null })
                        }
                    },
                    enabled = !state.isUploading && state.selectedVideoFile != null,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("yt_api_upload_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload via YouTube Data API v3")
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenInYouTubeApp,
                    enabled = state.selectedVideoFile != null,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("yt_app_share_btn"),
                    border = BorderStroke(1.dp, HoloCyan)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = HoloCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload via Official YouTube App", color = HoloCyan)
                }

                state.statusMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = EmeraldReady)
                }
                state.errorMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = CrimsonStop)
                }
            }
        }
    }
}
