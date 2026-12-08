package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ai.PlannedCommand
import com.example.automation.AutomationLiveState
import com.example.data.local.AssistantLanguage
import com.example.ui.theme.AmberThinking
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.voice.VoiceEngineState

@Composable
fun AnimatedJarvisAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    isListening: Boolean = false,
    isSpeaking: Boolean = false
) {
    val context = LocalContext.current
    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val ringColor = when {
        isListening -> HoloCyan
        isSpeaking -> ChampagneGold
        else -> ImperialGold
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = (this.size.minDimension / 2f) * if (isListening || isSpeaking) pulseScale else 1f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = 0.28f), Color.Transparent),
                    center = center,
                    radius = r
                ),
                radius = r
            )
        }

        Box(
            modifier = Modifier
                .size(size - 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(ImperialGold, HoloCyan, ImperialGold)),
                    shape = RoundedCornerShape(24.dp)
                )
                .background(ObsidianBlack)
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            runCatching {
                                val src = ImageDecoder.createSource(ctx.assets, "jarvis_avatar.gif")
                                val drawable = ImageDecoder.decodeDrawable(src)
                                setImageDrawable(drawable)
                                if (drawable is AnimatedImageDrawable) {
                                    drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                    drawable.start()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val fallbackBmp = remember {
                    runCatching {
                        context.assets.open("jarvis_avatar.gif").use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                }
                if (fallbackBmp != null) {
                    Image(
                        bitmap = fallbackBmp.asImageBitmap(),
                        contentDescription = "Jarvis Assistant Holographic Avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun JarvisCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianBorder,
    containerColor: Color = ObsidianCard,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val baseModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Card(
        modifier = baseModifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun JarvisTopHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = ChampagneGold
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = ChampagneGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun JarvisStatusSafetyBar(
    voiceState: VoiceEngineState,
    automationState: AutomationLiveState,
    onStopAutomation: () -> Unit,
    onResumeAutomation: () -> Unit,
    onStopVoice: () -> Unit
) {
    val showBar = voiceState.isListening || voiceState.isSpeaking ||
        automationState.isServiceConnected || automationState.isEmergencyStopped

    AnimatedVisibility(visible = showBar) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
            color = ObsidianElevated,
            border = BorderStroke(
                1.dp,
                when {
                    automationState.isEmergencyStopped -> CrimsonStop.copy(alpha = 0.7f)
                    voiceState.isListening -> HoloCyan
                    voiceState.isSpeaking -> ChampagneGold
                    else -> ObsidianBorder
                }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val dotColor = when {
                        automationState.isEmergencyStopped -> CrimsonStop
                        voiceState.isListening -> HoloCyan
                        voiceState.isSpeaking -> AmberThinking
                        automationState.isServiceConnected -> EmeraldReady
                        else -> ImperialGold
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val label = when {
                        voiceState.isListening -> "Mic Active • Listening (${voiceState.activeLanguage.nativeLabel})"
                        voiceState.isSpeaking -> "Speaking • Tap Stop to Interrupt"
                        automationState.isEmergencyStopped -> "Automation Paused by User"
                        automationState.isServiceConnected -> "Accessibility Active • ${automationState.currentStatusText}"
                        else -> "Jarvis Ready"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (voiceState.isListening || voiceState.isSpeaking) {
                    OutlinedButton(
                        onClick = onStopVoice,
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("interrupt_voice_button"),
                        border = BorderStroke(1.dp, ChampagneGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ChampagneGold)
                    ) {
                        Icon(
                            imageVector = if (voiceState.isSpeaking) Icons.Filled.VolumeUp else Icons.Filled.Mic,
                            contentDescription = "Interrupt Voice",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Interrupt", style = MaterialTheme.typography.labelSmall)
                    }
                } else if (automationState.isEmergencyStopped) {
                    OutlinedButton(
                        onClick = onResumeAutomation,
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("resume_automation_button"),
                        border = BorderStroke(1.dp, EmeraldReady),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldReady)
                    ) {
                        Text("Resume", style = MaterialTheme.typography.labelSmall)
                    }
                } else if (automationState.isServiceConnected) {
                    Button(
                        onClick = onStopAutomation,
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("stop_automation_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonStop,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.StopCircle,
                            contentDescription = "Stop Automation",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("STOP", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageSelectorRow(
    selected: AssistantLanguage,
    onSelect: (AssistantLanguage) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        AssistantLanguage.entries.forEach { lang ->
            val isSelected = lang == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(lang) },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("lang_chip_${lang.name.lowercase()}"),
                label = {
                    Text(
                        text = "${lang.nativeLabel} (${lang.label})",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GoldContainer,
                    selectedLabelColor = ChampagneGold,
                    containerColor = ObsidianCard,
                    labelColor = TextSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    selectedBorderColor = ImperialGold,
                    borderColor = ObsidianBorder
                )
            )
        }
    }
}

@Composable
fun CommandConfirmationDialog(
    command: PlannedCommand,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        titleContentColor = ChampagneGold,
        textContentColor = TextPrimary,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Action Authorization",
                tint = ImperialGold
            )
        },
        title = {
            Text("Authorize Jarvis Action", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Action: ${command.intentType} (${command.target})",
                    style = MaterialTheme.typography.labelMedium,
                    color = HoloCyan
                )
                Text(
                    text = command.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                if (command.payload.isNotBlank()) {
                    Surface(
                        color = ObsidianBlack,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Text(
                            text = command.payload,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_action_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ImperialGold,
                    contentColor = ObsidianBlack
                )
            ) {
                Text("Authorize & Run")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_action_button")
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
