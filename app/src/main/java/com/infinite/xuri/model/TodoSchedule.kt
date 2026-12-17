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

/** 判断待办是否带有有效日期（用于过滤掉无日期待办）。 */
fun TodoItem.hasTodoDate(): Boolean {
    val raw = todoDate?.trim().orEmpty()
    if (raw.isEmpty()) return false
    return runCatching { LocalDate.parse(raw) }.isSuccess || normalizeTodoDate(raw) != null
}

/** 解析待办日期为 LocalDate。 */
fun TodoItem.parsedTodoLocalDate(): LocalDate? {
    val raw = todoDate?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return runCatching { LocalDate.parse(raw) }.getOrNull()
        ?: normalizeTodoDate(raw)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}

/** 判断待办是否为全天属性。 */
fun TodoItem.isAllDayTodo(): Boolean =
    allDay || timeRange.contains("全天")

/** 用于同一天内按开始时间升序排列的分钟数（全天排在最前）。 */
private fun TodoItem.sortStartMinutes(): Int {
    if (isAllDayTodo()) return -1
    val startLocalTime = parseTodoDateTime(startAt)?.toLocalTime()
        ?: scheduleSlot()?.first?.toLocalTime()
    return startLocalTime?.let { it.hour * 60 + it.minute } ?: Int.MAX_VALUE
}

/** 格式化待办日期短文本（如 "12月16日"）。 */
fun TodoItem.formattedShortDate(): String? =
    parsedTodoLocalDate()?.let { formatShortMonthDay(it) } ?: dateLabel?.takeIf { it.isNotBlank() }

