package com.infinite.xuri.data.repository

import com.infinite.xuri.data.local.ChatMessageEntity
import com.infinite.xuri.data.local.ChatSessionEntity
import com.infinite.xuri.model.ChatMessage
import com.infinite.xuri.network.AiChatResult

/**
 * AI 对话数据源抽象。统一走规范路径 /xuri/chat；
 * 由 FakeChatRepository / RemoteChatRepository 双实现，按 BuildConfig.USE_MOCK_DATA 切换。
 */
interface ChatRepository {
    suspend fun sendMessage(
        userId: String,
        sessionId: String?,
        message: String,
        history: List<ChatMessage>
    ): Result<AiChatResult>

    /** 后端会话列表（真实模式以下端为准；假数据实现返回空列表走本地）。 */
    suspend fun fetchSessions(userId: String): Result<List<ChatSessionEntity>>

    /** 某会话的全部消息（后端按 created_at 升序返回）。 */
    suspend fun fetchMessages(sessionId: String): Result<List<ChatMessageEntity>>

    /** 删除后端会话及其消息。 */
    suspend fun deleteSession(sessionId: String): Result<Unit>
}
