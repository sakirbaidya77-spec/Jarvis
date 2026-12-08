package com.example.data.local

import kotlinx.coroutines.flow.Flow

class JarvisRepository(private val dao: JarvisDao) {
    val messages: Flow<List<ChatMessageEntity>> = dao.observeAllMessages()
    val memories: Flow<List<MemoryItemEntity>> = dao.observeAllMemories()
    val projects: Flow<List<ProjectEntity>> = dao.observeAllProjects()
    val usageMetrics: Flow<List<UsageMetricEntity>> = dao.observeRecentUsage()

    suspend fun getRecentMessages(limit: Int = 12): List<ChatMessageEntity> =
        dao.getRecentMessages(limit).reversed()

    suspend fun addMessage(
        role: String,
        text: String,
        languageCode: String = "bn-IN",
        attachmentUri: String? = null,
        actionTag: String? = null
    ): Long = dao.insertMessage(
        ChatMessageEntity(
            role = role,
            text = text,
            languageCode = languageCode,
            attachmentUri = attachmentUri,
            actionTag = actionTag
        )
    )

    suspend fun deleteMessage(id: Long) = dao.deleteMessageById(id)
    suspend fun clearChatHistory() = dao.clearAllMessages()

    suspend fun getApprovedMemories(): List<MemoryItemEntity> = dao.getApprovedMemories()

    suspend fun saveMemory(category: String, title: String, content: String): Long =
        dao.insertMemory(
            MemoryItemEntity(
                category = category,
                title = title,
                content = content,
                approvedByUser = true
            )
        )

    suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)
    suspend fun clearMemories() = dao.clearAllMemories()

    suspend fun saveProject(
        title: String,
        category: String,
        status: String,
        details: String,
        outputPath: String? = null
    ): Long = dao.insertProject(
        ProjectEntity(
            title = title,
            category = category,
            status = status,
            details = details,
            outputPath = outputPath
        )
    )

    suspend fun deleteProject(id: Long) = dao.deleteProjectById(id)

    suspend fun recordUsage(
        operationType: String,
        estimatedTokens: Int = 0,
        estimatedCostUsd: Double = 0.0,
        note: String = ""
    ) {
        dao.insertUsageMetric(
            UsageMetricEntity(
                operationType = operationType,
                estimatedTokens = estimatedTokens,
                estimatedCostUsd = estimatedCostUsd,
                note = note
            )
        )
    }

    suspend fun clearUsageMetrics() = dao.clearUsageMetrics()
}