/** 列表排序：todo_date 升序、同天全天排顶部，然后按开始时间升序（已完成保持正常位置，无日期排最后）。 */
fun sortTodosForDisplay(items: List<TodoItem>): List<TodoItem> = items.sortedWith(
    compareBy<TodoItem> { it.parsedTodoLocalDate()?.toString() ?: "\uFFFF" }
        .thenBy { if (it.isAllDayTodo()) 0 else 1 }
        .thenBy { it.sortStartMinutes() }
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

// ============ 真实日期 / 星期 / 二十四节气 / 连续天数工具 ============

data class SolarTermInfo(
    val name: String,
    val houLabel: String,
    val poeticLine: String,
    val advice: String,
    val weatherLabel: String
)

private data class SolarTermDef(
    val month: Int,
    val cValue21: Double,
    val name: String,
    val poeticLine: String,
    val advice: String,
    val weatherLabel: String
)

private val SOLAR_TERMS_DEFS = listOf(
    SolarTermDef(1, 5.4055, "小寒", "岁暮天寒，炉火温茶", "天寒添衣，宜泡一壶热茶慢理清单。", "❄️ 寒冬清冽"),
    SolarTermDef(1, 20.12, "大寒", "寒极暖生，静候春信", "岁末收尾时节，适合梳理心愿与计划。", "❄️ 微寒晴朗"),
    SolarTermDef(2, 3.87, "立春", "东风解冻，万物萌新", "立春宜立新愿，轻装开启今日待办。", "🌱 初春微风"),
    SolarTermDef(2, 18.73, "雨水", "润物细无声，草木初萌", "春雨润心，适合放慢节奏静思阅读。", "🌧️ 春雨清润"),
    SolarTermDef(3, 5.63, "惊蛰", "春雷乍响，生机勃发", "万物舒展，把念头化作一件件小事去完成。", "🌤️ 春意渐浓"),
    SolarTermDef(3, 20.646, "春分", "昼夜均分，燕归花开", "春色正好，留一点时间去户外走走。", "🌸 晴暖和风"),
    SolarTermDef(4, 4.81, "清明", "气清景明，草长莺飞", "清明时节最宜踏青呼吸，也别忘了记下感悟。", "🌿 清明晴朗"),
    SolarTermDef(4, 20.1, "谷雨", "雨生百谷，暮春清甜", "谷雨微润，宜喝春茶、读几页喜欢的书。", "🍵 细雨微凉"),
    SolarTermDef(5, 5.52, "立夏", "绿树阴浓，初夏微甜", "白昼渐长，保持规律作息与专注节奏。", "☀️ 初夏晴朗"),
    SolarTermDef(5, 21.04, "小满", "物致于此，小得盈满", "不必求十全十美，今日完成几件小事便是小满。", "🌾 清风和畅"),
    SolarTermDef(6, 5.678, "芒种", "仲夏忙碌，有耕有获", "专注当下每一件待办，耕耘自有回响。", "☀️ 晴暖微风"),
    SolarTermDef(6, 21.37, "夏至", "日长之至，繁荫生凉", "盛夏白昼漫长，记得午后小憩与补水。", "🍉 盛夏晴空"),
    SolarTermDef(7, 7.108, "小暑", "温风至，蝉鸣初起", "盛夏清心最难得，傍晚散步吹吹微风。", "☀️ 晴热微风"),
    SolarTermDef(7, 22.83, "大暑", "暑气蒸腾，静心自凉", "炎夏宜饮清茶，专注手边最重要的一件事。", "🌿 晴空蝉鸣"),
    SolarTermDef(8, 7.5, "立秋", "立秋 · 晨光微凉", "早晚添了一丝清凉，适合写下初秋心绪。", "🍂 初秋微凉"),
    SolarTermDef(8, 23.13, "处暑", "暑气渐止，秋云初高", "天高云淡，适合复盘近况与整理计划。", "🌤️ 秋爽晴朗"),
    SolarTermDef(9, 7.646, "白露", "白露为霜，清秋明净", "昼夜温差渐大，记得早晚加件薄外套。", "💧 清露微凉"),
    SolarTermDef(9, 23.042, "秋分", "秋色平分，桂香满院", "平分秋色之时，把生活与工作节奏也调至均衡。", "🌕 秋高气爽"),
    SolarTermDef(10, 8.318, "寒露", "露寒而冷，秋意深浓", "深秋微寒，泡一壶热乌龙陪自己写字。", "🍁 深秋微寒"),
    SolarTermDef(10, 23.438, "霜降", "秋深露重，柿红茶暖", "霜降时节微风宜人，宜泡一壶热茶梳理待办事项。", "🍂 霜降晴朗"),
    SolarTermDef(11, 7.438, "立冬", "水始冰，岁暮添温", "初冬微凉，记得按时吃饭与温暖作息。", "🧣 初冬微晴"),
    SolarTermDef(11, 22.36, "小雪", "寒风初起，煮茶读书", "天渐寒，在书桌前点一盏暖灯记录心情。", "❄️ 微寒晴云"),
    SolarTermDef(12, 7.18, "大雪", "冬日温茶，静待落雪", "大雪时节宜温茶慢读，一件件稳稳完成今日待办。", "❄️ 寒冬微晴"),
    SolarTermDef(12, 21.94, "冬至", "一阳初生，岁寒清欢", "冬至夜长，给自己留一段安静书写的时光。", "🥟 冬日暖阳")
)

private fun solarTermDateForYear(year: Int, def: SolarTermDef): LocalDate {
    val y = year % 100
    val leapCount = if (y > 0) (y - 1) / 4 else 0
    val day = kotlin.math.floor(y * 0.2422 + def.cValue21).toInt() - leapCount
    return LocalDate.of(year, def.month, day.coerceIn(1, 28))
}

fun solarTermForDate(date: LocalDate = LocalDate.now()): SolarTermInfo {
    val currentYearTerms = SOLAR_TERMS_DEFS.map { def -> solarTermDateForYear(date.year, def) to def }
    val prevYearLast = solarTermDateForYear(date.year - 1, SOLAR_TERMS_DEFS.last()) to SOLAR_TERMS_DEFS.last()
    val candidates = (listOf(prevYearLast) + currentYearTerms).filter { (termDate, _) -> !termDate.isAfter(date) }
    val (termDate, def) = candidates.maxByOrNull { it.first } ?: prevYearLast
    val daysIntoTerm = java.time.temporal.ChronoUnit.DAYS.between(termDate, date).toInt().coerceAtLeast(0)
    val houLabel = when ((daysIntoTerm / 5).coerceIn(0, 2)) {
        0 -> "初候"
        1 -> "次候"
        else -> "末候"
    }
    val shortPoetic = if (def.name == "立秋") "晨光微凉" else def.poeticLine
    return SolarTermInfo(
        name = def.name,
        houLabel = houLabel,
        poeticLine = shortPoetic,
        advice = def.advice,
        weatherLabel = def.weatherLabel
    )
}

fun splitWeatherIconAndText(weatherLabel: String): Pair<String, String> {
    val trimmed = weatherLabel.trim()
    if (trimmed.isEmpty()) return "🌤️" to "晴朗"
    val parts = trimmed.split(Regex("""\s+"""), limit = 2)
    return if (parts.size >= 2) {
        parts[0] to parts[1]
    } else {
        "🌤️" to parts[0]
    }
}

fun chineseWeekdayFull(date: LocalDate): String = when (date.dayOfWeek) {
    java.time.DayOfWeek.MONDAY -> "星期一"
    java.time.DayOfWeek.TUESDAY -> "星期二"
    java.time.DayOfWeek.WEDNESDAY -> "星期三"
    java.time.DayOfWeek.THURSDAY -> "星期四"
    java.time.DayOfWeek.FRIDAY -> "星期五"
    java.time.DayOfWeek.SATURDAY -> "星期六"
    java.time.DayOfWeek.SUNDAY -> "星期日"
}

fun chineseWeekdayShort(date: LocalDate): String = when (date.dayOfWeek) {
    java.time.DayOfWeek.MONDAY -> "周一"
    java.time.DayOfWeek.TUESDAY -> "周二"
    java.time.DayOfWeek.WEDNESDAY -> "周三"
    java.time.DayOfWeek.THURSDAY -> "周四"
    java.time.DayOfWeek.FRIDAY -> "周五"
    java.time.DayOfWeek.SATURDAY -> "周六"
    java.time.DayOfWeek.SUNDAY -> "周日"
}

fun formatChineseFullDate(date: LocalDate): String =
    "${date.year}年${date.monthValue}月${date.dayOfMonth}日 ${chineseWeekdayFull(date)}"

fun formatJournalDate(date: LocalDate): String =
    "${date.year}年 ${date.monthValue}月 ${date.dayOfMonth}日 ${chineseWeekdayFull(date)}"

fun formatShortMonthDay(date: LocalDate): String =
    "${date.monthValue}月${date.dayOfMonth}日"

fun formatMmDd(date: LocalDate): String =
    java.lang.String.format(java.util.Locale.US, "%02d-%02d", date.monthValue, date.dayOfMonth)

fun formatSlashDate(date: LocalDate): String =
    java.lang.String.format(java.util.Locale.US, "%04d/%02d/%02d", date.year, date.monthValue, date.dayOfMonth)

/** 根据日记列表计算连续记录天数（以今天或昨天为起点向前统计）。 */
fun computeJournalStreakDays(journals: List<JournalEntry>, today: LocalDate = LocalDate.now()): Int {
    val recordedDates = journals.mapNotNull { entry ->
        val day = entry.dayNum ?: return@mapNotNull null
        val parts = entry.monthKey.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        runCatching { LocalDate.of(y, m, day) }.getOrNull()
    }.toSet()
    if (recordedDates.isEmpty()) return 0
    var cursor = when {
        today in recordedDates -> today
        today.minusDays(1) in recordedDates -> today.minusDays(1)
        else -> return 0
    }
    var count = 0
    while (cursor in recordedDates) {
        count++
        cursor = cursor.minusDays(1)
    }
    return count
}

