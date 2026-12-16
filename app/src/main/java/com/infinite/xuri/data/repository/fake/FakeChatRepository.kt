package com.infinite.xuri.data.repository.fake

import com.infinite.xuri.data.local.ChatMessageEntity
import com.infinite.xuri.data.local.ChatSessionEntity
import com.infinite.xuri.data.repository.ChatRepository
import com.infinite.xuri.model.ChatMessage
import com.infinite.xuri.network.AiChatResult
import kotlinx.coroutines.delay

/**
 * 假数据实现：不发起网络请求，返回演示回复。
 * 默认 debug 走此实现，切 BuildConfig.USE_MOCK_DATA=false 后走 RemoteChatRepository。
 */
class FakeChatRepository : ChatRepository {
    override suspend fun sendMessage(
        userId: String,
        sessionId: String?,
        message: String,
        history: List<ChatMessage>
    ): Result<AiChatResult> {
        delay(400) // 模拟思考耗时
        return Result.success(
            AiChatResult(
                reply = "（演示模式）已收到你的想法：「$message」。切换 USE_MOCK_DATA=false 即可接入真实 AI 助手。"
            )
        )
    }

    override suspend fun fetchSessions(userId: String): Result<List<ChatSessionEntity>> =
        Result.success(emptyList())

    override suspend fun fetchMessages(sessionId: String): Result<List<ChatMessageEntity>> =
        Result.success(emptyList())

    override suspend fun deleteSession(sessionId: String): Result<Unit> =
        Result.success(Unit)
}
