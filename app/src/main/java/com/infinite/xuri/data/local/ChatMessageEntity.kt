package com.infinite.xuri.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 单条消息本地缓存实体。role 取值 "user" / "assistant"。
 * 真实模式下由后端 /xuri/chat/sessions/{id}/messages 覆盖写入；todoCardJson/journalCardJson
 * 保存 AI 建议卡片的 JSON，便于冷启动从缓存还原卡片。
 */
@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,
    val text: String,
    val createdAt: Long,
    val todoCardJson: String? = null,
    val journalCardJson: String? = null
)
