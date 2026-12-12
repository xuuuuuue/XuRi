package com.warmpaper.journal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.warmpaper.journal.R
import com.warmpaper.journal.data.JournalViewModel
import com.warmpaper.journal.model.*
import com.warmpaper.journal.ui.screens.*
import com.warmpaper.journal.ui.theme.WarmColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: JournalViewModel) {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_app_logo),
                                contentDescription = "日常手账 Logo",
                                modifier = Modifier
                                    .size(30.dp)
                                    .shadow(2.dp, RoundedCornerShape(8.dp))
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = activeTab.title,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = WarmColors.Primary
                            )
                        }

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
                                viewModel.isDayEditing = true
                                viewModel.changeJournalView(JournalViewMode.DAY)
                                viewModel.selectTab(TabId.JOURNAL)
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
                        inspirationPhotoUrl = viewModel.homeInspirationPhotoUrl,
                        inspirationLocation = viewModel.homeInspirationLocation,
                        isInspirationSaved = viewModel.homeInspirationSaved,
                        onToggleTodo = viewModel::toggleTodo,
                        onNavigateToPlan = { viewModel.selectTab(TabId.PLAN) },
                        onUpdateInspirationText = viewModel::updateHomeInspirationText,
                        onUpdateInspirationPhoto = viewModel::updateHomeInspirationPhoto,
                        onUpdateInspirationLocation = viewModel::updateHomeInspirationLocation,
                        onSaveInspirationDraft = viewModel::saveHomeInspirationDraft,
                        onTransferToJournal = viewModel::transferInspirationToJournal,
                        onShowToast = viewModel::showToast
                    )

                    TabId.JOURNAL -> JournalScreen(
                        entries = viewModel.journals,
                        activeView = viewModel.journalView,
                        selectedEntryId = viewModel.selectedJournalId,
                        draftTitle = viewModel.draftTitle,
                        draftContent = viewModel.draftContent,
                        draftMood = viewModel.draftMood,
                        draftPhotoUrl = viewModel.draftPhotoUrl,
                        draftLocation = viewModel.draftLocation,
                        isDayEditing = viewModel.isDayEditing,
                        onChangeView = viewModel::changeJournalView,
                        onOpenDetail = viewModel::openJournalDetail,
                        onToggleDayEditing = {
                            val it = false
                            viewModel.isDayEditing = it
                        },
                        onUpdateDraft = { title, content, mood ->
                            if (title != null) viewModel.draftTitle = title
                            if (content != null) viewModel.draftContent = content
                            if (mood != null) viewModel.draftMood = mood
                        },
                        onUpdateDraftPhoto = { viewModel.draftPhotoUrl = it },
                        onUpdateDraftLocation = { viewModel.draftLocation = it },
                        onSaveDayDraft = viewModel::saveDayDraft,
                        onSaveDayEntry = viewModel::saveDayEntry,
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
                        onShowToast = viewModel::showToast
                    )

                    TabId.PLAN -> TodoScreen(
                        todos = viewModel.todos,
                        timelineNodes = viewModel.timelineNodes,
                        streakDays = viewModel.profile.streakDays,
                        onToggleTodo = viewModel::toggleTodo,
                        onRequestDeleteTodo = viewModel::requestDeleteTodo,
                        onMoveTodoUp = viewModel::moveTodoUp,
                        onCycleTimelineStatus = viewModel::cycleTimelineStatus,
                        onOpenNewTodoSheet = viewModel::openNewTodoSheet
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

    // New Todo Bottom Sheet
    if (viewModel.isNewTodoSheetOpen) {
        var title by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2026-11-04") }
        var time by remember { mutableStateOf("16:00") }
        var category by remember(viewModel.presetTodoCategory) {
            mutableStateOf(viewModel.presetTodoCategory ?: TodoCategory.STUDY)
        }
        var notes by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = viewModel::closeNewTodoSheet,
            containerColor = WarmColors.SurfaceWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("新建待办", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = WarmColors.TextMain)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("待办内容 *") },
                    placeholder = { Text("例如：研读认知设计系统规范...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("日期") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        label = { Text("时间") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TodoCategory.entries.forEach { cat ->
                        val selected = category == cat
                        FilterChip(
                            selected = selected,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("备忘备注（选填）") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            viewModel.showToast("请先输入待办内容哦 ✍️")
                        } else {
                            viewModel.createTodo(title.trim(), date, time, category, notes.trim())
                            viewModel.closeNewTodoSheet()
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("确认创建待办", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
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

    // Today Journal Exists Dialog
    if (viewModel.isTodayExistsDialogOpen) {
        AlertDialog(
            onDismissRequest = viewModel::dismissTodayExistsDialog,
            containerColor = WarmColors.CanvasCream,
            title = { Text("提示", fontWeight = FontWeight.Bold) },
            text = { Text("今日已创建日记，是否要进入编辑日记页面？") },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmEnterDayEditor,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("是") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissTodayExistsDialog) { Text("否") }
            }
        )
    }

    // Notifications Dialog
    if (isNotificationsOpen) {
        AlertDialog(
            onDismissRequest = { isNotificationsOpen = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("今日提醒与节气推送", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("• 霜降第十候：今日微风宜人，宜泡一壶热茶梳理待办事项。", fontSize = 13.sp)
                    Text("• 连续记录第 ${viewModel.profile.streakDays} 天达成！", fontSize = 13.sp)
                    Text("• 日程提醒：产品体验与设计评审（15:00）", fontSize = 13.sp)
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
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab(
                label = "首页",
                icon = if (activeTab == TabId.HOME) Icons.Filled.Cottage else Icons.Outlined.Cottage,
                selected = activeTab == TabId.HOME,
                onClick = { onSelectTab(TabId.HOME) }
            )
            BottomNavTab(
                label = "日记",
                icon = if (activeTab == TabId.JOURNAL) Icons.Filled.AutoStories else Icons.Outlined.AutoStories,
                selected = activeTab == TabId.JOURNAL,
                onClick = { onSelectTab(TabId.JOURNAL) }
            )

            // AI Assistant tab (highlighted golden orb when active)
            if (activeTab == TabId.AI_CHAT) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset(y = (-8).dp)
                        .clickable { onSelectTab(TabId.AI_CHAT) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(WarmColors.AmberGold.copy(alpha = 0.4f), WarmColors.AmberSoft, WarmColors.AmberGold)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = "AI助手",
                            tint = WarmColors.CoffeePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text("AI助手", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = WarmColors.CoffeePrimary)
                }
            } else {
                BottomNavTab(
                    label = "AI助手",
                    icon = Icons.Outlined.SmartToy,
                    selected = false,
                    onClick = { onSelectTab(TabId.AI_CHAT) }
                )
            }

            BottomNavTab(
                label = "待办",
                icon = if (activeTab == TabId.PLAN) Icons.Filled.CalendarToday else Icons.Outlined.CalendarToday,
                selected = activeTab == TabId.PLAN,
                onClick = { onSelectTab(TabId.PLAN) }
            )
            BottomNavTab(
                label = "我的",
                icon = if (activeTab == TabId.PROFILE) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle,
                selected = activeTab == TabId.PROFILE,
                onClick = { onSelectTab(TabId.PROFILE) }
            )
        }
    }
}

@Composable
private fun BottomNavTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .widthIn(min = 56.dp)
            .height(48.dp)
            .clickable { onClick() }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) WarmColors.CoffeePrimary else WarmColors.TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) WarmColors.CoffeePrimary else WarmColors.TextSecondary
        )
    }
}
