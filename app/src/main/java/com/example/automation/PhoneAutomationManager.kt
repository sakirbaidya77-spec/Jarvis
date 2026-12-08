package com.example.automation

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

data class SupportedAppTarget(
    val id: String,
    val displayName: String,
    val packageName: String
)

class PhoneAutomationManager(private val context: Context) {

    val supportedApps = listOf(
        SupportedAppTarget("whatsapp", "WhatsApp", "com.whatsapp"),
        SupportedAppTarget("whatsapp_biz", "WhatsApp Business", "com.whatsapp.w4b"),
        SupportedAppTarget("youtube", "YouTube", "com.google.android.youtube"),
        SupportedAppTarget("termux", "Termux", "com.termux"),
        SupportedAppTarget("chrome", "Chrome", "com.android.chrome")
    )

    fun isAppInstalled(packageName: String): Boolean {
        return context.packageManager.getLaunchIntentForPackage(packageName) != null
    }

    fun launchApp(packageName: String): Result<String> {
        if (JarvisAccessibilityBridge.state.value.isEmergencyStopped) {
            return Result.failure(IllegalStateException("Automation is currently stopped. Tap Resume first."))
        }
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Result.failure(IllegalStateException("App ($packageName) is not installed on this device."))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return Result.success("Opened $packageName")
    }

    fun launchAppByName(nameQuery: String): Result<String> {
        val lower = nameQuery.lowercase()
        val match = supportedApps.firstOrNull {
            lower.contains(it.id) || lower.contains(it.displayName.lowercase())
        }
        return if (match != null) {
            launchApp(match.packageName)
        } else {
            Result.failure(IllegalStateException("Unsupported app target: $nameQuery"))
        }
    }

    fun openAndroidSettings(section: String = "main"): Boolean {
        val action = when (section.lowercase()) {
            "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "notifications" -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
            "tts" -> "com.android.settings.TTS_SETTINGS"
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            true
        }
    }

    fun shareTextToWhatsApp(message: String, phoneDigitsOptional: String = ""): Result<String> {
        return try {
            val cleanDigits = phoneDigitsOptional.filter { it.isDigit() }
            if (cleanDigits.length >= 8) {
                val uri = Uri.parse("https://wa.me/$cleanDigits?text=${Uri.encode(message)}")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                Result.success("Opened WhatsApp draft for +$cleanDigits")
            } else {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                Result.success("Opened WhatsApp share chooser with drafted message")
            }
        } catch (e: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(fallback, "Send Draft").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Result.success("WhatsApp not found; opened system share sheet")
        }
    }

    fun shareMediaUriToWhatsApp(uri: Uri, mimeType: String, caption: String = ""): Result<String> {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Shared media to WhatsApp")
        } catch (e: Exception) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Share Media"
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            Result.success("Opened system share sheet for media")
        }
    }

    fun shareFileToYouTubeOrChooser(file: File, mimeType: String, title: String, description: String): Result<String> {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, description)
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Opened official YouTube upload flow")
        } catch (_: Exception) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, description)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Upload Video"
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            Result.success("Opened share sheet to upload video")
        }
    }
}
