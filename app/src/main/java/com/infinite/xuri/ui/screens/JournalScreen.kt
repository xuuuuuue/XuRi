package com.infinite.xuri.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.infinite.xuri.model.CalendarMoodCell
import com.infinite.xuri.model.JournalEntry
import com.infinite.xuri.model.JournalViewMode
import com.infinite.xuri.model.MoodOption
import com.infinite.xuri.model.chineseWeekdayShort
import com.infinite.xuri.model.formatJournalDate
import com.infinite.xuri.model.formatMmDd
import com.infinite.xuri.model.formatShortMonthDay
import com.infinite.xuri.model.solarTermForDate
import com.infinite.xuri.ui.theme.WarmColors
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Calendar
import java.util.Locale

private data class MonthGridSpec(
    val key: String,
    val label: String,
    val leadingDays: List<Int>,
    val daysInMonth: Int,
    val trailingDays: List<Int>,
    val todayDay: Int? = null
)

private data class WeekStripDay(
    val date: LocalDate,
    val monthKey: String,
    val dayNum: Int,
    val mmDd: String,
    val day: String,
    val num: String,
    val emoji: String,
    val hasDot: Boolean,
    val entryId: String? = null
)

private fun buildYearMonthGrids(year: Int, today: LocalDate): List<MonthGridSpec> {
    return (1..12).map { month ->
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val leadingCount = (dow + 5) % 7
        val prevCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val prevDays = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val leadingDays = if (leadingCount > 0) {
            ((prevDays - leadingCount + 1)..prevDays).toList()
        } else emptyList()
        val totalUsed = leadingCount + daysInMonth
        val trailingCount = (7 - (totalUsed % 7)) % 7
        val trailingDays = if (trailingCount > 0) (1..trailingCount).toList() else emptyList()
        MonthGridSpec(
            key = "$year-$month",
            label = "${year}年 ${month}月",
            leadingDays = leadingDays,
            daysInMonth = daysInMonth,
            trailingDays = trailingDays,
            todayDay = if (year == today.year && month == today.monthValue) today.dayOfMonth else null
        )
    }
}

private fun buildCurrentWeekStrip(today: LocalDate, entries: List<JournalEntry>): List<WeekStripDay> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0..6).map { offset ->
        val date = monday.plusDays(offset.toLong())
        val monthKey = "${date.year}-${date.monthValue}"
        val dayNum = date.dayOfMonth
        val entry = entries.firstOrNull { it.monthKey == monthKey && it.dayNum == dayNum }
        WeekStripDay(
            date = date,
            monthKey = monthKey,
            dayNum = dayNum,
            mmDd = formatMmDd(date),
            day = if (date == today) "今天" else chineseWeekdayShort(date),
            num = String.format(Locale.US, "%02d", dayNum),
            emoji = entry?.mood ?: if (date == today) "✨" else "·",
            hasDot = entry != null,
            entryId = entry?.id
        )
    }
}

