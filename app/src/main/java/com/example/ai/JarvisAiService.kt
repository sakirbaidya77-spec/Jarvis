package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.AssistantLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryItemEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JarvisAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class PlannedCommand(
    val intentType: String, // OPEN_APP, OPEN_SETTINGS, DRAFT_WHATSAPP, CREATE_VIDEO, EDIT_PHOTO, CREATE_THUMBNAIL, SAVE_MEMORY, READ_SCREEN, GENERAL_ANSWER
    val target: String,
    val payload: String,
    val requiresConfirmation: Boolean,
    val explanation: String,
    val spokenReply: String
)

data class VideoScenePlan(
    val sceneNumber: Int,
    val durationSec: Int,
    val visualPrompt: String,
    val narration: String,
    val subtitle: String
)

data class VideoProductionPlan(
    val title: String,
    val format: String, // "SHORTS_9_16" or "STANDARD_16_9"
    val script: String,
    val thumbnailPrompt: String,
    val hashtags: List<String>,
    val scenes: List<VideoScenePlan>
)

data class YouTubeMetadataPlan(
    val title: String,
    val description: String,
    val hashtags: List<String>,
    val thumbnailHeadline: String
)

class JarvisAiService {

    private fun buildSystemPrompt(memories: List<MemoryItemEntity>, language: AssistantLanguage): String {
        val memSummary = if (memories.isEmpty()) {
            "No saved user memories yet."
        } else {
            memories.joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
        }
        return """
            You are JARVIS AI, a personal Android AI agent designed for Sakir.
            Capabilities: multilingual live voice assistant (Bengali, Hindi, English), phone automation planner, WhatsApp reply drafter, AI photo studio, AI video creator, YouTube Studio assistant, and local memory manager.
            Active preferred language: ${language.label} (${language.nativeLabel}). Respond naturally in the user's language (Bengali, Hindi, or English) unless they ask for another language.
            Keep voice responses concise, warm, clear, and practical.
            Never claim to bypass Android security, passwords, or biometric locks. Always respect user confirmation for sensitive actions, public posting, or deletion.
            User-approved memories & ongoing projects:
            $memSummary
        """.trimIndent()
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "intentType" to Schema.enumeration(
                values = listOf(
                    "OPEN_APP",
                    "OPEN_SETTINGS",
                    "DRAFT_WHATSAPP",
                    "CREATE_VIDEO",
                    "EDIT_PHOTO",
                    "CREATE_THUMBNAIL",
                    "SAVE_MEMORY",
                    "READ_SCREEN",
                    "GENERAL_ANSWER"
                ),
                description = "Classified intent for Jarvis Android execution"
            ),
            "target" to Schema.string(description = "App name, settings page, contact name, or topic"),
            "payload" to Schema.string(description = "Draft text, video topic, photo edit instruction, or memory value"),
            "requiresConfirmation" to Schema.boolean(description = "True for messaging, public uploads, deletions, or automation"),
            "explanation" to Schema.string(description = "Clear explanation of planned steps in user's language"),
            "spokenReply" to Schema.string(description = "Natural concise reply to speak aloud in user's language")
        )
    )

    private fun commandConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = commandSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val videoPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Compelling video title"),
            "script" to Schema.string(description = "Full narration script"),
            "thumbnailPrompt" to Schema.string(description = "Visual concept for YouTube thumbnail"),
            "hashtags" to Schema.array(items = Schema.string(), description = "5 to 8 relevant hashtags"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(),
                        "durationSec" to Schema.integer(),
                        "visualPrompt" to Schema.string(),
                        "narration" to Schema.string(),
                        "subtitle" to Schema.string()
                    )
                ),
                description = "4 to 6 sequential storyboard scenes"
            )
        )
    )

    private fun videoConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = videoPlanSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val youtubeSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "High CTR YouTube title under 95 chars"),
            "description" to Schema.string(description = "Structured YouTube description"),
            "hashtags" to Schema.array(items = Schema.string()),
            "thumbnailHeadline" to Schema.string(description = "Short 2-4 word bold thumbnail text")
        )
    )

    private fun youtubeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = youtubeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamConversationReply(
        userMessage: String,
        history: List<ChatMessageEntity>,
        memories: List<MemoryItemEntity>,
        language: AssistantLanguage,
        attachedImage: Bitmap? = null,
        onPartialText: (String) -> Unit
    ): String {
        val sysPrompt = buildSystemPrompt(memories, language)
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysPrompt)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysPrompt)

        val chatHistory: List<Content> = history.takeLast(10).map { msg ->
            val role = if (msg.role == "user") "user" else "model"
            content(role) { text(msg.text) }
        }

        val userContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userMessage)
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString().ifBlank {
                throw IllegalStateException("Model returned an empty response.")
            }
        }
    }

    suspend fun planUserCommand(
        commandText: String,
        memories: List<MemoryItemEntity>,
        language: AssistantLanguage
    ): PlannedCommand {
        val sysPrompt = buildSystemPrompt(memories, language)
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = commandConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(sysPrompt) }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = commandConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(sysPrompt) }
        )

        val prompt = """
            Analyze this user command (may be Bengali, Hindi, or English) and classify it into an Android Jarvis action plan:
            "$commandText"
        """.trimIndent()

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonStr)
        return PlannedCommand(
            intentType = json.optString("intentType", "GENERAL_ANSWER"),
            target = json.optString("target", ""),
            payload = json.optString("payload", ""),
            requiresConfirmation = json.optBoolean("requiresConfirmation", true),
            explanation = json.optString("explanation", ""),
            spokenReply = json.optString("spokenReply", "")
        )
    }

    suspend fun generateVideoPlan(
        topic: String,
        isShorts: Boolean,
        language: AssistantLanguage
    ): VideoProductionPlan {
        val formatLabel = if (isShorts) "YouTube Shorts (9:16 vertical, ~45 seconds)" else "Standard YouTube Video (16:9 widescreen, ~90 seconds)"
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = videoConfig(ThinkingLevel.LOW)
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = videoConfig(ThinkingLevel.MINIMAL)
        )
        val prompt = """
            Create a complete production plan for a $formatLabel about:
            "$topic"
            Language for script, narration, and subtitles: ${language.label} (${language.nativeLabel}).
            Provide 4 to 5 concise, vivid storyboard scenes with short subtitle lines suitable for burning onto video frames.
        """.trimIndent()

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(jsonStr)
        val hashtagsJson = json.optJSONArray("hashtags")
        val hashtags = buildList {
            if (hashtagsJson != null) {
                for (i in 0 until hashtagsJson.length()) {
                    add(hashtagsJson.optString(i))
                }
            }
        }
        val scenesJson = json.optJSONArray("scenes")
        val scenes = buildList {
            if (scenesJson != null) {
                for (i in 0 until scenesJson.length()) {
                    val item = scenesJson.getJSONObject(i)
                    add(
                        VideoScenePlan(
                            sceneNumber = item.optInt("sceneNumber", i + 1),
                            durationSec = item.optInt("durationSec", 6).coerceIn(3, 15),
                            visualPrompt = item.optString("visualPrompt", ""),
                            narration = item.optString("narration", ""),
                            subtitle = item.optString("subtitle", "")
                        )
                    )
                }
            }
        }

        return VideoProductionPlan(
            title = json.optString("title", topic),
            format = if (isShorts) "SHORTS_9_16" else "STANDARD_16_9",
            script = json.optString("script", ""),
            thumbnailPrompt = json.optString("thumbnailPrompt", ""),
            hashtags = hashtags,
            scenes = scenes
        )
    }

    suspend fun generateYouTubeMetadata(
        topicOrSummary: String,
        language: AssistantLanguage
    ): YouTubeMetadataPlan {
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = youtubeConfig(ThinkingLevel.LOW)
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = youtubeConfig(ThinkingLevel.MINIMAL)
        )
        val prompt = """
            Create YouTube publishing metadata in ${language.label} (${language.nativeLabel}) for this video:
            "$topicOrSummary"
        """.trimIndent()

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonStr)
        val tagsArr = json.optJSONArray("hashtags")
        val tags = buildList {
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    add(tagsArr.optString(i))
                }
            }
        }
        return YouTubeMetadataPlan(
            title = json.optString("title", topicOrSummary),
            description = json.optString("description", ""),
            hashtags = tags,
            thumbnailHeadline = json.optString("thumbnailHeadline", "WATCH NOW")
        )
    }

    suspend fun editOrGenerateImageWithAi(
        inputBitmap: Bitmap?,
        instruction: String
    ): Bitmap {
        val safetyInstruction = if (inputBitmap != null) {
            "Edit this photograph strictly according to the instruction: $instruction. " +
                "CRITICAL: Preserve the original person's face, skin tone, facial features, and fine clothing/embroidery details unless explicitly instructed to alter them."
        } else {
            instruction
        }

        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            if (inputBitmap != null) {
                primaryImageModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(safetyInstruction)
                    }
                )
            } else {
                primaryImageModel.generateContent(safetyInstruction)
            }
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image ?: throw IllegalStateException("No image was returned by the model.")
    }
}
