package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.JarvisAiService
import com.example.ai.PlannedCommand
import com.example.ai.VideoProductionPlan
import com.example.ai.YouTubeMetadataPlan
import com.example.automation.AutomationLiveState
import com.example.automation.JarvisAccessibilityBridge
import com.example.automation.PhoneAutomationManager
import com.example.data.local.AssistantLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.JarvisRepository
import com.example.data.local.MemoryItemEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.UsageMetricEntity
import com.example.media.LocalPhotoProcessor
import com.example.media.LocalVideoRenderer
import com.example.media.PhotoAdjustments
import com.example.network.YouTubeAndTermuxClient
import com.example.voice.VoiceController
import com.example.voice.VoiceEngineState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "JarvisViewModel"

sealed interface AiResponseState {
    data object Idle : AiResponseState
    data object Loading : AiResponseState
    data class Streaming(val partialText: String) : AiResponseState
    data class Success(val text: String) : AiResponseState
    data class Error(val message: String) : AiResponseState
}

data class PhotoStudioState(
    val sourceBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val adjustments: PhotoAdjustments = PhotoAdjustments(),
    val isProcessingAi: Boolean = false,
    val lastSavedFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class VideoStudioState(
    val plan: VideoProductionPlan? = null,
    val isGeneratingPlan: Boolean = false,
    val isRenderingVideo: Boolean = false,
    val renderProgress: Float = 0f,
    val renderStatus: String = "",
    val renderedVideoFile: File? = null,
    val voiceoverWavFile: File? = null,
    val thumbnailFile: File? = null,
    val sceneImages: Map<Int, Bitmap> = emptyMap(),
    val errorMessage: String? = null
)

data class YouTubeStudioState(
    val metadata: YouTubeMetadataPlan? = null,
    val isGeneratingMeta: Boolean = false,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val selectedVideoFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class JarvisWorkspaceFile(
    val file: File,
    val category: String,
    val sizeBytes: Long,
    val lastModified: Long
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val db = JarvisDatabase.getInstance(appContext)
    private val repository = JarvisRepository(db.jarvisDao())
    private val settingsStore = SettingsDataStore(appContext)
    private val aiService = JarvisAiService()
    val voiceController = VoiceController(appContext)
    val automationManager = PhoneAutomationManager(appContext)
    private val networkClient = YouTubeAndTermuxClient()

    val preferences: StateFlow<JarvisPreferences> = settingsStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JarvisPreferences())

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryItemEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val usageMetrics: StateFlow<List<UsageMetricEntity>> = repository.usageMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceState: StateFlow<VoiceEngineState> = voiceController.state
    val automationState: StateFlow<AutomationLiveState> = JarvisAccessibilityBridge.state

    private val _aiState = MutableStateFlow<AiResponseState>(AiResponseState.Idle)
    val aiState: StateFlow<AiResponseState> = _aiState.asStateFlow()

    private val _pendingCommand = MutableStateFlow<PlannedCommand?>(null)
    val pendingCommand: StateFlow<PlannedCommand?> = _pendingCommand.asStateFlow()

    private val _whatsAppDraft = MutableStateFlow("")
    val whatsAppDraft: StateFlow<String> = _whatsAppDraft.asStateFlow()

    private val _whatsAppBusy = MutableStateFlow(false)
    val whatsAppBusy: StateFlow<Boolean> = _whatsAppBusy.asStateFlow()

    private val _photoState = MutableStateFlow(PhotoStudioState())
    val photoState: StateFlow<PhotoStudioState> = _photoState.asStateFlow()

    private val _videoState = MutableStateFlow(VideoStudioState())
    val videoState: StateFlow<VideoStudioState> = _videoState.asStateFlow()

    private val _youtubeState = MutableStateFlow(YouTubeStudioState())
    val youtubeState: StateFlow<YouTubeStudioState> = _youtubeState.asStateFlow()

    private val _workspaceFiles = MutableStateFlow<List<JarvisWorkspaceFile>>(emptyList())
    val workspaceFiles: StateFlow<List<JarvisWorkspaceFile>> = _workspaceFiles.asStateFlow()

    private val _termuxHealthMessage = MutableStateFlow<String?>(null)
    val termuxHealthMessage: StateFlow<String?> = _termuxHealthMessage.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        refreshWorkspaceFiles()
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun startVoiceListening() {
        val prefs = preferences.value
        voiceController.startListening(prefs.voiceLanguage) { transcript ->
            handleUserPrompt(
                text = transcript,
                speakReply = true,
                planActions = true,
                attachedImage = null
            )
        }
    }

    fun stopVoiceOrInterrupt() {
        voiceController.stopListening()
        voiceController.stopSpeaking()
    }

    fun sendChatMessage(
        text: String,
        attachedImageUri: Uri? = null,
        speakReply: Boolean = false
    ) {
        if (text.isBlank() && attachedImageUri == null) return
        viewModelScope.launch {
            val bitmap = attachedImageUri?.let { uri ->
                withContext(Dispatchers.IO) {
                    LocalPhotoProcessor.decodeSampledBitmap(appContext, uri, 1024)
                }
            }
            val promptText = text.ifBlank { "Analyze this image and describe how I can edit or use it." }
            handleUserPrompt(
                text = promptText,
                speakReply = speakReply,
                planActions = true,
                attachedImage = bitmap,
                attachmentUriString = attachedImageUri?.toString()
            )
        }
    }

    private fun handleUserPrompt(
        text: String,
        speakReply: Boolean,
        planActions: Boolean,
        attachedImage: Bitmap?,
        attachmentUriString: String? = null
    ) {
        viewModelScope.launch {
            val prefs = preferences.value
            val lang = prefs.voiceLanguage
            repository.addMessage(
                role = "user",
                text = text,
                languageCode = lang.code,
                attachmentUri = attachmentUriString
            )

            // Offline-first local command handling (zero cloud cost!)
            val localHandled = tryHandleOfflineCommand(text, lang, speakReply)
            if (localHandled) return@launch

            if (prefs.offlineFirstMode) {
                val offlineMsg = when (lang) {
                    AssistantLanguage.BENGALI -> "অফলাইন মোড চালু আছে। লোকাল কমান্ড ('Open WhatsApp', 'Open Settings') ব্যবহার করুন অথবা সেটিংস থেকে ক্লাউড AI চালু করুন।"
                    AssistantLanguage.HINDI -> "ऑफलाइन मोड चालू है। लोकल कमांड का उपयोग करें या सेटिंग्स से क्लाउड AI सक्षम करें।"
                    AssistantLanguage.ENGLISH -> "Offline-First Mode is enabled. Use local device commands or disable Offline-First in API Settings for cloud Gemini AI."
                }
                repository.addMessage("assistant", offlineMsg, lang.code, actionTag = "OFFLINE_MODE")
                _aiState.value = AiResponseState.Success(offlineMsg)
                if (speakReply) voiceController.speak(offlineMsg, lang, prefs.ttsSpeechRate)
                return@launch
            }

            _aiState.value = AiResponseState.Loading
            try {
                if (planActions && attachedImage == null && looksLikeActionCommand(text)) {
                    val approvedMemories = repository.getApprovedMemories()
                    val plan = aiService.planUserCommand(text, approvedMemories, lang)
                    repository.recordUsage(
                        operationType = "CLOUD_TEXT",
                        estimatedTokens = (text.length + plan.explanation.length) / 3 + 120,
                        estimatedCostUsd = 0.0002,
                        note = "Command Planner: ${plan.intentType}"
                    )
                    if (plan.intentType != "GENERAL_ANSWER") {
                        val reply = plan.spokenReply.ifBlank { plan.explanation }
                        repository.addMessage(
                            role = "assistant",
                            text = "${reply}\n\n[Planned Action: ${plan.intentType} -> ${plan.target}]",
                            languageCode = lang.code,
                            actionTag = plan.intentType
                        )
                        _aiState.value = AiResponseState.Success(reply)
                        if (speakReply) voiceController.speak(reply, lang, prefs.ttsSpeechRate)

                        if (plan.requiresConfirmation && prefs.requireConfirmation) {
                            _pendingCommand.value = plan
                        } else {
                            executePlannedCommand(plan)
                        }
                        return@launch
                    }
                }

                val history = repository.getRecentMessages(10)
                val memoriesList = repository.getApprovedMemories()
                val fullReply = aiService.streamConversationReply(
                    userMessage = text,
                    history = history.dropLast(1),
                    memories = memoriesList,
                    language = lang,
                    attachedImage = attachedImage,
                    onPartialText = { partial ->
                        _aiState.value = AiResponseState.Streaming(partial)
                    }
                )
                repository.addMessage("assistant", fullReply, lang.code)
                repository.recordUsage(
                    operationType = "CLOUD_TEXT",
                    estimatedTokens = (text.length + fullReply.length) / 3 + 150,
                    estimatedCostUsd = 0.0003,
                    note = "Multilingual Chat"
                )
                _aiState.value = AiResponseState.Success(fullReply)
                if (speakReply) {
                    voiceController.speak(fullReply, lang, prefs.ttsSpeechRate)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI timed out", e)
                _aiState.value = AiResponseState.Error("Request timed out. Check your internet connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                _aiState.value = AiResponseState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    private suspend fun tryHandleOfflineCommand(
        text: String,
        lang: AssistantLanguage,
        speakReply: Boolean
    ): Boolean {
        val lower = text.lowercase().trim()
        if (lower == "stop" || lower == "stop automation" || lower.contains("থামো") || lower.contains("রুখো")) {
            JarvisAccessibilityBridge.emergencyStop()
            val msg = "Automation stopped immediately."
            repository.addMessage("assistant", msg, lang.code, actionTag = "EMERGENCY_STOP")
            repository.recordUsage("LOCAL_AUTOMATION", note = "Emergency stop")
            _aiState.value = AiResponseState.Success(msg)
            return true
        }
        if (lower.startsWith("open whatsapp") || lower == "whatsapp" || lower.contains("হোয়াটসঅ্যাপ খোল")) {
            _pendingCommand.value = PlannedCommand(
                intentType = "OPEN_APP",
                target = "whatsapp",
                payload = "",
                requiresConfirmation = preferences.value.requireConfirmation,
                explanation = "Open WhatsApp on your device.",
                spokenReply = if (lang == AssistantLanguage.BENGALI) "হোয়াটসঅ্যাপ খুলছি। অনুমতি নিশ্চিত করুন।" else "Ready to open WhatsApp. Confirm to proceed."
            )
            if (!preferences.value.requireConfirmation) executePlannedCommand(_pendingCommand.value!!)
            repository.recordUsage("LOCAL_AUTOMATION", note = "Offline intent: Open WhatsApp")
            return true
        }
        if (lower.startsWith("open settings") || lower.contains("সেটিংস খোল")) {
            automationManager.openAndroidSettings("main")
            val msg = "Opened Android Settings locally."
            repository.addMessage("assistant", msg, lang.code, actionTag = "OPEN_SETTINGS")
            repository.recordUsage("LOCAL_AUTOMATION", note = "Offline intent: Settings")
            _aiState.value = AiResponseState.Success(msg)
            if (speakReply) voiceController.speak(msg, lang)
            return true
        }
        return false
    }

    private fun looksLikeActionCommand(text: String): Boolean {
        val lower = text.lowercase()
        val keywords = listOf(
            "open ", "whatsapp", "youtube", "video", "edit ", "photo", "thumbnail",
            "remember", "save memory", "read screen", "settings", "embroidery",
            "খোল", "ভিডিও", "ছবি", "থাম্বনেইল", "মনে রাখ", "मेमोरी", "खोलो", "वीडियो"
        )
        return keywords.any { it in lower }
    }

    fun confirmPendingCommand(onNavigateRoute: (String) -> Unit) {
        val cmd = _pendingCommand.value ?: return
        _pendingCommand.value = null
        executePlannedCommand(cmd, onNavigateRoute)
    }

    fun dismissPendingCommand() {
        _pendingCommand.value = null
    }

    private fun executePlannedCommand(
        cmd: PlannedCommand,
        onNavigateRoute: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            when (cmd.intentType) {
                "OPEN_APP" -> {
                    val res = automationManager.launchAppByName(cmd.target)
                    _bannerMessage.value = res.getOrElse { it.message ?: "Failed to open app" }
                }
                "OPEN_SETTINGS" -> {
                    automationManager.openAndroidSettings(cmd.target)
                    _bannerMessage.value = "Opened Android Settings (${cmd.target})"
                }
                "READ_SCREEN" -> {
                    val lines = JarvisAccessibilityBridge.readCurrentScreenSafely()
                    _bannerMessage.value = if (lines.isEmpty()) {
                        "No screen content captured. Enable Jarvis Accessibility Service first."
                    } else {
                        "Captured ${lines.size} visible items safely."
                    }
                }
                "DRAFT_WHATSAPP" -> {
                    _whatsAppDraft.value = cmd.payload
                    onNavigateRoute?.invoke("whatsapp")
                }
                "CREATE_VIDEO" -> {
                    onNavigateRoute?.invoke("video")
                    generateVideoPlan(cmd.payload.ifBlank { cmd.target }, isShorts = true)
                }
                "EDIT_PHOTO" -> {
                    onNavigateRoute?.invoke("photo")
                    _bannerMessage.value = "Loaded instruction: ${cmd.payload}"
                }
                "CREATE_THUMBNAIL" -> {
                    onNavigateRoute?.invoke("youtube")
                    generateYouTubeMetadata(cmd.payload.ifBlank { cmd.target })
                }
                "SAVE_MEMORY" -> {
                    repository.saveMemory("FACT", cmd.target.ifBlank { "Saved Note" }, cmd.payload)
                    _bannerMessage.value = "Saved to local SQLite memory."
                }
                else -> Unit
            }
        }
    }

    // --- Automation Controls ---
    fun emergencyStopAutomation() {
        JarvisAccessibilityBridge.emergencyStop()
        _bannerMessage.value = "Automation stopped immediately."
    }

    fun resumeAutomation() {
        JarvisAccessibilityBridge.resumeAutomation()
        _bannerMessage.value = "Automation resumed."
    }

    fun readVisibleScreen() {
        val lines = JarvisAccessibilityBridge.readCurrentScreenSafely()
        viewModelScope.launch {
            repository.recordUsage("LOCAL_AUTOMATION", note = "Screen read (${lines.size} items)")
        }
        if (lines.isEmpty()) {
            _bannerMessage.value = "Enable Jarvis Accessibility Service in Permission Manager to read visible non-sensitive text."
        }
    }

    fun tapTextOnScreen(text: String) {
        val ok = JarvisAccessibilityBridge.clickNodeByText(text)
        _bannerMessage.value = if (ok) "Tapped '$text'" else "Could not find clickable node '$text' on active screen."
    }

    fun typeInFocusedInput(text: String) {
        val ok = JarvisAccessibilityBridge.enterTextInFocusedField(text)
        _bannerMessage.value = if (ok) "Entered text safely" else "No focused non-password input field active."
    }

    // --- WhatsApp Assistant ---
    fun updateWhatsAppDraft(text: String) {
        _whatsAppDraft.value = text
    }

    fun draftWhatsAppReplyWithAi(incomingContext: String, userGoal: String) {
        viewModelScope.launch {
            _whatsAppBusy.value = true
            try {
                val lang = preferences.value.voiceLanguage
                val prompt = """
                    Draft a polite, natural WhatsApp reply in ${lang.label} (${lang.nativeLabel}).
                    Incoming message context: "${incomingContext.ifBlank { "General greeting" }}"
                    User's intent: "$userGoal"
                    Output ONLY the ready-to-send message text without quotes or extra commentary.
                """.trimIndent()
                val reply = aiService.streamConversationReply(
                    userMessage = prompt,
                    history = emptyList(),
                    memories = repository.getApprovedMemories(),
                    language = lang,
                    onPartialText = { _whatsAppDraft.value = it }
                )
                _whatsAppDraft.value = reply.trim()
                repository.recordUsage("CLOUD_TEXT", estimatedTokens = 180, estimatedCostUsd = 0.0001, note = "WhatsApp Reply Draft")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _bannerMessage.value = "Draft error: ${e.localizedMessage}"
            } finally {
                _whatsAppBusy.value = false
            }
        }
    }

    fun sendAuthorizedWhatsAppDraft(phoneDigits: String) {
        val msg = _whatsAppDraft.value.trim()
        if (msg.isBlank()) return
        val res = automationManager.shareTextToWhatsApp(msg, phoneDigits)
        _bannerMessage.value = res.getOrElse { it.message }
    }

    fun shareMediaToWhatsApp(uri: Uri, mimeType: String) {
        val res = automationManager.shareMediaUriToWhatsApp(uri, mimeType, _whatsAppDraft.value)
        _bannerMessage.value = res.getOrElse { it.message }
    }

    // --- Photo Editing Studio ---
    fun loadPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                LocalPhotoProcessor.decodeSampledBitmap(appContext, uri, 1440)
            }
            if (bmp != null) {
                _photoState.value = PhotoStudioState(
                    sourceBitmap = bmp,
                    previewBitmap = bmp,
                    adjustments = PhotoAdjustments(),
                    statusMessage = "Photo loaded (${bmp.width}x${bmp.height}) for local editing"
                )
            } else {
                _photoState.value = _photoState.value.copy(errorMessage = "Could not decode selected photo.")
            }
        }
    }

    fun updatePhotoAdjustments(adjustments: PhotoAdjustments) {
        val src = _photoState.value.sourceBitmap ?: return
        viewModelScope.launch {
            val edited = withContext(Dispatchers.Default) {
                LocalPhotoProcessor.applyAdjustments(src, adjustments)
            }
            _photoState.value = _photoState.value.copy(
                previewBitmap = edited,
                adjustments = adjustments,
                errorMessage = null
            )
            repository.recordUsage("LOCAL_FILTER", note = "Offline ColorMatrix adjustment")
        }
    }

    fun applyAiPhotoEdit(instruction: String) {
        val src = _photoState.value.previewBitmap ?: _photoState.value.sourceBitmap
        viewModelScope.launch {
            _photoState.value = _photoState.value.copy(isProcessingAi = true, errorMessage = null)
            try {
                val prepared = src?.let { LocalPhotoProcessor.downscaleForAi(it, 1024) }
                val resultBmp = aiService.editOrGenerateImageWithAi(prepared, instruction)
                _photoState.value = _photoState.value.copy(
                    sourceBitmap = resultBmp,
                    previewBitmap = resultBmp,
                    adjustments = PhotoAdjustments(),
                    isProcessingAi = false,
                    statusMessage = "AI Studio edit complete (faces & clothing details preserved)"
                )
                repository.recordUsage("CLOUD_IMAGE", estimatedTokens = 1200, estimatedCostUsd = 0.039, note = "AI Photo Edit")
                repository.saveProject(
                    title = "Photo Edit: ${instruction.take(36)}",
                    category = "PHOTO",
                    status = "COMPLETED",
                    details = instruction
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image edit failed", e)
                _photoState.value = _photoState.value.copy(
                    isProcessingAi = false,
                    errorMessage = e.localizedMessage ?: "AI image edit failed."
                )
            }
        }
    }

    fun saveCurrentPhotoToGallery() {
        val bmp = _photoState.value.previewBitmap ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                LocalPhotoProcessor.saveBitmapToGalleryAndWorkspace(appContext, bmp)
            }
            res.onSuccess { file ->
                _photoState.value = _photoState.value.copy(
                    lastSavedFile = file,
                    statusMessage = "Saved to Pictures/JarvisAI (${file.name})"
                )
                refreshWorkspaceFiles()
            }.onFailure { err ->
                _photoState.value = _photoState.value.copy(errorMessage = err.localizedMessage)
            }
        }
    }

    // --- Video Creator ---
    fun generateVideoPlan(topic: String, isShorts: Boolean) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _videoState.value = _videoState.value.copy(isGeneratingPlan = true, errorMessage = null)
            try {
                val plan = aiService.generateVideoPlan(topic, isShorts, preferences.value.voiceLanguage)
                _videoState.value = _videoState.value.copy(
                    plan = plan,
                    isGeneratingPlan = false
                )
                repository.recordUsage("CLOUD_TEXT", estimatedTokens = 950, estimatedCostUsd = 0.0005, note = "Video Script & Storyboard")
                repository.saveProject(
                    title = plan.title,
                    category = "VIDEO",
                    status = "IN_PROGRESS",
                    details = "${plan.scenes.size} scenes • ${plan.format}"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _videoState.value = _videoState.value.copy(
                    isGeneratingPlan = false,
                    errorMessage = e.localizedMessage ?: "Failed to create video plan."
                )
            }
        }
    }

    fun attachScenePhoto(sceneNumber: Int, uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                LocalPhotoProcessor.decodeSampledBitmap(appContext, uri, 1280)
            }
            if (bmp != null) {
                val updated = _videoState.value.sceneImages.toMutableMap()
                updated[sceneNumber] = bmp
                _videoState.value = _videoState.value.copy(sceneImages = updated)
            }
        }
    }

    fun renderLocalVideoAndAssets() {
        val plan = _videoState.value.plan ?: return
        viewModelScope.launch {
            _videoState.value = _videoState.value.copy(
                isRenderingVideo = true,
                renderProgress = 0.05f,
                renderStatus = "Synthesizing voiceover & rendering MP4...",
                errorMessage = null
            )

            // 1. Synthesize local TTS voiceover WAV (free offline)
            val audioDir = File(appContext.filesDir, "exports/audio").apply { mkdirs() }
            val wavFile = File(audioDir, "voiceover_${System.currentTimeMillis()}.wav")
            voiceController.synthesizeToWav(
                text = plan.script,
                language = preferences.value.voiceLanguage,
                outputFile = wavFile
            ) { ok ->
                if (ok) {
                    _videoState.value = _videoState.value.copy(voiceoverWavFile = wavFile)
                }
            }

            // 2. Render MP4 locally with MediaCodec + MediaMuxer
            val videoRes = LocalVideoRenderer.renderVideoMp4(
                context = appContext,
                plan = plan,
                sceneImages = _videoState.value.sceneImages
            ) { progress, label ->
                _videoState.value = _videoState.value.copy(renderProgress = progress, renderStatus = label)
            }

            // 3. Generate YouTube Thumbnail PNG locally
            val thumbRes = withContext(Dispatchers.IO) {
                LocalVideoRenderer.generateYouTubeThumbnail(
                    context = appContext,
                    headline = plan.title.take(40),
                    subtitle = plan.hashtags.take(3).joinToString(" "),
                    backgroundBitmap = _videoState.value.sceneImages[1]
                )
            }

            videoRes.onSuccess { mp4File ->
                val thumbFile = thumbRes.getOrNull()
                _videoState.value = _videoState.value.copy(
                    isRenderingVideo = false,
                    renderProgress = 1f,
                    renderStatus = "Exported to Movies/JarvisAI/${mp4File.name}",
                    renderedVideoFile = mp4File,
                    thumbnailFile = thumbFile
                )
                _youtubeState.value = _youtubeState.value.copy(selectedVideoFile = mp4File)
                repository.recordUsage("LOCAL_FILTER", note = "Local MP4 & Thumbnail Render")
                repository.saveProject(
                    title = plan.title,
                    category = "VIDEO",
                    status = "COMPLETED",
                    details = "Exported MP4 (${mp4File.length() / 1024} KB)",
                    outputPath = mp4File.absolutePath
                )
                refreshWorkspaceFiles()
            }.onFailure { err ->
                _videoState.value = _videoState.value.copy(
                    isRenderingVideo = false,
                    errorMessage = err.localizedMessage ?: "MP4 render failed"
                )
            }
        }
    }

    // --- YouTube Studio ---
    fun generateYouTubeMetadata(topic: String) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _youtubeState.value = _youtubeState.value.copy(isGeneratingMeta = true, errorMessage = null)
            try {
                val meta = aiService.generateYouTubeMetadata(topic, preferences.value.voiceLanguage)
                _youtubeState.value = _youtubeState.value.copy(
                    metadata = meta,
                    isGeneratingMeta = false
                )
                repository.recordUsage("CLOUD_TEXT", estimatedTokens = 450, estimatedCostUsd = 0.0002, note = "YouTube SEO Metadata")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _youtubeState.value = _youtubeState.value.copy(
                    isGeneratingMeta = false,
                    errorMessage = e.localizedMessage
                )
            }
        }
    }

    fun selectVideoFileForYouTube(file: File) {
        _youtubeState.value = _youtubeState.value.copy(selectedVideoFile = file)
    }

    fun uploadVideoToYouTubeApi(
        privacyStatus: String,
        publishAtIsoUtc: String?
    ) {
        val file = _youtubeState.value.selectedVideoFile ?: _videoState.value.renderedVideoFile
        val meta = _youtubeState.value.metadata
        if (file == null || !file.exists()) {
            _youtubeState.value = _youtubeState.value.copy(errorMessage = "Render or select an MP4 video first.")
            return
        }
        val token = preferences.value.youtubeAccessToken
        viewModelScope.launch {
            _youtubeState.value = _youtubeState.value.copy(isUploading = true, uploadProgress = 0.1f, errorMessage = null)
            val res = networkClient.uploadVideoToYouTubeResumable(
                oauthAccessToken = token,
                videoFile = file,
                title = meta?.title ?: file.nameWithoutExtension,
                description = meta?.description ?: "Created with Jarvis AI Studio",
                hashtags = meta?.hashtags ?: listOf("#JarvisAI"),
                privacyStatus = privacyStatus,
                publishAtIsoUtc = publishAtIsoUtc,
                onProgress = { p -> _youtubeState.value = _youtubeState.value.copy(uploadProgress = p) }
            )
            res.onSuccess { msg ->
                _youtubeState.value = _youtubeState.value.copy(
                    isUploading = false,
                    uploadProgress = 1f,
                    statusMessage = msg
                )
            }.onFailure { err ->
                _youtubeState.value = _youtubeState.value.copy(
                    isUploading = false,
                    errorMessage = err.localizedMessage
                )
            }
        }
    }

    fun openSelectedVideoInYouTubeApp() {
        val file = _youtubeState.value.selectedVideoFile ?: _videoState.value.renderedVideoFile
        if (file == null || !file.exists()) {
            _youtubeState.value = _youtubeState.value.copy(errorMessage = "Render or select an MP4 video first.")
            return
        }
        val meta = _youtubeState.value.metadata
        val res = automationManager.shareFileToYouTubeOrChooser(
            file = file,
            mimeType = "video/mp4",
            title = meta?.title ?: file.nameWithoutExtension,
            description = meta?.description.orEmpty()
        )
        _youtubeState.value = _youtubeState.value.copy(statusMessage = res.getOrElse { it.message })
    }

    // --- File Manager ---
    fun refreshWorkspaceFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val root = File(appContext.filesDir, "exports")
            val collected = mutableListOf<JarvisWorkspaceFile>()
            listOf("photos" to "Photo", "videos" to "Video", "thumbnails" to "Thumbnail", "audio" to "Voiceover").forEach { (sub, label) ->
                val dir = File(root, sub)
                dir.listFiles()?.forEach { f ->
                    if (f.isFile) {
                        collected.add(JarvisWorkspaceFile(f, label, f.length(), f.lastModified()))
                    }
                }
            }
            _workspaceFiles.value = collected.sortedByDescending { it.lastModified }
        }
    }

    fun deleteWorkspaceFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            file.delete()
            refreshWorkspaceFiles()
        }
    }

    // --- Memory & Settings ---
    fun addManualMemory(category: String, title: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            repository.saveMemory(category, title.trim(), content.trim())
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch { repository.deleteProject(id) }
    }

    fun clearAllChatHistory() {
        viewModelScope.launch { repository.clearChatHistory() }
    }

    fun setVoiceLanguage(language: AssistantLanguage) {
        viewModelScope.launch {
            settingsStore.setVoiceLanguage(language)
            voiceController.applyLanguage(language, preferences.value.ttsSpeechRate)
        }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch {
            settingsStore.setTtsSpeechRate(rate)
            voiceController.applyLanguage(preferences.value.voiceLanguage, rate)
        }
    }

    fun setOfflineFirstMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setOfflineFirstMode(enabled) }
    }

    fun setRequireConfirmation(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setRequireConfirmation(enabled) }
    }

    fun setTermuxServerUrl(url: String) {
        viewModelScope.launch { settingsStore.setTermuxServerUrl(url) }
    }

    fun testTermuxConnection() {
        viewModelScope.launch {
            _termuxHealthMessage.value = "Checking ${preferences.value.termuxServerUrl}..."
            val res = networkClient.pingTermuxServer(preferences.value.termuxServerUrl)
            _termuxHealthMessage.value = res.getOrElse {
                "Not reachable (${it.localizedMessage}). Start Python server in Termux to connect."
            }
        }
    }

    fun saveYouTubeOAuthSession(token: String, channelName: String) {
        viewModelScope.launch { settingsStore.setYouTubeOAuthSession(token, channelName) }
    }

    fun clearYouTubeSession() {
        viewModelScope.launch { settingsStore.clearYouTubeSession() }
    }

    fun clearUsageStats() {
        viewModelScope.launch { repository.clearUsageMetrics() }
    }

    override fun onCleared() {
        voiceController.release()
        super.onCleared()
    }
}