/** 日记搜索匹配：标题关键词 / 正文内容 / 心情图标 / 心情标签 / 标签，空格分隔多词需全部命中，支持 "#标签" 写法。 */
private fun matchesJournalQuery(entry: JournalEntry, query: String): Boolean {
    val tokens = query.trim().lowercase()
        .split(Regex("\\s+"))
        .map { it.trimStart('#') }
        .filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return true
    val moodTagClean = entry.moodTag.removePrefix("心情 · ").trim()
    val haystacks = buildList {
        add(entry.title)
        add(entry.content)
        add(entry.mood)
        add(entry.moodTag)
        add(moodTagClean)
        addAll(entry.tags)
    }.map { it.lowercase() }
    return tokens.all { token -> haystacks.any { it.contains(token) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalScreen(
    entries: List<JournalEntry>,
    activeView: JournalViewMode,
    selectedEntryId: String,
    draftTitle: String,
    draftContent: String,
    draftMood: String,
    draftPhotoUrls: List<String>,
    draftLocation: String?,
    isDayEditing: Boolean,
    streakDays: Int = 0,
    todayWeatherLabel: String,
    moodOptions: List<MoodOption>,
    recentLocations: List<String> = emptyList(),
    onChangeView: (JournalViewMode) -> Unit,
    startEditing: Boolean = false,
    onOpenDetail: (String) -> Unit,
    onJournalFabClick: () -> Unit,
    onToggleDayEditing: (Boolean) -> Unit,
    onUpdateDraft: (String?, String?, String?) -> Unit,
    onAddDraftPhotos: (List<String>) -> Unit,
    onRemoveDraftPhoto: (Int) -> Unit,
    onUpdateDraftLocation: (String?) -> Unit,
    onAddCustomMood: (emoji: String, label: String) -> Unit,
    onEditMood: (oldLabel: String, newEmoji: String, newLabel: String) -> Unit,
    onRecordLocation: (String) -> Unit = {},
    onCoordinatesResolved: (Double, Double) -> Unit = { _, _ -> },
    onSaveDayDraft: (title: String, content: String, moodLabel: String, moodEmoji: String, photoUrls: List<String>, location: String?) -> Unit,
    onSaveDayEntry: (title: String, content: String, moodLabel: String, moodEmoji: String, photoUrls: List<String>, location: String?) -> Unit,
    onSyncTodayEntry: (JournalEntry) -> Unit = {},
    onUpdateEntry: (
        id: String,
        title: String?,
        content: String?,
        tags: List<String>?,
        photoUrls: List<String>?,
        photoCaption: String?,
        photoMeta: String?
    ) -> Unit,
    onDeleteEntry: (JournalEntry) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val tomorrow = remember(today) { today.plusDays(1) }
    val solarTerm = remember(today) { solarTermForDate(today) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedYear by remember { mutableStateOf(today.year.toString()) }
    var selectedMonth by remember { mutableIntStateOf(today.monthValue) }
    var showYearMenu by remember { mutableStateOf(false) }
    var showMonthMenu by remember { mutableStateOf(false) }
    var pendingMonthScrollTrigger by remember { mutableIntStateOf(0) }
    var pendingWeekMonthScrollTrigger by remember { mutableIntStateOf(0) }

    val recordedMonthsByYear = remember(entries, today) {
        val currentMonthKey = "${today.year}-${today.monthValue}"
        val allKeys = (entries.map { it.monthKey } + currentMonthKey).distinct()
        allKeys
            .mapNotNull { key ->
                val parts = key.split("-")
                val year = parts.getOrNull(0)
                val month = parts.getOrNull(1)?.toIntOrNull()
                if (year != null && month != null && month in 1..12) year to month else null
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, months) -> months.distinct().sorted() }
    }
    val recordedYears = remember(recordedMonthsByYear, today) {
        recordedMonthsByYear.keys.sortedDescending().ifEmpty { listOf(today.year.toString()) }
    }
    val recordedMonthsForSelectedYear = remember(recordedMonthsByYear, selectedYear, selectedMonth) {
        recordedMonthsByYear[selectedYear].orEmpty().ifEmpty { listOf(selectedMonth) }
    }

    var showCustomMoodDialog by remember { mutableStateOf(false) }
    var editingMoodTarget by remember { mutableStateOf<MoodOption?>(null) }
    var isLaunchingDayPhotoPicker by remember { mutableStateOf(false) }
    val lastDraftPhotoMemoryKeyRef = remember { arrayOfNulls<MemoryCache.Key>(1) }

    val dayPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        isLaunchingDayPhotoPicker = false
        if (uris.isNotEmpty()) {
            onAddDraftPhotos(uris.map { it.toString() })
            onShowToast(if (uris.size > 1) "已添加 ${uris.size} 张照片 📷" else "已添加本地配图 📷")
        }
    }

    val (isDayLocating, requestRealDayLocation) = rememberDeviceLocationRequester(
        recentLocations = recentLocations,
        onLocationResolved = onUpdateDraftLocation,
        onRecordRecentLocation = onRecordLocation,
        onCoordinatesResolved = onCoordinatesResolved,
        onShowToast = onShowToast
    )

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
                        if (it.isNotBlank() && activeView != JournalViewMode.DAY) {
                            onChangeView(JournalViewMode.DAY)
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
                        Box {
                            YearMonthPill(
                                label = "$selectedYear 年",
                                expanded = showYearMenu
                            ) {
                                showYearMenu = true
                            }
                            DropdownMenu(
                                expanded = showYearMenu,
                                onDismissRequest = { showYearMenu = false },
                                modifier = Modifier
                                    .background(WarmColors.SurfaceWhite)
                                    .widthIn(min = 136.dp)
                            ) {
                                recordedYears.forEach { yr ->
                                    val monthsForYr = recordedMonthsByYear[yr].orEmpty()
                                    val isSelected = yr == selectedYear
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "$yr 年",
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) WarmColors.CoffeePrimary else WarmColors.TextMain
                                                )
                                                Text(
                                                    text = "${monthsForYr.size} 个月",
                                                    fontSize = 11.sp,
                                                    color = WarmColors.TextSecondary
                                                )
                                            }
                                        },
                                        trailingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = WarmColors.CoffeePrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            showYearMenu = false
                                            selectedYear = yr
                                            val validMonths = recordedMonthsByYear[yr].orEmpty()
                                            if (validMonths.isNotEmpty() && selectedMonth !in validMonths) {
                                                selectedMonth = validMonths.first()
                                            }
                                            val targetKey = "$yr-$selectedMonth"
                                            val hasMonthEntryInWeek = activeView == JournalViewMode.WEEK &&
                                                    entries.any { it.monthKey == targetKey }
                                            if (hasMonthEntryInWeek) {
                                                pendingWeekMonthScrollTrigger++
                                                onShowToast("已定位至 ${yr}年 ${selectedMonth}月 日记")
                                            } else {
                                                onChangeView(JournalViewMode.MONTH)
                                                pendingMonthScrollTrigger++
                                                onShowToast("已定位至 ${yr}年 ${selectedMonth}月")
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Box {
                            YearMonthPill(
                                label = "$selectedMonth 月",
                                expanded = showMonthMenu
                            ) {
                                showMonthMenu = true
                            }
                            DropdownMenu(
                                expanded = showMonthMenu,
                                onDismissRequest = { showMonthMenu = false },
                                modifier = Modifier
                                    .background(WarmColors.SurfaceWhite)
                                    .widthIn(min = 132.dp)
                            ) {
                                recordedMonthsForSelectedYear.forEach { m ->
                                    val key = "$selectedYear-$m"
                                    val entryDays = entries.filter { it.monthKey == key }.mapNotNull { it.dayNum }.toSet()
                                    val entryWithoutDayCount = entries.count { it.monthKey == key && it.dayNum == null }
                                    val recordCount = entryDays.size + entryWithoutDayCount
                                    val isSelected = m == selectedMonth
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "$m 月",
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) WarmColors.CoffeePrimary else WarmColors.TextMain
                                                )
                                                Text(
                                                    text = "$recordCount 篇",
                                                    fontSize = 11.sp,
                                                    color = WarmColors.TextSecondary
                                                )
                                            }
                                        },
                                        trailingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = WarmColors.CoffeePrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            showMonthMenu = false
                                            selectedMonth = m
                                            val hasMonthEntryInWeek = activeView == JournalViewMode.WEEK &&
                                                    entries.any { it.monthKey == key }
                                            if (hasMonthEntryInWeek) {
                                                pendingWeekMonthScrollTrigger++
                                                onShowToast("已定位至 ${selectedYear}年 ${m}月 日记")
                                            } else {
                                                onChangeView(JournalViewMode.MONTH)
                                                pendingMonthScrollTrigger++
                                                onShowToast("已定位至 ${selectedYear}年 ${m}月")
                                            }
                                        }
                                    )
                                }
                            }
                        }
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
                val monthGrids = remember(selectedYear, today) {
                    buildYearMonthGrids(selectedYear.toIntOrNull() ?: today.year, today)
                }
                val monthListState = rememberLazyListState(
                    initialFirstVisibleItemIndex = (selectedMonth - 1).coerceIn(0, 11)
                )

                LaunchedEffect(selectedYear, pendingMonthScrollTrigger) {
                    if (pendingMonthScrollTrigger > 0) {
                        monthListState.animateScrollToItem((selectedMonth - 1).coerceIn(0, 11))
                    }
                }

                LazyColumn(
                    state = monthListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(monthGrids.size, key = { monthGrids[it].key }) { idx ->
                        val spec = monthGrids[idx]
                        MonthCalendarCard(
                            spec = spec,
                            entries = entries,
                            onDayClick = { day ->
                                val entryForDay = entries.firstOrNull {
                                    it.monthKey == spec.key && it.dayNum == day
                                }
                                if (entryForDay != null) {
                                    onOpenDetail(entryForDay.id)
                                } else if (day == spec.todayDay) {
                                    onJournalFabClick()
                                } else {
                                    onShowToast("${spec.label}${day}日 暂无日记，点击今日可记一篇 ✨")
                                }
                            }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(140.dp)) }
                }
            }

            JournalViewMode.WEEK -> {
                val filtered = remember(entries, searchQuery) {
                    if (searchQuery.isBlank()) entries
                    else entries.filter { matchesJournalQuery(it, searchQuery) }
                }
                val weekStripDays = remember(entries, today) {
                    buildCurrentWeekStrip(today, entries)
                }
                var selectedDateKey by remember(today) { mutableStateOf(today.toString()) }
                val weekListState = rememberLazyListState()

                LaunchedEffect(pendingWeekMonthScrollTrigger) {
                    if (pendingWeekMonthScrollTrigger > 0) {
                        val targetKey = "$selectedYear-$selectedMonth"
                        val idx = filtered.indexOfFirst { it.monthKey == targetKey }
                        if (idx >= 0) {
                            weekListState.animateScrollToItem(idx)
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Pinned Weekly Horizontal Quick-Strip
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WarmColors.SurfaceWhite,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp, bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            weekStripDays.forEach { item ->
                                val selected = selectedDateKey == item.date.toString()
                                val hasEntry = item.hasDot || entries.any {
                                    it.monthKey == item.monthKey && it.dayNum == item.dayNum
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) WarmColors.SurfaceContainerLow else Color.Transparent
                                        )
                                        .then(
                                            if (selected) {
                                                Modifier.border(
                                                    1.dp,
                                                    WarmColors.AmberGold,
                                                    RoundedCornerShape(10.dp)
                                                )
                                            } else Modifier
                                        )
                                        .clickable {
                                            selectedDateKey = item.date.toString()
                                            val targetIdx = filtered.indexOfFirst { entry ->
                                                entry.id == item.entryId ||
                                                        (entry.monthKey == item.monthKey && entry.dayNum == item.dayNum)
                                            }
                                            if (targetIdx >= 0) {
                                                coroutineScope.launch {
                                                    weekListState.animateScrollToItem(targetIdx)
                                                }
                                            } else {
                                                coroutineScope.launch {
                                                    weekListState.animateScrollToItem(filtered.size)
                                                }
                                                onShowToast("${item.mmDd} 暂无日记记录，点击下方卡片可新建 ✨")
                                            }
                                        }
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = item.day,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) WarmColors.CoffeePrimary else WarmColors.TextSecondary
                                    )
                                    Text(
                                        text = item.num,
                                        fontSize = 15.sp,
                                        fontWeight = if (selected || hasEntry) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            selected -> WarmColors.CoffeePrimary
                                            hasEntry -> WarmColors.TextMain
                                            else -> WarmColors.TextPlaceholder
                                        },
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    Text(
                                        text = item.emoji,
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    selected -> WarmColors.AmberGold
                                                    hasEntry -> WarmColors.CoffeePrimary.copy(alpha = 0.4f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }

                    LazyColumn(
                        state = weekListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Timeline Stream Cards (已有记录的日记卡片)
                        items(filtered.size, key = { filtered[it].id }) { idx ->
                            val entry = filtered[idx]
                            TimelineJournalRecordCard(
                                entry = entry,
                                isFirst = idx == 0,
                                onClick = { onOpenDetail(entry.id) }
                            )
                        }

                        // Blank Tomorrow Prompt
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.width(54.dp).padding(top = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = formatMmDd(tomorrow),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WarmColors.TextPlaceholder
                                    )
                                    Text(
                                        text = chineseWeekdayShort(tomorrow),
                                        fontSize = 11.sp,
                                        color = WarmColors.TextPlaceholder,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    Text(
                                        text = "⛅",
                                        fontSize = 17.sp,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = WarmColors.SurfaceContainerLow.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onChangeView(JournalViewMode.DAY) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.White,
                                                shadowElevation = 1.dp,
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.EditNote,
                                                        contentDescription = null,
                                                        tint = WarmColors.CoffeePrimary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = "记录明天的生活感悟",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WarmColors.TextMain
                                                )
                                                Text(
                                                    text = "静心记录每一个微小瞬间",
                                                    fontSize = 12.sp,
                                                    color = WarmColors.TextSecondary
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = WarmColors.TextPlaceholder,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Journal Quote Card
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = WarmColors.SurfaceContainerLow.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NaturePeople,
                                        contentDescription = null,
                                        tint = WarmColors.AmberGold,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "“文字是时间的琥珀，封存每一寸温暖。”",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WarmColors.CoffeePrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val thisWeekCount = entries.count { entry ->
                                        weekStripDays.any { it.monthKey == entry.monthKey && it.dayNum == entry.dayNum }
                                    }
                                    Text(
                                        text = "本周已记录 $thisWeekCount 篇 · 连续记录第 $streakDays 天",
                                        fontSize = 12.sp,
                                        color = WarmColors.TextSecondary
                                    )
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(160.dp)) }
                    }
                }
            }

            JournalViewMode.DAY -> {
                val todayMonthKey = "${today.year}-${today.monthValue}"
                val todaySavedEntry = remember(entries, todayMonthKey, today) {
                    entries.firstOrNull {
                        it.monthKey == todayMonthKey && it.dayNum == today.dayOfMonth
                    }
                }
                val isPreviewingSavedToday = !isDayEditing &&
                        todaySavedEntry != null &&
                        draftTitle.isBlank() &&
                        draftContent.isBlank() &&
                        draftPhotoUrls.isEmpty()
                val displayedMoodLabel = if (isPreviewingSavedToday) {
                    todaySavedEntry!!.moodTag.removePrefix("心情 · ").trim().ifBlank { draftMood }
                } else {
                    draftMood
                }
                val chosenMood = moodOptions.firstOrNull { it.label == displayedMoodLabel }
                    ?: if (isPreviewingSavedToday && todaySavedEntry != null) {
                        MoodOption(todaySavedEntry.mood.ifBlank { "😊" }, displayedMoodLabel)
                    } else {
                        moodOptions.firstOrNull() ?: MoodOption("🌿", "宁静专注")
                    }
                val displayedPhotoUrls = if (isPreviewingSavedToday) {
                    todaySavedEntry?.allPhotoUrls.orEmpty()
                } else {
                    draftPhotoUrls
                }
                val displayedLocation = if (isPreviewingSavedToday) {
                    draftLocation ?: todaySavedEntry?.location?.ifBlank { null }
                } else {
                    draftLocation
                }
                val displayedWeatherLabel = if (todaySavedEntry != null && !todaySavedEntry.weatherTag.isNullOrBlank()) {
                    todaySavedEntry.weatherTag
                } else {
                    todayWeatherLabel
                }
                val saveTitle = draftTitle.trim().ifBlank { todaySavedEntry?.title.orEmpty() }
                val saveContent = draftContent.trim().ifBlank { todaySavedEntry?.content.orEmpty() }

                // 今日已保存日记发生变化（保存成功 / AI 编辑 / 详情页编辑等）时，草稿卡片自动与其同步
                LaunchedEffect(todaySavedEntry) {
                    todaySavedEntry?.let { onSyncTodayEntry(it) }
                }

                // 日视图搜索：按关键词/内容/心情图标/心情标签/标签过滤，并定位到命中日记卡片顶部
                val isSearchingDay = searchQuery.isNotBlank()
                val daySearchResults = remember(entries, searchQuery, isSearchingDay) {
                    if (isSearchingDay) entries.filter { matchesJournalQuery(it, searchQuery) } else emptyList()
                }
                val dayListState = rememberLazyListState()
                LaunchedEffect(isSearchingDay, searchQuery, daySearchResults.map { it.id }) {
                    if (isSearchingDay && daySearchResults.isNotEmpty()) {
                        // 0 为搜索结果标题，1 为第一张命中日记卡片，滚动使其顶部对齐
                        dayListState.animateScrollToItem(1)
                    } else {
                        dayListState.scrollToItem(0)
                    }
                }

                LazyColumn(
                    state = dayListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (isSearchingDay) {
                        item(key = "day-search-header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "搜索结果",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmColors.CoffeePrimary
                                )
                                Text(
                                    text = "共 ${daySearchResults.size} 篇 · 关键词「${searchQuery.trim()}」",
                                    fontSize = 12.sp,
                                    color = WarmColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false).padding(start = 12.dp)
                                )
                            }
                        }
                        if (daySearchResults.isEmpty()) {
                            item(key = "day-search-empty") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = WarmColors.SurfaceWhite,
                                    border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.08f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SearchOff,
                                            contentDescription = null,
                                            tint = WarmColors.TextPlaceholder,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Text(
                                            text = "没有找到匹配的日记",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WarmColors.TextMain
                                        )
                                        Text(
                                            text = "试试日记标题、正文、心情图标或标签",
                                            fontSize = 12.sp,
                                            color = WarmColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            items(daySearchResults.size, key = { "day-search-${daySearchResults[it].id}" }) { idx ->
                                val entry = daySearchResults[idx]
                                TimelineJournalRecordCard(
                                    entry = entry,
                                    isFirst = idx == 0,
                                    onClick = { onOpenDetail(entry.id) }
                                )
                            }
                        }
                        item(key = "day-search-bottom-spacer") { Spacer(modifier = Modifier.height(72.dp)) }
                    } else {
                    // 1. Date Banner Card (Matches Image 4)
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = WarmColors.SurfaceWhite,
                            border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.08f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = WarmColors.AmberGold.copy(alpha = 0.26f)
                                        ) {
                                            Text(
                                                text = "今天",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = WarmColors.CoffeePrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = formatJournalDate(today),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = WarmColors.TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "${solarTerm.name} · ${solarTerm.poeticLine}",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmColors.CoffeePrimary
                                    )
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = WarmColors.SurfaceContainerLow,
                                    modifier = Modifier.clickable { onChangeView(JournalViewMode.MONTH) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CalendarMonth,
                                            contentDescription = null,
                                            tint = WarmColors.CoffeePrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "返回月历",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WarmColors.CoffeePrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Main Today Journal Creation / Preview Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = WarmColors.SurfaceWhite,
                            border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.08f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Header: Icon + Today Date 日记 + 编辑/保存 pills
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
                                            imageVector = Icons.Outlined.MenuBook,
                                            contentDescription = null,
                                            tint = WarmColors.CoffeePrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "${formatShortMonthDay(today)} 日记",
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmColors.CoffeePrimary
                                        )
                                        if (todaySavedEntry != null) {
                                            Surface(
                                                shape = CircleShape,
                                                color = WarmColors.AmberGold.copy(alpha = 0.22f)
                                            ) {
                                                Text(
                                                    text = "已记录",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WarmColors.CoffeePrimary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isDayEditing) WarmColors.SurfaceContainerHigh else WarmColors.AmberGold.copy(alpha = 0.25f),
                                            modifier = Modifier.clickable {
                                                onToggleDayEditing(!isDayEditing)
                                            }
                                        ) {
                                            Text(
                                                text = if (isDayEditing) "预览" else "编辑",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = WarmColors.CoffeePrimary,
                                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                                            )
                                        }

                                        Surface(
                                            shape = CircleShape,
                                            color = WarmColors.CoffeePrimary,
                                            shadowElevation = 1.dp,
                                            modifier = Modifier.clickable {
                                                onSaveDayEntry(
                                                    saveTitle,
                                                    saveContent,
                                                    chosenMood.label,
                                                    chosenMood.emoji,
                                                    displayedPhotoUrls,
                                                    displayedLocation
                                                )
                                            }
                                        ) {
                                            Text(
                                                text = "保存",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = WarmColors.SurfaceContainer, thickness = 1.dp)

                                MoodSelectorSection(
                                    moodOptions = moodOptions,
                                    selectedMood = displayedMoodLabel,
                                    onMoodClick = { editingMoodTarget = it },
                                    onOpenCustomDialog = { showCustomMoodDialog = true }
                                )

                                // Clean Paper-Style Title (Edit or Saved Preview)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isDayEditing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp)
                                        ) {
                                            if (draftTitle.isEmpty()) {
                                                Text(
                                                    text = "为今天起一个温暖的标题...",
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WarmColors.TextPlaceholder
                                                )
                                            }
                                            BasicTextField(
                                                value = draftTitle,
                                                onValueChange = { onUpdateDraft(it, null, null) },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WarmColors.CoffeePrimary
                                                ),
                                                cursorBrush = SolidColor(WarmColors.CoffeePrimary),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = draftTitle.ifBlank {
                                                todaySavedEntry?.title ?: "${formatShortMonthDay(today)} 随笔"
                                            },
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmColors.CoffeePrimary
                                        )
                                    }

                                    HorizontalDivider(color = WarmColors.SurfaceContainerLow, thickness = 1.dp)

                                    // Clean Paper-Style Body
                                    if (isDayEditing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 112.dp)
                                                .padding(vertical = 2.dp)
                                        ) {
                                            if (draftContent.isEmpty()) {
                                                Text(
                                                    text = "今天有什么打动你的微小片段？或是新收获的感悟？写在这里吧...",
                                                    fontSize = 14.sp,
                                                    lineHeight = 23.sp,
                                                    color = WarmColors.TextPlaceholder
                                                )
                                            }
                                            BasicTextField(
                                                value = draftContent,
                                                onValueChange = { onUpdateDraft(null, it, null) },
                                                textStyle = TextStyle(
                                                    fontSize = 14.sp,
                                                    lineHeight = 23.sp,
                                                    color = Color(0xFF1D1C15)
                                                ),
                                                cursorBrush = SolidColor(WarmColors.CoffeePrimary),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = draftContent.ifBlank {
                                                todaySavedEntry?.content ?: "点击右上角「编辑」，写下今天的心情与故事..."
                                            },
                                            fontSize = 14.5.sp,
                                            lineHeight = 24.sp,
                                            color = Color(0xFF1D1C15),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 96.dp)
                                        )
                                    }
                                }

                                // Attached photo previews (supports multiple photos with per-photo delete)
                                if (displayedPhotoUrls.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .animateContentSize(animationSpec = tween(180)),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        displayedPhotoUrls.forEachIndexed { index, photoUrl ->
                                            key(photoUrl) {
                                                val draftPhotoRequest = remember(photoUrl) {
                                                    ImageRequest.Builder(context)
                                                        .data(photoUrl)
                                                        .size(256)
                                                        .apply {
                                                            lastDraftPhotoMemoryKeyRef[0]?.let {
                                                                placeholderMemoryCacheKey(it)
                                                            }
                                                        }
                                                        .build()
                                                }
                                                Box(modifier = Modifier.size(76.dp)) {
                                                    AsyncImage(
                                                        model = draftPhotoRequest,
                                                        contentDescription = "日记配图",
                                                        contentScale = ContentScale.Crop,
                                                        onSuccess = { result ->
                                                            lastDraftPhotoMemoryKeyRef[0] = result.result.memoryCacheKey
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
                                                    if (displayedPhotoUrls.size > 1) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = Color.Black.copy(alpha = 0.55f),
                                                            modifier = Modifier
                                                                .align(Alignment.BottomStart)
                                                                .padding(4.dp)
                                                        ) {
                                                            Text(
                                                                text = "${index + 1}/${displayedPhotoUrls.size}",
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            if (displayedPhotoUrls.size == 1) lastDraftPhotoMemoryKeyRef[0] = null
                                                            onRemoveDraftPhoto(index)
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
                                            weatherLabel = displayedWeatherLabel,
                                            showTodayBadge = false
                                        )
                                    }
                                    if (displayedLocation != null) {
                                        LocationTagPill(location = displayedLocation)
                                    }
                                }

                                HorizontalDivider(color = WarmColors.SurfaceContainer, thickness = 1.dp)

                                // Bottom Action Bar: 照片 · 定位 · 语音 + ✓ 完成创建
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            onClick = {
                                                if (!isDayEditing && todaySavedEntry != null) {
                                                    onToggleDayEditing(true)
                                                    return@Surface
                                                }
                                                if (!isLaunchingDayPhotoPicker) {
                                                    isLaunchingDayPhotoPicker = true
                                                    runCatching {
                                                        dayPhotoPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    }.onFailure {
                                                        isLaunchingDayPhotoPicker = false
                                                        onShowToast("无法打开相册，请稍后重试")
                                                    }
                                                }
                                            },
                                            enabled = !isLaunchingDayPhotoPicker,
                                            shape = CircleShape,
                                            color = Color.Transparent
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                                    contentDescription = "照片",
                                                    tint = WarmColors.AmberGold,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "照片",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = WarmColors.CoffeePrimary
                                                )
                                            }
                                        }

                                        Surface(
                                            onClick = {
                                                if (!isDayEditing && todaySavedEntry != null) {
                                                    onToggleDayEditing(true)
                                                    return@Surface
                                                }
                                                if (draftLocation != null) {
                                                    onUpdateDraftLocation(null)
                                                    onShowToast("已移除位置信息")
                                                } else {
                                                    requestRealDayLocation()
                                                }
                                            },
                                            enabled = !isDayLocating,
                                            shape = CircleShape,
                                            color = Color.Transparent
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isDayLocating) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(13.dp),
                                                        strokeWidth = 1.6.dp,
                                                        color = WarmColors.AmberGold
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Outlined.LocationOn,
                                                        contentDescription = "定位",
                                                        tint = WarmColors.AmberGold,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Text(
                                                    text = if (isDayLocating) "定位中..." else "定位",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = WarmColors.CoffeePrimary
                                                )
                                            }
                                        }

                                        Surface(
                                            onClick = {
                                                if (!isDayEditing && todaySavedEntry != null) {
                                                    onToggleDayEditing(true)
                                                    return@Surface
                                                }
                                                val appended = if (draftContent.isBlank()) {
                                                    "微风吹过窗棂，记录下此刻松弛而安静的感受。"
                                                } else {
                                                    "$draftContent\n微风吹过窗棂，记录下此刻松弛而安静的感受。"
                                                }
                                                onUpdateDraft(null, appended, null)
                                                onToggleDayEditing(true)
                                                onShowToast("语音转文字已插入日记正文 🎙️")
                                            },
                                            shape = CircleShape,
                                            color = Color.Transparent
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Mic,
                                                    contentDescription = "语音",
                                                    tint = WarmColors.AmberGold,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "语音",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = WarmColors.CoffeePrimary
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            onSaveDayDraft(
                                                saveTitle,
                                                saveContent,
                                                chosenMood.label,
                                                chosenMood.emoji,
                                                displayedPhotoUrls,
                                                displayedLocation
                                            )
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = WarmColors.CoffeePrimary),
                                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "完成创建",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Existing Saved Journal Cards (已有记录的日记卡片，不含今天的日记)
                    val otherEntries = entries.filterNot {
                        it.monthKey == todayMonthKey && it.dayNum == today.dayOfMonth
                    }
                    if (otherEntries.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "已有日记记录",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmColors.CoffeePrimary
                                )
                                Text(
                                    text = "共 ${otherEntries.size} 篇 · 点击查看详情",
                                    fontSize = 12.sp,
                                    color = WarmColors.TextSecondary
                                )
                            }
                        }

                        items(otherEntries.size, key = { "day-rec-${otherEntries[it].id}" }) { idx ->
                            val entry = otherEntries[idx]
                            TimelineJournalRecordCard(
                                entry = entry,
                                isFirst = idx == 0,
                                onClick = { onOpenDetail(entry.id) }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }

            JournalViewMode.DETAIL -> {
                if (selectedEntry != null) {
                    JournalDetailScreen(
                        entry = selectedEntry,
                        startEditing = startEditing,
                        onBack = { onChangeView(JournalViewMode.MONTH) },
                        onUpdate = onUpdateEntry,
                        onDelete = onDeleteEntry,
                        onShowToast = onShowToast
                    )
                }
            }
        }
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
private fun YearMonthPill(
    label: String,
    expanded: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.2f)),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WarmColors.CoffeePrimary)
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = WarmColors.CoffeePrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun MonthCalendarCard(
    spec: MonthGridSpec,
    entries: List<JournalEntry>,
    onDayClick: (Int) -> Unit
) {
    val moodMap = entries
        .filter { it.monthKey == spec.key && it.dayNum != null }
        .associate { entry ->
            entry.dayNum!! to CalendarMoodCell(
                emoji = entry.mood,
                title = entry.title,
                entryId = entry.id,
                isFeatured = false,
                hasBolt = false
            )
        }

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
                Text(
                    text = spec.label,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmColors.CoffeePrimary
                )
                Text(
                    text = "${moodMap.size} 篇记录",
                    fontSize = 12.sp,
                    color = WarmColors.TextSecondary
                )
            }

            HorizontalDivider(color = WarmColors.SurfaceContainer, thickness = 1.dp)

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
                                .height(58.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isToday) WarmColors.AmberGold.copy(alpha = 0.09f) else Color.Transparent
                                )
                                .then(
                                    if (isToday) {
                                        Modifier.border(
                                            1.8.dp,
                                            WarmColors.AmberGold,
                                            RoundedCornerShape(14.dp)
                                        )
                                    } else Modifier
                                )
                                .clickable(enabled = inMonth) { onDayClick(dayNum) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Top
                            ) {
                                Row(
                                    modifier = Modifier.height(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (inMonth) WarmColors.TextMain else WarmColors.TextPlaceholder.copy(alpha = 0.5f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(3.dp))

                                Box(
                                    modifier = Modifier.size(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cell != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(WarmColors.SurfaceContainerLow),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = cell.emoji, fontSize = 14.5.sp)
                                        }
                                    } else if (isToday) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White,
                                            border = BorderStroke(1.dp, WarmColors.AmberGold.copy(alpha = 0.45f)),
                                            shadowElevation = 1.dp,
                                            modifier = Modifier.size(25.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = "写今日日记",
                                                    tint = WarmColors.CoffeePrimary,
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
        }
    }
}

