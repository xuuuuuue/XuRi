package com.infinite.xuri.network.dto

import com.google.gson.annotations.SerializedName

/**
 * AI 对话接口 DTO。
 * 注意：/xuri/chat 的请求/响应字段本身是 camelCase（answer/reply/steps/suggestedTodo/...），
 * 与 todo/journal 的 snake_case 不同，因此这里仅 user_id 需要映射。
 */
data class ChatHistoryItemDto(
    @SerializedName("role") val role: String,
    @SerializedName("text") val text: String
)

data class ChatRequestDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("session_id") val sessionId: String? = null,
    @SerializedName("message") val message: String,
    @SerializedName("history") val history: List<ChatHistoryItemDto>
)

data class AgentTraceStepDto(
    @SerializedName("step") val step: Int? = null,
    @SerializedName("thought") val thought: String? = null,
    @SerializedName("action") val action: String? = null,
    @SerializedName("action_input") val actionInput: Map<String, Any?>? = null,
    @SerializedName("observation") val observation: String? = null
)

data class SuggestedTodoCardDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("timeSlot") val timeSlot: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("priority") val priority: String? = null
)

data class SuggestedJournalCardDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("excerpt") val excerpt: String? = null
)

data class ChatResponseDto(
    @SerializedName("answer") val answer: String? = null,
    @SerializedName("reply") val reply: String? = null,
    @SerializedName("steps") val steps: List<AgentTraceStepDto>? = null,
    @SerializedName("suggestedTodo") val suggestedTodo: SuggestedTodoCardDto? = null,
    @SerializedName("suggestedJournal") val suggestedJournal: SuggestedJournalCardDto? = null
)

/** 会话列表 / 会话信息（GET /xuri/chat/sessions/{user_id}）。 */
data class ChatSessionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("user_id") val userId: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("last_message_preview") val lastMessagePreview: String? = null,
    @SerializedName("message_count") val messageCount: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

/** 会话消息（GET /xuri/chat/sessions/{session_id}/messages）。 */
data class ChatMessageDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("session_id") val sessionId: String? = null,
    @SerializedName("user_id") val userId: String? = null,
    @SerializedName("role") val role: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("client_msg_id") val clientMsgId: String? = null,
    @SerializedName("suggested_todo") val suggestedTodo: SuggestedTodoCardDto? = null,
    @SerializedName("suggested_journal") val suggestedJournal: SuggestedJournalCardDto? = null,
    @SerializedName("created_at") val createdAt: String? = null
)
