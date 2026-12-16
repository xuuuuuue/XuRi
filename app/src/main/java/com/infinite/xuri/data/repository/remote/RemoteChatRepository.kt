package com.infinite.xuri.data.repository.remote

import com.infinite.xuri.data.local.ChatMessageEntity
import com.infinite.xuri.data.local.ChatSessionEntity
import com.infinite.xuri.data.repository.ChatRepository
import com.infinite.xuri.model.ChatMessage
import com.infinite.xuri.network.AiChatResult
import com.infinite.xuri.network.RetrofitClient
import com.infinite.xuri.network.api.XuriApi
import com.infinite.xuri.network.dto.ChatHistoryItemDto
import com.infinite.xuri.network.dto.ChatRequestDto

/**
 * 真实接口实现：调用 FastAPI /xuri/chat（规范路径），并在本层完成 DTO → UI 模型映射。
 * 后端 /api/chat 兼容别名保留不动，前端新代码统一走 /xuri/chat。
 */
class RemoteChatRepository(private val api: XuriApi = RetrofitClient.api) : ChatRepository {

    override suspend fun sendMessage(
        userId: String,
        sessionId: String?,
        message: String,
        history: List<ChatMessage>
    ): Result<AiChatResult> = safeCall {
        val request = ChatRequestDto(
            userId = userId,
            sessionId = sessionId,
            message = message,
            history = history.takeLast(6).map {
                ChatHistoryItemDto(role = if (it.isUser) "user" else "ai", text = it.text)
            }
        )
        api.chat(request).toAiChatResult()
    }

    override suspend fun fetchSessions(userId: String): Result<List<ChatSessionEntity>> =
        safeCall { api.getChatSessions(userId).map { it.toChatSessionEntity() } }

    override suspend fun fetchMessages(sessionId: String): Result<List<ChatMessageEntity>> =
        safeCall { api.getChatMessages(sessionId).map { it.toChatMessageEntity() } }

    override suspend fun deleteSession(sessionId: String): Result<Unit> =
        safeCall { api.deleteChatSession(sessionId); Unit }
}
