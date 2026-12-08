package com.warmpaper.journal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.warmpaper.journal.data.InitialData
import com.warmpaper.journal.model.JournalEntry
import com.warmpaper.journal.model.JournalViewMode
import com.warmpaper.journal.ui.theme.WarmColors

private data class MonthGridSpec(
    val key: String,
    val label: String,
    val leadingDays: List<Int>,
    val daysInMonth: Int,
    val trailingDays: List<Int>,
    val todayDay: Int? = null
)

private val MONTH_GRIDS = listOf(
    MonthGridSpec("2026-8", "2026年 8月", listOf(27, 28, 29, 30, 31), 31, listOf(1, 2, 3, 4, 5, 6), todayDay = 5),
    MonthGridSpec("2026-9", "2026年 9月", listOf(31), 30, listOf(1, 2, 3, 4)),
    MonthGridSpec("2026-10", "2026年 10月", listOf(28, 29, 30), 31, listOf(1))
)

private val WEEK_DAYS = listOf("周一" to "02", "周二" to "03", "今天" to "04", "周四" to "05", "周五" to "06", "周六" to "07", "周日" to "08")
private val DEFAULT_MOODS = listOf("🌿" to "宁静专注", "☕" to "醇香晨咖", "🌤️" to "微风晴朗", "✨" to "灵感闪现")

