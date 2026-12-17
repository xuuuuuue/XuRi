package com.infinite.xuri.data.repository.remote

import com.google.gson.Gson
import com.infinite.xuri.data.local.ChatMessageEntity
import com.infinite.xuri.data.local.ChatSessionEntity
import com.infinite.xuri.model.ChatCardJournal
import com.infinite.xuri.model.ChatCardTodo
import com.infinite.xuri.model.JournalEntry
import com.infinite.xuri.model.TodoCategory
import com.infinite.xuri.model.TodoGroup
import com.infinite.xuri.model.TodoItem
import com.infinite.xuri.model.TodoPriority
import com.infinite.xuri.model.TodoStatus
import com.infinite.xuri.network.AiChatResult
import com.infinite.xuri.network.dto.ChatMessageDto
import com.infinite.xuri.network.dto.ChatResponseDto
import com.infinite.xuri.network.dto.ChatSessionDto
import com.infinite.xuri.network.dto.JournalCreateRequest
import com.infinite.xuri.network.dto.JournalResponseDto
import com.infinite.xuri.network.dto.JournalUpdateRequest
import com.infinite.xuri.network.dto.SuggestedJournalCardDto
import com.infinite.xuri.network.dto.SuggestedTodoCardDto
import com.infinite.xuri.network.dto.TodoCreateRequest
import com.infinite.xuri.network.dto.TodoResponseDto
import com.infinite.xuri.network.dto.TodoUpdateRequest
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

// ============ 枚举 ↔ 后端字符串 ============

val TodoStatus.apiValue: String
    get() = when (this) {
        TodoStatus.PENDING -> "pending"
        TodoStatus.IN_PROGRESS -> "in_progress"
        TodoStatus.COMPLETED -> "completed"
        TodoStatus.CANCELLED -> "cancelled"
    }

fun mapTodoStatus(value: String?): TodoStatus = when (value?.trim()?.lowercase()) {
    "in_progress", "进行中" -> TodoStatus.IN_PROGRESS
    "completed", "done", "已完成" -> TodoStatus.COMPLETED
    "cancelled", "已取消" -> TodoStatus.CANCELLED
    else -> TodoStatus.PENDING
}

private val ISO_SECONDS_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

/** 统一 start_at / end_at 为 yyyy-MM-ddTHH:mm:ss（解析失败时原样返回）。 */
private fun normalizeIsoSeconds(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return com.infinite.xuri.model.parseTodoDateTime(raw)?.format(ISO_SECONDS_FORMATTER) ?: raw
}

val TodoPriority.apiValue: String
    get() = when (this) {
        TodoPriority.HIGH -> "high"
        TodoPriority.MID -> "mid"
        TodoPriority.LOW -> "low"
    }

fun mapTodoPriority(value: String?): TodoPriority = when (value?.trim()?.lowercase()) {
    "high" -> TodoPriority.HIGH
    "low" -> TodoPriority.LOW
    else -> TodoPriority.MID
}

fun mapTodoCategory(value: String?): TodoCategory =
    TodoCategory.entries.firstOrNull { it.label == value } ?: TodoCategory.OTHER

// ============ Todo：DTO ↔ UI 模型 ============

fun TodoResponseDto.toTodoItem(): TodoItem {
    val status = mapTodoStatus(this.status)
    // 优先按 todo_date 相对今天计算分组：今天 / 明天 / 昨天及更早 / 未来
    val parsedDate = todoDate?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
        runCatching { java.time.LocalDate.parse(raw) }.getOrNull()
            ?: com.infinite.xuri.model.normalizeTodoDate(raw)?.let { iso ->
                runCatching { java.time.LocalDate.parse(iso) }.getOrNull()
            }
    }
    val today = java.time.LocalDate.now()
    val group = when {
        parsedDate == today -> TodoGroup.TODAY
        parsedDate == today.plusDays(1) -> TodoGroup.TOMORROW
        parsedDate != null && parsedDate < today -> TodoGroup.YESTERDAY
        else -> TodoGroup.FUTURE
    }
    val resolvedDateLabel = dateLabel?.takeIf { it.isNotBlank() } ?: parsedDate?.takeIf {
        group == TodoGroup.FUTURE || group == TodoGroup.YESTERDAY
    }?.let {
        "${it.monthValue}月${it.dayOfMonth}日"
    }
    val resolvedAllDay = allDay ?: (timeRange ?: "").contains("全天")
    return TodoItem(
        id = id.orEmpty(),
        title = title.orEmpty(),
        timeRange = timeRange ?: "全天规划",
        dateLabel = resolvedDateLabel,
        todoDate = parsedDate?.toString(),
        startAt = startAt,
        endAt = endAt,
        allDay = resolvedAllDay,
        category = mapTodoCategory(category),
        priority = mapTodoPriority(priority),
        completed = completed ?: (status == TodoStatus.COMPLETED),
        status = status,
        group = group,
        isFeatured = isFeatured ?: false,
        notes = notes,
        location = location,
        showOnHome = showOnHome ?: (parsedDate == today),
        customCategoryId = customCategoryId,
        customCategoryLabel = customCategoryLabel,
        customCategoryColorHex = customCategoryColorHex
    )
}

