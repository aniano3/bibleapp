package com.example.ai

import com.example.data.AiChatMessageEntity
import com.example.data.AiChatSessionEntity
import com.example.data.SanctuaryDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class AiChatRepository(
    private val dao: SanctuaryDao
) {
    val sessionsFlow: Flow<List<AiChatSession>> =
        dao.observeAiChatSessions()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    fun observeMessages(sessionId: String): Flow<List<AiChatMessage>> =
        dao.observeAiChatMessages(sessionId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    suspend fun getMessagesOnce(sessionId: String): List<AiChatMessage> = withContext(Dispatchers.IO) {
        dao.getAiChatMessagesOnce(sessionId).map { it.toDomain() }
    }

    suspend fun getSessionOnce(sessionId: String): AiChatSession? = withContext(Dispatchers.IO) {
        dao.getAiChatSessionOnce(sessionId)?.toDomain()
    }

    suspend fun getSessionBundleOnce(sessionId: String): AiChatSessionBundle? = withContext(Dispatchers.IO) {
        val session = dao.getAiChatSessionOnce(sessionId)?.toDomain() ?: return@withContext null
        val messages = dao.getAiChatMessagesOnce(sessionId).map { it.toDomain() }
        AiChatSessionBundle(session = session, messages = messages)
    }

    suspend fun createSession(
        title: String,
        settings: AiTeacherSettings
    ): AiChatSession = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val session = AiChatSession(
            id = "ai-${UUID.randomUUID().toString().take(12)}",
            title = title.trim().ifBlank { "Neues Bibelstudium" }.take(80),
            presetId = settings.presetId,
            systemPrompt = settings.customSystemPrompt,
            model = settings.model,
            createdAt = now,
            updatedAt = now,
            pinned = false
        )
        dao.removeDeletedItem("ai_session", session.id)
        dao.upsertAiChatSession(session.toEntity())
        session
    }

    suspend fun updateSession(session: AiChatSession) = withContext(Dispatchers.IO) {
        val bumped = session.copy(updatedAt = maxOf(System.currentTimeMillis(), session.updatedAt + 1L))
        dao.removeDeletedItem("ai_session", bumped.id)
        dao.upsertAiChatSession(bumped.toEntity())
    }

    suspend fun touchSession(sessionId: String, newTitle: String? = null) = withContext(Dispatchers.IO) {
        val existing = dao.getAiChatSessionOnce(sessionId) ?: return@withContext
        dao.upsertAiChatSession(
            existing.copy(
                title = newTitle?.trim()?.takeIf { it.isNotBlank() }?.take(80) ?: existing.title,
                updatedAt = maxOf(System.currentTimeMillis(), existing.updatedAt + 1L)
            )
        )
    }

    suspend fun togglePinSession(sessionId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getAiChatSessionOnce(sessionId) ?: return@withContext
        dao.upsertAiChatSession(
            existing.copy(
                pinned = !existing.pinned,
                updatedAt = maxOf(System.currentTimeMillis(), existing.updatedAt + 1L)
            )
        )
    }

    suspend fun deleteSession(sessionId: String) = withContext(Dispatchers.IO) {
        dao.deleteAiSessionWithMessages(sessionId)
    }

    suspend fun addMessage(
        sessionId: String,
        role: String,
        content: String,
        reasoning: String = "",
        id: String = "msg-${UUID.randomUUID().toString().take(12)}"
    ): AiChatMessage = withContext(Dispatchers.IO) {
        val msg = AiChatMessage(
            id = id,
            sessionId = sessionId,
            role = role,
            content = content,
            reasoning = reasoning,
            createdAt = System.currentTimeMillis(),
            savedEntryId = null
        )
        dao.upsertAiChatMessage(msg.toEntity())
        touchSession(sessionId)
        msg
    }

    suspend fun deleteMessage(messageId: String, sessionId: String? = null) = withContext(Dispatchers.IO) {
        dao.deleteAiChatMessage(messageId)
        if (!sessionId.isNullOrBlank()) {
            touchSession(sessionId)
        }
    }

    suspend fun markMessageSaved(messageId: String, entryId: String, sessionId: String? = null) = withContext(Dispatchers.IO) {
        dao.markAiMessageSaved(messageId, entryId)
        if (!sessionId.isNullOrBlank()) {
            touchSession(sessionId)
        }
    }

    private fun AiChatSessionEntity.toDomain() = AiChatSession(
        id = id,
        title = title,
        presetId = presetId,
        systemPrompt = systemPrompt,
        model = model,
        createdAt = createdAt,
        updatedAt = updatedAt,
        pinned = pinned
    )

    private fun AiChatSession.toEntity() = AiChatSessionEntity(
        id = id,
        title = title,
        presetId = presetId,
        systemPrompt = systemPrompt,
        model = model,
        createdAt = createdAt,
        updatedAt = updatedAt,
        pinned = pinned
    )

    private fun AiChatMessageEntity.toDomain() = AiChatMessage(
        id = id,
        sessionId = sessionId,
        role = role,
        content = content,
        reasoning = reasoning,
        createdAt = createdAt,
        savedEntryId = savedEntryId
    )

    private fun AiChatMessage.toEntity() = AiChatMessageEntity(
        id = id,
        sessionId = sessionId,
        role = role,
        content = content,
        reasoning = reasoning,
        createdAt = createdAt,
        savedEntryId = savedEntryId
    )
}
