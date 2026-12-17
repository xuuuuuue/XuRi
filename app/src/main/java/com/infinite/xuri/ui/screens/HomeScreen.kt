package com.infinite.xuri.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.infinite.xuri.data.location.DeviceLocationHelper
import com.infinite.xuri.model.MoodOption
import com.infinite.xuri.model.TodoCategory
import com.infinite.xuri.model.TodoGroup
import com.infinite.xuri.model.TodoItem
import com.infinite.xuri.model.TodoPriority
import com.infinite.xuri.model.UserProfile
import com.infinite.xuri.model.formatChineseFullDate
import com.infinite.xuri.model.solarTermForDate
import com.infinite.xuri.model.splitWeatherIconAndText
import com.infinite.xuri.ui.theme.WarmColors
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    profile: UserProfile,
    todos: List<TodoItem>,
    inspirationText: String,
    inspirationMood: String,
    todayWeatherLabel: String,
    inspirationPhotoUrls: List<String>,
    inspirationLocation: String?,
    isInspirationSaved: Boolean,
    moodOptions: List<MoodOption>,
    recentLocations: List<String> = emptyList(),
    onToggleTodo: (String) -> Unit,
    onNavigateToPlan: () -> Unit,
    onUpdateInspirationText: (String) -> Unit,
    onUpdateInspirationMood: (String) -> Unit,
    onUpdateInspirationPhoto: (List<String>) -> Unit,
    onRemoveInspirationPhoto: (Int) -> Unit = {},
    onUpdateInspirationLocation: (String?) -> Unit,
    onAddCustomMood: (emoji: String, label: String) -> Unit,
    onEditMood: (oldLabel: String, newEmoji: String, newLabel: String) -> Unit,
    onRecordLocation: (String) -> Unit = {},
    onCoordinatesResolved: (Double, Double) -> Unit = { _, _ -> },
    onSaveInspirationDraft: () -> Unit,
    onTransferToJournal: () -> Unit,
    onShowToast: (String) -> Unit,
    onEditTodo: (TodoItem) -> Unit
) {
    val context = LocalContext.current
    var isLaunchingPhotoPicker by remember { mutableStateOf(false) }
    var showCustomMoodDialog by remember { mutableStateOf(false) }
    var editingMoodTarget by remember { mutableStateOf<MoodOption?>(null) }
    val lastPhotoMemoryKeyRef = remember { arrayOfNulls<MemoryCache.Key>(1) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        isLaunchingPhotoPicker = false
        if (uris.isNotEmpty()) {
            onUpdateInspirationPhoto(uris.map { it.toString() })
            onShowToast(if (uris.size > 1) "已添加 ${uris.size} 张灵感配图 📷" else "已添加灵感配图 📷")
        }
    }

    val (isLocating, requestRealLocation) = rememberDeviceLocationRequester(
        recentLocations = recentLocations,
        onLocationResolved = onUpdateInspirationLocation,
        onRecordRecentLocation = onRecordLocation,
        onCoordinatesResolved = onCoordinatesResolved,
        onShowToast = onShowToast
    )

    val today = remember { LocalDate.now() }
    val solarTerm = remember(today) { solarTermForDate(today) }
    val headerDateLabel = remember(today, solarTerm) {
        "${formatChineseFullDate(today)} · ${solarTerm.name}${solarTerm.houLabel}"
    }

    val completedCount = todos.count { it.completed }
    val remainingCount = todos.size - completedCount
    val completionRate = if (todos.isNotEmpty()) ((completedCount * 100f) / todos.size).toInt() else 0
    val displayTasks = remember(todos, today) {
        val todayIso = today.toString()
        val home = todos.filter { it.showOnHome }
        home.ifEmpty {
            todos.filter { it.todoDate == todayIso || (it.todoDate == null && it.group == TodoGroup.TODAY) }
        }.take(3)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmColors.CanvasCream),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Greeting & Date Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = null,
                            tint = WarmColors.AmberAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = headerDateLabel,
                            fontSize = 11.5.sp,
                            color = WarmColors.TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "早安，今天也是充满期待的一天 ☕",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmColors.CoffeePrimary,
                        lineHeight = 23.sp
                    )
                }

                Box(modifier = Modifier.size(44.dp)) {
                    AsyncImage(
                        model = profile.avatarUrl,
                        contentDescription = "${profile.name} 的头像",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(WarmColors.SurfaceContainerHigh)
                            .border(2.dp, Color.White, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(WarmColors.PriorityLow)
                            .border(2.dp, WarmColors.CanvasCream, CircleShape)
                    )
                }
            }
        }

        // Rhythm Overview Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = WarmColors.SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(WarmColors.CoffeePrimary)
                            )
                            Text(
                                text = "今日节奏概览",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WarmColors.TextMain
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = WarmColors.AmberSoft.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color(0xFF785900),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "连续记录 ${profile.streakDays} 天",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF785900)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(72.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 6.5.dp.toPx()
                                drawArc(
                                    color = WarmColors.SurfaceContainer,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = WarmColors.CoffeePrimary,
                                    startAngle = -90f,
                                    sweepAngle = 360f * (completionRate / 100f),
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$completionRate%",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmColors.CoffeePrimary,
                                    lineHeight = 17.sp
                                )
                                Text(
                                    text = "完成率",
                                    fontSize = 9.sp,
                                    color = WarmColors.TextSecondary,
                                    lineHeight = 11.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricBox(
                                label = "待办已完成",
                                value = completedCount,
                                valueColor = WarmColors.CoffeePrimary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                label = "待办未完成",
                                value = remainingCount,
                                valueColor = WarmColors.PriorityMid,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Today's Todo Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "今日待办",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmColors.TextMain
                    )
                    Surface(
                        shape = CircleShape,
                        color = WarmColors.CoffeePrimary.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = "剩余 $remainingCount 项",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmColors.CoffeePrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.clickable { onNavigateToPlan() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "全部 (${todos.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = WarmColors.TextSecondary
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = WarmColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Home Tasks List
        if (displayTasks.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WarmColors.SurfaceWhite,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "今日暂无待办，点击右下角 + 添加安排 ✨",
                        fontSize = 13.sp,
                        color = WarmColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                    )
                }
            }
        } else {
            items(displayTasks.size, key = { displayTasks[it].id }) { index ->
                val task = displayTasks[index]
                SwipeToEditTodoRow(
                    onEdit = { onEditTodo(task) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    HomeTodoRow(task = task, onToggle = { onToggleTodo(task.id) })
                }
            }
        }


        // Quick Inspiration Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = WarmColors.SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = null,
                                tint = WarmColors.CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "今日灵感",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WarmColors.TextMain
                            )
                            if (isInspirationSaved) {
                                Surface(
                                    shape = CircleShape,
                                    color = WarmColors.AmberSoft.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "已暂存",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WarmColors.CoffeePrimary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onTransferToJournal() }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "写入日记",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = WarmColors.TextSecondary
                            )
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = "写入日记",
                                tint = WarmColors.TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    MoodSelectorSection(
                        moodOptions = moodOptions.take(3),
                        selectedMood = inspirationMood,
                        onMoodClick = { editingMoodTarget = it },
                        onOpenCustomDialog = { showCustomMoodDialog = true },
                        singleRowRecentMode = true
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WarmColors.CanvasCream.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, WarmColors.SurfaceContainerHighest),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 70.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (inspirationText.isEmpty()) {
                                Text(
                                    text = "“每一笔记录，都是与时间订下的安静契约。”写下此刻的想法...",
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = WarmColors.TextPlaceholder
                                )
                            }
                            BasicTextField(
                                value = inspirationText,
                                onValueChange = onUpdateInspirationText,
                                textStyle = TextStyle(
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = WarmColors.TextMain
                                ),
                                cursorBrush = SolidColor(WarmColors.CoffeePrimary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (inspirationPhotoUrls.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .animateContentSize(animationSpec = tween(180)),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            inspirationPhotoUrls.forEachIndexed { index, photoUrl ->
                                key(photoUrl) {
                                    val photoRequest = remember(photoUrl) {
                                        ImageRequest.Builder(context)
                                            .data(photoUrl)
                                            .size(256)
                                            .apply {
                                                lastPhotoMemoryKeyRef[0]?.let { placeholderMemoryCacheKey(it) }
                                            }
                                            .build()
                                    }
                                    Box(modifier = Modifier.size(68.dp)) {
                                        AsyncImage(
                                            model = photoRequest,
                                            contentDescription = "灵感配图",
                                            contentScale = ContentScale.Crop,
                                            onSuccess = { result ->
                                                lastPhotoMemoryKeyRef[0] = result.result.memoryCacheKey
                                            },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(
                                                    1.dp,
                                                    WarmColors.CoffeePrimary.copy(alpha = 0.15f),
                                                    RoundedCornerShape(12.dp)
                                                )
                                        )
                                        Surface(
                                            onClick = {
                                                if (inspirationPhotoUrls.size == 1) lastPhotoMemoryKeyRef[0] = null
                                                onRemoveInspirationPhoto(index)
                                                onShowToast("已移除图片")
                                            },
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.58f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = "移除图片",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "天气：",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = WarmColors.TextSecondary
                            )
                            TodayWeatherPill(
                                weatherLabel = todayWeatherLabel,
                                showTodayBadge = false
                            )
                        }
                        if (inspirationLocation != null) {
                            LocationTagPill(location = inspirationLocation)
                        }
                    }

                    val photoBtnColor by animateColorAsState(
                        targetValue = when {
                            isLaunchingPhotoPicker -> WarmColors.SurfaceContainerLow
                            inspirationPhotoUrls.isNotEmpty() -> WarmColors.AmberSoft.copy(alpha = 0.5f)
                            else -> WarmColors.CanvasCream
                        },
                        animationSpec = tween(160),
                        label = "photoBtnColor"
                    )
                    val locationBtnColor by animateColorAsState(
                        targetValue = when {
                            isLocating -> WarmColors.SurfaceContainerLow
                            inspirationLocation != null -> WarmColors.AmberSoft.copy(alpha = 0.5f)
                            else -> WarmColors.CanvasCream
                        },
                        animationSpec = tween(160),
                        label = "locationBtnColor"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = {
                                    if (!isLaunchingPhotoPicker) {
                                        isLaunchingPhotoPicker = true
                                        runCatching {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }.onFailure {
                                            isLaunchingPhotoPicker = false
                                            onShowToast("无法打开相册，请稍后重试")
                                        }
                                    }
                                },
                                enabled = !isLaunchingPhotoPicker,
                                shape = CircleShape,
                                color = photoBtnColor,
                                border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.12f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = WarmColors.CoffeePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "添加图片",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WarmColors.CoffeePrimary
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    if (inspirationLocation != null) {
                                        onUpdateInspirationLocation(null)
                                        onShowToast("已取消位置标记")
                                    } else {
                                        requestRealLocation()
                                    }
                                },
                                enabled = !isLocating,
                                shape = CircleShape,
                                color = locationBtnColor,
                                border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.12f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isLocating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.6.dp,
                                            color = WarmColors.CoffeePrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = WarmColors.CoffeePrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isLocating) "定位中..." else "定位",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WarmColors.CoffeePrimary
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onSaveInspirationDraft,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "保存记录", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(64.dp)) }
    }

    if (showCustomMoodDialog || editingMoodTarget != null) {
        val target = editingMoodTarget
        CustomMoodDialog(
            initialMood = target,
            onDismiss = {
                showCustomMoodDialog = false
                editingMoodTarget = null
            },
            onConfirm = { emoji, label ->
                showCustomMoodDialog = false
                editingMoodTarget = null
                if (target != null) {
                    onEditMood(target.label, emoji, label)
                } else {
                    onAddCustomMood(emoji, label)
                }
            }
        )
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: Int,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WarmColors.CanvasCream.copy(alpha = 0.75f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(text = label, fontSize = 10.5.sp, color = WarmColors.TextSecondary)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$value",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = valueColor
                )
                Text(
                    text = "项",
                    fontSize = 11.sp,
                    color = WarmColors.TextSecondary,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeTodoRow(task: TodoItem, onToggle: () -> Unit) {
    val priorityColor = when (task.priority) {
        TodoPriority.HIGH -> WarmColors.PriorityHigh
        TodoPriority.MID -> WarmColors.PriorityMid
        TodoPriority.LOW -> WarmColors.PriorityLow
    }
    val (catBg, catText) = if (task.customCategoryColorHex != null) {
        val accent = Color(task.customCategoryColorHex)
        accent.copy(alpha = 0.14f) to accent
    } else {
        when (task.category) {
            TodoCategory.STUDY -> Color(0xFFE3F2FD) to Color(0xFF1976D2)
            TodoCategory.LIFE -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
            TodoCategory.WORK -> Color(0xFFFFF4C7) to Color(0xFF8C6D1F)
            TodoCategory.OTHER -> Color(0xFFF3ECE4) to WarmColors.CoffeePrimary
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WarmColors.SurfaceWhite.copy(alpha = if (task.completed) 0.7f else 1f),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(if (task.completed) WarmColors.PriorityLow else Color.Transparent)
                        .border(
                            width = 1.8.dp,
                            color = if (task.completed) WarmColors.PriorityLow else WarmColors.CoffeePrimary.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .clickable { onToggle() },
                    contentAlignment = Alignment.Center
                ) {
                    if (task.completed) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "已完成",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(priorityColor)
                        )
                        Text(
                            text = task.title,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (task.completed) WarmColors.TextPlaceholder else WarmColors.TextMain,
                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = WarmColors.TextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = task.timeRange,
                            fontSize = 11.sp,
                            color = WarmColors.TextSecondary
                        )
                    }
                }
            }

            Surface(shape = CircleShape, color = catBg) {
                Text(
                    text = task.displayCategoryLabel,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = catText,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
internal fun rememberDeviceLocationRequester(
    recentLocations: List<String>,
    onLocationResolved: (String) -> Unit,
    onRecordRecentLocation: (String) -> Unit,
    onCoordinatesResolved: (Double, Double) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit
): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLocating by remember { mutableStateOf(false) }
    var showRationaleDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var manualEditCoords by remember { mutableStateOf<String?>(null) }
    var recentPickerOutcome by remember {
        mutableStateOf<DeviceLocationHelper.LocationLookupOutcome.CoordinatesFailed?>(null)
    }

    val startLocate: () -> Unit = {
        if (!isLocating) {
            isLocating = true
            scope.launch {
                val outcome = DeviceLocationHelper.fetchLocationOutcome(context)
                isLocating = false
                when (outcome) {
                    is DeviceLocationHelper.LocationLookupOutcome.ResolvedAddress -> {
                        onLocationResolved(outcome.address)
                        onRecordRecentLocation(outcome.address)
                        onCoordinatesResolved(outcome.latitude, outcome.longitude)
                        onShowToast("已获取当前位置：${outcome.address} 📍")
                    }

                    is DeviceLocationHelper.LocationLookupOutcome.CoordinatesOnly -> {
                        // 先回退显示经纬度，再弹窗允许手动编辑地址文本
                        onLocationResolved(outcome.coordinatesText)
                        onCoordinatesResolved(outcome.latitude, outcome.longitude)
                        manualEditCoords = outcome.coordinatesText
                    }

                    is DeviceLocationHelper.LocationLookupOutcome.CoordinatesFailed -> {
                        recentPickerOutcome = outcome
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            startLocate()
        } else if (!DeviceLocationHelper.shouldShowPermissionRationale(context)) {
            showSettingsDialog = true
        } else {
            onShowToast("未授予定位权限，暂无法获取当前位置")
        }
    }

    val requestLocation: () -> Unit = {
        when {
            isLocating -> Unit
            DeviceLocationHelper.hasLocationPermission(context) -> startLocate()
            DeviceLocationHelper.shouldShowPermissionRationale(context) -> showRationaleDialog = true
            else -> permissionLauncher.launch(DeviceLocationHelper.LOCATION_PERMISSIONS)
        }
    }

    if (showRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showRationaleDialog = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("位置权限说明", fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary) },
            text = { Text("需要获取手机位置权限，才能通过定位服务读取当前城市与街道地址并添加到记录中。") },
            confirmButton = {
                Button(
                    onClick = {
                        showRationaleDialog = false
                        permissionLauncher.launch(DeviceLocationHelper.LOCATION_PERMISSIONS)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("去授权") }
            },
            dismissButton = {
                TextButton(onClick = { showRationaleDialog = false }) { Text("暂不") }
            }
        )
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("开启位置权限", fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary) },
            text = { Text("定位权限已被拒绝或关闭，请在系统应用设置中开启「位置信息」权限后再试。") },
            confirmButton = {
                Button(
                    onClick = {
                        showSettingsDialog = false
                        DeviceLocationHelper.openAppLocationSettings(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("去设置") }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("取消") }
            }
        )
    }

    manualEditCoords?.let { coords ->
        var addressInput by remember(coords) { mutableStateOf(coords) }
        AlertDialog(
            onDismissRequest = { manualEditCoords = null },
            containerColor = WarmColors.SurfaceWhite,
            title = {
                Text("手动编辑位置", fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "已获取经纬度（$coords），但暂时无法解析为详细地址，已先回退显示坐标，您可以手动编辑位置名称：",
                        fontSize = 12.5.sp,
                        color = WarmColors.TextSecondary,
                        lineHeight = 18.sp
                    )
                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        label = { Text("位置文本") },
                        placeholder = { Text("例如：上海 · 静安区咖啡馆") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (recentLocations.isNotEmpty()) {
                        Text(
                            text = "快速选用最近地址",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = WarmColors.TextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            recentLocations.forEach { recent ->
                                Surface(
                                    onClick = { addressInput = recent },
                                    shape = CircleShape,
                                    color = WarmColors.SurfaceContainerLow,
                                    border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.14f))
                                ) {
                                    Text(
                                        text = recent,
                                        fontSize = 11.sp,
                                        color = WarmColors.CoffeePrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalText = addressInput.trim().ifEmpty { coords }
                        manualEditCoords = null
                        onLocationResolved(finalText)
                        if (finalText != coords) {
                            onRecordRecentLocation(finalText)
                        }
                        onShowToast("已保存位置：$finalText 📍")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { manualEditCoords = null }) {
                    Text("保留经纬度", color = WarmColors.TextSecondary)
                }
            }
        )
    }

    recentPickerOutcome?.let { failed ->
        var manualFallbackText by remember(failed) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { recentPickerOutcome = null },
            containerColor = WarmColors.SurfaceWhite,
            title = {
                Text("选择最近使用的地址", fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = failed.reason,
                        fontSize = 12.5.sp,
                        color = WarmColors.TextSecondary,
                        lineHeight = 18.sp
                    )
                    if (recentLocations.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            recentLocations.forEach { recent ->
                                Surface(
                                    onClick = {
                                        recentPickerOutcome = null
                                        onLocationResolved(recent)
                                        onRecordRecentLocation(recent)
                                        onShowToast("已选择位置：$recent 📍")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = WarmColors.SurfaceContainerLow,
                                    border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.12f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = WarmColors.CoffeePrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = recent,
                                            fontSize = 13.sp,
                                            color = WarmColors.TextMain,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.ChevronRight,
                                            contentDescription = null,
                                            tint = WarmColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WarmColors.SurfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "暂无最近使用地址，可直接在下方输入常用地点",
                                fontSize = 12.sp,
                                color = WarmColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualFallbackText,
                            onValueChange = { manualFallbackText = it },
                            placeholder = { Text("或手动输入地址...", fontSize = 12.5.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = manualFallbackText.trim()
                                if (trimmed.isNotEmpty()) {
                                    recentPickerOutcome = null
                                    onLocationResolved(trimmed)
                                    onRecordRecentLocation(trimmed)
                                    onShowToast("已设置位置：$trimmed 📍")
                                }
                            },
                            enabled = manualFallbackText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text("使用", fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                if (failed.locationServiceDisabled) {
                    Button(
                        onClick = {
                            recentPickerOutcome = null
                            DeviceLocationHelper.openSystemLocationSettings(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                    ) { Text("去开启定位") }
                } else {
                    TextButton(
                        onClick = {
                            recentPickerOutcome = null
                            startLocate()
                        }
                    ) { Text("重试定位", color = WarmColors.CoffeePrimary) }
                }
            },
            dismissButton = {
                TextButton(onClick = { recentPickerOutcome = null }) { Text("取消") }
            }
        )
    }

    return isLocating to requestLocation
}

@Composable
internal fun TodayWeatherPill(
    weatherLabel: String,
    showTodayBadge: Boolean = true
) {
    val (weatherIcon, weatherText) = remember(weatherLabel) {
        splitWeatherIconAndText(weatherLabel)
    }
    Surface(
        shape = CircleShape,
        color = WarmColors.SurfaceContainerLow,
        border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (showTodayBadge) 9.dp else 10.dp,
                vertical = if (showTodayBadge) 4.5.dp else 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showTodayBadge) {
                Surface(
                    shape = CircleShape,
                    color = WarmColors.AmberGold.copy(alpha = 0.24f)
                ) {
                    Text(
                        text = "今天",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmColors.CoffeePrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Text(text = weatherIcon, fontSize = 12.5.sp)
            Text(
                text = weatherText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = WarmColors.CoffeePrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun LocationTagPill(location: String) {
    Surface(
        shape = CircleShape,
        color = WarmColors.SurfaceContainerLow,
        border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = WarmColors.CoffeePrimary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = location,
                fontSize = 11.5.sp,
                color = WarmColors.CoffeePrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoodSelectorSection(
    moodOptions: List<MoodOption>,
    selectedMood: String,
    onMoodClick: (MoodOption) -> Unit,
    onOpenCustomDialog: () -> Unit,
    singleRowRecentMode: Boolean = false
) {
    if (singleRowRecentMode) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            moodOptions.forEach { moodItem ->
                MoodOptionPill(
                    moodItem = moodItem,
                    selected = selectedMood == moodItem.label,
                    compact = true,
                    onClick = { onMoodClick(moodItem) }
                )
            }
            CustomMoodDashedPill(
                compact = true,
                onClick = onOpenCustomDialog
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "选择今日心情与状态:",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = WarmColors.TextSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moodOptions.forEach { moodItem ->
                    MoodOptionPill(
                        moodItem = moodItem,
                        selected = selectedMood == moodItem.label,
                        compact = false,
                        onClick = { onMoodClick(moodItem) }
                    )
                }

                CustomMoodDashedPill(
                    compact = false,
                    onClick = onOpenCustomDialog
                )
            }
        }
    }
}

@Composable
private fun MoodOptionPill(
    moodItem: MoodOption,
    selected: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val pillBg by animateColorAsState(
        targetValue = if (selected) WarmColors.CoffeePrimary else WarmColors.SurfaceContainerLow,
        animationSpec = tween(140),
        label = "moodPillBg"
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(pillBg, CircleShape)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) WarmColors.AmberAccent else WarmColors.CoffeePrimary.copy(alpha = 0.1f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 9.dp else 11.dp,
                vertical = if (compact) 5.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = moodItem.emoji, fontSize = if (compact) 12.sp else 13.sp)
            Text(
                text = moodItem.label,
                fontSize = if (compact) 11.5.sp else 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else WarmColors.CoffeePrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomMoodDashedPill(
    compact: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .drawBehind {
                val strokeWidth = 1.2.dp.toPx()
                val half = strokeWidth / 2f
                val stroke = Stroke(
                    width = strokeWidth,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
                drawRoundRect(
                    color = WarmColors.CoffeePrimary.copy(alpha = 0.42f),
                    topLeft = Offset(half, half),
                    size = Size(
                        width = (size.width - strokeWidth).coerceAtLeast(0f),
                        height = (size.height - strokeWidth).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    style = stroke
                )
            }
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 9.dp,
                vertical = if (compact) 5.dp else 6.dp
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "自定义心情",
                tint = WarmColors.CoffeePrimary,
                modifier = Modifier.size(if (compact) 14.dp else 15.dp)
            )
        }
    }
}

@Composable
internal fun CustomMoodDialog(
    initialMood: MoodOption? = null,
    onDismiss: () -> Unit,
    onConfirm: (emoji: String, label: String) -> Unit
) {
    var moodEmoji by remember(initialMood) { mutableStateOf(initialMood?.emoji.orEmpty()) }
    var moodLabel by remember(initialMood) { mutableStateOf(initialMood?.label.orEmpty()) }
    val previewEmoji = moodEmoji.trim().ifEmpty { "😊" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmColors.SurfaceWhite,
        title = {
            Text(
                text = if (initialMood != null) "编辑心情标签" else "自定义今日心情",
                fontWeight = FontWeight.Bold,
                color = WarmColors.CoffeePrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WarmColors.AmberGold.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, WarmColors.AmberAccent.copy(alpha = 0.6f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = previewEmoji, fontSize = 22.sp)
                        }
                    }
                    OutlinedTextField(
                        value = moodEmoji,
                        onValueChange = { if (it.length <= 8) moodEmoji = it },
                        label = { Text("心情图标") },
                        placeholder = { Text("如：☕ / 🌈") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = moodLabel,
                    onValueChange = { if (it.length <= 24) moodLabel = it },
                    label = { Text("心情文字标签") },
                    placeholder = { Text("如：惬意阅读") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedLabel = moodLabel.trim()
                    if (trimmedLabel.isNotEmpty()) {
                        val finalEmoji = moodEmoji.trim().ifEmpty { "😊" }
                        onConfirm(finalEmoji, trimmedLabel)
                    }
                },
                enabled = moodLabel.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
            ) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
