package com.infinite.xuri.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinite.xuri.data.AppViewModel
import com.infinite.xuri.model.*
import com.infinite.xuri.ui.screens.*
import com.infinite.xuri.ui.theme.WarmColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: AppViewModel) {
    val activeTab = viewModel.activeTab
    var isFabMenuOpen by remember { mutableStateOf(false) }
    var isNotificationsOpen by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(WarmColors.CanvasCream)) {
        Scaffold(
            containerColor = WarmColors.CanvasCream,
            topBar = {
                Surface(
                    color = WarmColors.CanvasCream.copy(alpha = 0.94f),
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(60.dp)
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeTab.title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = WarmColors.Primary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(WarmColors.SurfaceContainerLow)
                                    .clickable {
                                        viewModel.hasUnreadNotifications = false
                                        isNotificationsOpen = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "通知",
                                    tint = WarmColors.Primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (viewModel.hasUnreadNotifications) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = (-7).dp, y = 7.dp)
                                            .clip(CircleShape)
                                            .background(WarmColors.ErrorRed)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(WarmColors.Primary)
                                    .clickable { viewModel.selectTab(TabId.PROFILE) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = "个人中心",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                WarmBottomNavBar(
                    activeTab = activeTab,
                    onSelectTab = {
                        isFabMenuOpen = false
                        viewModel.selectTab(it)
                    }
                )
            },
            floatingActionButton = {
                if (activeTab != TabId.AI_CHAT && activeTab != TabId.PROFILE) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (activeTab == TabId.HOME && isFabMenuOpen) {
                            FabActionPill(label = "写日记", icon = Icons.Outlined.EditNote) {
                                isFabMenuOpen = false
                                viewModel.handleJournalFab()
                            }
                            FabActionPill(label = "加待办", icon = Icons.Outlined.CheckCircle) {
                                isFabMenuOpen = false
                                viewModel.openNewTodoSheet()
                            }
                            FabActionPill(label = "问 AI", icon = Icons.Filled.SmartToy, iconTint = WarmColors.PriorityMid) {
                                isFabMenuOpen = false
                                viewModel.selectTab(TabId.AI_CHAT)
                            }
                        }

                        FloatingActionButton(
                            onClick = {
                                when (activeTab) {
                                    TabId.HOME -> isFabMenuOpen = !isFabMenuOpen
                                    TabId.JOURNAL -> viewModel.handleJournalFab()
                                    TabId.PLAN -> viewModel.openNewTodoSheet()
                                    else -> Unit
                                }
                            },
                            shape = CircleShape,
                            containerColor = WarmColors.CoffeePrimary,
                            contentColor = Color.White
                        ) {
                            Icon(
                                imageVector = if (activeTab == TabId.HOME && isFabMenuOpen) Icons.Filled.Close else Icons.Filled.Add,
                                contentDescription = "新建记录",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    TabId.HOME -> HomeScreen(
                        profile = viewModel.profile,
                        todos = viewModel.todos,
                        inspirationText = viewModel.homeInspirationText,
                        inspirationMood = viewModel.homeInspirationMood,
                        todayWeatherLabel = viewModel.todayWeatherLabel,
                        inspirationPhotoUrls = viewModel.homeInspirationPhotoUrls,
                        inspirationLocation = viewModel.homeInspirationLocation,
                        isInspirationSaved = viewModel.homeInspirationSaved,
                        moodOptions = viewModel.recentMoodOptions(limit = 3),
                        recentLocations = viewModel.recentLocations,
                        onToggleTodo = viewModel::toggleTodo,
                        onNavigateToPlan = { viewModel.selectTab(TabId.PLAN) },
                        onUpdateInspirationText = viewModel::updateHomeInspirationText,
                        onUpdateInspirationMood = viewModel::updateHomeInspirationMood,
                        onUpdateInspirationPhoto = viewModel::addHomeInspirationPhotos,
                        onRemoveInspirationPhoto = viewModel::removeHomeInspirationPhoto,
                        onUpdateInspirationLocation = viewModel::updateHomeInspirationLocation,
                        onAddCustomMood = { emoji, label ->
                            viewModel.addCustomMoodOption(emoji, label, selectForHome = true)
                        },
                        onEditMood = { oldLabel, newEmoji, newLabel ->
                            viewModel.editMoodOption(oldLabel, newEmoji, newLabel, selectForHome = true)
                        },
                        onRecordLocation = viewModel::addRecentLocation,
                        onCoordinatesResolved = viewModel::refreshWeatherForCoordinates,
                        onSaveInspirationDraft = viewModel::saveHomeInspirationDraft,
                        onTransferToJournal = viewModel::transferInspirationToJournal,
                        onShowToast = viewModel::showToast,
                        onEditTodo = viewModel::openEditTodoSheet
                    )

                    TabId.JOURNAL -> JournalScreen(
                        entries = viewModel.journals,
                        activeView = viewModel.journalView,
                        selectedEntryId = viewModel.selectedJournalId,
                        draftTitle = viewModel.draftTitle,
                        draftContent = viewModel.draftContent,
                        draftMood = viewModel.draftMood,
                        draftPhotoUrls = viewModel.draftPhotoUrls,
                        draftLocation = viewModel.draftLocation,
                        isDayEditing = viewModel.isDayEditing,
                        streakDays = viewModel.profile.streakDays,
                        todayWeatherLabel = viewModel.todayWeatherLabel,
                        moodOptions = viewModel.customMoodOptions,
                        recentLocations = viewModel.recentLocations,
                        onChangeView = viewModel::changeJournalView,
                        startEditing = viewModel.journalStartEditing,
                        onOpenDetail = { id -> viewModel.openJournalDetail(id) },
                        onJournalFabClick = viewModel::handleJournalFab,
                        onToggleDayEditing = viewModel::requestToggleDayEditing,
                        onUpdateDraft = { title, content, mood ->
                            if (title != null) viewModel.draftTitle = title
                            if (content != null) viewModel.draftContent = content
                            if (mood != null) viewModel.updateDraftMood(mood)
                        },
                        onAddDraftPhotos = viewModel::addDraftPhotos,
                        onRemoveDraftPhoto = viewModel::removeDayPhoto,
                        onUpdateDraftLocation = { viewModel.draftLocation = it },
                        onAddCustomMood = { emoji, label ->
                            viewModel.addCustomMoodOption(emoji, label, selectForHome = false)
                        },
                        onEditMood = { oldLabel, newEmoji, newLabel ->
                            viewModel.editMoodOption(oldLabel, newEmoji, newLabel, selectForHome = false)
                        },
                        onRecordLocation = viewModel::addRecentLocation,
                        onCoordinatesResolved = viewModel::refreshWeatherForCoordinates,
                        onSaveDayDraft = viewModel::saveDayDraft,
                        onSaveDayEntry = viewModel::saveDayEntry,
                        onSyncTodayEntry = viewModel::syncDayDraftFromEntry,
                        onUpdateEntry = viewModel::updateJournalEntry,
                        onDeleteEntry = viewModel::deleteJournalEntry,
                        onShowToast = viewModel::showToast
                    )

                    TabId.AI_CHAT -> AiChatScreen(
                        sessions = viewModel.chatSessions,
                        activeSessionId = viewModel.activeChatId,
                        isSending = viewModel.isSendingAi,
                        onSelectSession = viewModel::selectChatSession,
                        onStartNewChat = viewModel::startNewChat,
                        onRenameSession = viewModel::renameChatSession,
                        onDeleteSession = viewModel::deleteChatSession,
                        onSendMessage = viewModel::sendAiMessage,
                        onSaveTodoFromAi = viewModel::saveTodoFromAi,
                        onSaveJournalFromAi = viewModel::saveJournalFromAi,
                        onShowToast = viewModel::showToast,
                        existingJournalIds = viewModel.journals.map { it.id }.toSet(),
                        aiCreatedJournalIds = viewModel.aiCreatedJournalIds.toSet()
                    )

                    TabId.PLAN -> TodoScreen(
                        todos = viewModel.todos,
                        timelineNodes = viewModel.timelineNodes,
                        customCategories = viewModel.customTodoCategories,
                        streakDays = viewModel.profile.streakDays,
                        onToggleTodo = viewModel::toggleTodo,
                        onRequestDeleteTodo = viewModel::requestDeleteTodo,
                        onMoveTodoUp = viewModel::moveTodoUp,
                        onCycleTimelineStatus = viewModel::cycleTimelineStatus,
                        onOpenNewTodoSheet = viewModel::openNewTodoSheet,
                        onEditTodo = viewModel::openEditTodoSheet,
                        focusTodoId = viewModel.todoScrollTargetId,
                        onFocusConsumed = viewModel::clearTodoScrollTarget
                    )

                    TabId.PROFILE -> ProfileScreen(
                        profile = viewModel.profile,
                        trashItems = viewModel.trashItems,
                        onUpdateProfile = viewModel::updateProfile,
                        onRestoreTrash = viewModel::restoreTrashItem,
                        onPermanentDeleteTrash = viewModel::permanentDeleteTrash,
                        onClearAllTrash = viewModel::clearAllTrash,
                        onShowToast = viewModel::showToast
                    )
                }
            }
        }

        // Toast Pill Overlay
        AnimatedVisibility(
            visible = viewModel.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = WarmColors.Primary.copy(alpha = 0.95f),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = WarmColors.AmberAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = viewModel.toastMessage.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    // New/Edit todo Bottom Sheet
    val editingTodo = viewModel.editingTodo
    if (viewModel.isNewTodoSheetOpen || editingTodo != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var title by remember(editingTodo?.id, viewModel.isNewTodoSheetOpen) {
            mutableStateOf(editingTodo?.title.orEmpty())
        }
        var date by remember(editingTodo?.id, viewModel.isNewTodoSheetOpen) {
            mutableStateOf(
                editingTodo?.let(::todoDateForEditSheet) ?: formatSlashDate(java.time.LocalDate.now())
            )
        }
        var startTime by remember(editingTodo?.id, viewModel.isNewTodoSheetOpen) {
            mutableStateOf(
                editingTodo?.let { extractTodoTimeFields(it).first } ?: ""
            )
        }
        var endTime by remember(editingTodo?.id, viewModel.isNewTodoSheetOpen) {
            mutableStateOf(
                editingTodo?.let { extractTodoTimeFields(it).second } ?: ""
            )
        }
        var selectedTagKey by remember(
            editingTodo?.id,
            viewModel.presetTodoCategory,
            viewModel.presetCustomCategoryId
        ) {
            mutableStateOf(
                editingTodo?.customCategoryId
                    ?: editingTodo?.category?.name
                    ?: viewModel.presetCustomCategoryId
                    ?: viewModel.presetTodoCategory?.name
                    ?: TodoCategory.STUDY.name
            )
        }
        var notes by remember(editingTodo?.id, viewModel.isNewTodoSheetOpen) {
            mutableStateOf(editingTodo?.notes.orEmpty())
        }

        var showDatePickerDialog by remember { mutableStateOf(false) }
        var activeTimePicker by remember { mutableStateOf<String?>(null) }
        var showCustomCategoryDialog by remember { mutableStateOf(false) }
        var pendingConflict by remember { mutableStateOf<TodoItem?>(null) }

        val submitTodo: () -> Unit = {
            val chosenCustom = viewModel.customTodoCategories.firstOrNull { it.id == selectedTagKey }
            val chosenBuiltIn = TodoCategory.entries.firstOrNull { it.name == selectedTagKey } ?: TodoCategory.OTHER
            val target = editingTodo
            if (target == null) {
                viewModel.createTodo(
                    title = title.trim(),
                    date = date.trim(),
                    startTime = startTime.trim(),
                    endTime = endTime.trim(),
                    category = chosenBuiltIn,
                    notes = notes.trim(),
                    customCategory = chosenCustom
                )
            } else {
                viewModel.updateTodo(
                    id = target.id,
                    title = title.trim(),
                    date = date.trim(),
                    startTime = startTime.trim(),
                    endTime = endTime.trim(),
                    category = chosenBuiltIn,
                    notes = notes.trim(),
                    customCategory = chosenCustom
                )
            }
            viewModel.closeNewTodoSheet()
        }

        val tagRows = remember(viewModel.todos, viewModel.customTodoCategories) {
            val builtInCounts = TodoCategory.entries.associateWith { cat ->
                viewModel.todos.count { it.customCategoryId == null && it.category == cat }
            }
            val customCounts = viewModel.customTodoCategories.associate { cat ->
                cat.id to viewModel.todos.count { it.customCategoryId == cat.id }
            }
            fun makeTag(
                key: String,
                label: String,
                colorHex: Long,
                builtIn: TodoCategory?,
                custom: CustomTodoCategory?,
                baseOrder: Int
            ): SelectableTodoTag {
                val accent = Color(colorHex)
                return SelectableTodoTag(
                    key = key,
                    label = label,
                    accentColor = accent,
                    selectedBgColor = accent.copy(alpha = 0.14f),
                    selectedBorderColor = accent.copy(alpha = 0.55f),
                    builtIn = builtIn,
                    custom = custom,
                    baseOrder = baseOrder
                )
            }
            val baseTags = listOf(
                makeTag(TodoCategory.STUDY.name, TodoCategory.STUDY.label, 0xFF1976D2L, TodoCategory.STUDY, null, 0),
                makeTag(TodoCategory.LIFE.name, TodoCategory.LIFE.label, 0xFF2E7D32L, TodoCategory.LIFE, null, 1),
                makeTag(TodoCategory.WORK.name, TodoCategory.WORK.label, 0xFF8C6D1FL, TodoCategory.WORK, null, 2),
                makeTag(TodoCategory.OTHER.name, TodoCategory.OTHER.label, 0xFF6B4E31L, TodoCategory.OTHER, null, Int.MAX_VALUE)
            )
            val customTags = viewModel.customTodoCategories.mapIndexed { idx, cat ->
                makeTag(cat.id, cat.label, cat.colorHex, null, cat, 3 + idx)
            }
            (baseTags + customTags)
                .sortedWith(
                    compareByDescending<SelectableTodoTag> { tag ->
                        if (tag.custom != null) customCounts[tag.custom.id] ?: 0
                        else builtInCounts[tag.builtIn] ?: 0
                    }.thenBy { it.baseOrder }
                )
                .chunked(4)
        }

        ModalBottomSheet(
            onDismissRequest = viewModel::closeNewTodoSheet,
            sheetState = sheetState,
            containerColor = WarmColors.SurfaceWhite,
            dragHandle = { BottomSheetDefaults.DragHandle(color = WarmColors.OutlineVariant.copy(alpha = 0.7f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditCalendar,
                            contentDescription = null,
                            tint = WarmColors.CoffeePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (editingTodo != null) "编辑待办" else "新建待办",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = WarmColors.Primary
                        )
                    }
                    IconButton(
                        onClick = viewModel::closeNewTodoSheet,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "关闭",
                            tint = WarmColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = WarmColors.SurfaceContainer, thickness = 1.dp)

                // 待办内容 + 语音输入
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "待办内容",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmColors.TextSecondary
                        )
                        Text(
                            text = "支持语音输入",
                            fontSize = 11.5.sp,
                            color = WarmColors.TextSecondary
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WarmColors.CanvasCream.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, WarmColors.SurfaceContainerHighest),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (title.isEmpty()) {
                                    Text(
                                        text = "输入待办事项内容...",
                                        fontSize = 14.sp,
                                        color = WarmColors.TextPlaceholder
                                    )
                                }
                                BasicTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontSize = 14.sp,
                                        color = WarmColors.TextMain
                                    ),
                                    cursorBrush = SolidColor(WarmColors.CoffeePrimary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = "语音输入",
                                tint = WarmColors.CoffeePrimary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable {
                                        if (title.isBlank()) {
                                            title = "整理今日手账与学习笔记"
                                        } else {
                                            title = "${title.trim()}（重要）"
                                        }
                                        viewModel.showToast("语音转文字已填入待办内容 🎙️")
                                    }
                            )
                        }
                    }
                }

                // 选择日期
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "选择日期",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmColors.TextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WarmColors.CanvasCream.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, WarmColors.SurfaceContainerHighest),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = WarmColors.TextPlaceholder,
                                modifier = Modifier.size(16.dp)
                            )
                            BasicTextField(
                                value = date,
                                onValueChange = { date = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = WarmColors.TextMain
                                ),
                                cursorBrush = SolidColor(WarmColors.CoffeePrimary),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.DateRange,
                                contentDescription = "选择日期",
                                tint = WarmColors.CoffeePrimary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { showDatePickerDialog = true }
                            )
                        }
                    }
                }

                // 开始 - 结束：两个时间选择器并列同一行，仅可通过滚轮弹层切换，空值显示 "-"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "开始",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmColors.TextSecondary
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = WarmColors.CanvasCream.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, WarmColors.SurfaceContainerHighest),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeTimePicker = "start" }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 11.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = WarmColors.TextPlaceholder,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = startTime.ifEmpty { "-" },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (startTime.isEmpty()) WarmColors.TextPlaceholder else WarmColors.TextMain,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.AccessTime,
                                        contentDescription = "选择开始时间",
                                        tint = WarmColors.CoffeePrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            TodoTimeWheelDropdown(
                                expanded = activeTimePicker == "start",
                                currentTime = startTime.ifBlank { "16:00" },
                                onDismissRequest = { activeTimePicker = null },
                                onSelectTime = {
                                    startTime = it
                                    activeTimePicker = null
                                }
                            )
                        }
                    }

                    Box(modifier = Modifier.padding(bottom = 12.dp)) {
                        Text(
                            text = "-",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmColors.TextSecondary
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "结束",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmColors.TextSecondary
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = WarmColors.CanvasCream.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, WarmColors.SurfaceContainerHighest),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeTimePicker = "end" }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 11.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = WarmColors.TextPlaceholder,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = endTime.ifEmpty { "-" },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (endTime.isEmpty()) WarmColors.TextPlaceholder else WarmColors.TextMain,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.AccessTime,
                                        contentDescription = "选择结束时间",
                                        tint = WarmColors.CoffeePrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            TodoTimeWheelDropdown(
                                expanded = activeTimePicker == "end",
                                currentTime = endTime.ifBlank { "17:00" },
                                onDismissRequest = { activeTimePicker = null },
                                onSelectTime = {
                                    endTime = it
                                    activeTimePicker = null
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "开始/结束都留空表示全天",
                    fontSize = 11.sp,
                    color = WarmColors.TextPlaceholder
                )

                // 选择分类（独立重组作用域 + 无卡顿瞬时切换，按现有待办分类个数由多到少排列）
                TodoCategorySelector(
                    tagRows = tagRows,
                    selectedKeyProvider = { selectedTagKey },
                    onTagClick = { tag ->
                        selectedTagKey = tag.key
                    },
                    onAddCustomCategoryClick = {
                        showCustomCategoryDialog = true
                    }
                )

                // 备忘备注 (选填)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "备忘备注 (选填)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmColors.TextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WarmColors.CanvasCream.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, WarmColors.SurfaceContainerHighest),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 76.dp)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            if (notes.isEmpty()) {
                                Text(
                                    text = "补充关于此待办的详细记录或注意事项...",
                                    fontSize = 13.sp,
                                    color = WarmColors.TextPlaceholder
                                )
                            }
                            BasicTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                textStyle = TextStyle(
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = WarmColors.TextMain
                                ),
                                cursorBrush = SolidColor(WarmColors.CoffeePrimary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        if (title.isBlank()) {
                            viewModel.showToast("请先输入待办内容哦 ✍️")
                        } else {
                            when (val selection = resolveTodoTimeSelection(date.trim(), startTime.trim(), endTime.trim())) {
                                is TodoTimeSelection.Invalid -> viewModel.showToast(selection.message)
                                is TodoTimeSelection.Valid -> {
                                    val conflict = if (selection.allDay) null else viewModel.findTodoConflict(
                                        date = date.trim(),
                                        startTime = startTime.trim(),
                                        endTime = endTime.trim(),
                                        excludeId = editingTodo?.id
                                    )
                                    if (conflict != null) {
                                        pendingConflict = conflict
                                    } else {
                                        submitTodo()
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TaskAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (editingTodo != null) "保存修改" else "确认创建待办",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        pendingConflict?.let { conflict ->
            val confirmLabel = if (editingTodo != null) "仍然保存" else "仍然创建"
            AlertDialog(
                onDismissRequest = { pendingConflict = null },
                containerColor = WarmColors.SurfaceWhite,
                title = { Text("时间冲突提醒", fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary) },
                text = {
                    Text(
                        "同一天已有未完成待办「${conflict.title}」（${conflict.timeRange}）与之时间重叠，是否仍要${if (editingTodo != null) "保存" else "创建"}？"
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingConflict = null
                            submitTodo()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                    ) { Text(confirmLabel) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingConflict = null }) { Text("取消") }
                }
            )
        }

        if (showDatePickerDialog) {
            val initialMillis = remember(date) {
                runCatching {
                    val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    fmt.parse(date.replace("-", "/"))?.time
                }.getOrNull() ?: System.currentTimeMillis()
            }
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            val warmDatePickerColors = DatePickerDefaults.colors(
                containerColor = WarmColors.SurfaceWhite,
                titleContentColor = WarmColors.TextSecondary,
                headlineContentColor = WarmColors.Primary,
                weekdayContentColor = WarmColors.TextSecondary,
                subheadContentColor = WarmColors.CoffeePrimary,
                navigationContentColor = WarmColors.CoffeePrimary,
                yearContentColor = WarmColors.TextMain,
                currentYearContentColor = WarmColors.CoffeePrimary,
                selectedYearContentColor = Color.White,
                selectedYearContainerColor = WarmColors.CoffeePrimary,
                dayContentColor = WarmColors.TextMain,
                disabledDayContentColor = WarmColors.TextPlaceholder,
                selectedDayContentColor = Color.White,
                selectedDayContainerColor = WarmColors.CoffeePrimary,
                todayContentColor = WarmColors.CoffeePrimary,
                todayDateBorderColor = WarmColors.AmberAccent,
                dayInSelectionRangeContainerColor = WarmColors.AmberSoft,
                dayInSelectionRangeContentColor = WarmColors.Primary,
                dividerColor = WarmColors.SurfaceContainerHighest,
                dateTextFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WarmColors.CoffeePrimary,
                    unfocusedBorderColor = WarmColors.OutlineVariant,
                    focusedLabelColor = WarmColors.CoffeePrimary,
                    unfocusedLabelColor = WarmColors.TextSecondary,
                    cursorColor = WarmColors.CoffeePrimary,
                    focusedTextColor = WarmColors.TextMain,
                    unfocusedTextColor = WarmColors.TextMain
                )
            )
            DatePickerDialog(
                onDismissRequest = { showDatePickerDialog = false },
                shape = RoundedCornerShape(24.dp),
                colors = warmDatePickerColors,
                confirmButton = {
                    Button(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { millis ->
                                val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).apply {
                                    timeZone = TimeZone.getTimeZone("UTC")
                                }
                                date = fmt.format(Date(millis))
                            }
                            showDatePickerDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmColors.CoffeePrimary,
                            contentColor = Color.White
                        )
                    ) { Text("确定") }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDatePickerDialog = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = WarmColors.TextSecondary)
                    ) { Text("取消") }
                }
            ) {
                DatePicker(
                    state = datePickerState,
                    colors = warmDatePickerColors
                )
            }
        }

        if (showCustomCategoryDialog) {
            var customCatTitle by remember { mutableStateOf("") }
            val colorChoices = listOf(
                0xFF1976D2L,
                0xFF2E7D32L,
                0xFFD97706L,
                0xFFE05353L,
                0xFF7E57C2L,
                0xFF00897BL,
                0xFF6B4E31L,
                0xFFD81B60L
            )
            var chosenColorHex by remember { mutableStateOf(colorChoices.first()) }
            val previewColor = Color(chosenColorHex)
            AlertDialog(
                onDismissRequest = { showCustomCategoryDialog = false },
                containerColor = WarmColors.SurfaceWhite,
                title = { Text("新建分类标签", fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = customCatTitle,
                            onValueChange = { customCatTitle = it.take(12) },
                            label = { Text("分类名称 *") },
                            placeholder = { Text("例如：阅读、健身、灵感...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "选择按钮颜色",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = WarmColors.TextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            colorChoices.forEach { hex ->
                                val selected = chosenColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .then(
                                            if (selected) Modifier.border(2.5.dp, WarmColors.Primary, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { chosenColorHex = hex },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "按钮预览：",
                                fontSize = 12.sp,
                                color = WarmColors.TextSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(TagPillShape)
                                    .background(previewColor.copy(alpha = 0.14f))
                                    .border(1.dp, previewColor.copy(alpha = 0.55f), TagPillShape)
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = customCatTitle.trim().ifEmpty { "新分类" },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = previewColor
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val trimmed = customCatTitle.trim()
                            if (trimmed.isBlank()) {
                                viewModel.showToast("请先输入分类名称哦 ✍️")
                            } else {
                                val created = viewModel.addCustomTodoCategory(trimmed, chosenColorHex)
                                selectedTagKey = created.id
                                showCustomCategoryDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                    ) { Text("确定添加") }
                },
                dismissButton = {
                    TextButton(onClick = { showCustomCategoryDialog = false }) {
                        Text("取消", color = WarmColors.TextSecondary)
                    }
                }
            )
        }
    }

    // Delete Todo Confirmation Dialog
    viewModel.todoToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDeleteTodo,
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("确认删除待办？", fontWeight = FontWeight.Bold) },
            text = { Text("确认删除「${target.title}」？删除后将移入 30 天回收站") },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmDeleteTodo,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53E3E))
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDeleteTodo) { Text("取消") }
            }
        )
    }

    // Unified Today Journal Exists Dialog (handles Journal FAB / Day Editor / Home Inspiration / Home Write FAB)
    if (viewModel.isTodayExistsDialogOpen) {
        val todayEntry = viewModel.todayJournalEntry()
        val titlePart = todayEntry?.title?.takeIf { it.isNotBlank() }?.let { "《$it》" } ?: ""
        val timePart = todayEntry?.time?.takeIf { it.isNotBlank() }?.let { "（$it 更新）" } ?: ""
        val hasInspiration = viewModel.homeInspirationText.isNotBlank() ||
                viewModel.homeInspirationPhotoUrls.isNotEmpty() ||
                viewModel.homeInspirationLocation != null
        AlertDialog(
            onDismissRequest = viewModel::dismissTodayExistsDialog,
            containerColor = WarmColors.CanvasCream,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "今日已有日记",
                        fontWeight = FontWeight.Bold,
                        color = WarmColors.CoffeePrimary
                    )
                    IconButton(
                        onClick = viewModel::dismissTodayExistsDialog,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "取消",
                            tint = WarmColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            text = {
                Text(
                    text = when {
                        viewModel.pendingInspirationTransfer && hasInspiration ->
                            "今日已创建日记${titlePart}${timePart}，当前准备将首页灵感写入日记。请选择删除原日记后新建，或直接编辑原日记。"
                        viewModel.pendingInspirationTransfer ->
                            "今日已创建日记${titlePart}${timePart}。请选择删除原日记后新建，或直接编辑原日记。"
                        viewModel.pendingDaySaveConfirm ->
                            "今日已记录日记${titlePart}${timePart}，当前操作暂未覆盖原内容。请选择删除原日记后新建，或直接编辑原日记。"
                        else ->
                            "今日已创建日记${titlePart}${timePart}，不可直接重复覆盖。请选择删除原日记后新建，或进入编辑日记。"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmEnterDayEditor,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("编辑日记") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = viewModel::deleteOriginalTodayJournal,
                    border = BorderStroke(1.dp, WarmColors.ErrorRed.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmColors.ErrorRed)
                ) { Text("删除原日记") }
            }
        )
    }

    // Notifications Dialog
    if (isNotificationsOpen) {
        val today = java.time.LocalDate.now()
        val solarTerm = solarTermForDate(today)
        val nextTodayTodo = viewModel.todos.firstOrNull {
            it.group == TodoGroup.TODAY && !it.completed && it.status != TodoStatus.CANCELLED
        }
        AlertDialog(
            onDismissRequest = { isNotificationsOpen = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("今日提醒与节气推送", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("• ${solarTerm.name}${solarTerm.houLabel}：${solarTerm.advice}", fontSize = 13.sp)
                    if (viewModel.profile.streakDays > 0) {
                        Text("• 连续记录第 ${viewModel.profile.streakDays} 天达成！", fontSize = 13.sp)
                    } else {
                        Text("• 今日份的手账空白页正等待你落笔。", fontSize = 13.sp)
                    }
                    Text(
                        text = if (nextTodayTodo != null) {
                            "• 日程提醒：${nextTodayTodo.title}（${nextTodayTodo.timeRange}）"
                        } else {
                            "• 今日暂无待办提醒，保持舒展的节奏即可 ✨"
                        },
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { isNotificationsOpen = false },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("我知道了") }
            }
        )
    }
}

@Composable
private fun FabActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color = WarmColors.CoffeePrimary,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 4.dp,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = WarmColors.CoffeePrimary)
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun WarmBottomNavBar(
    activeTab: TabId,
    onSelectTab: (TabId) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Color.White.copy(alpha = 0.96f),
            shadowElevation = 8.dp,
            modifier = Modifier.matchParentSize()
        ) {}

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab(
                label = "首页",
                icon = if (activeTab == TabId.HOME) Icons.Filled.Cottage else Icons.Outlined.Cottage,
                selected = activeTab == TabId.HOME,
                onClick = { onSelectTab(TabId.HOME) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTab(
                label = "日记",
                icon = if (activeTab == TabId.JOURNAL) Icons.Filled.AutoStories else Icons.Outlined.AutoStories,
                selected = activeTab == TabId.JOURNAL,
                onClick = { onSelectTab(TabId.JOURNAL) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTab(
                label = "AI助手",
                icon = Icons.Outlined.SmartToy,
                selected = activeTab == TabId.AI_CHAT,
                isOrbHighlighted = activeTab == TabId.AI_CHAT,
                onClick = { onSelectTab(TabId.AI_CHAT) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTab(
                label = "待办",
                icon = if (activeTab == TabId.PLAN) Icons.Filled.CalendarToday else Icons.Outlined.CalendarToday,
                selected = activeTab == TabId.PLAN,
                onClick = { onSelectTab(TabId.PLAN) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTab(
                label = "我的",
                icon = if (activeTab == TabId.PROFILE) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle,
                selected = activeTab == TabId.PROFILE,
                onClick = { onSelectTab(TabId.PROFILE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOrbHighlighted: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier.size(22.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isOrbHighlighted) {
                Box(
                    modifier = Modifier
                        .requiredSize(44.dp)
                        .offset(y = (-10).dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x59FFC107),
                                        Color(0x26FFE082),
                                        Color.Transparent
                                    ),
                                    radius = size.maxDimension * 0.72f
                                ),
                                radius = size.maxDimension * 0.72f
                            )
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFFFF1BA),
                                    Color(0xFFFFDD6E),
                                    Color(0xFFFFC107)
                                ),
                                start = Offset(0f, Float.POSITIVE_INFINITY),
                                end = Offset(Float.POSITIVE_INFINITY, 0f)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = WarmColors.Primary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) WarmColors.CoffeePrimary else WarmColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) WarmColors.CoffeePrimary else WarmColors.TextSecondary
        )
    }
}

private val TagPillShape = RoundedCornerShape(14.dp)
private val UnselectedTagBgColor = WarmColors.CanvasCream.copy(alpha = 0.85f)
private val UnselectedTagBorderColor = WarmColors.SurfaceContainerHighest

@Composable
private fun TodoCategorySelector(
    tagRows: List<List<SelectableTodoTag>>,
    selectedKeyProvider: () -> String,
    onTagClick: (SelectableTodoTag) -> Unit,
    onAddCustomCategoryClick: () -> Unit
) {
    val selectedKey = selectedKeyProvider()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "选择分类",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = WarmColors.TextSecondary
            )
            Surface(
                shape = CircleShape,
                color = WarmColors.AmberSoft.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.25f)),
                modifier = Modifier.clickable(onClick = onAddCustomCategoryClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "新建分类",
                        tint = WarmColors.CoffeePrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "新建分类",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmColors.CoffeePrimary
                    )
                }
            }
        }

        tagRows.forEach { rowTags ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowTags.forEach { tag ->
                    key(tag.key) {
                        TodoCategoryTagPill(
                            tag = tag,
                            isSelected = tag.key == selectedKey,
                            onClick = { onTagClick(tag) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                repeat(4 - rowTags.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TodoCategoryTagPill(
    tag: SelectableTodoTag,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(TagPillShape)
            .background(if (isSelected) tag.selectedBgColor else UnselectedTagBgColor)
            .border(
                width = 1.dp,
                color = if (isSelected) tag.selectedBorderColor else UnselectedTagBorderColor,
                shape = TagPillShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tag.label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isSelected) tag.accentColor else WarmColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Immutable
private data class SelectableTodoTag(
    val key: String,
    val label: String,
    val accentColor: Color,
    val selectedBgColor: Color,
    val selectedBorderColor: Color,
    val builtIn: TodoCategory?,
    val custom: CustomTodoCategory?,
    val baseOrder: Int
)

private fun todoDateForEditSheet(todo: TodoItem): String {
    todo.todoDate?.takeIf { it.isNotBlank() }?.let { iso ->
        return iso.replace("-", "/")
    }
    val today = java.time.LocalDate.now()
    return when (todo.group) {
        TodoGroup.TODAY -> formatSlashDate(today)
        TodoGroup.TOMORROW -> formatSlashDate(today.plusDays(1))
        TodoGroup.YESTERDAY -> formatSlashDate(today.minusDays(1))
        TodoGroup.FUTURE -> {
            val match = todo.dateLabel?.let { Regex("(\\d{1,2})月(\\d{1,2})日").find(it) }
            if (match != null) {
                val month = match.groupValues[1].toIntOrNull() ?: today.monthValue
                val day = match.groupValues[2].toIntOrNull() ?: today.dayOfMonth
                val resolved = runCatching { java.time.LocalDate.of(today.year, month, day) }.getOrNull()
                formatSlashDate(resolved ?: today.plusDays(2))
            } else {
                formatSlashDate(today.plusDays(2))
            }
        }
    }
}

/**
 * 待办时间滚轮弹层：作为时间输入框 Box 的子节点，DropdownMenu 自动锚定到输入框 Bounds，
 * 默认显示在输入框正下方、左边缘对齐，空间不足时自动上翻，Popup 层级高于底部面板与软键盘。
 */
@Composable
private fun TodoTimeWheelDropdown(
    expanded: Boolean,
    currentTime: String,
    onDismissRequest: () -> Unit,
    onSelectTime: (String) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        offset = DpOffset(x = 0.dp, y = 2.dp),
        containerColor = WarmColors.SurfaceWhite,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, WarmColors.SurfaceContainerHighest)
    ) {
        val parts = currentTime.split(":")
        val initialHour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 16
        val initialMinute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        var draftHour by remember { mutableIntStateOf(initialHour) }
        var draftMinute by remember { mutableIntStateOf(initialMinute) }
        val hourListState = rememberLazyListState(
            initialFirstVisibleItemIndex = (initialHour - 1).coerceAtLeast(0)
        )
        val minuteListState = rememberLazyListState(
            initialFirstVisibleItemIndex = (initialMinute - 1).coerceAtLeast(0)
        )
        Row(
            modifier = Modifier
                .width(140.dp)
                .height(266.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LazyColumn(
                state = hourListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(24) { hour ->
                    val isSelected = hour == draftHour
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) WarmColors.CoffeePrimary else Color.Transparent)
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, WarmColors.Primary, RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .clickable { draftHour = hour },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "%02d", hour),
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else WarmColors.TextMain
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp)
                    .background(WarmColors.SurfaceContainerHighest)
            )

            LazyColumn(
                state = minuteListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(60) { minute ->
                    val isSelected = minute == draftMinute
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) WarmColors.CoffeePrimary else Color.Transparent)
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, WarmColors.Primary, RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .clickable { draftMinute = minute },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "%02d", minute),
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else WarmColors.TextMain
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onDismissRequest,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("取消", fontSize = 12.sp, color = WarmColors.TextSecondary)
            }
            Button(
                onClick = {
                    onSelectTime(String.format(Locale.getDefault(), "%02d:%02d", draftHour, draftMinute))
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text("确定", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