@Composable
fun JournalScreen(
    entries: List<JournalEntry>,
    activeView: JournalViewMode,
    selectedEntryId: String,
    draftTitle: String,
    draftContent: String,
    draftMood: String,
    onChangeView: (JournalViewMode) -> Unit,
    onOpenDetail: (String) -> Unit,
    onUpdateDraft: (String?, String?, String?) -> Unit,
    onSaveDayEntry: (title: String, content: String, moodLabel: String, moodEmoji: String, location: String?) -> Unit,
    onUpdateEntry: (id: String, title: String?, content: String?, tags: List<String>?) -> Unit,
    onDeleteEntry: (JournalEntry) -> Unit,
    onShowToast: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedYear by remember { mutableStateOf("2026") }
    var selectedMonth by remember { mutableIntStateOf(8) }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedEntry = entries.firstOrNull { it.id == selectedEntryId } ?: entries.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmColors.CanvasCream)
    ) {
        if (activeView != JournalViewMode.DETAIL) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WarmColors.CanvasCream)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        if (it.isNotBlank() && activeView != JournalViewMode.WEEK) {
                            onChangeView(JournalViewMode.WEEK)
                        }
                    },
                    placeholder = { Text("搜索日记、关键词、心情...", fontSize = 14.sp, color = WarmColors.TextPlaceholder) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = WarmColors.CoffeePrimary)
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "清除")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = WarmColors.SurfaceContainerLow,
                        unfocusedContainerColor = WarmColors.SurfaceContainerLow,
                        focusedBorderColor = WarmColors.CoffeePrimary.copy(alpha = 0.25f),
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YearMonthPill(label = "$selectedYear 年") { showDatePicker = true }
                        YearMonthPill(label = "$selectedMonth 月") { showDatePicker = true }
                    }

                    Surface(shape = CircleShape, color = WarmColors.SurfaceContainerHighest) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            listOf(JournalViewMode.DAY, JournalViewMode.WEEK, JournalViewMode.MONTH).forEach { mode ->
                                val active = activeView == mode
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) WarmColors.CoffeePrimary else Color.Transparent,
                                    modifier = Modifier.clickable { onChangeView(mode) }
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (active) Color.White else Color(0xFF4F453C),
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        when (activeView) {
            JournalViewMode.MONTH -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(MONTH_GRIDS.size) { idx ->
                        val spec = MONTH_GRIDS[idx]
                        MonthCalendarCard(
                            spec = spec,
                            onDayClick = { day ->
                                val cell = InitialData.CALENDAR_MOOD_MAP[spec.key]?.get(day)
                                if (cell != null) {
                                    onOpenDetail(cell.entryId)
                                } else if (day == spec.todayDay) {
                                    onChangeView(JournalViewMode.DAY)
                                } else {
                                    onShowToast("${spec.label}${day}日 暂无日记，点击今日可记一篇 ✨")
                                }
                            }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }

            JournalViewMode.WEEK -> {
                val filtered = remember(entries, searchQuery) {
                    if (searchQuery.isBlank()) entries
                    else {
                        val q = searchQuery.trim().lowercase()
                        entries.filter {
                            it.title.lowercase().contains(q) ||
                                it.content.lowercase().contains(q) ||
                                it.moodTag.lowercase().contains(q) ||
                                it.tags.any { tag -> tag.lowercase().contains(q) }
                        }
                    }
                }
                var selectedDay by remember { mutableStateOf("04") }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WarmColors.SurfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                WEEK_DAYS.forEach { (label, num) ->
                                    val selected = selectedDay == num
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) WarmColors.CoffeePrimary else Color.Transparent)
                                            .clickable { selectedDay = num }
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            color = if (selected) Color.White else WarmColors.TextSecondary
                                        )
                                        Text(
                                            text = num,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else WarmColors.TextMain
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(filtered.size, key = { filtered[it].id }) { idx ->
                        val entry = filtered[idx]
                        WeekEntryCard(entry = entry, onClick = { onOpenDetail(entry.id) })
                    }

                    item {
                        Text(
                            text = "“写给自己的每一行字，都是时光留下的温柔回声。”",
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            color = WarmColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        )
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }

            JournalViewMode.DAY -> {
                var dayLocation by remember { mutableStateOf<String?>(null) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = WarmColors.SurfaceWhite,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "8月5日 日记",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmColors.CoffeePrimary
                                )

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DEFAULT_MOODS.forEach { (emoji, label) ->
                                        val selected = draftMood == label
                                        Surface(
                                            shape = CircleShape,
                                            color = if (selected) WarmColors.CoffeePrimary else WarmColors.SurfaceContainerLow,
                                            modifier = Modifier.clickable { onUpdateDraft(null, null, label) }
                                        ) {
                                            Text(
                                                text = "$emoji $label",
                                                fontSize = 12.sp,
                                                color = if (selected) Color.White else WarmColors.CoffeePrimary,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = draftTitle,
                                    onValueChange = { onUpdateDraft(it, null, null) },
                                    placeholder = { Text("给今天的日记起个标题...", fontSize = 14.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = draftContent,
                                    onValueChange = { onUpdateDraft(null, it, null) },
                                    placeholder = { Text("记录今天发生的小事、心情与感悟...", fontSize = 14.sp) },
                                    minLines = 6,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = WarmColors.SurfaceContainerLow,
                                        modifier = Modifier.clickable {
                                            dayLocation = if (dayLocation == null) "书房 · 静心斋" else null
                                            onShowToast(if (dayLocation != null) "已定位：$dayLocation 📍" else "已清除定位")
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = WarmColors.CoffeePrimary, modifier = Modifier.size(16.dp))
                                            Text(text = dayLocation ?: "添加地点", fontSize = 12.sp, color = WarmColors.CoffeePrimary)
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (draftContent.isBlank()) {
                                                onShowToast("请先写下一点今日内容哦 ✍️")
                                            } else {
                                                val emoji = DEFAULT_MOODS.firstOrNull { it.second == draftMood }?.first ?: "🌿"
                                                onSaveDayEntry(
                                                    draftTitle.ifBlank { "8月5日随笔" },
                                                    draftContent.trim(),
                                                    draftMood,
                                                    emoji,
                                                    dayLocation
                                                )
                                            }
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                                    ) {
                                        Text("保存日记", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }

            JournalViewMode.DETAIL -> {
                if (selectedEntry != null) {
                    JournalDetailScreen(
                        entry = selectedEntry,
                        onBack = { onChangeView(JournalViewMode.MONTH) },
                        onUpdate = onUpdateEntry,
                        onDelete = onDeleteEntry,
                        onShowToast = onShowToast
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        AlertDialog(
            onDismissRequest = { showDatePicker = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("选择年月", fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("2024", "2025", "2026", "2027").forEach { yr ->
                            FilterChip(
                                selected = selectedYear == yr,
                                onClick = { selectedYear = yr },
                                label = { Text(yr) }
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (row in 0..2) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (col in 1..4) {
                                    val m = row * 4 + col
                                    val active = selectedMonth == m
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) WarmColors.CoffeePrimary else WarmColors.SurfaceContainerLow,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedMonth = m
                                                showDatePicker = false
                                                onChangeView(JournalViewMode.MONTH)
                                                onShowToast("已定位至 ${selectedYear}年 ${m}月")
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "${m}月",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) Color.White else WarmColors.TextMain
                                            )
                                            Text(
                                                text = InitialData.MONTH_COUNTS[m] ?: "",
                                                fontSize = 10.sp,
                                                color = if (active) Color.White.copy(alpha = 0.85f) else WarmColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun YearMonthPill(label: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.2f)),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary)
            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = WarmColors.CoffeePrimary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun MonthCalendarCard(spec: MonthGridSpec, onDayClick: (Int) -> Unit) {
    val moodMap = InitialData.CALENDAR_MOOD_MAP[spec.key].orEmpty()
    val allCells: List<Pair<Int, Boolean>> =
        spec.leadingDays.map { it to false } +
            (1..spec.daysInMonth).map { it to true } +
            spec.trailingDays.map { it to false }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = WarmColors.SurfaceWhite,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = spec.label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary)
                Text(text = "${moodMap.size} 篇记录", fontSize = 12.sp, color = WarmColors.TextSecondary)
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                    Text(
                        text = d,
                        fontSize = 11.sp,
                        color = WarmColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            allCells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { (dayNum, inMonth) ->
                        val cell = if (inMonth) moodMap[dayNum] else null
                        val isToday = inMonth && spec.todayDay == dayNum
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        cell?.isFeatured == true -> WarmColors.AmberSoft.copy(alpha = 0.45f)
                                        isToday -> WarmColors.CoffeePrimary.copy(alpha = 0.1f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable(enabled = inMonth) { onDayClick(dayNum) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$dayNum",
                                    fontSize = 12.sp,
                                    fontWeight = if (isToday || cell != null) FontWeight.Bold else FontWeight.Normal,
                                    color = if (inMonth) WarmColors.TextMain else WarmColors.TextPlaceholder.copy(alpha = 0.5f)
                                )
                                if (cell != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = cell.emoji, fontSize = 12.sp)
                                        if (cell.hasBolt) {
                                            Icon(
                                                imageVector = Icons.Filled.Bolt,
                                                contentDescription = null,
                                                tint = WarmColors.AmberAccent,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                } else if (isToday) {
                                    Text(text = "+", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary)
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
private fun WeekEntryCard(entry: JournalEntry, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WarmColors.SurfaceWhite,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "${entry.shortDate} · ${entry.time}", fontSize = 12.sp, color = WarmColors.TextSecondary)
                Surface(shape = CircleShape, color = WarmColors.SurfaceContainerLow) {
                    Text(
                        text = "${entry.mood} ${entry.moodTag}",
                        fontSize = 11.sp,
                        color = WarmColors.CoffeePrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(text = entry.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WarmColors.TextMain)
            Text(
                text = entry.content,
                fontSize = 13.sp,
                color = Color(0xFF4F453C),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp
            )
            if (entry.photoUrl != null) {
                AsyncImage(
                    model = entry.photoUrl,
                    contentDescription = entry.photoCaption ?: entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    entry.tags.take(3).forEach { tag ->
                        Surface(shape = CircleShape, color = WarmColors.SurfaceBright) {
                            Text(
                                text = "# $tag",
                                fontSize = 11.sp,
                                color = WarmColors.CoffeePrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(text = entry.location, fontSize = 11.sp, color = WarmColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun JournalDetailScreen(
    entry: JournalEntry,
    onBack: () -> Unit,
    onUpdate: (id: String, title: String?, content: String?, tags: List<String>?) -> Unit,
    onDelete: (JournalEntry) -> Unit,
    onShowToast: (String) -> Unit
) {
    var isEditing by remember(entry.id) { mutableStateOf(false) }
    var editTitle by remember(entry.id) { mutableStateOf(entry.title) }
    var editContent by remember(entry.id) { mutableStateOf(entry.content) }
    var isBookmarked by remember(entry.id) { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(WarmColors.CanvasCream),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "返回", tint = WarmColors.Primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = {
                        isBookmarked = !isBookmarked
                        onShowToast(if (isBookmarked) "已收藏此篇日记" else "已取消收藏")
                    }) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "收藏",
                            tint = WarmColors.CoffeePrimary
                        )
                    }
                    TextButton(onClick = {
                        if (isEditing) {
                            onUpdate(entry.id, editTitle.trim(), editContent.trim(), null)
                            onShowToast("日记修改已保存 ✨")
                        }
                        isEditing = !isEditing
                    }) {
                        Text(if (isEditing) "保存" else "编辑", color = WarmColors.CoffeePrimary, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { onDelete(entry) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "移入回收站", tint = WarmColors.ErrorRed)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = WarmColors.SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "${entry.date} · ${entry.time}", fontSize = 12.sp, color = WarmColors.TextSecondary)
                    if (isEditing) {
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = { Text("标题") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editContent,
                            onValueChange = { editContent = it },
                            label = { Text("正文") },
                            minLines = 7,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(text = entry.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = WarmColors.Primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = CircleShape, color = WarmColors.SurfaceContainerLow) {
                                Text(text = "${entry.mood} ${entry.moodTag}", fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            Surface(shape = CircleShape, color = WarmColors.SurfaceContainerLow) {
                                Text(text = entry.weatherTag, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                        Text(text = entry.content, fontSize = 15.sp, lineHeight = 25.sp, color = WarmColors.TextMain)
                    }

                    if (entry.photoUrl != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(WarmColors.SurfaceContainerLow)
                                .padding(10.dp)
                        ) {
                            AsyncImage(
                                model = entry.photoUrl,
                                contentDescription = entry.photoCaption ?: entry.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            if (entry.photoCaption != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(text = entry.photoCaption, fontSize = 12.sp, color = WarmColors.CoffeePrimary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        entry.tags.forEach { tag ->
                            Surface(shape = CircleShape, color = WarmColors.SurfaceContainerLow) {
                                Text(text = "# $tag", fontSize = 12.sp, color = WarmColors.CoffeePrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = WarmColors.SurfaceBright,
                            modifier = Modifier.clickable { showAddTagDialog = true }
                        ) {
                            Text(text = "+ 添加标签", fontSize = 12.sp, color = WarmColors.Secondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showAddTagDialog) {
        var newTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTagDialog = false },
            containerColor = WarmColors.SurfaceWhite,
            title = { Text("添加日记标签", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = newTag, onValueChange = { newTag = it }, label = { Text("标签名称") }, singleLine = true)
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newTag.trim()
                        if (trimmed.isNotEmpty()) {
                            onUpdate(entry.id, null, null, entry.tags + trimmed)
                            onShowToast("已添加标签 #$trimmed")
                        }
                        showAddTagDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary)
                ) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTagDialog = false }) { Text("取消") }
            }
        )
    }
}
