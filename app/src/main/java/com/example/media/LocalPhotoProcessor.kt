package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class PhotoAdjustments(
    val brightness: Float = 0f,     // -100f..100f
    val contrast: Float = 1f,       // 0.5f..2.0f
    val saturation: Float = 1f,     // 0f..2.0f
    val warmth: Float = 0f,         // -0.4f..0.4f
    val embroideryBoost: Boolean = false,
    val studioFrame: Boolean = false,
    val vignette: Float = 0f        // 0f..1f
)

object LocalPhotoProcessor {

    fun decodeSampledBitmap(context: Context, uri: Uri, maxDimension: Int = 1440): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        val rawW = opts.outWidth
        val rawH = opts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sample = 1
        while (rawW / sample > maxDimension || rawH / sample > maxDimension) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }

    fun applyAdjustments(source: Bitmap, adj: PhotoAdjustments): Bitmap {
        val working = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(working)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val effectiveContrast = if (adj.embroideryBoost) (adj.contrast * 1.18f).coerceAtMost(2.2f) else adj.contrast
        val effectiveSat = if (adj.embroideryBoost) (adj.saturation * 1.15f).coerceAtMost(2.2f) else adj.saturation

        val satMatrix = ColorMatrix().apply { setSaturation(effectiveSat) }

        val t = (1f - effectiveContrast) * 128f + adj.brightness
        val rWarm = 1f + adj.warmth.coerceAtLeast(0f)
        val bWarm = 1f + (-adj.warmth).coerceAtLeast(0f)

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                effectiveContrast * rWarm, 0f, 0f, 0f, t,
                0f, effectiveContrast, 0f, 0f, t,
                0f, 0f, effectiveContrast * bWarm, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(toneMatrix)
        paint.colorFilter = ColorMatrixColorFilter(satMatrix)
        canvas.drawBitmap(source, 0f, 0f, paint)

        if (adj.vignette > 0.05f) {
            val radius = max(working.width, working.height) * 0.72f
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    working.width / 2f,
                    working.height / 2f,
                    radius,
                    intArrayOf(Color.TRANSPARENT, Color.argb((adj.vignette * 175).toInt(), 6, 8, 14)),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, working.width.toFloat(), working.height.toFloat(), vignettePaint)
        }

        if (adj.studioFrame) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(6f, working.width * 0.012f)
                color = Color.rgb(212, 175, 55)
            }
            val inset = borderPaint.strokeWidth
            canvas.drawRect(
                inset,
                inset,
                working.width - inset,
                working.height - inset,
                borderPaint
            )
        }

        return working
    }

    fun downscaleForAi(source: Bitmap, maxEdge: Int = 1024): Bitmap {
        val ratio = maxEdge.toFloat() / max(source.width, source.height).toFloat()
        if (ratio >= 1f) return source
        val matrix = Matrix().apply { postScale(ratio, ratio) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun saveBitmapToGalleryAndWorkspace(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String = "jarvis_edit"
    ): Result<File> {
        return try {
            val dir = File(context.filesDir, "exports/photos").apply { mkdirs() }
            val fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.jpg"
            val workspaceFile = File(dir, fileName)
            FileOutputStream(workspaceFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/JarvisAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { os ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, os)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                }
            }
            Result.success(workspaceFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
