package com.infinite.xuri.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 待办日期 / 时间槽解析工具：
 * 供编辑保存、冲突检测与列表排序共用，与后端 time_utils.py 的解析规则保持一致。
 */
private val TIME_RANGE_REGEX = Regex("(\\d{1,2}):(\\d{2})\\s*(?:-|–|—|~|～|至|到)\\s*(\\d{1,2}):(\\d{2})")
private val SINGLE_TIME_REGEX = Regex("(\\d{1,2}):(\\d{2})")
private val CLOCK_INPUT_REGEX = Regex("^(\\d{1,2}):(\\d{2})$")
private val CLOCK_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val ISO_SECONDS_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
private val ALL_DAY_TEXT = "全天规划"

/** 将 "2026/11/04"、"2026年11月4日" 等输入规范化为 ISO yyyy-MM-dd，解析失败返回 null。 */
fun normalizeTodoDate(input: String): String? {
    val text = input.trim()
    if (text.isEmpty()) return null
    val normalized = text
        .replace("/", "-")
        .replace(".", "-")
        .replace("年", "-")
        .replace("月", "-")
        .replace("日", "")
        .substringBefore('T')
        .substringBefore(' ')
    val parts = normalized.split("-").filter { it.isNotBlank() }
    if (parts.size != 3) return null
    val year = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null
    return runCatching { LocalDate.of(year, month, day).toString() }.getOrNull()
}

/** 解析后端返回的 ISO 日期时间字符串（naive 本地时间）。 */
fun parseTodoDateTime(raw: String?): LocalDateTime? {
    if (raw.isNullOrBlank()) return null
    val text = raw.trim()
    return runCatching { LocalDateTime.parse(text) }.getOrNull()
        ?: runCatching { LocalDateTime.parse(text.replace(' ', 'T')) }.getOrNull()
        ?: runCatching { LocalDate.parse(text).atStartOfDay() }.getOrNull()
}

/**
 * 根据 todoDate + 时间段文本解析出起止时间：
 * "15:00 - 16:30" → 起止区间；"16:00 开始" / "16:00" → 开始时间 + 1 小时；
 * "全天规划" 或空 → null（视为全天）。
 */
fun parseTodoTimeRange(todoDate: String?, timeText: String?): Pair<LocalDateTime, LocalDateTime>? {
    val dateText = todoDate?.trim().orEmpty()
    val slotText = timeText?.trim().orEmpty()
    if (dateText.isEmpty() || slotText.isEmpty() || slotText.contains("全天")) return null
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull() ?: return null

    TIME_RANGE_REGEX.find(slotText)?.let { match ->
        val startHour = match.groupValues[1].toIntOrNull() ?: return null
        val startMinute = match.groupValues[2].toIntOrNull() ?: return null
        val endHour = match.groupValues[3].toIntOrNull() ?: return null
        val endMinute = match.groupValues[4].toIntOrNull() ?: return null
        if (startHour !in 0..23 || endHour !in 0..23 || startMinute !in 0..59 || endMinute !in 0..59) return null
        val start = date.atTime(startHour, startMinute)
        var end = date.atTime(endHour, endMinute)
        if (end <= start) end = end.plusDays(1)
        return start to end
    }

    val single = SINGLE_TIME_REGEX.find(slotText) ?: return null
    val hour = single.groupValues[1].toIntOrNull() ?: return null
    val minute = single.groupValues[2].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    val start = date.atTime(hour, minute)
    return start to start.plusHours(1)
}

/** 取待办自身的时间区间；全天待办或无法解析时返回 null。 */
fun TodoItem.scheduleSlot(): Pair<LocalDateTime, LocalDateTime>? {
    if (allDay) return null
    val start = parseTodoDateTime(startAt)
    if (start != null) {
        val parsedEnd = parseTodoDateTime(endAt)
        val end = if (parsedEnd != null && parsedEnd > start) parsedEnd else start.plusHours(1)
        return start to end
    }
    return parseTodoTimeRange(todoDate, timeRange)
}

/** 列表排序：todo_date 升序、同天按 start_at 升序（全天 / 无时间排前，无日期排最后）。 */
fun sortTodosForDisplay(items: List<TodoItem>): List<TodoItem> = items.sortedWith(
    compareBy<TodoItem> { it.todoDate ?: "\uFFFF" }
        .thenBy { if (it.allDay) "" else (it.startAt ?: "\uFFFF") }
)

