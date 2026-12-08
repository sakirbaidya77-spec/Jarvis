package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.ai.VideoProductionPlan
import com.example.ai.VideoScenePlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object LocalVideoRenderer {

    suspend fun renderVideoMp4(
        context: Context,
        plan: VideoProductionPlan,
        sceneImages: Map<Int, Bitmap> = emptyMap(),
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        try {
            val isShorts = plan.format == "SHORTS_9_16"
            val width = if (isShorts) 720 else 1280
            val height = if (isShorts) 1280 else 720
            val fps = 15

            val outDir = File(context.filesDir, "exports/videos").apply { mkdirs() }
            val fileName = "jarvis_${if (isShorts) "shorts" else "video"}_${System.currentTimeMillis()}.mp4"
            val outFile = File(outDir, fileName)

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, if (isShorts) 2_200_000 else 3_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false

            val scenes = plan.scenes.ifEmpty {
                listOf(
                    VideoScenePlan(
                        sceneNumber = 1,
                        durationSec = 4,
                        visualPrompt = plan.title,
                        narration = plan.script,
                        subtitle = plan.title
                    )
                )
            }

            val totalFrames = scenes.sumOf { it.durationSec.coerceIn(2, 12) * fps }
            var frameIndex = 0
            val bufferInfo = MediaCodec.BufferInfo()

            for (scene in scenes) {
                val sceneFrames = scene.durationSec.coerceIn(2, 12) * fps
                val bgBitmap = sceneImages[scene.sceneNumber]

                for (f in 0 until sceneFrames) {
                    val progressWithinScene = f.toFloat() / sceneFrames.coerceAtLeast(1)
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawSceneFrame(
                            canvas = canvas,
                            width = width,
                            height = height,
                            title = plan.title,
                            scene = scene,
                            bgBitmap = bgBitmap,
                            animProgress = progressWithinScene
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }

                    drainEncoder(codec, muxer, bufferInfo, endOfStream = false) { newTrack, started ->
                        trackIndex = newTrack
                        muxerStarted = started
                    }.let { updated ->
                        trackIndex = updated.first
                        muxerStarted = updated.second
                    }

                    frameIndex++
                    if (frameIndex % 5 == 0 || frameIndex == totalFrames) {
                        onProgress(
                            frameIndex.toFloat() / totalFrames.coerceAtLeast(1),
                            "Rendering scene ${scene.sceneNumber}/${scenes.size}..."
                        )
                    }
                }
            }

            codec.signalEndOfInputStream()
            drainEncoder(
                codec = codec,
                muxer = muxer,
                bufferInfo = bufferInfo,
                endOfStream = true,
                initialTrackIndex = trackIndex,
                initialMuxerStarted = muxerStarted
            ) { _, _ -> }

            // Also publish copy to Movies/JarvisAI on Android 10+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/JarvisAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                    resolver.openOutputStream(uri)?.use { os ->
                        outFile.inputStream().use { it.copyTo(os) }
                    }
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }

            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        initialTrackIndex: Int = -1,
        initialMuxerStarted: Boolean = false,
        onTrackChange: (Int, Boolean) -> Unit
    ): Pair<Int, Boolean> {
        var trackIndex = initialTrackIndex
        var muxerStarted = initialMuxerStarted
        while (true) {
            val status = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
            if (status == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
            } else if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!muxerStarted) {
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                    onTrackChange(trackIndex, true)
                }
            } else if (status >= 0) {
                val encodedData = codec.getOutputBuffer(status)
                if (encodedData != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted) {
                    encodedData.position(bufferInfo.offset)
                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                    muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                }
                codec.releaseOutputBuffer(status, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
        return trackIndex to muxerStarted
    }

    private fun drawSceneFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        title: String,
        scene: VideoScenePlan,
        bgBitmap: Bitmap?,
        animProgress: Float
    ) {
        if (bgBitmap != null) {
            val srcRect = Rect(0, 0, bgBitmap.width, bgBitmap.height)
            val dstRect = Rect(0, 0, width, height)
            canvas.drawBitmap(bgBitmap, srcRect, dstRect, null)
            val overlay = Paint().apply {
                color = Color.argb(135, 6, 8, 14)
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlay)
        } else {
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    width.toFloat(),
                    height.toFloat(),
                    intArrayOf(Color.rgb(8, 12, 22), Color.rgb(22, 30, 48), Color.rgb(12, 16, 26)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        }

        // Gold HUD border & progress bar
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(212, 175, 55)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(24f, 24f, width - 24f, height - 24f, goldPaint)

        val barPaint = Paint().apply { color = Color.rgb(245, 208, 97) }
        canvas.drawRect(24f, 24f, 24f + (width - 48f) * animProgress, 34f, barPaint)

        // Header badge
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(56, 189, 248)
            textSize = (width * 0.032f).coerceAtLeast(24f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("JARVIS STUDIO • SCENE ${scene.sceneNumber}", 52f, 92f, headerPaint)

        // Title / visual prompt
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 208, 97)
            textSize = (width * 0.046f).coerceAtLeast(32f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawMultilineText(canvas, title, titlePaint, width - 104, 52f, height * 0.16f)

        // Burned-in Subtitle Card at bottom
        val subtitleBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 10, 14, 24)
        }
        val boxTop = height * 0.68f
        canvas.drawRoundRect(44f, boxTop, width - 44f, height - 56f, 24f, 24f, subtitleBoxPaint)

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (width * 0.042f).coerceAtLeast(28f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitleText = scene.subtitle.ifBlank { scene.narration }
        drawMultilineText(canvas, subtitleText, subPaint, width - 136, 68f, boxTop + 36f)
    }

    private fun drawMultilineText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        maxWidth: Int,
        x: Float,
        y: Float
    ) {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, maxWidth.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    fun generateYouTubeThumbnail(
        context: Context,
        headline: String,
        subtitle: String,
        backgroundBitmap: Bitmap? = null
    ): Result<File> {
        return try {
            val w = 1280
            val h = 720
            val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)

            if (backgroundBitmap != null) {
                canvas.drawBitmap(backgroundBitmap, null, Rect(0, 0, w, h), null)
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { color = Color.argb(145, 7, 10, 18) })
            } else {
                val bg = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        intArrayOf(Color.rgb(9, 13, 24), Color.rgb(34, 26, 8), Color.rgb(10, 18, 32)),
                        null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
            }

            val goldBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(212, 175, 55)
                style = Paint.Style.STROKE
                strokeWidth = 14f
            }
            canvas.drawRect(18f, 18f, w - 18f, h - 18f, goldBorder)

            val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 208, 97)
                textSize = 76f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawMultilineText(canvas, headline.uppercase(), headlinePaint, w - 140, 70f, 170f)

            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 40f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            drawMultilineText(canvas, subtitle, subPaint, w - 140, 70f, 470f)

            val dir = File(context.filesDir, "exports/thumbnails").apply { mkdirs() }
            val file = File(dir, "jarvis_thumb_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { outBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildTermuxFfmpegCommand(plan: VideoProductionPlan): String {
        return """
            # Run in Termux after copying exported voiceover.wav & scenes:
            ffmpeg -y -i jarvis_video.mp4 -i voiceover.wav -i bgm_halal_ambient.mp3 \
              -filter_complex "[2:a]volume=0.18[bgm];[1:a][bgm]amix=inputs=2:duration=shortest[aout]" \
              -map 0:v -map "[aout]" -c:v copy -c:a aac -shortest "jarvis_final_${plan.format.lowercase()}.mp4"
        """.trimIndent()
    }
}