fun TodoItem.toCreateRequest(userId: String): TodoCreateRequest = TodoCreateRequest(
    userId = userId,
    title = title,
    status = status.apiValue,
    timeRange = timeRange,
    dateLabel = dateLabel,
    todoDate = todoDate,
    startAt = normalizeIsoSeconds(startAt),
    endAt = normalizeIsoSeconds(endAt),
    allDay = allDay,
    category = category.label,
    priority = priority.apiValue,
    notes = notes,
    location = location,
    customCategoryId = customCategoryId,
    customCategoryLabel = customCategoryLabel,
    customCategoryColorHex = customCategoryColorHex,
    isFeatured = isFeatured,
    showOnHome = showOnHome
)

fun TodoItem.toUpdateRequest(): TodoUpdateRequest = TodoUpdateRequest(
    title = title,
    status = status.apiValue,
    completed = completed,
    timeRange = timeRange,
    dateLabel = dateLabel,
    todoDate = todoDate,
    startAt = normalizeIsoSeconds(startAt),
    endAt = normalizeIsoSeconds(endAt),
    allDay = allDay,
    category = category.label,
    priority = priority.apiValue,
    notes = notes,
    location = location,
    customCategoryId = customCategoryId,
    customCategoryLabel = customCategoryLabel,
    customCategoryColorHex = customCategoryColorHex,
    isFeatured = isFeatured,
    showOnHome = showOnHome
)

// ============ Journal：DTO ↔ UI 模型 ============

private val WEEKDAY_LABELS = mapOf(
    DayOfWeek.MONDAY to "周一",
    DayOfWeek.TUESDAY to "周二",
    DayOfWeek.WEDNESDAY to "周三",
    DayOfWeek.THURSDAY to "周四",
    DayOfWeek.FRIDAY to "周五",
    DayOfWeek.SATURDAY to "周六",
    DayOfWeek.SUNDAY to "周日"
)

private fun parseCreatedAt(iso: String?): ZonedDateTime? {
    if (iso.isNullOrBlank()) return null
    val text = iso.trim()
    return runCatching { Instant.parse(text).atZone(ZoneId.systemDefault()) }.getOrNull()
        ?: runCatching { java.time.OffsetDateTime.parse(text).atZoneSameInstant(ZoneId.systemDefault()) }.getOrNull()
        ?: runCatching {
            java.time.LocalDateTime.parse(text.replace(' ', 'T'))
                .atZone(java.time.ZoneOffset.UTC)
                .withZoneSameInstant(ZoneId.systemDefault())
        }.getOrNull()
}

/**
 * 后端 journals 只有单个 image_url 字段：单图直接存 URL；多图把 URL 列表序列化为 JSON 数组字符串存入。
 */
fun decodeImageUrls(raw: String?): List<String> {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return emptyList()
    if (text.startsWith("[")) {
        val parsed = runCatching {
            val arr = org.json.JSONArray(text)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).trim().takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
        if (!parsed.isNullOrEmpty()) return parsed
    }
    return listOf(text)
}

fun encodeImageUrls(urls: List<String>): String? {
    val clean = urls.map { it.trim() }.filter { it.isNotEmpty() }
    return when (clean.size) {
        0 -> null
        1 -> clean.first()
        else -> org.json.JSONArray().apply { clean.forEach { put(it) } }.toString()
    }
}

