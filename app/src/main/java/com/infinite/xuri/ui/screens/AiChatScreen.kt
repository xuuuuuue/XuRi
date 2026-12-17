package com.infinite.xuri.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinite.xuri.model.*
import com.infinite.xuri.ui.theme.WarmColors

private val SUGGESTIONS = listOf(
    "💡" to "梳理今日待办",
    "✨" to "心情日记润色",
    "📅" to "规划明日",
    "🍵" to "呼吸片刻放松"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    sessions: List<ChatSession>,
    activeSessionId: String,
    isSending: Boolean,
    onSelectSession: (String) -> Unit,
    onStartNewChat: () -> Unit,
    onRenameSession: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onSaveTodoFromAi: (ChatCardTodo) -> Unit,
    onSaveJournalFromAi: (ChatCardJournal) -> Unit,
    onShowToast: (String) -> Unit,
    existingJournalIds: Set<String> = emptySet(),
    aiCreatedJournalIds: Set<String> = emptySet()
) {
    val activeSession = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.first()
    var inputText by remember { mutableStateOf("") }
    var isHistoryOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ChatSession?>(null) }
    var deleteTarget by remember { mutableStateOf<ChatSession?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(activeSession.messages.size, isSending) {
        if (activeSession.messages.isNotEmpty()) {
            listState.animateScrollToItem(activeSession.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmColors.CanvasCream)
    ) {
        // Chat top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(WarmColors.GreenCheck))
                Text(
                    text = activeSession.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmColors.TextMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { isHistoryOpen = true },
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(WarmColors.SurfaceContainerHigh)
                ) {
                    Icon(Icons.Outlined.History, contentDescription = "历史对话", tint = WarmColors.CoffeePrimary, modifier = Modifier.size(19.dp))
                }
                Button(
                    onClick = onStartNewChat,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.Primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("开始新对话", fontSize = 12.sp)
                }
            }
        }

        // Suggestion Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SUGGESTIONS.forEach { (emoji, label) ->
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.clickable { onSendMessage(label) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = emoji, fontSize = 13.sp)
                        Text(text = label, fontSize = 12.sp, color = Color(0xFF4F453C), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Chat Stream
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(activeSession.messages, key = { it.id }) { msg ->
                ChatMessageRow(
                    msg = msg,
                    onSaveTodo = onSaveTodoFromAi,
                    onSaveJournal = onSaveJournalFromAi,
                    existingJournalIds = existingJournalIds,
                    aiCreatedJournalIds = aiCreatedJournalIds
                )
            }

            if (isSending) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFFDE9BF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.SmartToy, contentDescription = null, tint = WarmColors.CoffeePrimary, modifier = Modifier.size(18.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White
                        ) {
                            Text(
                                text = "正在为你整理思绪...",
                                fontSize = 13.sp,
                                color = WarmColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Input Bar
        Surface(
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onShowToast("语音输入准备就绪 🎙️") }) {
                    Icon(Icons.Outlined.Mic, contentDescription = "语音输入", tint = WarmColors.CoffeePrimary)
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("向 AI 倾诉或发送指令...", fontSize = 14.sp, color = WarmColors.TextPlaceholder) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank() && !isSending) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(WarmColors.CoffeePrimary)
                ) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "发送", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    if (isHistoryOpen) {
        ModalBottomSheet(
            onDismissRequest = { isHistoryOpen = false },
            containerColor = WarmColors.SurfaceBright
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("对话历史", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = {
                            onStartNewChat()
                            isHistoryOpen = false
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = WarmColors.Primary)
                    ) {
                        Text("开始新对话", fontSize = 12.sp)
                    }
                }

                sessions.forEach { s ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (s.id == activeSessionId) WarmColors.AmberSoft.copy(alpha = 0.3f) else Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectSession(s.id)
                                isHistoryOpen = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${s.group} · ${s.timeLabel}", fontSize = 11.sp, color = WarmColors.TextSecondary)
                            }
                            Row {
                                IconButton(onClick = { renameTarget = s }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "重命名", tint = WarmColors.CoffeePrimary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteTarget = s }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = WarmColors.ErrorRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    renameTarget?.let { target ->
        var newTitle by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("编辑名称", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, singleLine = true) },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) onRenameSession(target.id, newTitle.trim())
                        renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("确认删除此对话？", fontWeight = FontWeight.Bold) },
            text = { Text("删除「${target.title}」后将无法恢复。") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSession(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.ErrorRed)
                ) { Text("确认删除") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun ChatMessageRow(
    msg: ChatMessage,
    onSaveTodo: (ChatCardTodo) -> Unit,
    onSaveJournal: (ChatCardJournal) -> Unit,
    existingJournalIds: Set<String> = emptySet(),
    aiCreatedJournalIds: Set<String> = emptySet()
) {
    if (msg.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                horizontalAlignment = Alignment.End
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                    color = WarmColors.Primary
                ) {
                    Text(
                        text = msg.text,
                        fontSize = 14.sp,
                        color = Color.White,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Text(text = msg.timestampLabel, fontSize = 11.sp, color = WarmColors.TextSecondary, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFDEDACE)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = WarmColors.CoffeePrimary, modifier = Modifier.size(18.dp))
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFFDE9BF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.SmartToy, contentDescription = null, tint = WarmColors.CoffeePrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                    color = if (msg.isError) WarmColors.ErrorContainer else Color.White,
                    shadowElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = msg.text,
                            fontSize = 14.sp,
                            color = if (msg.isError) WarmColors.ErrorRed else WarmColors.TextMain,
                            lineHeight = 21.sp
                        )

                        msg.todoCard?.let { todo ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = WarmColors.SurfaceBright,
                                border = androidx.compose.foundation.BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.12f)),
                                modifier = Modifier.fillMaxWidth().clickable { onSaveTodo(todo) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFF0E4D3)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CalendarMonth,
                                            contentDescription = null,
                                            tint = WarmColors.CoffeePrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "点击归入今日待办并查看",
                                            fontSize = 11.sp,
                                            color = WarmColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${todo.timeSlot} · ${todo.title}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmColors.Primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF0E4D3)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ArrowForward,
                                            contentDescription = null,
                                            tint = WarmColors.CoffeePrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        msg.journalCard?.let { journal ->
                            val isExistingSavedJournal = !journal.id.isNullOrBlank() &&
                                    journal.id in existingJournalIds &&
                                    journal.id !in aiCreatedJournalIds
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = WarmColors.SurfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.1f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.MenuBook,
                                            contentDescription = null,
                                            tint = WarmColors.CoffeePrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = if (isExistingSavedJournal) {
                                                "今日已有日记 · ${journal.title}"
                                            } else {
                                                "生成随笔草稿 · ${journal.title}"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmColors.CoffeePrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFFF0DFD3),
                                            modifier = Modifier.clickable { onSaveJournal(journal) }
                                        ) {
                                            Text(
                                                text = if (isExistingSavedJournal) "查看/编辑 ›" else "存入日记 ›",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = WarmColors.CoffeePrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = WarmColors.SurfaceBright,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "“${journal.excerpt}”",
                                            fontSize = 12.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = Color(0xFF4F453C),
                                            lineHeight = 18.sp,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(text = msg.timestampLabel, fontSize = 11.sp, color = WarmColors.TextSecondary, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