@Composable
private fun TimelineJournalRecordCard(
    entry: JournalEntry,
    isFirst: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left timeline date + mood column
        Column(
            modifier = Modifier.width(54.dp).padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = entry.shortDate,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (isFirst) WarmColors.CoffeePrimary else Color(0xFF4F453C)
            )
            val isTodayLabel = entry.weekdayLabel == "今天"
            if (isTodayLabel) {
                Surface(
                    shape = CircleShape,
                    color = WarmColors.AmberSoft.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    Text(
                        text = "今天",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmColors.CoffeePrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = entry.weekdayLabel ?: "日常",
                    fontSize = 11.sp,
                    color = WarmColors.TextSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Text(
                text = entry.mood,
                fontSize = 20.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .width(2.dp)
                    .height(64.dp)
                    .clip(CircleShape)
                    .background(WarmColors.OutlineVariant.copy(alpha = 0.45f))
            )
        }

        // Right paper entry card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = WarmColors.SurfaceWhite,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.06f)),
            modifier = Modifier.weight(1f).clickable { onClick() }
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        entry.tags.take(2).forEachIndexed { idx, tag ->
                            Surface(
                                shape = CircleShape,
                                color = if (idx == 1) WarmColors.AmberGold.copy(alpha = 0.2f) else WarmColors.SurfaceContainerLow
                            ) {
                                Text(
                                    text = tag,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = WarmColors.CoffeePrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (entry.tags.size < 2) {
                            Text(
                                text = entry.weatherTag,
                                fontSize = 11.sp,
                                color = WarmColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = "${entry.time} 更新",
                        fontSize = 11.sp,
                        color = WarmColors.TextSecondary
                    )
                }

                Text(
                    text = entry.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF333333)
                )

                Text(
                    text = entry.content,
                    fontSize = 13.5.sp,
                    color = Color(0xFF4F453C),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 21.sp
                )

                val cardPhotos = entry.allPhotoUrls
                if (cardPhotos.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp))
                    ) {
                        if (cardPhotos.size == 1) {
                            AsyncImage(
                                model = cardPhotos.first(),
                                contentDescription = entry.photoCaption ?: entry.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                cardPhotos.take(3).forEach { url ->
                                    AsyncImage(
                                        model = url,
                                        contentDescription = entry.photoCaption ?: entry.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(96.dp)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }
                        if (entry.displayedPhotoCount > 1) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF1D1C15).copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${entry.displayedPhotoCount} 张照片",
                                        fontSize = 11.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = WarmColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = entry.location,
                            fontSize = 11.sp,
                            color = WarmColors.TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = null,
                        tint = Color(0xFF4F453C),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalDetailScreen(
    entry: JournalEntry,
    startEditing: Boolean = false,
    onBack: () -> Unit,
    onUpdate: (
        id: String,
        title: String?,
        content: String?,
        tags: List<String>?,
        photoUrls: List<String>?,
        photoCaption: String?,
        photoMeta: String?
    ) -> Unit,
    onDelete: (JournalEntry) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var isEditing by remember(entry.id, startEditing) { mutableStateOf(startEditing) }
    var editTitle by remember(entry.id) { mutableStateOf(entry.title) }
    var editContent by remember(entry.id) { mutableStateOf(entry.content) }
    var isBookmarked by remember(entry.id) { mutableStateOf(false) }
    var alignCenter by remember(entry.id) { mutableStateOf(false) }
    var boldBody by remember(entry.id) { mutableStateOf(false) }
    var quoteStyle by remember(entry.id) { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var lightboxIndex by remember { mutableStateOf<Int?>(null) }
    var replacePhotoIndex by remember { mutableStateOf(-1) }

    val detailPhotos = entry.allPhotoUrls

    val detailPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        val replaceIndex = replacePhotoIndex
        replacePhotoIndex = -1
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val picked = uris.map { it.toString() }
            val next = when {
                replaceIndex in detailPhotos.indices -> detailPhotos.toMutableList().apply {
                    set(replaceIndex, picked.first())
                }
                else -> detailPhotos + picked
            }
            onUpdate(
                entry.id,
                null,
                null,
                null,
                next,
                "${entry.shortDate} 个人手账配图",
                "本地相册上传"
            )
            onShowToast(if (picked.size > 1 && replaceIndex !in detailPhotos.indices) "已添加 ${picked.size} 张配图 ✨" else "配图已更新 ✨")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(WarmColors.CanvasCream),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Action Bar (Matches JournalView.tsx Detail header)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable { onBack() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = WarmColors.CoffeePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "返回",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmColors.CoffeePrimary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = if (isEditing) WarmColors.AmberGold.copy(alpha = 0.28f) else WarmColors.SurfaceContainerHigh,
                        modifier = Modifier.clickable {
                            if (isEditing) {
                                onUpdate(entry.id, editTitle.trim(), editContent.trim(), null, null, null, null)
                                isEditing = false
                                onShowToast("修改已保存 ✨")
                            } else {
                                isEditing = true
                                onShowToast("已进入编辑模式，可直接修改正文")
                            }
                        }
                    ) {
                        Text(
                            text = if (isEditing) "完成" else "编辑",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmColors.CoffeePrimary,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = WarmColors.CoffeePrimary,
                        modifier = Modifier.clickable {
                            onUpdate(entry.id, editTitle.trim(), editContent.trim(), null, null, null, null)
                            isEditing = false
                            onShowToast("修改已成功保存")
                        }
                    ) {
                        Text(
                            text = "保存",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Main Paper Detail Article
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = WarmColors.SurfaceWhite,
                border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.08f)),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Meta Header
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = entry.mood, fontSize = 20.sp)
                                Surface(
                                    shape = CircleShape,
                                    color = WarmColors.AmberGold.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, WarmColors.AmberGold.copy(alpha = 0.3f))
                                ) {
                                    Text(
                                        text = entry.moodTag,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WarmColors.CoffeePrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = WarmColors.SurfaceContainerLow
                                ) {
                                    Text(
                                        text = entry.weatherTag,
                                        fontSize = 11.sp,
                                        color = WarmColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                entry.tags.forEach { t ->
                                    Surface(shape = CircleShape, color = WarmColors.SurfaceContainer) {
                                        Text(
                                            text = "#$t",
                                            fontSize = 11.sp,
                                            color = WarmColors.CoffeePrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    isBookmarked = !isBookmarked
                                    onShowToast(if (isBookmarked) "已收藏这篇日记 🔖" else "已取消收藏")
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "收藏日记",
                                    tint = if (isBookmarked) WarmColors.AmberGold else WarmColors.OutlineVariant
                                )
                            }
                        }

                        if (isEditing) {
                            OutlinedTextField(
                                value = editTitle,
                                onValueChange = { editTitle = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = entry.title,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF333333)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = WarmColors.TextSecondary, modifier = Modifier.size(14.dp))
                                Text(text = entry.date, fontSize = 12.sp, color = WarmColors.TextSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = WarmColors.TextSecondary, modifier = Modifier.size(14.dp))
                                Text(text = entry.time, fontSize = 12.sp, color = WarmColors.TextSecondary)
                            }
                        }
                    }

                    HorizontalDivider(color = WarmColors.SurfaceContainer, thickness = 1.dp)

                    // Content
                    if (isEditing) {
                        OutlinedTextField(
                            value = editContent,
                            onValueChange = { editContent = it },
                            minLines = 7,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (quoteStyle) WarmColors.SurfaceContainerLow.copy(alpha = 0.7f) else Color.Transparent
                        ) {
                            Text(
                                text = entry.content,
                                fontSize = 15.sp,
                                lineHeight = 25.sp,
                                fontWeight = if (boldBody) FontWeight.SemiBold else FontWeight.Normal,
                                fontStyle = if (quoteStyle) FontStyle.Italic else FontStyle.Normal,
                                textAlign = if (alignCenter) TextAlign.Center else TextAlign.Start,
                                color = Color(0xFF1D1C15),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(if (quoteStyle) 12.dp else 2.dp)
                            )
                        }
                    }

                    // Typesetting Toolbar
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WarmColors.SurfaceContainerLow.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.1f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ToolbarIconBtn(
                                    active = !alignCenter,
                                    icon = Icons.Outlined.FormatAlignLeft,
                                    onClick = { alignCenter = false }
                                )
                                ToolbarIconBtn(
                                    active = alignCenter,
                                    icon = Icons.Outlined.FormatAlignCenter,
                                    onClick = { alignCenter = true }
                                )
                                ToolbarIconBtn(
                                    active = boldBody,
                                    icon = Icons.Outlined.FormatBold,
                                    onClick = { boldBody = !boldBody }
                                )
                                ToolbarIconBtn(
                                    active = quoteStyle,
                                    icon = Icons.Outlined.FormatQuote,
                                    onClick = { quoteStyle = !quoteStyle }
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = WarmColors.AmberGold.copy(alpha = 0.22f),
                                modifier = Modifier.clickable { showAddTagDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sell,
                                        contentDescription = null,
                                        tint = WarmColors.CoffeePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "添加胶囊标签",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WarmColors.CoffeePrimary
                                    )
                                }
                            }
                        }
                    }

                    // Polaroid Photo Card (multi-photo pager)
                    if (detailPhotos.isNotEmpty()) {
                        val photoPagerState = rememberPagerState(initialPage = 0) { detailPhotos.size }
                        val lastIndex = detailPhotos.size - 1
                        LaunchedEffect(detailPhotos.size) {
                            if (photoPagerState.currentPage > lastIndex) {
                                photoPagerState.scrollToPage(lastIndex.coerceAtLeast(0))
                            }
                        }
                        val currentPhotoIndex = photoPagerState.currentPage.coerceIn(0, lastIndex)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.1f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    HorizontalPager(
                                        state = photoPagerState,
                                        modifier = Modifier.fillMaxSize()
                                    ) { page ->
                                        val url = detailPhotos.getOrNull(page)
                                        if (url != null) {
                                            AsyncImage(
                                                model = url,
                                                contentDescription = entry.photoCaption ?: entry.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PhotoLibrary,
                                                contentDescription = null,
                                                tint = WarmColors.AmberGold,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "${currentPhotoIndex + 1} / ${detailPhotos.size} 张",
                                                fontSize = 11.sp,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        PhotoOverlayButton(
                                            icon = Icons.Outlined.Fullscreen,
                                            tint = WarmColors.CoffeePrimary,
                                            onClick = { lightboxIndex = currentPhotoIndex }
                                        )
                                        PhotoOverlayButton(
                                            icon = Icons.Outlined.Sync,
                                            tint = WarmColors.CoffeePrimary,
                                            onClick = {
                                                replacePhotoIndex = currentPhotoIndex
                                                detailPhotoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        )
                                        PhotoOverlayButton(
                                            icon = Icons.Outlined.Delete,
                                            tint = WarmColors.ErrorRed,
                                            onClick = {
                                                val next = detailPhotos.filterIndexed { i, _ -> i != currentPhotoIndex }
                                                onUpdate(entry.id, null, null, null, next, null, null)
                                                onShowToast(
                                                    if (next.isEmpty()) "已移除全部配图" else "已移除第 ${currentPhotoIndex + 1} 张配图"
                                                )
                                            }
                                        )
                                    }

                                    if (detailPhotos.size > 1) {
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            detailPhotos.indices.forEach { idx ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (idx == currentPhotoIndex) 7.dp else 5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (idx == currentPhotoIndex) Color.White
                                                            else Color.White.copy(alpha = 0.5f)
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoCamera,
                                            contentDescription = null,
                                            tint = WarmColors.AmberGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = entry.photoCaption ?: entry.title,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF4F453C),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = entry.photoMeta ?: "原图直出",
                                        fontSize = 11.sp,
                                        color = WarmColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Add Photo Dropzone
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(WarmColors.SurfaceContainerLow.copy(alpha = 0.5f))
                            .drawBehind {
                                val stroke = Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                )
                                drawRoundRect(
                                    color = WarmColors.CoffeePrimary.copy(alpha = 0.2f),
                                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                                    style = stroke
                                )
                            }
                            .clickable {
                                replacePhotoIndex = -1
                                detailPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.1f)),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddAPhoto,
                                            contentDescription = null,
                                            tint = WarmColors.AmberGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "添加日常配图",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WarmColors.CoffeePrimary
                                    )
                                    Text(
                                        text = "从相册选择照片，支持一次添加多张",
                                        fontSize = 11.5.sp,
                                        color = WarmColors.TextSecondary
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                border = BorderStroke(1.dp, WarmColors.CoffeePrimary.copy(alpha = 0.12f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Upload,
                                        contentDescription = null,
                                        tint = WarmColors.CoffeePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "选择相片",
                                        fontSize = 11.5.sp,
                                        color = WarmColors.CoffeePrimary
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = WarmColors.SurfaceContainer, thickness = 1.dp)

                    // Footer Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = WarmColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = entry.location.ifBlank { "书房 · 静心斋" },
                                fontSize = 12.sp,
                                color = WarmColors.TextSecondary
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString("${entry.title}\n${entry.content}"))
                                    onShowToast("日记内容已复制，快去分享吧 ✨")
                                },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "分享",
                                    tint = WarmColors.TextSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(text = "分享", fontSize = 12.sp, color = WarmColors.TextSecondary)
                            }
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "移入回收站",
                                tint = WarmColors.ErrorRed,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onDelete(entry) }
                            )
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
                            onUpdate(entry.id, null, null, entry.tags + trimmed, null, null, null)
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

    if (lightboxIndex != null && detailPhotos.isNotEmpty()) {
        val startPage = (lightboxIndex ?: 0).coerceIn(0, detailPhotos.lastIndex)
        val lightboxPagerState = rememberPagerState(initialPage = startPage) { detailPhotos.size }
        Dialog(
            onDismissRequest = { lightboxIndex = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { lightboxIndex = null },
                contentAlignment = Alignment.Center
            ) {
                HorizontalPager(
                    state = lightboxPagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val url = detailPhotos.getOrNull(page)
                    if (url != null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = url,
                                contentDescription = "大图预览",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    }
                }
                if (detailPhotos.size > 1) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                    ) {
                        Text(
                            text = "${lightboxPagerState.currentPage + 1} / ${detailPhotos.size}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { lightboxIndex = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭大图", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconBtn(
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) Color.White else Color.Transparent,
        shadowElevation = if (active) 1.dp else 0.dp,
        modifier = Modifier.size(30.dp).clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) WarmColors.CoffeePrimary else Color(0xFF4F453C),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun PhotoOverlayButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 2.dp,
        modifier = Modifier.size(28.dp).clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