// ============ 开始时间 + 结束时间 选择结果 ============

sealed interface TodoTimeSelection {
    /** 校验通过后的待办时间字段（可直接写入 TodoItem / 提交后端）。 */
    data class Valid(
        val todoDate: String?,
        val startTime: String?,
        val endTime: String?,
        val timeRange: String,
        val startAt: String?,
        val endAt: String?,
        val allDay: Boolean
    ) : TodoTimeSelection

    data class Invalid(val message: String) : TodoTimeSelection
}

private fun parseClockInput(raw: String): LocalTime? {
    val match = CLOCK_INPUT_REGEX.matchEntire(raw.trim()) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return LocalTime.of(hour, minute)
}

private fun LocalTime.toClockText(): String = format(CLOCK_FORMATTER)

/**
 * 校验并生成待办时间字段：
 * - 开始、结束都为空 → 全天（timeRange="全天规划"，startAt/endAt=null）；
 * - 只填开始 → 结束 = 开始 + 1 小时；
 * - 只填结束 → 提示补开始时间；
 * - 开始 >= 结束 → 提示结束时间必须晚于开始时间。
 */
fun resolveTodoTimeSelection(date: String?, startTime: String?, endTime: String?): TodoTimeSelection {
    val startRaw = startTime?.trim().orEmpty()
    val endRaw = endTime?.trim().orEmpty()
    val todoDate = date?.let { normalizeTodoDate(it) }

    if (startRaw.isEmpty() && endRaw.isEmpty()) {
        return TodoTimeSelection.Valid(
            todoDate = todoDate,
            startTime = null,
            endTime = null,
            timeRange = ALL_DAY_TEXT,
            startAt = null,
            endAt = null,
            allDay = true
        )
    }

    if (startRaw.isEmpty()) {
        return TodoTimeSelection.Invalid("请先填写开始时间")
    }
    val start = parseClockInput(startRaw)
        ?: return TodoTimeSelection.Invalid("开始时间格式应为 HH:mm")
    val endInput = if (endRaw.isEmpty()) null else {
        parseClockInput(endRaw) ?: return TodoTimeSelection.Invalid("结束时间格式应为 HH:mm")
    }

    val baseDate = todoDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
    val startDateTime = LocalDateTime.of(baseDate, start)
    val endDateTime: LocalDateTime
    if (endInput == null) {
        // 仅填开始时间：默认结束 = 开始 + 1 小时（跨天自动顺延日期）
        endDateTime = startDateTime.plusHours(1)
    } else {
        if (endInput <= start) {
            return TodoTimeSelection.Invalid("结束时间必须晚于开始时间")
        }
        endDateTime = LocalDateTime.of(baseDate, endInput)
    }

    val startText = start.toClockText()
    val endText = endDateTime.toLocalTime().toClockText()
    return TodoTimeSelection.Valid(
        todoDate = todoDate,
        startTime = startText,
        endTime = endText,
        timeRange = "$startText - $endText",
        startAt = startDateTime.format(ISO_SECONDS_FORMATTER),
        endAt = endDateTime.format(ISO_SECONDS_FORMATTER),
        allDay = false
    )
}

/**
 * 编辑面板回填：优先从 TodoItem.startAt / endAt 解析 HH:mm；
 * 缺失时回退到 timeRange（"HH:mm - HH:mm" 或单个 HH:mm）；全天待办返回两个空串。
 */
fun extractTodoTimeFields(todo: TodoItem): Pair<String, String> {
    val rangeText = todo.timeRange.trim()
    if (todo.allDay || rangeText.contains("全天")) return "" to ""

    val rangeSlot = parseTodoTimeRange(todo.todoDate ?: "2000-01-01", rangeText)
    val rangeStart = rangeSlot?.first?.toLocalTime()?.toClockText()
    val rangeEnd = rangeSlot?.second?.toLocalTime()?.toClockText()
    val singleStart = if (rangeSlot == null) {
        SINGLE_TIME_REGEX.find(rangeText)?.value?.let { raw ->
            parseClockInput(raw)?.toClockText()
        }
    } else null

    val start = parseTodoDateTime(todo.startAt)?.toLocalTime()?.toClockText()
        ?: rangeStart ?: singleStart ?: ""
    val end = parseTodoDateTime(todo.endAt)?.toLocalTime()?.toClockText()
        ?: rangeEnd ?: ""
    return start to end
}
