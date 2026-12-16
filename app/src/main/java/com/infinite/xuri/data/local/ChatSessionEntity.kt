package com.infinite.xuri.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 会话列表本地缓存实体。真实模式下以后端 GET /xuri/chat/sessions/{user_id} 为准覆盖写入，
 * preview 保存后端返回的最后一条消息预览（消息未拉取时的兜底展示）。
 */
@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val preview: String? = null
)
