package com.infinite.xuri.data

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.infinite.xuri.BuildConfig
import com.infinite.xuri.data.image.LocalImageStore
import com.infinite.xuri.data.local.AppDatabase
import com.infinite.xuri.data.location.DeviceLocationHelper
import com.infinite.xuri.data.local.ChatDao
import com.infinite.xuri.data.local.ChatMessageEntity
import com.infinite.xuri.data.local.ChatSessionEntity
import com.infinite.xuri.data.repository.ChatRepository
import com.infinite.xuri.data.repository.JournalRepository
import com.infinite.xuri.data.repository.TodoRepository
import com.infinite.xuri.data.repository.fake.FakeChatRepository
import com.infinite.xuri.data.repository.fake.FakeJournalRepository
import com.infinite.xuri.data.repository.fake.FakeTodoRepository
import com.infinite.xuri.data.repository.remote.RemoteChatRepository
import com.infinite.xuri.data.repository.remote.RemoteJournalRepository
import com.infinite.xuri.data.repository.remote.RemoteTodoRepository
import com.google.gson.Gson
import com.infinite.xuri.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val NEW_CHAT_TITLE = "新的手账对话"
private const val WELCOME_TEXT = "你好呀！我已经准备好倾听你的想法了。无论是整理今日待办、润色一段心情日记，还是聊聊此刻的思绪，都可以直接告诉我。"
private val DEFAULT_MOOD_OPTIONS = listOf(
    MoodOption("🌿", "宁静专注"),
    MoodOption("☕", "醇香晨咖"),
    MoodOption("🌤️", "微风晴朗"),
    MoodOption("✨", "灵感闪现")
)
private val COORDINATE_PAIR_REGEX = Regex("""^-?\d+(?:\.\d+)?,\s*-?\d+(?:\.\d+)?$""")

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("warm_paper_journal_prefs", Context.MODE_PRIVATE)

    // 数据源分流：debug 默认走假数据，切 BuildConfig.USE_MOCK_DATA=false 走真实接口
    private val useMockData = BuildConfig.USE_MOCK_DATA
    private val currentUserId = AppConfig.CURRENT_USER_ID
    private val todoRepository: TodoRepository =
        if (useMockData) FakeTodoRepository() else RemoteTodoRepository()
    private val journalRepository: JournalRepository =
        if (useMockData) FakeJournalRepository() else RemoteJournalRepository()
    private val chatRepository: ChatRepository =
        if (useMockData) FakeChatRepository() else RemoteChatRepository()
    private val chatDao: ChatDao = AppDatabase.get(application).chatDao()
    private val imageStore = LocalImageStore(application)

    var activeTab by mutableStateOf(TabId.HOME)
        private set

    var profile by mutableStateOf(
        if (useMockData) InitialData.INITIAL_PROFILE else InitialData.INITIAL_PROFILE.copy(streakDays = 0)
    )
        private set

    var todos by mutableStateOf(if (useMockData) InitialData.INITIAL_TODOS else emptyList())
        private set

    var timelineNodes by mutableStateOf(if (useMockData) InitialData.INITIAL_TIMELINE_NODES else emptyList())
        private set

    var journals by mutableStateOf(if (useMockData) InitialData.INITIAL_JOURNALS else emptyList())
        private set

    var chatSessions by mutableStateOf<List<ChatSession>>(emptyList())
        private set

    var activeChatId by mutableStateOf("")
        private set

    var trashItems by mutableStateOf(if (useMockData) InitialData.INITIAL_TRASH_ITEMS else emptyList())
        private set

    var journalView by mutableStateOf(JournalViewMode.DAY)
        private set

    var selectedJournalId by mutableStateOf(if (useMockData) "aug4" else "")
        private set

    var draftTitle by mutableStateOf("")
    var draftContent by mutableStateOf("")
    var draftMood by mutableStateOf("宁静专注")
    var draftPhotoUrls by mutableStateOf<List<String>>(emptyList())
    var draftLocation by mutableStateOf<String?>(null)
    var isDayEditing by mutableStateOf(true)

    var homeInspirationText by mutableStateOf("")
        private set
    var homeInspirationMood by mutableStateOf("宁静专注")
        private set
    var homeInspirationPhotoUrls by mutableStateOf<List<String>>(emptyList())
        private set
    var homeInspirationLocation by mutableStateOf<String?>(null)
        private set
    var homeInspirationSaved by mutableStateOf(false)
        private set

    var todayWeatherLabel by mutableStateOf(
        solarTermForDate(java.time.LocalDate.now()).weatherLabel
    )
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

    var customMoodOptions by mutableStateOf(DEFAULT_MOOD_OPTIONS)
        private set

    var recentMoodLabels by mutableStateOf(DEFAULT_MOOD_OPTIONS.map { it.label })
        private set

    var recentLocations by mutableStateOf<List<String>>(emptyList())
        private set

    var todoToDelete by mutableStateOf<TodoItem?>(null)
        private set

    /** AI 卡片点击后请求待办页滚动定位到的待办 id（消费后清空）。 */
    var todoScrollTargetId by mutableStateOf<String?>(null)
        private set

    /** 从 AI 日记卡片进入详情页时是否直接进入编辑态。 */
    var journalStartEditing by mutableStateOf(false)
        private set

    fun clearTodoScrollTarget() {
        todoScrollTargetId = null
    }

    var isTodayExistsDialogOpen by mutableStateOf(false)
        private set

    var pendingDaySaveConfirm by mutableStateOf(false)
        private set

    var pendingInspirationTransfer by mutableStateOf(false)
        private set

    private data class PendingDaySave(
        val title: String,
        val content: String,
        val moodLabel: String,
        val moodEmoji: String,
        val photoUrls: List<String>,
        val location: String?,
        val finish: Boolean
    ) {
        val hasUserDraft: Boolean
            get() = title.isNotBlank() || content.isNotBlank() || photoUrls.isNotEmpty()
    }

    private var pendingDaySave: PendingDaySave? = null
    private var hasConfirmedEditTodayJournal by mutableStateOf(false)

    fun todayJournalEntry(): JournalEntry? = journals.firstOrNull { isTodayJournal(it) }

    var hasUnreadNotifications by mutableStateOf(true)

    // 尚未发过消息的新对话：仅前端持有 UUID 草稿，不预先写 Room，首发 /xuri/chat 时由后端建会话
    private var pendingSessionId: String? = null
    private var pendingSessionTitle: String = NEW_CHAT_TITLE

    /** 本次会话中由 AI 新建（而非编辑已有）的日记 id，用于区分日记卡片的「新建」与「编辑」跳转。 */
    var aiCreatedJournalIds by mutableStateOf<Set<String>>(emptySet())
        private set

    private var persistDebounceJob: Job? = null
    private val persistMutex = Mutex()
    private var persistSequence = 0L
    private var latestWrittenSequence = 0L

    init {
        loadFromPrefs()
        viewModelScope.launch {
            val cachedCoords = DeviceLocationHelper.peekCachedCoordinates(getApplication())
            if (cachedCoords != null) {
                refreshWeatherForCoordinates(cachedCoords.first, cachedCoords.second)
            }
        }
        viewModelScope.launch {
            if (useMockData) {
                loadChatSessionsFromRoom()
            } else {
                // 先展示 Room 缓存垫底，再以后端会话列表与消息覆盖缓存
                loadChatSessionsFromRoomCache()
                refreshChatSessionsFromRemote(loadActiveMessages = true)
            }
        }
        if (!useMockData) {
            refreshFromRemote()
        }
    }

    /** 真实接口模式下，启动时从后端拉取待办与日记覆盖本地缓存。 */
    private fun refreshFromRemote() {
        viewModelScope.launch {
            todoRepository.getAll(currentUserId).onSuccess {
                todos = sortTodosForDisplay(it)
                persist()
            }
            journalRepository.getAll(currentUserId).onSuccess {
                journals = it
                if (selectedJournalId.isBlank() || journals.none { j -> j.id == selectedJournalId }) {
                    selectedJournalId = journals.firstOrNull()?.id.orEmpty()
                }
                if (it.any { j -> isTodayJournal(j) } &&
                    !hasConfirmedEditTodayJournal &&
                    draftTitle.isBlank() &&
                    draftContent.isBlank() &&
                    draftPhotoUrls.isEmpty()
                ) {
                    isDayEditing = false
                }
                profile = profile.copy(streakDays = computeJournalStreakDays(it))
                persist()
            }
        }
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
        if (tab == TabId.AI_CHAT && !useMockData) {
            // 进入聊天页时刷新后端会话列表与当前会话消息
            viewModelScope.launch {
                refreshChatSessionsFromRemote(loadActiveMessages = true)
            }
        }
    }

    fun changeJournalView(view: JournalViewMode) {
        journalView = view
        if (view == JournalViewMode.DAY &&
            todayJournalEntry() != null &&
            !hasConfirmedEditTodayJournal &&
            draftTitle.isBlank() &&
            draftContent.isBlank() &&
            draftPhotoUrls.isEmpty()
        ) {
            isDayEditing = false
        }
    }

    fun openJournalDetail(entryId: String, startEditing: Boolean = false) {
        selectedJournalId = entryId
        journalStartEditing = startEditing
        journalView = JournalViewMode.DETAIL
    }

    fun handleJournalFab() {
        val todayEntry = todayJournalEntry()
        if (todayEntry != null) {
            pendingDaySave = null
            pendingDaySaveConfirm = false
            pendingInspirationTransfer = false
            isTodayExistsDialogOpen = true
        } else {
            hasConfirmedEditTodayJournal = false
            isDayEditing = true
            journalView = JournalViewMode.DAY
            activeTab = TabId.JOURNAL
            showToast("已进入今日日记创建页 ✍️")
        }
    }

    fun requestToggleDayEditing(nextEditing: Boolean) {
        if (!nextEditing) {
            isDayEditing = false
            showToast("已切换至预览模式")
            return
        }
        val todayEntry = todayJournalEntry()
        if (todayEntry != null && !hasConfirmedEditTodayJournal) {
            pendingDaySave = null
            pendingDaySaveConfirm = false
            pendingInspirationTransfer = false
            isTodayExistsDialogOpen = true
            return
        }
        if (todayEntry != null && draftTitle.isBlank() && draftContent.isBlank() && draftPhotoUrls.isEmpty()) {
            loadTodayEntryIntoDraft(todayEntry)
        }
        isDayEditing = true
        showToast("已切换至编辑状态")
    }

    fun dismissTodayExistsDialog() {
        isTodayExistsDialogOpen = false
        pendingDaySave = null
        pendingDaySaveConfirm = false
        pendingInspirationTransfer = false
    }

    fun deleteOriginalTodayJournal() {
        val pending = pendingDaySave
        val transferInspiration = pendingInspirationTransfer
        isTodayExistsDialogOpen = false
        pendingDaySave = null
        pendingDaySaveConfirm = false
        pendingInspirationTransfer = false
        hasConfirmedEditTodayJournal = false

        val todayEntry = todayJournalEntry()
        if (todayEntry == null) {
            if (transferInspiration) {
                executeInspirationTransferToJournal(todayEntry = null)
            } else {
                isDayEditing = true
                journalView = JournalViewMode.DAY
                activeTab = TabId.JOURNAL
            }
            return
        }

        viewModelScope.launch {
            journalRepository.delete(currentUserId, todayEntry.id)
                .onSuccess {
                    journals = journals.filterNot { it.id == todayEntry.id }
                    if (!useMockData) {
                        profile = profile.copy(streakDays = computeJournalStreakDays(journals))
                    }
                    trashItems = listOf(
                        TrashItem(
                            id = "trash-journal-${System.currentTimeMillis()}",
                            type = TrashType.JOURNAL,
                            title = todayEntry.title,
                            daysLeft = 30,
                            originalJournal = todayEntry
                        )
                    ) + trashItems
                    persist()

                    if (transferInspiration) {
                        resetDayDraft()
                        executeInspirationTransferToJournal(todayEntry = null)
                        showToast("已删除原日记《${todayEntry.title}》，开始新建今日日记 ✨")
                    } else if (pending != null && pending.hasUserDraft) {
                        upsertTodayEntry(
                            title = pending.title,
                            content = pending.content,
                            moodLabel = pending.moodLabel,
                            moodEmoji = pending.moodEmoji,
                            photoUrls = pending.photoUrls,
                            location = pending.location,
                            finish = pending.finish
                        )
                    } else {
                        resetDayDraft()
                        isDayEditing = true
                        journalView = JournalViewMode.DAY
                        activeTab = TabId.JOURNAL
                        showToast("已删除原日记《${todayEntry.title}》，可新建今日日记 ✍️")
                    }
                }
                .onFailure { showToast("删除原日记失败：${it.message}") }
        }
    }

    fun confirmEnterDayEditor() {
        val pending = pendingDaySave
        val transferInspiration = pendingInspirationTransfer
        isTodayExistsDialogOpen = false
        pendingDaySave = null
        pendingDaySaveConfirm = false
        pendingInspirationTransfer = false
        hasConfirmedEditTodayJournal = true

        val todayEntry = todayJournalEntry()
        if (transferInspiration) {
            executeInspirationTransferToJournal(todayEntry = todayEntry)
            return
        }

        if (pending != null) {
            if (pending.hasUserDraft || todayEntry == null) {
                upsertTodayEntry(
                    title = pending.title,
                    content = pending.content,
                    moodLabel = pending.moodLabel,
                    moodEmoji = pending.moodEmoji,
                    photoUrls = pending.photoUrls,
                    location = pending.location,
                    finish = pending.finish
                )
                return
            }
            loadTodayEntryIntoDraft(todayEntry)
            isDayEditing = true
            journalView = JournalViewMode.DAY
            activeTab = TabId.JOURNAL
            showToast("已载入今日原日记，可开始编辑 ✍️")
            return
        }

        if (todayEntry != null && ((draftTitle.isBlank() && draftContent.isBlank() && draftPhotoUrls.isEmpty()) || !isDayEditing)) {
            loadTodayEntryIntoDraft(todayEntry)
        }
        isDayEditing = true
        journalView = JournalViewMode.DAY
        activeTab = TabId.JOURNAL
        showToast("已进入今日日记编辑 ✍️")
    }

    private fun loadTodayEntryIntoDraft(todayEntry: JournalEntry) {
        draftTitle = todayEntry.title
        draftContent = todayEntry.content
        val entryMood = todayEntry.moodTag.removePrefix("心情 · ").trim()
        if (entryMood.isNotBlank()) {
            if (customMoodOptions.none { it.label == entryMood }) {
                customMoodOptions = customMoodOptions + MoodOption(
                    emoji = todayEntry.mood.ifBlank { "😊" },
                    label = entryMood
                )
                persist()
            }
            draftMood = entryMood
        }
        draftPhotoUrls = todayEntry.allPhotoUrls
        draftLocation = todayEntry.location.ifBlank { null }
    }

    private fun resetDayDraft() {
        draftTitle = ""
        draftContent = ""
        draftPhotoUrls = emptyList()
        draftLocation = null
        isDayDraftStaged = false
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
        val current = todos.firstOrNull { it.id == id } ?: return
        val nextCompleted = !current.completed
        val updated = current.copy(
            completed = nextCompleted,
            status = if (nextCompleted) TodoStatus.COMPLETED else TodoStatus.PENDING
        )
        viewModelScope.launch {
            todoRepository.update(currentUserId, updated)
                .onSuccess { item ->
                    todos = sortTodosForDisplay(todos.map { if (it.id == id) item else it })
                    persist()
                    if (nextCompleted) showToast("已完成待办，很棒！")
                }
                .onFailure { showToast("更新待办失败：${it.message}") }
        }
    }

    fun createTodo(
        title: String,
        date: String,
        startTime: String?,
        endTime: String?,
        category: TodoCategory,
        notes: String,
        customCategory: CustomTodoCategory? = null
    ) {
        val selection = resolveTodoTimeSelection(date, startTime, endTime)
        if (selection is TodoTimeSelection.Invalid) {
            showToast(selection.message)
            return
        }
        selection as TodoTimeSelection.Valid
        val (group, parsedDateLabel) = resolveTodoDate(date)

        val newItem = TodoItem(
            id = "todo-${System.currentTimeMillis()}",
            title = title,
            timeRange = selection.timeRange,
            dateLabel = parsedDateLabel,
            todoDate = selection.todoDate,
            startAt = selection.startAt,
            endAt = selection.endAt,
            allDay = selection.allDay,
            category = if (customCategory != null) TodoCategory.OTHER else category,
            priority = TodoPriority.MID,
            completed = false,
            status = TodoStatus.PENDING,
            group = group,
            notes = notes.ifBlank { null },
            showOnHome = group == TodoGroup.TODAY,
            customCategoryId = customCategory?.id,
            customCategoryLabel = customCategory?.label,
            customCategoryColorHex = customCategory?.colorHex
        )
        viewModelScope.launch {
            todoRepository.create(currentUserId, newItem)
                .onSuccess { item ->
                    todos = sortTodosForDisplay(listOf(item) + todos)
                    persist()
                    showToast("待办「$title」创建成功！🌿")
                }
                .onFailure { showToast("待办创建失败：${it.message}") }
        }
    }

    fun updateTodo(
        id: String,
        title: String,
        date: String,
        startTime: String?,
        endTime: String?,
        category: TodoCategory,
        notes: String,
        customCategory: CustomTodoCategory? = null
    ) {
        val selection = resolveTodoTimeSelection(date, startTime, endTime)
        if (selection is TodoTimeSelection.Invalid) {
            showToast(selection.message)
            return
        }
        selection as TodoTimeSelection.Valid
        val (group, parsedDateLabel) = resolveTodoDate(date)
        val current = todos.firstOrNull { it.id == id } ?: return
        val updated = current.copy(
            title = title,
            timeRange = selection.timeRange,
            dateLabel = parsedDateLabel,
            todoDate = selection.todoDate ?: current.todoDate,
            startAt = selection.startAt,
            endAt = selection.endAt,
            allDay = selection.allDay,
            category = if (customCategory != null) TodoCategory.OTHER else category,
            group = group,
            notes = notes.ifBlank { null },
            showOnHome = if (group == current.group) current.showOnHome else group == TodoGroup.TODAY,
            customCategoryId = customCategory?.id,
            customCategoryLabel = customCategory?.label,
            customCategoryColorHex = customCategory?.colorHex
        )
        viewModelScope.launch {
            todoRepository.update(currentUserId, updated)
                .onSuccess { item ->
                    todos = sortTodosForDisplay(todos.map { if (it.id == id) item else it })
                    persist()
                    showToast("待办「$title」已更新 ✨")
                }
                .onFailure { showToast("待办更新失败：${it.message}") }
        }
    }

    /**
     * 查找与（date, startTime, endTime）冲突的待办：同一天、未完成、非全天、时间区间重叠。
     * 编辑时通过 excludeId 排除自身；全天（两个时间都为空）时不视为冲突。
     */
    fun findTodoConflict(
        date: String,
        startTime: String?,
        endTime: String?,
        excludeId: String? = null
    ): TodoItem? {
        val selection = resolveTodoTimeSelection(date, startTime, endTime)
        if (selection !is TodoTimeSelection.Valid || selection.allDay) return null
        val normalizedDate = selection.todoDate ?: normalizeTodoDate(date) ?: return null
        val targetStart = parseTodoDateTime(selection.startAt) ?: return null
        val targetEnd = parseTodoDateTime(selection.endAt) ?: return null
        return todos.firstOrNull { other ->
            other.id != excludeId &&
                    other.todoDate == normalizedDate &&
                    !other.completed &&
                    other.status != TodoStatus.CANCELLED &&
                    !other.allDay &&
                    other.scheduleSlot()?.let { (otherStart, otherEnd) ->
                        targetStart < otherEnd && targetEnd > otherStart
                    } == true
        }
    }

    private fun resolveTodoDate(date: String): Pair<TodoGroup, String?> {
        val normalized = normalizeTodoDate(date) ?: date.trim().replace("/", "-")
        val parsed = runCatching { java.time.LocalDate.parse(normalized) }.getOrNull()
        val today = java.time.LocalDate.now()
        val group = when {
            parsed == today -> TodoGroup.TODAY
            parsed == today.plusDays(1) -> TodoGroup.TOMORROW
            parsed != null && parsed < today -> TodoGroup.YESTERDAY
            else -> TodoGroup.FUTURE
        }
        val parsedDateLabel = if (parsed != today && parsed != today.plusDays(1)) {
            parsed?.let { "${it.monthValue}月${it.dayOfMonth}日" } ?: normalized.ifBlank { null }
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
        viewModelScope.launch {
            todoRepository.delete(currentUserId, target.id)
                .onSuccess {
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
                .onFailure { showToast("删除待办失败：${it.message}") }
        }
    }

    fun moveTodoUp(id: String) {
        val idx = todos.indexOfFirst { it.id == id }
        if (idx <= 0) return
        val item = todos[idx]
        val prevIdx = (idx - 1 downTo 0).firstOrNull { todos[it].group == item.group } ?: return
        val mutable = todos.toMutableList()
        mutable.removeAt(idx)
        mutable.add(prevIdx, item)
        todos = mutable
        persist()
        showToast("已调整待办顺序（仅本地展示顺序）")
    }

    fun cycleTimelineStatus(nodeId: String) {
        val realTodo = todos.firstOrNull { it.id == nodeId }
        if (realTodo != null) {
            val next = realTodo.status.next()
            val updated = realTodo.copy(
                status = next,
                completed = next == TodoStatus.COMPLETED
            )
            viewModelScope.launch {
                todoRepository.update(currentUserId, updated)
                    .onSuccess { item ->
                        todos = sortTodosForDisplay(todos.map { if (it.id == nodeId) item else it })
                        persist()
                        showToast("${item.title} · 已更新为「${item.status.label}」")
                    }
                    .onFailure { showToast("更新待办状态失败：${it.message}") }
            }
            return
        }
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
        persist(delayMs = 260L)
    }

    /** 首页灵感卡片：追加一张或多张配图，先立即展示，再后台复制到私有目录。 */
    fun addHomeInspirationPhotos(photoUrls: List<String>) {
        val cleaned = photoUrls.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return
        homeInspirationPhotoUrls = homeInspirationPhotoUrls + cleaned
        if (homeInspirationSaved) {
            homeInspirationSaved = false
        }
        persist()
        viewModelScope.launch {
            val replacements = cleaned.associateWith { imageStore.persistLocal(it) ?: it }
            val next = homeInspirationPhotoUrls.map { replacements[it] ?: it }
            if (next != homeInspirationPhotoUrls) {
                homeInspirationPhotoUrls = next
                persist()
            }
        }
    }

    /** 首页灵感卡片：删除指定位置的配图。 */
    fun removeHomeInspirationPhoto(index: Int) {
        if (index !in homeInspirationPhotoUrls.indices) return
        homeInspirationPhotoUrls = homeInspirationPhotoUrls.filterIndexed { i, _ -> i != index }
        if (homeInspirationSaved) {
            homeInspirationSaved = false
        }
        persist()
    }

    fun recentMoodOptions(limit: Int = 3): List<MoodOption> {
        val byLabel = customMoodOptions.associateBy { it.label }
        val ordered = recentMoodLabels.mapNotNull { byLabel[it] } +
                customMoodOptions.filter { opt -> recentMoodLabels.none { it == opt.label } }
        return ordered.distinctBy { it.label }.take(limit)
    }

    private fun touchRecentMood(moodLabel: String) {
        val trimmed = moodLabel.trim()
        if (trimmed.isEmpty()) return
        recentMoodLabels = (listOf(trimmed) + recentMoodLabels.filterNot { it == trimmed }).distinct()
    }

    fun addCustomMoodOption(emoji: String, label: String, selectForHome: Boolean = false) {
        val trimmedLabel = label.trim().take(24)
        if (trimmedLabel.isEmpty()) return
        val trimmedEmoji = emoji.trim().ifEmpty { "😊" }.take(8)
        customMoodOptions = if (customMoodOptions.any { it.label == trimmedLabel }) {
            customMoodOptions.map {
                if (it.label == trimmedLabel) MoodOption(trimmedEmoji, trimmedLabel) else it
            }
        } else {
            customMoodOptions + MoodOption(trimmedEmoji, trimmedLabel)
        }
        touchRecentMood(trimmedLabel)
        if (selectForHome) {
            homeInspirationMood = trimmedLabel
            if (homeInspirationSaved) {
                homeInspirationSaved = false
            }
        } else {
            draftMood = trimmedLabel
        }
        persist()
        showToast("已保存心情标签：$trimmedEmoji $trimmedLabel")
    }

    fun editMoodOption(
        oldLabel: String,
        newEmoji: String,
        newLabel: String,
        selectForHome: Boolean
    ) {
        val trimmedLabel = newLabel.trim().take(24)
        if (trimmedLabel.isEmpty()) return
        val trimmedEmoji = newEmoji.trim().ifEmpty { "😊" }.take(8)
        val previousEmoji = customMoodOptions.firstOrNull { it.label == oldLabel }?.emoji
        val unchanged = previousEmoji == trimmedEmoji && oldLabel == trimmedLabel

        val updatedList = mutableListOf<MoodOption>()
        var replaced = false
        for (option in customMoodOptions) {
            when {
                option.label == oldLabel -> {
                    if (!replaced && updatedList.none { it.label == trimmedLabel }) {
                        updatedList.add(MoodOption(trimmedEmoji, trimmedLabel))
                        replaced = true
                    }
                }
                option.label == trimmedLabel -> {
                    updatedList.add(MoodOption(trimmedEmoji, trimmedLabel))
                    replaced = true
                }
                else -> updatedList.add(option)
            }
        }
        if (!replaced) {
            updatedList.add(MoodOption(trimmedEmoji, trimmedLabel))
        }
        customMoodOptions = updatedList

        recentMoodLabels = (
                listOf(trimmedLabel) +
                        recentMoodLabels.map { if (it == oldLabel) trimmedLabel else it }.filterNot { it == trimmedLabel }
                ).distinct()

        if (selectForHome || homeInspirationMood == oldLabel || homeInspirationText.isBlank()) {
            homeInspirationMood = trimmedLabel
            if (homeInspirationSaved && selectForHome) {
                homeInspirationSaved = false
            }
        }
        if (!selectForHome || draftMood == oldLabel || (draftTitle.isBlank() && draftContent.isBlank())) {
            draftMood = trimmedLabel
        }
        persist()
        if (!unchanged) {
            showToast("已更新心情标签：$trimmedEmoji $trimmedLabel")
        }
    }

    fun updateHomeInspirationMood(moodLabel: String) {
        homeInspirationMood = moodLabel
        touchRecentMood(moodLabel)
        if (draftTitle.isBlank() && draftContent.isBlank()) {
            draftMood = moodLabel
        }
        if (homeInspirationSaved) {
            homeInspirationSaved = false
        }
        persist()
    }

    fun updateDraftMood(moodLabel: String) {
        draftMood = moodLabel
        touchRecentMood(moodLabel)
        if (homeInspirationText.isBlank()) {
            homeInspirationMood = moodLabel
        }
        persist(delayMs = 260L)
    }

    fun refreshWeatherForCoordinates(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            val live = DeviceLocationHelper.fetchLiveWeatherLabel(latitude, longitude)
            if (!live.isNullOrBlank() && live != todayWeatherLabel) {
                todayWeatherLabel = live
                persist()
            }
        }
    }

    fun addRecentLocation(location: String) {
        val trimmed = location.trim()
        if (trimmed.isEmpty() || COORDINATE_PAIR_REGEX.matches(trimmed)) return
        recentLocations = (listOf(trimmed) + recentLocations.filterNot { it == trimmed }).take(12)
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
                homeInspirationPhotoUrls.isNotEmpty() ||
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
        val todayEntry = journals.firstOrNull { isTodayJournal(it) }
        if (todayEntry != null) {
            pendingDaySave = null
            pendingDaySaveConfirm = false
            pendingInspirationTransfer = true
            isTodayExistsDialogOpen = true
            return
        }
        executeInspirationTransferToJournal(todayEntry = null)
    }

    private fun executeInspirationTransferToJournal(todayEntry: JournalEntry?) {
        val trimmedContent = homeInspirationText.trim()
        val hasAnyInput = trimmedContent.isNotEmpty() ||
                homeInspirationPhotoUrls.isNotEmpty() ||
                homeInspirationLocation != null

        if (todayEntry != null) {
            if (draftTitle.isBlank()) draftTitle = todayEntry.title
            if (draftContent.isBlank()) draftContent = todayEntry.content
            val entryMood = todayEntry.moodTag.removePrefix("心情 · ").trim()
            if (entryMood.isNotBlank()) {
                if (customMoodOptions.none { it.label == entryMood }) {
                    customMoodOptions = customMoodOptions + MoodOption(
                        emoji = todayEntry.mood.ifBlank { "😊" },
                        label = entryMood
                    )
                    persist()
                }
                draftMood = entryMood
            }
            if (draftPhotoUrls.isEmpty()) draftPhotoUrls = todayEntry.allPhotoUrls
            if (draftLocation.isNullOrBlank() && todayEntry.location.isNotBlank()) {
                draftLocation = todayEntry.location
            }
        }

        if (trimmedContent.isNotEmpty()) {
            draftContent = when {
                draftContent.isBlank() -> trimmedContent
                draftContent.trim() == trimmedContent || draftContent.contains(trimmedContent) -> draftContent
                else -> "${draftContent.trimEnd()}\n$trimmedContent"
            }
        }
        if (homeInspirationMood.isNotBlank()) {
            draftMood = homeInspirationMood
        }
        if (homeInspirationPhotoUrls.isNotEmpty()) {
            draftPhotoUrls = (draftPhotoUrls + homeInspirationPhotoUrls).distinct()
        }
        if (homeInspirationLocation != null) {
            draftLocation = homeInspirationLocation
        }

        hasConfirmedEditTodayJournal = todayEntry != null
        isDayEditing = true
        journalView = JournalViewMode.DAY
        activeTab = TabId.JOURNAL

        if (hasAnyInput) {
            homeInspirationText = ""
            homeInspirationPhotoUrls = emptyList()
            homeInspirationLocation = null
            homeInspirationSaved = false
            persist()
            showToast(
                if (todayEntry != null) "今日已有日记，已将首页灵感导入编辑页 ✨"
                else "已将首页灵感导入今日日记编辑页 ✨"
            )
        } else {
            showToast(
                if (todayEntry != null) "已进入今日日记编辑页 ✍️"
                else "已进入今日日记创建页 ✍️"
            )
        }
    }

    /** 是否处于「暂存草稿」状态（暂存只保存在本地，不写入数据库）。 */
    private var isDayDraftStaged by mutableStateOf(false)

    /**
     * 暂存草稿：只把当前内容保留在本地草稿里（持久化到本地缓存），不写数据库、不离开日视图。
     * 真正的落库由「保存」按钮走 saveDayEntry 完成。
     */
    fun saveDayDraft(
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        photoUrls: List<String>,
        location: String?
    ) {
        val todayEntry = todayJournalEntry()
        val stagedTitle = title.ifBlank { todayEntry?.title.orEmpty() }
        val stagedContent = content.ifBlank { todayEntry?.content.orEmpty() }
        val stagedPhotos = photoUrls.ifEmpty { todayEntry?.allPhotoUrls.orEmpty() }
        val stagedLocation = location ?: todayEntry?.location?.ifBlank { null }
        val hasInput = stagedTitle.isNotBlank() || stagedContent.isNotBlank() ||
                stagedPhotos.isNotEmpty() || stagedLocation != null
        if (!hasInput) {
            showToast("先写下一点今日内容再暂存哦 ✍️")
            return
        }
        draftTitle = stagedTitle
        draftContent = stagedContent
        draftMood = moodLabel
        draftPhotoUrls = stagedPhotos
        draftLocation = stagedLocation
        isDayDraftStaged = true
        hasConfirmedEditTodayJournal = todayEntry != null
        isDayEditing = true
        persist()
        showToast("今日日记已暂存，点击「保存」写入日记本 ✨")
    }

    /** 保存到数据库：将当前内容写入今日日记（创建或更新）。 */
    fun saveDayEntry(
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        photoUrls: List<String>,
        location: String?
    ) {
        if (todayJournalEntry() != null && !hasConfirmedEditTodayJournal) {
            pendingDaySave = PendingDaySave(title, content, moodLabel, moodEmoji, photoUrls, location, finish = true)
            pendingDaySaveConfirm = true
            pendingInspirationTransfer = false
            isTodayExistsDialogOpen = true
            return
        }
        upsertTodayEntry(title, content, moodLabel, moodEmoji, photoUrls, location, finish = true)
    }

    /** 将今日已保存日记的数据同步回日视图草稿卡片；若有未落库的暂存草稿则保留暂存内容。 */
    fun syncDayDraftFromEntry(entry: JournalEntry) {
        if (isDayDraftStaged) return
        loadTodayEntryIntoDraft(entry)
    }

    /** 今日日记的创建/更新入口：假数据与真实接口共用，走 journalRepository 分流。 */
    private fun upsertTodayEntry(
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        photoUrls: List<String>,
        location: String?,
        finish: Boolean
    ) {
        val today = java.time.LocalDate.now()
        val solarTerm = solarTermForDate(today)
        val shortMonthDay = formatShortMonthDay(today)
        val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val finalTitle = title.ifBlank { "$shortMonthDay 温暖手账" }
        val finalContent = content.ifBlank { "今日安静地度过了充实的一天，感谢自己留下的这一刻文字。" }
        val existing = journals.firstOrNull { isTodayJournal(it) }

        viewModelScope.launch {
            // 本地图片统一保存私有目录 file:// 路径用于预览
            val resolvedPhotoUrls = photoUrls.mapNotNull { persistPhotoLocal(it) }.filter { it.isNotBlank() }

            val draft = if (existing != null) {
                existing.copy(
                    title = finalTitle,
                    content = finalContent,
                    time = hhmm,
                    mood = moodEmoji,
                    moodTag = "心情 · $moodLabel",
                    tags = listOf("今日日记", moodLabel),
                    location = location ?: existing.location,
                    photoUrl = resolvedPhotoUrls.firstOrNull(),
                    photoUrls = resolvedPhotoUrls,
                    photoCaption = if (resolvedPhotoUrls.isNotEmpty()) "$shortMonthDay 个人手账配图" else null,
                    photoMeta = if (resolvedPhotoUrls.isNotEmpty()) "本地相册上传" else null,
                    photoCount = resolvedPhotoUrls.size
                )
            } else {
                JournalEntry(
                    id = "day-${System.currentTimeMillis()}",
                    title = finalTitle,
                    date = formatJournalDate(today),
                    shortDate = formatMmDd(today),
                    monthKey = "${today.year}-${today.monthValue}",
                    dayNum = today.dayOfMonth,
                    weekdayLabel = "今天",
                    time = hhmm,
                    mood = moodEmoji,
                    moodTag = "心情 · $moodLabel",
                    weatherTag = todayWeatherLabel.ifBlank { solarTerm.weatherLabel },
                    tags = listOf("今日日记", moodLabel),
                    content = finalContent,
                    location = location ?: "书房 · 静心斋",
                    photoUrl = resolvedPhotoUrls.firstOrNull(),
                    photoUrls = resolvedPhotoUrls,
                    photoCaption = if (resolvedPhotoUrls.isNotEmpty()) "$shortMonthDay 个人手账配图" else null,
                    photoMeta = if (resolvedPhotoUrls.isNotEmpty()) "本地相册上传" else null,
                    photoCount = resolvedPhotoUrls.size
                )
            }

            val result = if (existing != null) {
                journalRepository.update(currentUserId, draft)
            } else {
                journalRepository.create(currentUserId, draft)
            }
            result.onSuccess { saved ->
                journals = if (existing != null) {
                    journals.map { if (it.id == saved.id) saved else it }
                } else {
                    listOf(saved) + journals
                }
                if (!useMockData) {
                    profile = profile.copy(streakDays = computeJournalStreakDays(journals))
                }
                persist()
                hasConfirmedEditTodayJournal = false
                isDayDraftStaged = false
                resetDayDraft()
                isDayEditing = false
                // 保存后停留在当前页面（不跳转），卡片通过同步逻辑展示已保存数据
                showToast(if (finish) "今日日记已保存！✨" else "今日日记已保存 ✨")
            }.onFailure { showToast("日记保存失败：${it.message}") }
        }
    }

    /**
     * 更新已有日记。photoUrls 传 null 表示不改动配图；传空列表表示清空全部配图；其余为完整的新配图列表。
     */
    fun updateJournalEntry(
        id: String,
        title: String? = null,
        content: String? = null,
        tags: List<String>? = null,
        photoUrls: List<String>? = null,
        photoCaption: String? = null,
        photoMeta: String? = null
    ) {
        val current = journals.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val resolvedPhotoUrls = if (photoUrls != null) {
                photoUrls.mapNotNull { persistPhotoLocal(it) }.filter { it.isNotBlank() }
            } else {
                current.allPhotoUrls
            }
            val updated = current.copy(
                title = title ?: current.title,
                content = content ?: current.content,
                tags = tags ?: current.tags,
                photoUrl = resolvedPhotoUrls.firstOrNull(),
                photoUrls = resolvedPhotoUrls,
                photoCaption = if (resolvedPhotoUrls.isEmpty()) null else (photoCaption ?: current.photoCaption),
                photoMeta = if (resolvedPhotoUrls.isEmpty()) null else (photoMeta ?: current.photoMeta),
                photoCount = resolvedPhotoUrls.size
            )
            journalRepository.update(currentUserId, updated)
                .onSuccess { saved ->
                    journals = journals.map { if (it.id == id) saved else it }
                    persist()
                }
                .onFailure { showToast("日记更新失败：${it.message}") }
        }
    }

    fun deleteJournalEntry(entry: JournalEntry) {
        viewModelScope.launch {
            journalRepository.delete(currentUserId, entry.id)
                .onSuccess {
                    journals = journals.filterNot { it.id == entry.id }
                    if (!useMockData) {
                        profile = profile.copy(streakDays = computeJournalStreakDays(journals))
                    }
                    if (isTodayJournal(entry) && journals.none { isTodayJournal(it) }) {
                        hasConfirmedEditTodayJournal = false
                        resetDayDraft()
                        isDayEditing = true
                    }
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
                .onFailure { showToast("删除日记失败：${it.message}") }
        }
    }

    fun selectChatSession(id: String) {
        activeChatId = id
        if (useMockData || id == pendingSessionId) return
        // 切换会话：从后端加载该会话消息并覆盖 Room 缓存
        viewModelScope.launch {
            if (fetchAndCacheMessages(id)) {
                reloadChatSessions()
            }
        }
    }

    fun startNewChat() {
        if (useMockData) {
            viewModelScope.launch {
                val newSession = ensureNewSession()
                chatSessions = listOf(newSession) + chatSessions
                activeChatId = newSession.id
                showToast("已开始新的手账对话 ✨")
            }
            return
        }
        // 真实模式：前端生成 UUID 草稿，不预先写 Room，也不请求后端；发第一条消息时由后端创建会话
        val id = UUID.randomUUID().toString()
        pendingSessionId = id
        pendingSessionTitle = NEW_CHAT_TITLE
        activeChatId = id
        val draft = buildPendingSession(id)
        chatSessions = listOf(draft) + chatSessions.filterNot { it.id == id }
        showToast("已开始新的手账对话 ✨")
    }

    fun renameChatSession(id: String, newTitle: String) {
        viewModelScope.launch {
            // 后端暂未提供会话重命名接口（如后续实现可在此补充远程调用），先更新本地缓存 / 待发草稿
            if (id == pendingSessionId) {
                pendingSessionTitle = newTitle
                chatSessions = chatSessions.map { if (it.id == id) it.copy(title = newTitle) else it }
            } else {
                chatDao.getSession(id)?.let {
                    chatDao.updateSession(it.copy(title = newTitle))
                }
                reloadChatSessions()
            }
            showToast("对话名称已更新")
        }
    }

    fun deleteChatSession(id: String) {
        viewModelScope.launch {
            if (!useMockData && id != pendingSessionId) {
                chatRepository.deleteSession(id)
                    .onFailure { showToast("删除会话失败：${it.message}") }
            }
            if (id == pendingSessionId) {
                pendingSessionId = null
                pendingSessionTitle = NEW_CHAT_TITLE
            }
            chatDao.deleteMessages(id)
            chatDao.deleteSessionById(id)
            if (!useMockData) {
                // 删除后刷新后端会话列表
                refreshChatSessionsFromRemote(loadActiveMessages = true)
            } else {
                var sessions = buildChatSessions(chatDao.getAllSessions())
                if (sessions.isEmpty()) {
                    sessions = listOf(ensureNewSession())
                }
                chatSessions = sessions
                if (activeChatId == id || activeChatId.isEmpty()) {
                    activeChatId = sessions.first().id
                }
            }
            showToast("对话已删除")
        }
    }

    fun sendAiMessage(text: String) {
        val trimmed = text.trim()
        val sessionId = activeChatId
        if (trimmed.isEmpty() || isSendingAi || sessionId.isEmpty()) return

        val now = System.currentTimeMillis()
        val userMsg = ChatMessage(
            id = "user-$now",
            isUser = true,
            text = trimmed,
            timestampLabel = "刚刚 · 我"
        )

        viewModelScope.launch {
            val isPendingSession = sessionId == pendingSessionId
            // history 取当前会话最近 6 条（不含本条用户消息与本地欢迎语）；后端只取 history[-6:]
            val recent = if (isPendingSession) {
                chatSessions.firstOrNull { it.id == sessionId }
                    ?.messages
                    ?.filterNot { it.id.startsWith("welcome-") || it.isError }
                    ?.takeLast(6)
                    .orEmpty()
            } else {
                chatDao.getRecentMessages(sessionId, 6).reversed().map { it.toChatMessage() }
            }

            // 首发消息时才把草稿会话写入 Room；session_id 与发送给后端的 session_id 保持一致
            if (chatDao.getSession(sessionId) == null) {
                chatDao.insertSession(
                    ChatSessionEntity(
                        id = sessionId,
                        title = pendingSessionTitle,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            if (isPendingSession) {
                pendingSessionId = null
                pendingSessionTitle = NEW_CHAT_TITLE
            }
            chatDao.insertMessage(userMsg.toEntity(sessionId, now))
            chatDao.getSession(sessionId)?.let { se ->
                val newTitle = if (se.title == NEW_CHAT_TITLE) {
                    trimmed.take(14) + if (trimmed.length > 14) "..." else ""
                } else se.title
                chatDao.updateSession(se.copy(title = newTitle, updatedAt = now))
            }
            reloadChatSessions()

            isSendingAi = true
            val result = chatRepository.sendMessage(currentUserId, sessionId, trimmed, recent)
            isSendingAi = false
            result.onSuccess { data ->
                data.suggestedJournal?.id?.takeIf { it.isNotBlank() }?.let { id ->
                    if (journals.none { it.id == id }) aiCreatedJournalIds = aiCreatedJournalIds + id
                }
                val aiMsg = ChatMessage(
                    id = "ai-$now",
                    isUser = false,
                    text = data.reply,
                    timestampLabel = "刚刚 · 温暖伴侣",
                    todoCard = data.suggestedTodo,
                    journalCard = data.suggestedJournal
                )
                chatDao.insertMessage(aiMsg.toEntity(sessionId, now + 1))
                reloadChatSessions()
                // AI 对话中可能直接增删改了日记或待办，同步拉取后端最新列表保持端云一致
                refreshFromRemote()
            }.onFailure { err ->
                val errMsg = ChatMessage(
                    id = "err-$now",
                    isUser = false,
                    text = "连接 AI 服务时遇到了一点状况：${err.message ?: "请检查网络与服务状态"}",
                    timestampLabel = "刚刚 · 状态提示",
                    isError = true
                )
                chatDao.insertMessage(errMsg.toEntity(sessionId, now + 1))
                reloadChatSessions()
            }
        }
    }

    // ===== 会话存储：后端为准 + Room 本地缓存降级 =====

    /** 真实模式启动/进入聊天页：拉取后端会话列表覆盖 Room，再加载当前会话消息。 */
    private suspend fun refreshChatSessionsFromRemote(loadActiveMessages: Boolean = true) {
        val remoteSessions = chatRepository.fetchSessions(currentUserId).getOrNull()
        if (remoteSessions == null) {
            // 后端不可用：保留 Room 缓存；缓存也为空时展示一个前端 UUID 草稿会话
            if (chatSessions.isEmpty()) {
                val fromRoom = buildChatSessions(chatDao.getAllSessions())
                if (fromRoom.isNotEmpty()) {
                    chatSessions = fromRoom
                    if (activeChatId.isBlank() || fromRoom.none { it.id == activeChatId }) {
                        activeChatId = fromRoom.first().id
                    }
                } else {
                    ensurePendingSessionState()
                }
            }
            return
        }

        // 后端暂未提供重命名接口：后端标题仍为默认值时，保留本地自定义标题，避免同步覆盖用户改名
        val localTitles = chatDao.getAllSessions().associate { it.id to it.title }
        val merged = remoteSessions.map { se ->
            val localTitle = localTitles[se.id]
            if (se.title == NEW_CHAT_TITLE && !localTitle.isNullOrBlank() && localTitle != NEW_CHAT_TITLE) {
                se.copy(title = localTitle)
            } else se
        }
        chatDao.deleteAllSessions()
        if (merged.isNotEmpty()) chatDao.insertSessions(merged)

        if (merged.any { it.id == activeChatId }) {
            if (loadActiveMessages) fetchAndCacheMessages(activeChatId)
        } else {
            pendingSessionId = null
            pendingSessionTitle = NEW_CHAT_TITLE
            if (merged.isNotEmpty()) {
                activeChatId = merged.first().id
                if (loadActiveMessages) fetchAndCacheMessages(activeChatId)
            } else {
                ensurePendingSessionState()
                return
            }
        }
        reloadChatSessions()
    }

    /** 拉取某会话全部消息并覆盖 Room 中该会话的消息缓存；失败时返回 false 保留缓存。 */
    private suspend fun fetchAndCacheMessages(sessionId: String): Boolean {
        val fetched = chatRepository.fetchMessages(sessionId).getOrNull() ?: return false
        chatDao.deleteMessages(sessionId)
        if (fetched.isNotEmpty()) {
            chatDao.insertMessages(fetched)
            // 同步刷新会话预览与更新时间
            chatDao.getSession(sessionId)?.let { se ->
                val lastText = fetched.lastOrNull()?.text.orEmpty()
                val preview = lastText.take(32) + if (lastText.length > 32) "..." else ""
                val lastAt = fetched.maxOfOrNull { it.createdAt } ?: se.updatedAt
                chatDao.updateSession(se.copy(preview = preview, updatedAt = maxOf(se.updatedAt, lastAt)))
            }
        }
        return true
    }

    private fun ensurePendingSessionState() {
        val id = UUID.randomUUID().toString()
        pendingSessionId = id
        pendingSessionTitle = NEW_CHAT_TITLE
        activeChatId = id
        chatSessions = listOf(buildPendingSession(id))
    }

    private fun buildPendingSession(id: String): ChatSession {
        val welcome = ChatMessage(
            id = "welcome-$id",
            isUser = false,
            text = WELCOME_TEXT,
            timestampLabel = "刚刚 · 温暖伴侣"
        )
        return ChatSession(
            id = id,
            title = pendingSessionTitle,
            group = "今天",
            timeLabel = "刚刚",
            preview = WELCOME_TEXT.take(32),
            messages = listOf(welcome)
        )
    }

    private suspend fun loadChatSessionsFromRoomCache() {
        val fromRoom = buildChatSessions(chatDao.getAllSessions())
        if (fromRoom.isEmpty()) {
            ensurePendingSessionState()
        } else {
            chatSessions = fromRoom
            if (activeChatId.isBlank() || fromRoom.none { it.id == activeChatId }) {
                activeChatId = fromRoom.first().id
            }
        }
    }

    /** 假数据模式：以 Room 为唯一数据源。 */
    private suspend fun loadChatSessionsFromRoom() {
        var sessions = buildChatSessions(chatDao.getAllSessions())
        if (sessions.isEmpty()) {
            ensureNewSession()
            sessions = buildChatSessions(chatDao.getAllSessions())
        }
        chatSessions = sessions
        if (activeChatId.isEmpty()) {
            activeChatId = sessions.first().id
        }
    }

    private suspend fun reloadChatSessions() {
        val fromRoom = buildChatSessions(chatDao.getAllSessions())
        val pending = pendingSessionId
            ?.takeIf { pid -> fromRoom.none { it.id == pid } }
            ?.let { buildPendingSession(it) }
        chatSessions = if (pending != null) listOf(pending) + fromRoom else fromRoom
    }

    private suspend fun buildChatSessions(sessionEntities: List<ChatSessionEntity>): List<ChatSession> =
        sessionEntities.map { se ->
            val messages = chatDao.getMessages(se.id).map { it.toChatMessage() }
            val lastText = messages.lastOrNull()?.text ?: se.preview.orEmpty()
            ChatSession(
                id = se.id,
                title = se.title,
                group = groupLabel(se.updatedAt),
                timeLabel = timeLabel(se.updatedAt),
                preview = lastText.take(32) + if (lastText.length > 32) "..." else "",
                messages = messages
            )
        }

    /** 假数据模式使用：本地直接创建并写入一个带欢迎语的会话。 */
    private suspend fun ensureNewSession(): ChatSession {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        chatDao.insertSession(ChatSessionEntity(id = id, title = NEW_CHAT_TITLE, createdAt = now, updatedAt = now))
        val welcome = ChatMessage(
            id = "welcome-$id",
            isUser = false,
            text = WELCOME_TEXT,
            timestampLabel = "刚刚 · 温暖伴侣"
        )
        chatDao.insertMessage(welcome.toEntity(id, now))
        return ChatSession(
            id = id,
            title = NEW_CHAT_TITLE,
            group = "今天",
            timeLabel = "刚刚",
            preview = WELCOME_TEXT.take(32),
            messages = listOf(welcome)
        )
    }

    private val chatCardGson = Gson()

    private fun ChatMessage.toEntity(sessionId: String, createdAt: Long): ChatMessageEntity =
        ChatMessageEntity(
            id = id,
            sessionId = sessionId,
            role = if (isUser) "user" else "assistant",
            text = text,
            createdAt = createdAt,
            todoCardJson = todoCard?.let { chatCardGson.toJson(it) },
            journalCardJson = journalCard?.let { chatCardGson.toJson(it) }
        )

    private fun ChatMessageEntity.toChatMessage(): ChatMessage = ChatMessage(
        id = id,
        isUser = role == "user",
        text = text,
        timestampLabel = timeLabel(createdAt) + if (role == "user") " · 我" else " · 温暖伴侣",
        todoCard = todoCardJson?.let {
            runCatching { chatCardGson.fromJson(it, ChatCardTodo::class.java) }.getOrNull()
        },
        journalCard = journalCardJson?.let {
            runCatching { chatCardGson.fromJson(it, ChatCardJournal::class.java) }.getOrNull()
        },
        isError = false
    )

    private fun timeLabel(ts: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))

    private fun groupLabel(ts: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        val now = Calendar.getInstance()
        val day = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR)
        val target = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        return when (day - target) {
            0 -> "今天"
            1 -> "昨天"
            else -> "更早"
        }
    }

    /** 将选图得到的临时 content:// URI 复制到私有目录 filesDir/journal_images/，返回可持久化的 file:// URI。 */
    private suspend fun persistPhotoLocal(photoUrl: String?): String? {
        if (photoUrl.isNullOrBlank()) return null
        return imageStore.persistLocal(photoUrl) ?: photoUrl
    }

    /** 日视图草稿：追加一张或多张配图，先立即展示，再后台复制到私有目录 filesDir/journal_images/。 */
    fun addDraftPhotos(photoUrls: List<String>) {
        val cleaned = photoUrls.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return
        draftPhotoUrls = draftPhotoUrls + cleaned
        persist()
        viewModelScope.launch {
            val replacements = cleaned.associateWith { imageStore.persistLocal(it) ?: it }
            val next = draftPhotoUrls.map { replacements[it] ?: it }
            if (next != draftPhotoUrls) {
                draftPhotoUrls = next
                persist()
            }
        }
    }

    /** 日视图草稿：删除指定位置配图（仅编辑态调用）。 */
    fun removeDraftPhoto(index: Int) {
        if (index !in draftPhotoUrls.indices) return
        draftPhotoUrls = draftPhotoUrls.filterIndexed { i, _ -> i != index }
        persist()
    }

    /**
     * 日视图卡片配图删除：
     * 编辑态删草稿里的图；预览态直接同步删除今日已保存日记里的对应图片并持久化。
     */
    fun removeDayPhoto(index: Int) {
        val todayEntry = todayJournalEntry()
        if (!isDayEditing && todayEntry != null) {
            val current = todayEntry.allPhotoUrls
            if (index !in current.indices) return
            val next = current.filterIndexed { i, _ -> i != index }
            draftPhotoUrls = next
            updateJournalEntry(todayEntry.id, photoUrls = next)
        } else {
            removeDraftPhoto(index)
        }
    }

    fun saveTodoFromAi(card: ChatCardTodo) {
        val cardId = card.id?.takeIf { it.isNotBlank() }
        if (cardId != null) {
            // 后端已创建/更新真实待办：按 id 跳到待办首页并滚动定位到对应条目
            val local = todos.firstOrNull { it.id == cardId }
            if (local != null) {
                activeTab = TabId.PLAN
                todoScrollTargetId = local.id
                showToast("已定位到待办「${local.title}」")
                return
            }
            viewModelScope.launch {
                val fetched = todoRepository.getAll(currentUserId).getOrNull()
                if (fetched != null) {
                    todos = sortTodosForDisplay(fetched)
                    persist()
                }
                val target = todos.firstOrNull { it.id == cardId }
                activeTab = TabId.PLAN
                if (target != null) {
                    todoScrollTargetId = target.id
                    showToast("已定位到待办「${target.title}」")
                } else {
                    showToast("未找到对应待办，可能已被删除")
                }
            }
            return
        }
        val exists = todos.any { it.title == card.title && !it.completed }
        if (!exists) {
            val todayIso = java.time.LocalDate.now().toString()
            val newTodo = TodoItem(
                id = "ai-todo-${System.currentTimeMillis()}",
                title = card.title,
                timeRange = card.timeSlot,
                todoDate = todayIso,
                category = card.category,
                priority = card.priority,
                completed = false,
                status = TodoStatus.PENDING,
                group = TodoGroup.TODAY,
                showOnHome = true
            )
            viewModelScope.launch {
                todoRepository.create(currentUserId, newTodo)
                    .onSuccess { item ->
                        todos = sortTodosForDisplay(listOf(item) + todos)
                        persist()
                        showToast("已将「${card.title}」加入今日待办")
                    }
                    .onFailure { showToast("加入待办失败：${it.message}") }
            }
        } else {
            showToast("正在前往今日待办视图")
        }
        activeTab = TabId.PLAN
    }

    fun saveJournalFromAi(card: ChatCardJournal) {
        val cardId = card.id?.takeIf { it.isNotBlank() }
        if (cardId != null) {
            // 后端已生成真实日记：按日期与新建/编辑状态分流跳转
            val local = journals.firstOrNull { it.id == cardId }
            if (local != null) {
                openJournalCardTarget(card, local)
                return
            }
            viewModelScope.launch {
                val fetched = journalRepository.getAll(currentUserId).getOrNull()
                if (fetched != null) {
                    journals = fetched
                    persist()
                }
                val target = journals.firstOrNull { it.id == cardId }
                if (target != null) {
                    openJournalCardTarget(card, target)
                } else {
                    showToast("未找到对应日记，可能已被删除")
                }
            }
            return
        }
        // 无 id 的草稿卡片：按今日新建处理，进入日视图并导入内容
        importJournalDraftToDayView(
            title = card.title,
            content = card.excerpt,
            toast = "已将随笔草稿导入今日日记编辑器 ✨"
        )
    }

    /**
     * 日记卡片跳转分流：
     * - 今日日记：跳到日记页日视图（新建时导入内容；编辑时直接进入日视图首页并载入该日记）
     * - 非今日日记：走现有详情编辑页
     */
    private fun openJournalCardTarget(card: ChatCardJournal, entry: JournalEntry) {
        if (isTodayJournal(entry)) {
            hasConfirmedEditTodayJournal = true
            if (entry.id in aiCreatedJournalIds) {
                importJournalDraftToDayView(
                    title = entry.title.ifBlank { card.title },
                    content = entry.content.ifBlank { card.excerpt },
                    toast = "已将今日日记导入编辑器 ✨"
                )
            } else {
                loadTodayEntryIntoDraft(entry)
                isDayEditing = true
                journalView = JournalViewMode.DAY
                activeTab = TabId.JOURNAL
                showToast("已进入今日日记")
            }
        } else {
            openJournalDetail(entry.id, startEditing = true)
            activeTab = TabId.JOURNAL
            showToast("已打开日记编辑页《${entry.title}》")
        }
    }

    private fun importJournalDraftToDayView(title: String, content: String, toast: String) {
        draftTitle = title
        draftContent = content
        draftMood = "宁静专注"
        isDayEditing = true
        journalView = JournalViewMode.DAY
        activeTab = TabId.JOURNAL
        showToast(toast)
    }

    private fun isTodayJournal(entry: JournalEntry): Boolean {
        val today = java.time.LocalDate.now()
        return entry.monthKey == "${today.year}-${today.monthValue}" && entry.dayNum == today.dayOfMonth
    }

    fun updateProfile(name: String, handle: String, motto: String) {
        profile = profile.copy(name = name, handle = handle, motto = motto)
        persist()
        showToast("个人资料已更新 ✨")
    }

    fun restoreTrashItem(id: String) {
        val target = trashItems.firstOrNull { it.id == id } ?: return
        if (useMockData) {
            when (target.type) {
                TrashType.JOURNAL -> {
                    target.originalJournal?.let { j ->
                        if (journals.none { it.id == j.id }) journals = listOf(j) + journals
                    }
                    showToast("已成功恢复 日记《${target.title}》")
                }
                TrashType.TODO -> {
                    target.originalTodo?.let { t ->
                        if (todos.none { it.id == t.id }) todos = sortTodosForDisplay(listOf(t) + todos)
                    }
                    showToast("已成功恢复 待办“${target.title}”")
                }
            }
            trashItems = trashItems.filterNot { it.id == id }
            persist()
            return
        }

        // 真实接口模式：后端 DELETE 为物理删除，恢复时重新创建写回后端
        viewModelScope.launch {
            when (target.type) {
                TrashType.JOURNAL -> {
                    val orig = target.originalJournal
                    if (orig != null) {
                        journalRepository.create(currentUserId, orig)
                            .onSuccess { restored ->
                                journals = listOf(restored) + journals.filterNot { it.id == restored.id }
                                profile = profile.copy(streakDays = computeJournalStreakDays(journals))
                                trashItems = trashItems.filterNot { it.id == id }
                                persist()
                                showToast("已成功恢复 日记《${target.title}》")
                            }
                            .onFailure { showToast("恢复日记失败：${it.message}") }
                    }
                }
                TrashType.TODO -> {
                    val orig = target.originalTodo
                    if (orig != null) {
                        todoRepository.create(currentUserId, orig)
                            .onSuccess { restored ->
                                todos = sortTodosForDisplay(listOf(restored) + todos.filterNot { it.id == restored.id })
                                trashItems = trashItems.filterNot { it.id == id }
                                persist()
                                showToast("已成功恢复 待办“${target.title}”")
                            }
                            .onFailure { showToast("恢复待办失败：${it.message}") }
                    }
                }
            }
        }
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

    private fun todoToJson(t: TodoItem): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("timeRange", t.timeRange)
        put("dateLabel", t.dateLabel ?: "")
        put("todoDate", t.todoDate ?: "")
        put("startAt", t.startAt ?: "")
        put("endAt", t.endAt ?: "")
        put("allDay", t.allDay)
        put("category", t.category.name)
        put("priority", t.priority.name)
        put("completed", t.completed)
        put("status", t.status.name)
        put("group", t.group.name)
        put("isFeatured", t.isFeatured)
        put("showOnHome", t.showOnHome)
        put("notes", t.notes ?: "")
        put("location", t.location ?: "")
        put("customCategoryId", t.customCategoryId ?: "")
        put("customCategoryLabel", t.customCategoryLabel ?: "")
        put("customCategoryColorHex", t.customCategoryColorHex ?: 0L)
    }

    private fun jsonToTodo(o: JSONObject): TodoItem {
        val rawTodoDate = o.optString("todoDate").ifBlank { null }
        val parsedDate = rawTodoDate?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        val today = java.time.LocalDate.now()
        val resolvedGroup = if (parsedDate != null) {
            when {
                parsedDate == today -> TodoGroup.TODAY
                parsedDate == today.plusDays(1) -> TodoGroup.TOMORROW
                parsedDate < today -> TodoGroup.YESTERDAY
                else -> TodoGroup.FUTURE
            }
        } else {
            runCatching { TodoGroup.valueOf(o.getString("group")) }.getOrDefault(TodoGroup.FUTURE)
        }
        return TodoItem(
            id = o.getString("id"),
            title = o.getString("title"),
            timeRange = o.getString("timeRange"),
            dateLabel = o.optString("dateLabel").ifBlank { null },
            todoDate = parsedDate?.toString() ?: rawTodoDate,
            startAt = o.optString("startAt").ifBlank { null },
            endAt = o.optString("endAt").ifBlank { null },
            allDay = o.optBoolean("allDay", false),
            category = TodoCategory.valueOf(o.getString("category")),
            priority = TodoPriority.valueOf(o.getString("priority")),
            completed = o.getBoolean("completed"),
            status = o.optString("status")
                .takeIf { it.isNotBlank() }
                ?.let { runCatching { TodoStatus.valueOf(it) }.getOrNull() }
                ?: if (o.getBoolean("completed")) TodoStatus.COMPLETED else TodoStatus.PENDING,
            group = resolvedGroup,
            isFeatured = o.optBoolean("isFeatured", false),
            showOnHome = o.optBoolean("showOnHome", false),
            notes = o.optString("notes").ifBlank { null },
            location = o.optString("location").ifBlank { null },
            customCategoryId = o.optString("customCategoryId").ifBlank { null },
            customCategoryLabel = o.optString("customCategoryLabel").ifBlank { null },
            customCategoryColorHex = o.optLong("customCategoryColorHex", 0L).takeIf { it != 0L }
        )
    }

    private fun journalToJson(j: JournalEntry): JSONObject = JSONObject().apply {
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
        put("photoUrls", JSONArray(j.photoUrls))
        put("photoCaption", j.photoCaption ?: "")
        put("photoMeta", j.photoMeta ?: "")
        put("photoCount", j.photoCount)
    }

    private fun jsonToJournal(o: JSONObject): JournalEntry {
        val tagsArr = o.optJSONArray("tags")
        val tagsList = mutableListOf<String>()
        if (tagsArr != null) {
            for (tIdx in 0 until tagsArr.length()) {
                tagsList.add(tagsArr.getString(tIdx))
            }
        }
        val rawDayNum = o.optInt("dayNum", -1)
        val photoUrlsArr = o.optJSONArray("photoUrls")
        val photoUrlsList = mutableListOf<String>()
        if (photoUrlsArr != null) {
            for (pIdx in 0 until photoUrlsArr.length()) {
                val url = photoUrlsArr.optString(pIdx).trim()
                if (url.isNotEmpty()) photoUrlsList.add(url)
            }
        }
        val hasStoredPhotoUrls = photoUrlsList.isNotEmpty()
        val legacyPhotoUrl = o.optString("photoUrl").ifBlank { null }
        if (photoUrlsList.isEmpty() && legacyPhotoUrl != null) {
            photoUrlsList.add(legacyPhotoUrl)
        }
        return JournalEntry(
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
            photoUrl = photoUrlsList.firstOrNull(),
            photoUrls = photoUrlsList,
            photoCaption = o.optString("photoCaption").ifBlank { null },
            photoMeta = o.optString("photoMeta").ifBlank { null },
            photoCount = if (hasStoredPhotoUrls) photoUrlsList.size else o.optInt("photoCount", photoUrlsList.size)
        )
    }

    private fun persist(delayMs: Long = 0L) {
        persistDebounceJob?.cancel()
        if (delayMs > 0L) {
            persistDebounceJob = viewModelScope.launch {
                delay(delayMs)
                enqueuePersistSnapshot()
            }
        } else {
            enqueuePersistSnapshot()
        }
    }

    private fun enqueuePersistSnapshot() {
        val seq = ++persistSequence
        val snapshotProfile = profile
        val snapshotTodos = todos
        val snapshotCategories = customTodoCategories
        val snapshotMoodOptions = customMoodOptions
        val snapshotRecentMoods = recentMoodLabels
        val snapshotRecentLocations = recentLocations
        val snapshotJournals = journals
        val snapshotTrash = trashItems
        val snapshotInspDate = java.time.LocalDate.now().toString()
        val snapshotInspText = homeInspirationText
        val snapshotInspMood = homeInspirationMood
        val snapshotInspPhotos = homeInspirationPhotoUrls
        val snapshotInspLoc = homeInspirationLocation
        val snapshotInspSaved = homeInspirationSaved
        val snapshotTodayWeather = todayWeatherLabel
        val snapshotUseMock = useMockData
        val snapshotDraftStaged = isDayDraftStaged
        val snapshotDraftTitle = draftTitle
        val snapshotDraftContent = draftContent
        val snapshotDraftMood = draftMood
        val snapshotDraftPhotos = draftPhotoUrls
        val snapshotDraftLocation = draftLocation

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                persistMutex.withLock {
                    if (seq <= latestWrittenSequence) return@withLock
                    runCatching {
                        val root = JSONObject().apply {
                            put("cacheMode", if (snapshotUseMock) "mock" else "remote")
                            put("profile", JSONObject().apply {
                                put("name", snapshotProfile.name)
                                put("handle", snapshotProfile.handle)
                                put("badge", snapshotProfile.badge)
                                put("motto", snapshotProfile.motto)
                                put("avatarUrl", snapshotProfile.avatarUrl)
                                put("streakDays", snapshotProfile.streakDays)
                            })
                            put("todos", JSONArray().apply {
                                snapshotTodos.forEach { put(todoToJson(it)) }
                            })
                            put("customTodoCategories", JSONArray().apply {
                                snapshotCategories.forEach { cat ->
                                    put(JSONObject().apply {
                                        put("id", cat.id)
                                        put("label", cat.label)
                                        put("colorHex", cat.colorHex)
                                    })
                                }
                            })
                            put("customMoodOptions", JSONArray().apply {
                                snapshotMoodOptions.forEach { mood ->
                                    put(JSONObject().apply {
                                        put("emoji", mood.emoji)
                                        put("label", mood.label)
                                    })
                                }
                            })
                            put("recentMoodLabels", JSONArray().apply {
                                snapshotRecentMoods.forEach { put(it) }
                            })
                            put("recentLocations", JSONArray().apply {
                                snapshotRecentLocations.forEach { put(it) }
                            })
                            put("journals", JSONArray().apply {
                                snapshotJournals.forEach { put(journalToJson(it)) }
                            })
                            put("trashItems", JSONArray().apply {
                                snapshotTrash.forEach { item ->
                                    put(JSONObject().apply {
                                        put("id", item.id)
                                        put("type", item.type.name)
                                        put("title", item.title)
                                        put("daysLeft", item.daysLeft)
                                        item.originalTodo?.let { put("originalTodo", todoToJson(it)) }
                                        item.originalJournal?.let { put("originalJournal", journalToJson(it)) }
                                    })
                                }
                            })
                            put("homeInspiration", JSONObject().apply {
                                put("date", snapshotInspDate)
                                put("text", snapshotInspText)
                                put("mood", snapshotInspMood)
                                put("photoUrl", snapshotInspPhotos.firstOrNull() ?: "")
                                put("photoUrls", JSONArray(snapshotInspPhotos))
                                put("location", snapshotInspLoc ?: "")
                                put("saved", snapshotInspSaved)
                                put("weatherLabel", snapshotTodayWeather)
                            })
                            if (snapshotDraftStaged) {
                                put("dayDraft", JSONObject().apply {
                                    put("title", snapshotDraftTitle)
                                    put("content", snapshotDraftContent)
                                    put("mood", snapshotDraftMood)
                                    put("photos", JSONArray(snapshotDraftPhotos))
                                    put("location", snapshotDraftLocation ?: "")
                                })
                            }
                        }
                        prefs.edit().putString("state_v1", root.toString()).commit()
                        latestWrittenSequence = seq
                    }
                }
            }
        }
    }

    private fun loadFromPrefs() {
        runCatching {
            val raw = prefs.getString("state_v1", null) ?: return
            val root = JSONObject(raw)
            val cacheMode = root.optString("cacheMode", "")
            val allowCachedContent = useMockData || cacheMode == "remote"

            root.optJSONObject("profile")?.let { p ->
                profile = profile.copy(
                    name = p.optString("name", profile.name),
                    handle = p.optString("handle", profile.handle),
                    motto = p.optString("motto", profile.motto)
                )
            }
            if (allowCachedContent && root.has("todos")) {
                root.optJSONArray("todos")?.let { arr ->
                    val list = mutableListOf<TodoItem>()
                    for (i in 0 until arr.length()) {
                        list.add(jsonToTodo(arr.getJSONObject(i)))
                    }
                    todos = sortTodosForDisplay(list)
                }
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
            root.optJSONArray("customMoodOptions")?.let { arr ->
                val list = mutableListOf<MoodOption>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val label = o.optString("label").trim()
                    val emoji = o.optString("emoji").trim().ifEmpty { "😊" }
                    if (label.isNotEmpty() && list.none { it.label == label }) {
                        list.add(MoodOption(emoji = emoji, label = label))
                    }
                }
                if (list.isNotEmpty()) {
                    customMoodOptions = list
                }
            }
            root.optJSONArray("recentMoodLabels")?.let { arr ->
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val lbl = arr.optString(i).trim()
                    if (lbl.isNotEmpty() && lbl !in list) {
                        list.add(lbl)
                    }
                }
                if (list.isNotEmpty()) {
                    recentMoodLabels = list
                }
            } ?: run {
                recentMoodLabels = customMoodOptions.map { it.label }
            }
            root.optJSONArray("recentLocations")?.let { arr ->
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val loc = arr.optString(i).trim()
                    if (loc.isNotEmpty() && !COORDINATE_PAIR_REGEX.matches(loc) && loc !in list) {
                        list.add(loc)
                    }
                }
                recentLocations = list.take(12)
            }
            // 恢复本地暂存的今日日记草稿（未写入数据库）
            root.optJSONObject("dayDraft")?.let { draftObj ->
                val stagedPhotos = mutableListOf<String>()
                draftObj.optJSONArray("photos")?.let { arr ->
                    for (pIdx in 0 until arr.length()) {
                        val url = arr.optString(pIdx).trim()
                        if (url.isNotEmpty()) stagedPhotos.add(url)
                    }
                }
                draftTitle = draftObj.optString("title", "")
                draftContent = draftObj.optString("content", "")
                draftMood = draftObj.optString("mood").ifBlank { "宁静专注" }
                draftPhotoUrls = stagedPhotos
                draftLocation = draftObj.optString("location").ifBlank { null }
                isDayDraftStaged = true
                isDayEditing = true
            }
            if (allowCachedContent && root.has("journals")) {
                root.optJSONArray("journals")?.let { arr ->
                    val list = mutableListOf<JournalEntry>()
                    for (i in 0 until arr.length()) {
                        list.add(jsonToJournal(arr.getJSONObject(i)))
                    }
                    journals = list
                    if (selectedJournalId.isBlank() || list.none { it.id == selectedJournalId }) {
                        selectedJournalId = list.firstOrNull()?.id.orEmpty()
                    }
                    if (list.any { isTodayJournal(it) } &&
                        draftTitle.isBlank() &&
                        draftContent.isBlank() &&
                        draftPhotoUrls.isEmpty()
                    ) {
                        isDayEditing = false
                    }
                    if (!useMockData) {
                        profile = profile.copy(streakDays = computeJournalStreakDays(list))
                    }
                }
            }
            if (allowCachedContent && root.has("trashItems")) {
                root.optJSONArray("trashItems")?.let { arr ->
                    val list = mutableListOf<TrashItem>()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val type = TrashType.valueOf(o.getString("type"))
                        list.add(
                            TrashItem(
                                id = o.getString("id"),
                                type = type,
                                title = o.getString("title"),
                                daysLeft = o.optInt("daysLeft", 30),
                                originalTodo = o.optJSONObject("originalTodo")?.let(::jsonToTodo),
                                originalJournal = o.optJSONObject("originalJournal")?.let(::jsonToJournal)
                            )
                        )
                    }
                    trashItems = list
                }
            }
            root.optJSONObject("homeInspiration")?.let { insp ->
                val savedDate = insp.optString("date", "")
                val todayIso = java.time.LocalDate.now().toString()
                homeInspirationText = insp.optString("text", "")
                homeInspirationMood = insp.optString("mood").ifBlank { "宁静专注" }
                val inspPhotos = mutableListOf<String>()
                insp.optJSONArray("photoUrls")?.let { arr ->
                    for (pIdx in 0 until arr.length()) {
                        val url = arr.optString(pIdx).trim()
                        if (url.isNotEmpty()) inspPhotos.add(url)
                    }
                }
                if (inspPhotos.isEmpty()) {
                    insp.optString("photoUrl").trim().takeIf { it.isNotEmpty() }?.let { inspPhotos.add(it) }
                }
                homeInspirationPhotoUrls = inspPhotos
                homeInspirationLocation = insp.optString("location").ifBlank { null }
                homeInspirationSaved = insp.optBoolean("saved", false)
                if (savedDate == todayIso) {
                    insp.optString("weatherLabel").takeIf { it.isNotBlank() }?.let {
                        todayWeatherLabel = it
                    }
                }
            }
        }
    }
}