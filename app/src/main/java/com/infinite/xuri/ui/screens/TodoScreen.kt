package com.infinite.xuri.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinite.xuri.model.*
import com.infinite.xuri.ui.theme.WarmColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Shape

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodoScreen(
    todos: List<TodoItem>,
    timelineNodes: List<TimelineNode>,
    customCategories: List<CustomTodoCategory>,
    streakDays: Int,
    onToggleTodo: (String) -> Unit,
    onRequestDeleteTodo: (TodoItem) -> Unit,
    onMoveTodoUp: (String) -> Unit,
    onCycleTimelineStatus: (String) -> Unit,
    onOpenNewTodoSheet: (TodoCategory?, String?) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    focusTodoId: String? = null,
    onFocusConsumed: () -> Unit = {}
) {
    var viewMode by remember { mutableStateOf(TodoViewMode.HOME) }
    var filterMode by remember { mutableStateOf(TodoFilterMode.ALL) }
    var homeDeleteMode by remember { mutableStateOf(false) }
    var catDeleteMode by remember { mutableStateOf(false) }
    var expandedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }

    // AI 卡片跳转定位：切回待办首页并滚动到对应待办项
    LaunchedEffect(focusTodoId) {
        if (focusTodoId != null) {
            viewMode = TodoViewMode.HOME
            filterMode = TodoFilterMode.ALL
            if (todos.none { it.id == focusTodoId }) onFocusConsumed()
        }
    }

    val today = remember { java.time.LocalDate.now() }
    val tomorrow = remember(today) { today.plusDays(1) }
    val yesterday = remember(today) { today.minusDays(1) }
    val headerDateLabel = remember(today) {
        "${formatShortMonthDay(today)} · ${chineseWeekdayShort(today)}"
    }
    val todayHeaderTitle = remember(today) { "今天 · ${formatShortMonthDay(today)}" }
    val tomorrowHeaderTitle = remember(tomorrow) { "明天 · ${formatShortMonthDay(tomorrow)}" }
    val yesterdayHeaderTitle = remember(yesterday) { "昨天 · ${formatShortMonthDay(yesterday)}" }

    // 全部待办列表：过滤掉没有日期的待办，按日期 + 时间升序排列（全天排前，已完成不后置）
    val datedTodos = remember(todos) {
        sortTodosForDisplay(todos.filter { it.hasTodoDate() })
    }
    val completedCount = datedTodos.count { it.completed }
    val unfinishedCount = datedTodos.size - completedCount

    val filteredTodos = remember(datedTodos, filterMode) {
        when (filterMode) {
            TodoFilterMode.ALL -> datedTodos
            TodoFilterMode.ACTIVE -> datedTodos.filter { !it.completed }
            TodoFilterMode.COMPLETED -> datedTodos.filter { it.completed }
        }
    }

    // 今日时间轴：过滤掉没有日期的待办，只保留今日待办；全天排顶部，其余按时间升序（已完成正常排列）
    val todayTimelineNodes = remember(todos, today) {
        val todayIso = today.toString()
        val todayTodos = sortTodosForDisplay(
            todos.filter { it.parsedTodoLocalDate()?.toString() == todayIso }
        )
        todayTodos.mapIndexed { idx, todo ->
            val isAllDay = todo.isAllDayTodo()
            val startTime = if (isAllDay) "全天" else extractTodoTimeFields(todo).first.ifBlank { "全天" }
            val theme = when (todo.category) {
                TodoCategory.WORK -> TimelineTheme.YELLOW
                TodoCategory.STUDY -> if (idx % 2 == 1) TimelineTheme.CYAN else TimelineTheme.GREEN
                TodoCategory.LIFE -> TimelineTheme.MINT_BLUE
                TodoCategory.OTHER -> TimelineTheme.PURPLE
            }
            TimelineNode(
                id = todo.id,
                timeLabel = startTime,
                rangeLabel = if (isAllDay) "全天规划" else todo.timeRange,
                title = todo.title,
                status = todo.status,
                isRightSide = idx % 2 == 0,
                theme = theme
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmColors.CanvasCream),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Date & 3-State Segmented Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = headerDateLabel,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D1C15)
                    )
                    Text(
                        text = "愿今天也是平静专注的一天",
                        fontSize = 12.sp,
                        color = Color(0xFF888888)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEDE4D6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TodoViewMode.entries.forEach { mode ->
                            val selected = viewMode == mode
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) WarmColors.CoffeeMuted else Color.Transparent,
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewMode = mode }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Color.White else Color(0xFF888888)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        when (viewMode) {
            TodoViewMode.HOME -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TodoStatCard(
                            icon = Icons.Outlined.AssignmentLate,
                            iconBg = WarmColors.AmberGold.copy(alpha = 0.15f),
                            iconTint = Color(0xFF785900),
                            value = unfinishedCount,
                            label = "待办未完成",
                            modifier = Modifier.weight(1f)
                        )
                        TodoStatCard(
                            icon = Icons.Outlined.TaskAlt,
                            iconBg = WarmColors.GreenCheck.copy(alpha = 0.15f),
                            iconTint = Color(0xFF004816),
                            value = completedCount,
                            label = "待办已完成",
                            modifier = Modifier.weight(1f)
                        )
                        TodoStatCard(
                            icon = Icons.Filled.LocalFireDepartment,
                            iconBg = WarmColors.AmberSoft,
                            iconTint = WarmColors.CoffeePrimary,
                            value = streakDays,
                            label = "已坚持天数",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = WarmColors.SurfaceWhite,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "全部待办列表",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF333333)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (homeDeleteMode) Color(0xFFE53E3E) else Color.Transparent)
                                        .clickable { homeDeleteMode = !homeDeleteMode },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "删除管理",
                                        tint = if (homeDeleteMode) Color.White else Color(0xFF888888),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    TodoFilterMode.ALL to "全部 (${datedTodos.size})",
                                    TodoFilterMode.ACTIVE to "进行中 ($unfinishedCount)",
                                    TodoFilterMode.COMPLETED to "已完成 ($completedCount)"
                                ).forEach { (mode, label) ->
                                    val selected = filterMode == mode
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) WarmColors.CoffeePrimary else WarmColors.SurfaceBright,
                                        modifier = Modifier.clickable { filterMode = mode }
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Color.White else Color(0xFF888888),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = WarmColors.CoffeePrimary.copy(alpha = 0.08f))

                            val todayList = filteredTodos.filter { it.parsedTodoLocalDate() == today }
                            val tomorrowList = filteredTodos.filter { it.parsedTodoLocalDate() == tomorrow }
                            val yesterdayList = filteredTodos.filter {
                                val d = it.parsedTodoLocalDate()
                                d != null && d.isBefore(today)
                            }
                            val futureList = filteredTodos.filter {
                                val d = it.parsedTodoLocalDate()
                                d != null && d.isAfter(tomorrow)
                            }

                            if (filteredTodos.isEmpty()) {
                                Text(
                                    text = "暂无带有日期的待办安排，点击右下角 + 新建待办 ✨",
                                    fontSize = 13.sp,
                                    color = WarmColors.TextSecondary,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }

                            if (todayList.isNotEmpty()) {
                                TodoGroupSection(
                                    dotColor = WarmColors.CoffeePrimary,
                                    title = todayHeaderTitle,
                                    showItemDate = false,
                                    items = todayList,
                                    deleteMode = homeDeleteMode,
                                    onToggle = onToggleTodo,
                                    onDelete = onRequestDeleteTodo,
                                    onMoveUp = onMoveTodoUp,
                                    onEdit = onEditTodo,
                                    focusTodoId = focusTodoId,
                                    onFocusConsumed = onFocusConsumed
                                )
                            }
                            if (tomorrowList.isNotEmpty()) {
                                TodoGroupSection(
                                    dotColor = Color(0xFF785900),
                                    title = tomorrowHeaderTitle,
                                    showItemDate = false,
                                    items = tomorrowList,
                                    deleteMode = homeDeleteMode,
                                    onToggle = onToggleTodo,
                                    onDelete = onRequestDeleteTodo,
                                    onMoveUp = onMoveTodoUp,
                                    onEdit = onEditTodo,
                                    focusTodoId = focusTodoId,
                                    onFocusConsumed = onFocusConsumed
                                )
                            }
                            if (yesterdayList.isNotEmpty()) {
                                val hasEarlierThanYesterday = yesterdayList.any {
                                    it.parsedTodoLocalDate()?.isBefore(yesterday) == true
                                }
                                TodoGroupSection(
                                    dotColor = Color(0xFF9E9E9E),
                                    title = if (hasEarlierThanYesterday) "昨天及更早" else yesterdayHeaderTitle,
                                    showItemDate = hasEarlierThanYesterday,
                                    items = yesterdayList,
                                    deleteMode = homeDeleteMode,
                                    onToggle = onToggleTodo,
                                    onDelete = onRequestDeleteTodo,
                                    onMoveUp = onMoveTodoUp,
                                    onEdit = onEditTodo,
                                    focusTodoId = focusTodoId,
                                    onFocusConsumed = onFocusConsumed
                                )
                            }
                            if (futureList.isNotEmpty()) {
                                TodoGroupSection(
                                    dotColor = WarmColors.OutlineVariant,
                                    title = "未来",
                                    showItemDate = true,
                                    items = futureList,
                                    deleteMode = homeDeleteMode,
                                    onToggle = onToggleTodo,
                                    onDelete = onRequestDeleteTodo,
                                    onMoveUp = onMoveTodoUp,
                                    onEdit = onEditTodo,
                                    focusTodoId = focusTodoId,
                                    onFocusConsumed = onFocusConsumed
                                )
                            }
                        }
                    }
                }
            }

            TodoViewMode.TIMELINE -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = WarmColors.SurfaceWhite,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "今日待办",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF333333)
                                )
                                Text(
                                    text = "08:00 - 22:00",
                                    fontSize = 11.sp,
                                    color = Color(0xFF888888)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = WarmColors.CoffeePrimary.copy(alpha = 0.08f))
                            Spacer(modifier = Modifier.height(10.dp))

                            if (todayTimelineNodes.isEmpty()) {
                                Text(
                                    text = "今日暂无待办安排，点击右下角 + 添加今日待办 ✨",
                                    fontSize = 13.sp,
                                    color = WarmColors.TextSecondary,
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    todayTimelineNodes.forEachIndexed { idx, node ->
                                        TimelineNodeRow(
                                            node = node,
                                            isFirst = idx == 0,
                                            isLast = idx == todayTimelineNodes.lastIndex,
                                            onCycleStatus = { onCycleTimelineStatus(node.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TodoViewMode.CATEGORY -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(TodoCategory.STUDY, TodoCategory.LIFE, TodoCategory.WORK, TodoCategory.OTHER).forEach { cat ->
                            val catTasks = remember(todos, cat) {
                                sortTodosForDisplay(todos.filter { it.customCategoryId == null && it.category == cat })
                            }
                            if (catTasks.isNotEmpty() || cat == TodoCategory.STUDY || cat == TodoCategory.LIFE) {
                                val catKey = cat.name
                                val isExpanded = catKey in expandedCategories
                                val (badgeBg, badgeText) = when (cat) {
                                    TodoCategory.STUDY -> Color(0xFFE3F2FD) to Color(0xFF1976D2)
                                    TodoCategory.LIFE -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
                                    TodoCategory.WORK -> Color(0xFFFFF4C7) to Color(0xFF8C6D1F)
                                    TodoCategory.OTHER -> WarmColors.AmberSoft.copy(alpha = 0.45f) to WarmColors.CoffeePrimary
                                }
                                CategoryCard(
                                    label = cat.label,
                                    badgeBg = badgeBg,
                                    badgeText = badgeText,
                                    tasks = catTasks,
                                    isExpanded = isExpanded,
                                    onToggleExpand = {
                                        expandedCategories = if (isExpanded) {
                                            expandedCategories - catKey
                                        } else {
                                            expandedCategories + catKey
                                        }
                                    },
                                    deleteMode = catDeleteMode,
                                    onToggleDeleteMode = { catDeleteMode = !catDeleteMode },
                                    onAddCategoryTodo = { onOpenNewTodoSheet(cat, null) },
                                    onToggleTodo = onToggleTodo,
                                    onDeleteTodo = onRequestDeleteTodo,
                                    onEditTodo = onEditTodo
                                )
                            }
                        }

                        customCategories.forEach { customCat ->
                            val catTasks = remember(todos, customCat.id) {
                                sortTodosForDisplay(todos.filter { it.customCategoryId == customCat.id })
                            }
                            val isExpanded = customCat.id in expandedCategories
                            val accent = Color(customCat.colorHex)
                            CategoryCard(
                                label = customCat.label,
                                badgeBg = accent.copy(alpha = 0.14f),
                                badgeText = accent,
                                tasks = catTasks,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    expandedCategories = if (isExpanded) {
                                        expandedCategories - customCat.id
                                    } else {
                                        expandedCategories + customCat.id
                                    }
                                },
                                deleteMode = catDeleteMode,
                                onToggleDeleteMode = { catDeleteMode = !catDeleteMode },
                                onAddCategoryTodo = { onOpenNewTodoSheet(null, customCat.id) },
                                onToggleTodo = onToggleTodo,
                                onDeleteTodo = onRequestDeleteTodo,
                                onEditTodo = onEditTodo
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun TodoStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    value: Int,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WarmColors.SurfaceWhite,
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(17.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "$value", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D1C15))
            Text(text = label, fontSize = 11.sp, color = Color(0xFF888888))
        }
    }
}

private fun todoCategoryTagColors(task: TodoItem): Pair<Color, Color> {
    if (task.customCategoryColorHex != null) {
        val accent = Color(task.customCategoryColorHex)
        return accent.copy(alpha = 0.14f) to accent
    }
    return when (task.category) {
        TodoCategory.STUDY -> Color(0xFFE3F2FD) to Color(0xFF1976D2)
        TodoCategory.LIFE -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        TodoCategory.WORK -> Color(0xFFFFF4C7) to Color(0xFF8C6D1F)
        TodoCategory.OTHER -> WarmColors.AmberSoft.copy(alpha = 0.45f) to WarmColors.CoffeePrimary
    }
}

private fun todoPriorityDotColor(priority: TodoPriority): Color = when (priority) {
    TodoPriority.HIGH -> WarmColors.PriorityHigh
    TodoPriority.MID -> WarmColors.PriorityMid
    TodoPriority.LOW -> WarmColors.PriorityLow
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodoGroupSection(
    dotColor: Color,
    title: String,
    showItemDate: Boolean,
    items: List<TodoItem>,
    deleteMode: Boolean,
    onToggle: (String) -> Unit,
    onDelete: (TodoItem) -> Unit,
    onMoveUp: (String) -> Unit,
    onEdit: (TodoItem) -> Unit,
    focusTodoId: String? = null,
    onFocusConsumed: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary)
            Text(text = "(${items.size}项)", fontSize = 11.sp, color = Color(0xFF888888))
        }

        items.forEach { task ->
            val bg = when {
                task.isFeatured && !task.completed -> WarmColors.AmberGold.copy(alpha = 0.12f)
                task.completed -> WarmColors.SurfaceBright.copy(alpha = 0.5f)
                else -> WarmColors.SurfaceBright
            }
            val (catBg, catText) = todoCategoryTagColors(task)
            val priorityColor = todoPriorityDotColor(task.priority)
            val timeMeta = if (showItemDate) {
                val datePart = task.formattedShortDate()
                if (datePart != null) "$datePart · ${task.timeRange}" else task.timeRange
            } else {
                task.timeRange
            }

            key(task.id) {
                val isFocusTarget = task.id == focusTodoId
                val bringIntoViewRequester = remember { BringIntoViewRequester() }
                LaunchedEffect(focusTodoId) {
                    if (isFocusTarget) {
                        delay(180)
                        bringIntoViewRequester.bringIntoView()
                        delay(150)
                        onFocusConsumed()
                    }
                }
                SwipeToEditTodoRow(
                    onEdit = { onEdit(task) },
                    modifier = if (isFocusTarget) Modifier.bringIntoViewRequester(bringIntoViewRequester) else Modifier
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        border = if (task.isFeatured && !task.completed) androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF2DE92)) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable { onToggle(task.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (task.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (task.completed) Color(0xFF51CF66) else Color(0xFF81756B),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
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
                                            fontSize = 14.sp,
                                            fontWeight = if (task.isFeatured) FontWeight.Bold else FontWeight.Medium,
                                            color = if (task.completed) WarmColors.TextPlaceholder else Color(0xFF333333),
                                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = if (task.completed) WarmColors.TextPlaceholder else Color(0xFF888888),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = timeMeta,
                                            fontSize = 11.5.sp,
                                            color = if (task.completed) WarmColors.TextPlaceholder else Color(0xFF888888),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (task.completed) catBg.copy(alpha = 0.6f) else catBg
                                        ) {
                                            Text(
                                                text = task.displayCategoryLabel,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (task.completed) catText.copy(alpha = 0.65f) else catText,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (deleteMode) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(WarmColors.ErrorContainer)
                                        .clickable { onDelete(task) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "删除",
                                        tint = WarmColors.ErrorRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else if (!task.completed) {
                                IconButton(
                                    onClick = { onMoveUp(task.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DragHandle,
                                        contentDescription = "上移",
                                        tint = WarmColors.OutlineVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineNodeRow(
    node: TimelineNode,
    isFirst: Boolean,
    isLast: Boolean,
    onCycleStatus: () -> Unit
) {
    val cardColor = when (node.theme) {
        TimelineTheme.YELLOW -> Color(0xFFFFF4C7)
        TimelineTheme.GREEN -> Color(0xFFE7F8E8)
        TimelineTheme.CYAN -> Color(0xFFD8F3FE)
        TimelineTheme.MINT_BLUE -> Color(0xFFEDF9EE)
        TimelineTheme.PURPLE -> Color(0xFFF3EEFE)
    }

    val isCross = node.status == TodoStatus.CANCELLED
    val isCompleted = node.status == TodoStatus.COMPLETED
    val isInProgress = node.status == TodoStatus.IN_PROGRESS

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp, top = 8.dp, bottom = 8.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (node.isRightSide) {
                Text(text = node.timeLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF333333))
            } else {
                TimelineCard(node = node, bg = cardColor, onCycleStatus = onCycleStatus)
            }
        }

        Box(
            modifier = Modifier
                .width(30.dp)
                .fillMaxHeight()
                .drawBehind {
                    val x = size.width / 2f
                    val startY = if (isFirst) 4.dp.toPx() else 0f
                    val endY = if (isLast) size.height - 4.dp.toPx() else size.height
                    drawLine(
                        color = Color(0xFF685C53).copy(alpha = 0.68f),
                        start = Offset(x, startY),
                        end = Offset(x, endY),
                        strokeWidth = 1.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isCompleted -> WarmColors.GreenCheck
                            isCross -> Color(0xFFE53E3E)
                            else -> Color.White
                        }
                    )
                    .border(
                        width = 2.dp,
                        color = when {
                            isCompleted -> WarmColors.GreenCheck
                            isCross -> Color(0xFFE53E3E)
                            isInProgress -> Color(0xFF1E88E5)
                            else -> Color(0xFFB0B0B0)
                        },
                        shape = CircleShape
                    )
                    .clickable { onCycleStatus() },
                contentAlignment = Alignment.Center
            ) {
                when {
                    isCompleted -> Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "已完成",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    isCross -> Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "已取消",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    isInProgress -> Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E88E5))
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (node.isRightSide) {
                TimelineCard(node = node, bg = cardColor, onCycleStatus = onCycleStatus)
            } else {
                Text(text = node.timeLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF333333))
            }
        }
    }
}

@Composable
private fun TimelineCard(node: TimelineNode, bg: Color, onCycleStatus: () -> Unit) {
    val hasBlueOutline = node.status == TodoStatus.IN_PROGRESS
    val statusColor = when {
        node.status == TodoStatus.COMPLETED -> Color(0xFF2E7D32)
        node.status == TodoStatus.CANCELLED -> Color(0xFFE53E3E)
        node.status == TodoStatus.IN_PROGRESS -> Color(0xFF1976D2)
        else -> WarmColors.CoffeePrimary
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (hasBlueOutline) BorderStroke(1.5.dp, Color(0xFF1E88E5)) else null,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(text = node.rangeLabel, fontSize = 11.sp, color = Color(0xFF5F564F))
            Text(text = node.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF262320))
            Spacer(modifier = Modifier.height(5.dp))
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.88f),
                border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.25f)),
                modifier = Modifier.clickable { onCycleStatus() }
            ) {
                Text(
                    text = node.status.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    label: String,
    badgeBg: Color,
    badgeText: Color,
    tasks: List<TodoItem>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    deleteMode: Boolean,
    onToggleDeleteMode: () -> Unit,
    onAddCategoryTodo: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onDeleteTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit
) {
    val visibleTasks = if (isExpanded || tasks.size <= 3) tasks else tasks.take(3)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WarmColors.SurfaceWhite,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = tasks.size > 3,
                        onClick = onToggleExpand
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(shape = RoundedCornerShape(12.dp), color = badgeBg) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(text = "${tasks.size} 项待办", fontSize = 11.sp, color = Color(0xFF888888))
                        if (tasks.size > 3) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "收起" else "展开全部",
                                tint = Color(0xFF888888),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (deleteMode) Color(0xFFE53E3E) else Color.Transparent)
                            .clickable(onClick = onToggleDeleteMode),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "删除管理",
                            tint = if (deleteMode) Color.White else Color(0xFF888888),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(badgeBg)
                            .clickable(onClick = onAddCategoryTodo),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "添加${label}待办",
                            tint = badgeText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = WarmColors.CoffeePrimary.copy(alpha = 0.08f))

            if (visibleTasks.isEmpty()) {
                Text(
                    text = "暂无待办，点击右上角 + 添加",
                    fontSize = 12.sp,
                    color = WarmColors.TextPlaceholder,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            visibleTasks.forEach { task ->
                val datePart = task.formattedShortDate() ?: "未设日期"
                val priorityColor = todoPriorityDotColor(task.priority)
                SwipeToEditTodoRow(
                    onEdit = { onEditTodo(task) },
                    revealWidth = 68.dp,
                    editIconSize = 17.dp,
                    editFontSize = 10.sp,
                    editLabelSpacing = 2.dp
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WarmColors.SurfaceBright,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(22.dp).clickable { onToggleTodo(task.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (task.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (task.completed) WarmColors.GreenCheck else Color(0xFF81756B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(priorityColor)
                                        )
                                        Text(
                                            text = task.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (task.completed) WarmColors.TextPlaceholder else Color(0xFF333333),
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
                                            tint = if (task.completed) WarmColors.TextPlaceholder else Color(0xFF888888),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "$datePart · ${task.timeRange}",
                                            fontSize = 11.5.sp,
                                            color = if (task.completed) WarmColors.TextPlaceholder else Color(0xFF888888),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (deleteMode) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(WarmColors.ErrorContainer)
                                        .clickable { onDeleteTodo(task) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "删除",
                                        tint = WarmColors.ErrorRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SwipeToEditTodoRow(
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    revealWidth: Dp = 88.dp,
    editIconSize: Dp = 24.dp,
    editFontSize: TextUnit = 12.sp,
    editLabelSpacing: Dp = 3.dp,
    content: @Composable () -> Unit
) {
    val revealPx = with(LocalDensity.current) { revealWidth.toPx() }
    val scope = rememberCoroutineScope()
    var offsetX by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val dragState = rememberDraggableState { delta ->
        settleJob?.cancel()
        offsetX = (offsetX + delta).coerceIn(-revealPx, 0f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        if (offsetX < 0f) {
            Box(
                modifier = Modifier.matchParentSize(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(revealWidth)
                        .background(WarmColors.CoffeePrimary)
                        .clickable(onClickLabel = "编辑待办") {
                            onEdit()
                            settleJob?.cancel()
                            settleJob = scope.launch {
                                animate(
                                    initialValue = offsetX,
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 180)
                                ) { value, _ ->
                                    offsetX = value
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = EditSquareIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(editIconSize)
                        )
                        Spacer(modifier = Modifier.height(editLabelSpacing))
                        Text(
                            text = "编辑",
                            fontSize = editFontSize,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = { settleJob?.cancel() },
                    onDragStopped = { velocity ->
                        settleJob?.cancel()
                        val target = when {
                            velocity < -600f -> -revealPx
                            velocity > 600f -> 0f
                            offsetX <= -revealPx * 0.42f -> -revealPx
                            else -> 0f
                        }
                        settleJob = scope.launch {
                            animate(
                                initialValue = offsetX,
                                targetValue = target,
                                animationSpec = tween(durationMillis = 180)
                            ) { value, _ ->
                                offsetX = value
                            }
                        }
                    }
                )
        ) {
            content()
        }
    }
}

private val EditSquareIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "EditSquare",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f
    )
        .addGroup(translationY = 960f)
        .addPath(
            pathData = PathParser().parsePathString(
                "M180-120q-24 0-42-18t-18-42v-600q0-24 18-42t42-18h405l-60 60H180v600h600v-348l60-60v408q0 24-18 42t-42 18H180Zm300-360ZM360-360v-170l382-382q9-9 20-13t22-4q11 0 22.32 4.5Q817.63-920 827-911l83 84q8.61 8.96 13.3 19.78 4.7 10.83 4.7 22.02 0 11.2-4.5 22.7T910-742L530-360H360Zm508-425-84-84 84 84ZM420-420h85l253-253-43-42-43-42-252 251v86Zm295-295-43-42 43 42 43 42-43-42Z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
        .clearGroup()
        .build()
}