fun JournalResponseDto.toJournalEntry(): JournalEntry {
    val dt = parseCreatedAt(createdAt)
    val today = java.time.LocalDate.now()
    val imageUrls = decodeImageUrls(imageUrl)
    return JournalEntry(
        id = id.orEmpty(),
        title = title ?: "无题日记",
        date = dt?.let { "${it.year}年 ${it.monthValue}月 ${it.dayOfMonth}日 ${WEEKDAY_LABELS[it.dayOfWeek] ?: ""}".trim() }
            .orEmpty(),
        shortDate = dt?.let { String.format(Locale.US, "%02d-%02d", it.monthValue, it.dayOfMonth) }.orEmpty(),
        monthKey = dt?.let { "${it.year}-${it.monthValue}" }.orEmpty(),
        dayNum = dt?.dayOfMonth,
        weekdayLabel = dt?.let {
            if (it.toLocalDate() == today) "今天" else WEEKDAY_LABELS[it.dayOfWeek]
        },
        time = dt?.let { String.format(Locale.US, "%02d:%02d", it.hour, it.minute) }.orEmpty(),
        mood = mood ?: "😊",
        moodTag = moodTag ?: "心情 · 宁静专注",
        weatherTag = weatherTag.orEmpty(),
        tags = tags ?: emptyList(),
        content = content.orEmpty(),
        location = location.orEmpty(),
        photoUrl = imageUrls.firstOrNull(),
        photoCaption = null,
        photoMeta = null,
        photoCount = imageUrls.size,
        photoUrls = imageUrls
    )
}

fun JournalEntry.toCreateRequest(userId: String): JournalCreateRequest = JournalCreateRequest(
    userId = userId,
    title = title,
    content = content,
    imageUrl = encodeImageUrls(allPhotoUrls),
    mood = mood,
    moodTag = moodTag,
    weatherTag = weatherTag.ifBlank { null },
    tags = tags,
    location = location.ifBlank { null }
)

fun JournalEntry.toUpdateRequest(): JournalUpdateRequest = JournalUpdateRequest(
    title = title,
    content = content,
    // 后端用空串/null 清空 image_url；Gson 默认不序列化 null，所以用空串显式表示已清空配图
    imageUrl = encodeImageUrls(allPhotoUrls) ?: "",
    mood = mood,
    moodTag = moodTag,
    weatherTag = weatherTag.ifBlank { null },
    tags = tags,
    location = location.ifBlank { null }
)

// ============ Chat：DTO ↔ UI 模型 ============

fun ChatResponseDto.toAiChatResult(): AiChatResult = AiChatResult(
    reply = reply ?: answer ?: "收到你的心意了，我会一直陪伴在旁。",
    suggestedTodo = suggestedTodo?.toChatCardTodo(),
    suggestedJournal = suggestedJournal?.toChatCardJournal()
)

fun SuggestedTodoCardDto.toChatCardTodo(): ChatCardTodo = ChatCardTodo(
    id = id,
    title = title ?: "新建手账待办",
    timeSlot = timeSlot ?: "15:00 - 16:00",
    category = TodoCategory.entries.firstOrNull { it.label == category } ?: TodoCategory.WORK,
    priority = mapTodoPriority(priority)
)

fun SuggestedJournalCardDto.toChatCardJournal(): ChatCardJournal = ChatCardJournal(
    id = id,
    title = title ?: "随笔草稿",
    excerpt = excerpt.orEmpty()
)

// ============ 聊天会话 / 消息：后端 DTO → Room 缓存实体 ============

private val cardGson = Gson()
private val DEFAULT_CHAT_TITLE = "新的手账对话"

/** 后端 datetime 可能是带时区 ISO，也可能是 naive UTC（MySQL）。 */
private fun parseIsoInstantMillis(iso: String?): Long {
    if (iso.isNullOrBlank()) return System.currentTimeMillis()
    val instant = runCatching { Instant.parse(iso) }.getOrNull()
        ?: runCatching { java.time.OffsetDateTime.parse(iso).toInstant() }.getOrNull()
        ?: runCatching {
            java.time.LocalDateTime.parse(iso).toInstant(java.time.ZoneOffset.UTC)
        }.getOrNull()
    return instant?.toEpochMilli() ?: System.currentTimeMillis()
}

fun ChatSessionDto.toChatSessionEntity(): ChatSessionEntity {
    val created = parseIsoInstantMillis(createdAt)
    return ChatSessionEntity(
        id = id.orEmpty(),
        title = title?.takeIf { it.isNotBlank() } ?: DEFAULT_CHAT_TITLE,
        createdAt = created,
        updatedAt = if (updatedAt.isNullOrBlank()) created else parseIsoInstantMillis(updatedAt),
        preview = lastMessagePreview
    )
}

fun ChatMessageDto.toChatMessageEntity(): ChatMessageEntity = ChatMessageEntity(
    id = id.orEmpty(),
    sessionId = sessionId.orEmpty(),
    role = if (role == "user") "user" else "assistant",
    text = text.orEmpty(),
    createdAt = parseIsoInstantMillis(createdAt),
    todoCardJson = suggestedTodo?.toChatCardTodo()?.let { cardGson.toJson(it) },
    journalCardJson = suggestedJournal?.toChatCardJournal()?.let { cardGson.toJson(it) }
)
