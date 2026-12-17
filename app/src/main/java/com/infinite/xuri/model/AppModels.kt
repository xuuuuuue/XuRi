package com.infinite.xuri.model

enum class TabId(val title: String) {
    HOME("首页"),
    JOURNAL("日记"),
    AI_CHAT("AI助手"),
    PLAN("待办"),
    PROFILE("我的")
}

enum class TodoCategory(val label: String) {
    STUDY("学习"),
    LIFE("生活"),
    WORK("工作"),
    OTHER("其他")
}

enum class TodoPriority {
    HIGH, MID, LOW
}

enum class TodoStatus(val label: String) {
    PENDING("未完成"),
    IN_PROGRESS("进行中"),
    COMPLETED("已完成"),
    CANCELLED("已取消");

    fun next(): TodoStatus {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class TodoGroup {
    TODAY, TOMORROW, YESTERDAY, FUTURE
}

enum class TodoViewMode(val label: String) {
    HOME("首页"),
    TIMELINE("时间轴"),
    CATEGORY("待办分类")
}

enum class TodoFilterMode {
    ALL, ACTIVE, COMPLETED
}

enum class JournalViewMode(val label: String) {
    DAY("日"),
    WEEK("周"),
    MONTH("月"),
    DETAIL("详情")
}

data class CustomTodoCategory(
    val id: String,
    val label: String,
    val colorHex: Long
)

data class MoodOption(
    val emoji: String,
    val label: String
)

data class TodoItem(
    val id: String,
    val title: String,
    val timeRange: String,
    val dateLabel: String? = null,
    /** 待办日期 ISO yyyy-MM-dd（对应后端 todo_date，用于排序与冲突检测）。 */
    val todoDate: String? = null,
    /** 开始/结束时间 ISO 本地时间（对应后端 start_at / end_at，全天待办为空）。 */
    val startAt: String? = null,
    val endAt: String? = null,
    val allDay: Boolean = false,
    val category: TodoCategory,
    val priority: TodoPriority,
    val completed: Boolean,
    val status: TodoStatus = if (completed) TodoStatus.COMPLETED else TodoStatus.PENDING,
    val group: TodoGroup,
    val isFeatured: Boolean = false,
    val notes: String? = null,
    val location: String? = null,
    val showOnHome: Boolean = false,
    val customCategoryId: String? = null,
    val customCategoryLabel: String? = null,
    val customCategoryColorHex: Long? = null
) {
    val displayCategoryLabel: String
        get() = customCategoryLabel?.takeIf { it.isNotBlank() } ?: category.label
}

enum class TimelineTheme {
    YELLOW, GREEN, CYAN, MINT_BLUE, PURPLE
}

data class TimelineNode(
    val id: String,
    val timeLabel: String,
    val rangeLabel: String,
    val title: String,
    val status: TodoStatus,
    val isRightSide: Boolean,
    val theme: TimelineTheme
)

data class JournalEntry(
    val id: String,
    val title: String,
    val date: String,
    val shortDate: String,
    val monthKey: String,
    val dayNum: Int? = null,
    val weekdayLabel: String? = null,
    val time: String,
    val mood: String,
    val moodTag: String,
    val weatherTag: String,
    val tags: List<String>,
    val content: String,
    val location: String,
    val photoUrl: String? = null,
    val photoCaption: String? = null,
    val photoMeta: String? = null,
    val photoCount: Int = 0,
    /** 全部配图（多图）；为空时回退到单图 photoUrl（兼容旧数据与假数据）。 */
    val photoUrls: List<String> = emptyList()
) {
    val allPhotoUrls: List<String>
        get() = photoUrls.filter { it.isNotBlank() }
            .ifEmpty { listOfNotNull(photoUrl?.takeIf { it.isNotBlank() }) }

    /** 卡片上展示的图片总数：多图以真实数量为准，假数据仍可显示 photoCount 角标。 */
    val displayedPhotoCount: Int
        get() = if (photoUrls.isNotEmpty()) photoUrls.count { it.isNotBlank() } else maxOf(allPhotoUrls.size, photoCount)
}

data class ChatCardTodo(
    val title: String,
    val timeSlot: String,
    val category: TodoCategory,
    val priority: TodoPriority,
    val id: String? = null
)

data class ChatCardJournal(
    val title: String,
    val excerpt: String,
    val id: String? = null
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampLabel: String,
    val todoCard: ChatCardTodo? = null,
    val journalCard: ChatCardJournal? = null,
    val isError: Boolean = false
)

data class ChatSession(
    val id: String,
    val title: String,
    val group: String,
    val timeLabel: String,
    val preview: String,
    val messages: List<ChatMessage>
)

enum class TrashType {
    JOURNAL, TODO
}

data class TrashItem(
    val id: String,
    val type: TrashType,
    val title: String,
    val daysLeft: Int,
    val originalJournal: JournalEntry? = null,
    val originalTodo: TodoItem? = null
)

data class UserProfile(
    val name: String,
    val handle: String,
    val badge: String,
    val motto: String,
    val avatarUrl: String,
    val streakDays: Int
)

data class CalendarMoodCell(
    val emoji: String,
    val title: String,
    val entryId: String,
    val isFeatured: Boolean = false,
    val hasBolt: Boolean = false
)
