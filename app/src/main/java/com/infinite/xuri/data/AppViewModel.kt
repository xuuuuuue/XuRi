package com.infinite.xuri.data

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.infinite.xuri.model.*
import com.infinite.xuri.network.AiChatClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("warm_paper_journal_prefs", Context.MODE_PRIVATE)

    var activeTab by mutableStateOf(TabId.HOME)
        private set

    var profile by mutableStateOf(InitialData.INITIAL_PROFILE)
        private set

    var todos by mutableStateOf(InitialData.INITIAL_TODOS)
        private set

    var timelineNodes by mutableStateOf(InitialData.INITIAL_TIMELINE_NODES)
        private set

    var journals by mutableStateOf(InitialData.INITIAL_JOURNALS)
        private set

    var chatSessions by mutableStateOf(InitialData.INITIAL_CHAT_SESSIONS)
        private set

    var activeChatId by mutableStateOf(InitialData.INITIAL_CHAT_SESSIONS.first().id)
        private set

    var trashItems by mutableStateOf(InitialData.INITIAL_TRASH_ITEMS)
        private set

    var journalView by mutableStateOf(JournalViewMode.DAY)
        private set

    var selectedJournalId by mutableStateOf("aug4")
        private set

    var draftTitle by mutableStateOf("")
    var draftContent by mutableStateOf("")
    var draftMood by mutableStateOf("宁静专注")
    var draftPhotoUrl by mutableStateOf<String?>(null)
    var draftLocation by mutableStateOf<String?>(null)
    var isDayEditing by mutableStateOf(true)

    var homeInspirationText by mutableStateOf("")
        private set
    var homeInspirationPhotoUrl by mutableStateOf<String?>(null)
        private set
    var homeInspirationLocation by mutableStateOf<String?>(null)
        private set
    var homeInspirationSaved by mutableStateOf(false)
        private set

    var isSendingAi by mutableStateOf(false)
        private set

    var toastMessage by mutableStateOf<String?>(null)
        private set

    var isNewTodoSheetOpen by mutableStateOf(false)
        private set

    var editingTodo by mutableStateOf<TodoItem?>(null)
        private set

    var presetTodoCategory by mutableStateOf<TodoCategory?>(null)
        private set

    var presetCustomCategoryId by mutableStateOf<String?>(null)
        private set

    var customTodoCategories by mutableStateOf<List<CustomTodoCategory>>(emptyList())
        private set

    var todoToDelete by mutableStateOf<TodoItem?>(null)
        private set

    var isTodayExistsDialogOpen by mutableStateOf(false)
        private set

    var hasUnreadNotifications by mutableStateOf(true)

    init {
        loadFromPrefs()
    }

    fun showToast(msg: String) {
        toastMessage = msg
        viewModelScope.launch {
            delay(2300)
            if (toastMessage == msg) {
                toastMessage = null
            }
        }
    }

    fun selectTab(tab: TabId) {
        activeTab = tab
    }

    fun changeJournalView(view: JournalViewMode) {
        journalView = view
    }

    fun openJournalDetail(entryId: String) {
        selectedJournalId = entryId
        journalView = JournalViewMode.DETAIL
    }

    fun handleJournalFab() {
        val hasToday = journals.any { it.monthKey == "2026-8" && it.dayNum == 5 }
        if (hasToday) {
            isTodayExistsDialogOpen = true
        } else {
            isDayEditing = true
            journalView = JournalViewMode.DAY
            activeTab = TabId.JOURNAL
            showToast("已进入今日日记创建页 ✍️")
        }
    }

    fun dismissTodayExistsDialog() {
        isTodayExistsDialogOpen = false
    }

    fun confirmEnterDayEditor() {
        isTodayExistsDialogOpen = false
        isDayEditing = true
        journalView = JournalViewMode.DAY
        activeTab = TabId.JOURNAL
    }

    fun openNewTodoSheet(category: TodoCategory? = null, customCategoryId: String? = null) {
        editingTodo = null
        presetTodoCategory = category
        presetCustomCategoryId = customCategoryId
        isNewTodoSheetOpen = true
    }

    fun openEditTodoSheet(todo: TodoItem) {
        editingTodo = todo
        isNewTodoSheetOpen = false
    }

    fun closeNewTodoSheet() {
        isNewTodoSheetOpen = false
        editingTodo = null
    }

    fun addCustomTodoCategory(label: String, colorHex: Long): CustomTodoCategory {
        val trimmed = label.trim()
        val existing = customTodoCategories.firstOrNull { it.label == trimmed }
        val result = if (existing != null) {
            val updated = existing.copy(colorHex = colorHex)
            customTodoCategories = customTodoCategories.map { if (it.id == existing.id) updated else it }
            updated
        } else {
            val created = CustomTodoCategory(
                id = "custom-cat-${System.currentTimeMillis()}",
                label = trimmed,
                colorHex = colorHex
            )
            customTodoCategories = customTodoCategories + created
            created
        }
        persist()
        showToast("已添加自定义分类「$trimmed」✨")
        return result
    }

    fun toggleTodo(id: String) {
        todos = todos.map { item ->
            if (item.id != id) item
            else {
                val next = !item.completed
                if (next) showToast("已完成待办，很棒！")
                item.copy(completed = next)
            }
        }
        persist()
    }

    fun createTodo(
        title: String,
        date: String,
        time: String,
        category: TodoCategory,
        notes: String,
        customCategory: CustomTodoCategory? = null
    ) {
        val (group, parsedDateLabel) = resolveTodoDate(date)

        val newItem = TodoItem(
            id = "todo-${System.currentTimeMillis()}",
            title = title,
            timeRange = if (time.isNotBlank()) "$time 开始" else "全天规划",
            dateLabel = parsedDateLabel,
            category = if (customCategory != null) TodoCategory.OTHER else category,
            priority = TodoPriority.MID,
            completed = false,
            group = group,
            notes = notes.ifBlank { null },
            showOnHome = group == TodoGroup.TODAY,
            customCategoryId = customCategory?.id,
            customCategoryLabel = customCategory?.label,
            customCategoryColorHex = customCategory?.colorHex
        )
        todos = listOf(newItem) + todos
        persist()
        showToast("待办「$title」创建成功！🌿")
    }

    fun updateTodo(
        id: String,
        title: String,
        date: String,
        time: String,
        category: TodoCategory,
        notes: String,
        customCategory: CustomTodoCategory? = null
    ) {
        val (group, parsedDateLabel) = resolveTodoDate(date)
        todos = todos.map { item ->
            if (item.id != id) {
                item
            } else {
                val currentStart = Regex("\\d{1,2}:\\d{2}").find(item.timeRange)?.value
                val updatedTimeRange = when {
                    time.isBlank() -> "全天规划"
                    currentStart == time -> item.timeRange
                    else -> "$time 开始"
                }
                item.copy(
                    title = title,
                    timeRange = updatedTimeRange,
                    dateLabel = parsedDateLabel,
                    category = if (customCategory != null) TodoCategory.OTHER else category,
                    group = group,
                    notes = notes.ifBlank { null },
                    showOnHome = if (group == item.group) item.showOnHome else group == TodoGroup.TODAY,
                    customCategoryId = customCategory?.id,
                    customCategoryLabel = customCategory?.label,
                    customCategoryColorHex = customCategory?.colorHex
                )
            }
        }
        persist()
        showToast("待办「$title」已更新 ✨")
    }

    private fun resolveTodoDate(date: String): Pair<TodoGroup, String?> {
        val normalized = date.trim().replace("/", "-")
        val isToday = normalized == "2026-11-04" || normalized == "2026-04-18" || normalized == "2024-04-18"
        val isTomorrow = normalized == "2026-11-05" || normalized == "2026-04-19" || normalized == "2024-04-19"
        val group = when {
            isToday -> TodoGroup.TODAY
            isTomorrow -> TodoGroup.TOMORROW
            else -> TodoGroup.FUTURE
        }
        val parsedDateLabel = if (!isToday && !isTomorrow) {
            val parts = normalized.split("-")
            if (parts.size == 3) {
                val m = parts[1].toIntOrNull()?.toString() ?: parts[1]
                val d = parts[2].toIntOrNull()?.toString() ?: parts[2]
                "${m}月${d}日"
            } else normalized.ifBlank { null }
        } else null
        return group to parsedDateLabel
    }

    fun requestDeleteTodo(todo: TodoItem) {
        todoToDelete = todo
    }

    fun cancelDeleteTodo() {
        todoToDelete = null
    }

    fun confirmDeleteTodo() {
        val target = todoToDelete ?: return
        todos = todos.filterNot { it.id == target.id }
        trashItems = listOf(
            TrashItem(
                id = "trash-todo-${System.currentTimeMillis()}",
                type = TrashType.TODO,
                title = target.title,
                daysLeft = 30,
                originalTodo = target
            )
        ) + trashItems
        todoToDelete = null
        persist()
        showToast("待办「${target.title}」已移入 30 天回收站")
    }

    fun moveTodoUp(id: String) {
        val idx = todos.indexOfFirst { it.id == id }
        if (idx <= 0) return
        val mutable = todos.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(idx - 1, item)
        todos = mutable
        persist()
        showToast("已调整待办顺序")
    }

    fun cycleTimelineStatus(nodeId: String) {
        timelineNodes = timelineNodes.map { node ->
            if (node.id != nodeId) node
            else {
                val next = node.status.next()
                showToast("${node.title} · 已更新为「${next.label}」")
                node.copy(status = next)
            }
        }
        persist()
    }

    fun updateHomeInspirationText(text: String) {
        homeInspirationText = text
        if (homeInspirationSaved) {
            homeInspirationSaved = false
        }
    }

    fun updateHomeInspirationPhoto(photoUrl: String?) {
        homeInspirationPhotoUrl = photoUrl
        if (homeInspirationSaved) {
            homeInspirationSaved = false
        }
        persist()
    }

    fun updateHomeInspirationLocation(location: String?) {
        homeInspirationLocation = location
        if (homeInspirationSaved) {
            homeInspirationSaved = false
        }
        persist()
    }

    fun saveHomeInspirationDraft() {
        val hasInput = homeInspirationText.isNotBlank() ||
                homeInspirationPhotoUrl != null ||
                homeInspirationLocation != null
        if (!hasInput) {
            showToast("请先输入灵感内容或添加图片、定位再暂存 ✍️")
            return
        }
        homeInspirationSaved = true
        persist()
        showToast("已暂存在首页，点击「写入日记」可继续编辑 ✨")
    }

    fun transferInspirationToJournal() {
        val trimmedContent = homeInspirationText.trim()
        val hasAnyInput = trimmedContent.isNotEmpty() ||
                homeInspirationPhotoUrl != null ||
                homeInspirationLocation != null

        if (trimmedContent.isNotEmpty()) {
            draftContent = when {
                draftContent.isBlank() -> trimmedContent
                draftContent.trim() == trimmedContent -> draftContent
                else -> "${draftContent.trimEnd()}\n$trimmedContent"
            }
        }
        if (homeInspirationPhotoUrl != null) {
            draftPhotoUrl = homeInspirationPhotoUrl
        }
        if (homeInspirationLocation != null) {
            draftLocation = homeInspirationLocation
        }

        isDayEditing = true
        journalView = JournalViewMode.DAY
        activeTab = TabId.JOURNAL

        if (hasAnyInput) {
            homeInspirationText = ""
            homeInspirationPhotoUrl = null
            homeInspirationLocation = null
            homeInspirationSaved = false
            persist()
            showToast("已将首页灵感导入今日日记编辑页 ✨")
        } else {
            showToast("已进入今日日记编辑页 ✍️")
        }
    }

    fun saveDayDraft(
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        photoUrl: String?,
        location: String?
    ) {
        val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val finalTitle = title.ifBlank { "8月5日 温暖手账" }
        val finalContent = content.ifBlank { "今日安静地度过了充实的一天，感谢自己留下的这一刻文字。" }
        val existing = journals.firstOrNull { it.monthKey == "2026-8" && it.dayNum == 5 }
        journals = if (existing != null) {
            journals.map { item ->
                if (item.id != existing.id) item
                else item.copy(
                    title = finalTitle,
                    content = finalContent,
                    time = hhmm,
                    mood = moodEmoji,
                    moodTag = "心情 · $moodLabel",
                    tags = listOf("今日日记", moodLabel),
                    location = location ?: item.location,
                    photoUrl = photoUrl,
                    photoCaption = if (photoUrl != null) "8月5日 个人手账配图" else null,
                    photoMeta = if (photoUrl != null) "本地相册上传" else null,
                    photoCount = if (photoUrl != null) 1 else 0
                )
            }
        } else {
            val entry = JournalEntry(
                id = "day-${System.currentTimeMillis()}",
                title = finalTitle,
                date = "2026年 8月 5日 星期三",
                shortDate = "08-05",
                monthKey = "2026-8",
                dayNum = 5,
                weekdayLabel = "今天",
                time = hhmm,
                mood = moodEmoji,
                moodTag = "心情 · $moodLabel",
                weatherTag = "☀️ 晴朗 28℃",
                tags = listOf("今日日记", moodLabel),
                content = finalContent,
                location = location ?: "书房 · 静心斋",
                photoUrl = photoUrl,
                photoCaption = if (photoUrl != null) "8月5日 个人手账配图" else null,
                photoMeta = if (photoUrl != null) "本地相册上传" else null,
                photoCount = if (photoUrl != null) 1 else 0
            )
            listOf(entry) + journals
        }
        persist()
        showToast("今日日记已保存 ✨")
    }

    fun saveDayEntry(
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        photoUrl: String?,
        location: String?
    ) {
        val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val finalTitle = title.ifBlank { "8月5日 温暖手账" }
        val finalContent = content.ifBlank { "今日安静地度过了充实的一天，感谢自己留下的这一刻文字。" }
        val existing = journals.firstOrNull { it.monthKey == "2026-8" && it.dayNum == 5 }
        journals = if (existing != null) {
            journals.map { item ->
                if (item.id != existing.id) item
                else item.copy(
                    title = finalTitle,
                    content = finalContent,
                    time = hhmm,
                    mood = moodEmoji,
                    moodTag = "心情 · $moodLabel",
                    tags = listOf("今日日记", moodLabel),
                    location = location ?: item.location,
                    photoUrl = photoUrl,
                    photoCaption = if (photoUrl != null) "8月5日 个人手账配图" else null,
                    photoMeta = if (photoUrl != null) "本地相册上传" else null,
                    photoCount = if (photoUrl != null) 1 else 0
                )
            }
        } else {
            val entry = JournalEntry(
                id = "day-${System.currentTimeMillis()}",
                title = finalTitle,
                date = "2026年 8月 5日 星期三",
                shortDate = "08-05",
                monthKey = "2026-8",
                dayNum = 5,
                weekdayLabel = "今天",
                time = hhmm,
                mood = moodEmoji,
                moodTag = "心情 · $moodLabel",
                weatherTag = "☀️ 晴朗 28℃",
                tags = listOf("今日日记", moodLabel),
                content = finalContent,
                location = location ?: "书房 · 静心斋",
                photoUrl = photoUrl,
                photoCaption = if (photoUrl != null) "8月5日 个人手账配图" else null,
                photoMeta = if (photoUrl != null) "本地相册上传" else null,
                photoCount = if (photoUrl != null) 1 else 0
            )
            listOf(entry) + journals
        }
        draftTitle = ""
        draftContent = ""
        draftPhotoUrl = null
        draftLocation = null
        journalView = JournalViewMode.WEEK
        persist()
        showToast("今日日记已保存！✨")
    }

    fun updateJournalEntry(
        id: String,
        title: String? = null,
        content: String? = null,
        tags: List<String>? = null,
        photoUrl: String? = null,
        clearPhoto: Boolean = false,
        photoCaption: String? = null,
        photoMeta: String? = null,
        photoCount: Int? = null
    ) {
        journals = journals.map { entry ->
            if (entry.id != id) entry
            else entry.copy(
                title = title ?: entry.title,
                content = content ?: entry.content,
                tags = tags ?: entry.tags,
                photoUrl = if (clearPhoto) null else (photoUrl ?: entry.photoUrl),
                photoCaption = if (clearPhoto) null else (photoCaption ?: entry.photoCaption),
                photoMeta = if (clearPhoto) null else (photoMeta ?: entry.photoMeta),
                photoCount = if (clearPhoto) 0 else (photoCount ?: entry.photoCount)
            )
        }
        persist()
    }

    fun deleteJournalEntry(entry: JournalEntry) {
        journals = journals.filterNot { it.id == entry.id }
        trashItems = listOf(
            TrashItem(
                id = "trash-journal-${System.currentTimeMillis()}",
                type = TrashType.JOURNAL,
                title = entry.title,
                daysLeft = 30,
                originalJournal = entry
            )
        ) + trashItems
        journalView = JournalViewMode.MONTH
        persist()
        showToast("《${entry.title}》已移至 30 天回收站")
    }

    fun selectChatSession(id: String) {
        activeChatId = id
        persist()
    }

    fun startNewChat() {
        val id = "chat-${System.currentTimeMillis()}"
        val session = ChatSession(
            id = id,
            title = "新的手账对话",
            group = "今天",
            timeLabel = "刚刚",
            preview = "随时告诉我你今天的想法、心情或待办计划...",
            messages = listOf(
                ChatMessage(
                    id = "welcome-${System.currentTimeMillis()}",
                    isUser = false,
                    text = "你好呀！我已经准备好倾听你的想法了。无论是整理今日待办、润色一段心情日记，还是聊聊此刻的思绪，都可以直接告诉我。",
                    timestampLabel = "刚刚 · 温暖伴侣"
                )
            )
        )
        chatSessions = listOf(session) + chatSessions
        activeChatId = id
        persist()
        showToast("已开始新的手账对话 ✨")
    }

    fun renameChatSession(id: String, newTitle: String) {
        chatSessions = chatSessions.map { if (it.id == id) it.copy(title = newTitle) else it }
        persist()
        showToast("对话名称已更新")
    }

    fun deleteChatSession(id: String) {
        val remaining = chatSessions.filterNot { it.id == id }
        if (remaining.isEmpty()) {
            startNewChat()
            return
        }
        chatSessions = remaining
        if (activeChatId == id) {
            activeChatId = remaining.first().id
        }
        persist()
        showToast("对话已删除")
    }

    fun sendAiMessage(text: String) {
        val trimmed = text.trim()
        val session = chatSessions.firstOrNull { it.id == activeChatId } ?: return
        if (trimmed.isEmpty() || isSendingAi) return

        val userMsg = ChatMessage(
            id = "user-${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed,
            timestampLabel = "刚刚 · 我"
        )
        appendMessageToSession(session.id, userMsg)
        isSendingAi = true

        viewModelScope.launch {
            val result = AiChatClient.sendMessage(trimmed, session.messages)
            isSendingAi = false
            result.onSuccess { data ->
                appendMessageToSession(
                    session.id,
                    ChatMessage(
                        id = "ai-${System.currentTimeMillis()}",
                        isUser = false,
                        text = data.reply,
                        timestampLabel = "刚刚 · 温暖伴侣",
                        todoCard = data.suggestedTodo,
                        journalCard = data.suggestedJournal
                    )
                )
            }.onFailure { err ->
                appendMessageToSession(
                    session.id,
                    ChatMessage(
                        id = "err-${System.currentTimeMillis()}",
                        isUser = false,
                        text = "连接 AI 服务时遇到了一点状况：${err.message ?: "请检查网络与服务状态"}",
                        timestampLabel = "刚刚 · 状态提示",
                        isError = true
                    )
                )
            }
        }
    }

    private fun appendMessageToSession(sessionId: String, msg: ChatMessage) {
        chatSessions = chatSessions.map { s ->
            if (s.id != sessionId) s
            else {
                val nextTitle = if (s.title == "新的手账对话" && msg.isUser) {
                    msg.text.take(14) + if (msg.text.length > 14) "..." else ""
                } else s.title
                s.copy(
                    title = nextTitle,
                    timeLabel = "刚刚",
                    preview = msg.text.take(32) + if (msg.text.length > 32) "..." else "",
                    messages = s.messages + msg
                )
            }
        }
        persist()
    }

    fun saveTodoFromAi(card: ChatCardTodo) {
        val exists = todos.any { it.title == card.title && !it.completed }
        if (!exists) {
            val newTodo = TodoItem(
                id = "ai-todo-${System.currentTimeMillis()}",
                title = card.title,
                timeRange = card.timeSlot,
                category = card.category,
                priority = card.priority,
                completed = false,
                group = TodoGroup.TODAY,
                showOnHome = true
            )
            todos = listOf(newTodo) + todos
            persist()
            showToast("已将「${card.title}」加入今日待办")
        } else {
            showToast("正在前往今日待办视图")
        }
        activeTab = TabId.PLAN
    }

    fun saveJournalFromAi(card: ChatCardJournal) {
        draftTitle = card.title
        draftContent = card.excerpt
        draftMood = "宁静专注"
        isDayEditing = true
        journalView = JournalViewMode.DAY
        activeTab = TabId.JOURNAL
        showToast("已将随笔草稿导入今日日记编辑器 ✨")
    }

    fun updateProfile(name: String, handle: String, motto: String) {
        profile = profile.copy(name = name, handle = handle, motto = motto)
        persist()
        showToast("个人资料已更新 ✨")
    }

    fun restoreTrashItem(id: String) {
        val target = trashItems.firstOrNull { it.id == id } ?: return
        when (target.type) {
            TrashType.JOURNAL -> {
                target.originalJournal?.let { j ->
                    if (journals.none { it.id == j.id }) journals = listOf(j) + journals
                }
                showToast("已成功恢复 日记《${target.title}》")
            }
            TrashType.TODO -> {
                target.originalTodo?.let { t ->
                    if (todos.none { it.id == t.id }) todos = listOf(t) + todos
                }
                showToast("已成功恢复 待办“${target.title}”")
            }
        }
        trashItems = trashItems.filterNot { it.id == id }
        persist()
    }

    fun permanentDeleteTrash(id: String) {
        trashItems = trashItems.filterNot { it.id == id }
        persist()
        showToast("已彻底删除该项")
    }

    fun clearAllTrash() {
        trashItems = emptyList()
        persist()
        showToast("30天回收站已全部清空")
    }

    private fun persist() {
        runCatching {
            val root = JSONObject().apply {
                put("profile", JSONObject().apply {
                    put("name", profile.name)
                    put("handle", profile.handle)
                    put("badge", profile.badge)
                    put("motto", profile.motto)
                    put("avatarUrl", profile.avatarUrl)
                    put("streakDays", profile.streakDays)
                })
                put("todos", JSONArray().apply {
                    todos.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("title", t.title)
                            put("timeRange", t.timeRange)
                            put("dateLabel", t.dateLabel ?: "")
                            put("category", t.category.name)
                            put("priority", t.priority.name)
                            put("completed", t.completed)
                            put("group", t.group.name)
                            put("isFeatured", t.isFeatured)
                            put("showOnHome", t.showOnHome)
                            put("notes", t.notes ?: "")
                            put("customCategoryId", t.customCategoryId ?: "")
                            put("customCategoryLabel", t.customCategoryLabel ?: "")
                            put("customCategoryColorHex", t.customCategoryColorHex ?: 0L)
                        })
                    }
                })
                put("customTodoCategories", JSONArray().apply {
                    customTodoCategories.forEach { cat ->
                        put(JSONObject().apply {
                            put("id", cat.id)
                            put("label", cat.label)
                            put("colorHex", cat.colorHex)
                        })
                    }
                })
                put("journals", JSONArray().apply {
                    journals.forEach { j ->
                        put(JSONObject().apply {
                            put("id", j.id)
                            put("title", j.title)
                            put("date", j.date)
                            put("shortDate", j.shortDate)
                            put("monthKey", j.monthKey)
                            put("dayNum", j.dayNum ?: -1)
                            put("weekdayLabel", j.weekdayLabel ?: "")
                            put("time", j.time)
                            put("mood", j.mood)
                            put("moodTag", j.moodTag)
                            put("weatherTag", j.weatherTag)
                            put("tags", JSONArray(j.tags))
                            put("content", j.content)
                            put("location", j.location)
                            put("photoUrl", j.photoUrl ?: "")
                            put("photoCaption", j.photoCaption ?: "")
                            put("photoMeta", j.photoMeta ?: "")
                            put("photoCount", j.photoCount)
                        })
                    }
                })
                put("homeInspiration", JSONObject().apply {
                    put("text", homeInspirationText)
                    put("photoUrl", homeInspirationPhotoUrl ?: "")
                    put("location", homeInspirationLocation ?: "")
                    put("saved", homeInspirationSaved)
                })
            }
            prefs.edit().putString("state_v1", root.toString()).apply()
        }
    }

    private fun loadFromPrefs() {
        runCatching {
            val raw = prefs.getString("state_v1", null) ?: return
            val root = JSONObject(raw)
            root.optJSONObject("profile")?.let { p ->
                profile = profile.copy(
                    name = p.optString("name", profile.name),
                    handle = p.optString("handle", profile.handle),
                    motto = p.optString("motto", profile.motto)
                )
            }
            root.optJSONArray("todos")?.let { arr ->
                val list = mutableListOf<TodoItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        TodoItem(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            timeRange = o.getString("timeRange"),
                            dateLabel = o.optString("dateLabel").ifBlank { null },
                            category = TodoCategory.valueOf(o.getString("category")),
                            priority = TodoPriority.valueOf(o.getString("priority")),
                            completed = o.getBoolean("completed"),
                            group = TodoGroup.valueOf(o.getString("group")),
                            isFeatured = o.optBoolean("isFeatured", false),
                            showOnHome = o.optBoolean("showOnHome", false),
                            notes = o.optString("notes").ifBlank { null },
                            customCategoryId = o.optString("customCategoryId").ifBlank { null },
                            customCategoryLabel = o.optString("customCategoryLabel").ifBlank { null },
                            customCategoryColorHex = o.optLong("customCategoryColorHex", 0L).takeIf { it != 0L }
                        )
                    )
                }
                if (list.isNotEmpty()) todos = list
            }
            root.optJSONArray("customTodoCategories")?.let { arr ->
                val list = mutableListOf<CustomTodoCategory>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        CustomTodoCategory(
                            id = o.getString("id"),
                            label = o.getString("label"),
                            colorHex = o.getLong("colorHex")
                        )
                    )
                }
                customTodoCategories = list
            }
            root.optJSONArray("journals")?.let { arr ->
                val list = mutableListOf<JournalEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val tagsArr = o.optJSONArray("tags")
                    val tagsList = mutableListOf<String>()
                    if (tagsArr != null) {
                        for (tIdx in 0 until tagsArr.length()) {
                            tagsList.add(tagsArr.getString(tIdx))
                        }
                    }
                    val rawDayNum = o.optInt("dayNum", -1)
                    list.add(
                        JournalEntry(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            date = o.getString("date"),
                            shortDate = o.getString("shortDate"),
                            monthKey = o.getString("monthKey"),
                            dayNum = if (rawDayNum > 0) rawDayNum else null,
                            weekdayLabel = o.optString("weekdayLabel").ifBlank { null },
                            time = o.getString("time"),
                            mood = o.getString("mood"),
                            moodTag = o.getString("moodTag"),
                            weatherTag = o.getString("weatherTag"),
                            tags = tagsList,
                            content = o.getString("content"),
                            location = o.getString("location"),
                            photoUrl = o.optString("photoUrl").ifBlank { null },
                            photoCaption = o.optString("photoCaption").ifBlank { null },
                            photoMeta = o.optString("photoMeta").ifBlank { null },
                            photoCount = o.optInt("photoCount", 0)
                        )
                    )
                }
                if (list.isNotEmpty()) journals = list
            }
            root.optJSONObject("homeInspiration")?.let { insp ->
                homeInspirationText = insp.optString("text", "")
                homeInspirationPhotoUrl = insp.optString("photoUrl").ifBlank { null }
                homeInspirationLocation = insp.optString("location").ifBlank { null }
                homeInspirationSaved = insp.optBoolean("saved", false)
            }
        }
    }
}