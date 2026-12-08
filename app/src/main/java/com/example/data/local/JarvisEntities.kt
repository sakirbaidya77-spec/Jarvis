package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user", "assistant", "system"
    val text: String,
    val languageCode: String = "bn-IN",
    val attachmentUri: String? = null,
    val actionTag: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_items")
data class MemoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "PREFERENCE", "PROJECT", "FACT", "AUTOMATION"
    val title: String,
    val content: String,
    val approvedByUser: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String, // "VIDEO", "PHOTO", "YOUTUBE", "AUTOMATION"
    val status: String, // "DRAFT", "IN_PROGRESS", "COMPLETED"
    val details: String,
    val outputPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "usage_metrics")
data class UsageMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationType: String, // "LOCAL_FILTER", "LOCAL_VOICE", "LOCAL_AUTOMATION", "CLOUD_TEXT", "CLOUD_IMAGE"
    val estimatedTokens: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
