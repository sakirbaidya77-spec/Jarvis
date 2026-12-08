package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object TermuxScripts {
    val requirementsTxt = """
        fastapi==0.115.6
        uvicorn==0.34.0
        pillow==11.1.0
        numpy==2.2.2
    """.trimIndent()

    val serverPy = """
        #!/usr/bin/env python3
        \"\"\"Jarvis AI Termux Companion Server (Localhost Only)\"\"\"
        import subprocess
        from fastapi import FastAPI
        from pydantic import BaseModel

        app = FastAPI(title="Jarvis Termux Backend")

        class TaskRequest(BaseModel):
            command: str
            args: list[str] = []

        @app.get("/health")
        def health():
            return {"status": "online", "service": "jarvis-termux-companion"}

        @app.post("/ffmpeg_version")
        def check_ffmpeg():
            res = subprocess.run(["ffmpeg", "-version"], capture_output=True, text=True)
            return {"ok": res.returncode == 0, "output": res.stdout.splitlines()[0] if res.stdout else res.stderr}

        if __name__ == "__main__":
            import uvicorn
            uvicorn.run(app, host="127.0.0.1", port=8765)
    """.trimIndent()

    val setupTermuxSh = """
        #!/data/data/com.termux/files/usr/bin/bash
        set -e
        pkg update -y && pkg upgrade -y
        pkg install -y python ffmpeg git openjdk-17 gradle
        mkdir -p ~/jarvis-backend && cd ~/jarvis-backend
        pip install -r requirements.txt
        python server.py
    """.trimIndent()
}

class YouTubeAndTermuxClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun pingTermuxServer(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val clean = baseUrl.trimEnd('/')
            val req = Request.Builder().url("$clean/health").get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    Result.success(resp.body?.string().orEmpty().ifBlank { "Online (200 OK)" })
                } else {
                    Result.failure(IllegalStateException("HTTP ${resp.code}: ${resp.message}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadVideoToYouTubeResumable(
        oauthAccessToken: String,
        videoFile: File,
        title: String,
        description: String,
        hashtags: List<String>,
        privacyStatus: String, // "private", "unlisted", "public"
        publishAtIsoUtc: String?,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (oauthAccessToken.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Google OAuth access token is required for direct API upload, or use 'Open in YouTube App' below.")
                )
            }
            val tagsArray = JSONArray().apply {
                hashtags.map { it.removePrefix("#").trim() }.filter { it.isNotEmpty() }.forEach { put(it) }
            }
            val snippet = JSONObject().apply {
                put("title", title.take(100))
                put("description", "$description\n\n${hashtags.joinToString(" ")}")
                put("tags", tagsArray)
                put("categoryId", "22")
            }
            val status = JSONObject().apply {
                if (!publishAtIsoUtc.isNullOrBlank()) {
                    put("privacyStatus", "private")
                    put("publishAt", publishAtIsoUtc)
                } else {
                    put("privacyStatus", privacyStatus)
                }
            }
            val metadataBody = JSONObject().apply {
                put("snippet", snippet)
                put("status", status)
            }.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

            val initRequest = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .addHeader("Authorization", "Bearer $oauthAccessToken")
                .addHeader("X-Upload-Content-Length", videoFile.length().toString())
                .addHeader("X-Upload-Content-Type", "video/mp4")
                .post(metadataBody)
                .build()

            val uploadUrl = client.newCall(initRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    return@withContext Result.failure(IllegalStateException("YouTube API (${resp.code}): $errBody"))
                }
                resp.header("Location") ?: return@withContext Result.failure(
                    IllegalStateException("YouTube upload session did not return Location header.")
                )
            }

            onProgress(0.3f)
            val putRequest = Request.Builder()
                .url(uploadUrl)
                .addHeader("Authorization", "Bearer $oauthAccessToken")
                .put(videoFile.asRequestBody("video/mp4".toMediaType()))
                .build()

            client.newCall(putRequest).execute().use { putResp ->
                val body = putResp.body?.string().orEmpty()
                if (!putResp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Upload failed (${putResp.code}): $body"))
                }
                onProgress(1f)
                val videoId = runCatching { JSONObject(body).optString("id") }.getOrDefault("")
                Result.success(if (videoId.isNotBlank()) "Uploaded! Video ID: $videoId" else "Uploaded successfully")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
