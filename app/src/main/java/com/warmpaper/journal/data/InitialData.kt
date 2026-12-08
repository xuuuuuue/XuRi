package com.warmpaper.journal.data

import com.warmpaper.journal.model.*

object InitialData {
    const val AVATAR_HOME_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuAhlobYpq4HNnTURFtIeUskjxRtcsQktaN2pu8WRpXsumcXt_RbFmKqAofTvxAAaXPa5IMWtfCefIG9WfmJKuBDt-iR8lq0ShWepdUnIDf8ZEdqcWYeNiXPbP9V7rAMN3DJj583kkSI5n6w1PVLsJN2kiugcy6ltNMeYBX0Xszwt6HUfMsk3k9xIlkWzwqR7_uUOlSp8g7ksW5hi147bGgc9L_rUnDt-It83Ra7J2AO"

    const val AVATAR_PROFILE_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuCqKra6_6BStYnUU5_Ia0OYFBjFt6e352A4aDincf47bqsgun2ryqPDXJR08fQTvHGfz3ENSAnfQkiwAqAyQfTid1Q4vmlH4aQ4EAGaUD-C6-exfsq9pYxU80ZbUAUhxqHFlT1MKLGEDUdgZKnvwGxiMHppJ6OrY9Sea7fBPab5brVXUq8JZu3ZjD-uBvIx2yoHzjJewKml61s1_Wkn-idwJpFZKEcjf4y1yi8WiJd7"

    const val JOURNAL_WEEK_PHOTO_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuAjcdb0heVRv7e-yvrnBNEDslx_hBrKmy4bHv6YdSCLx44gbLCXRu-PmKOxzE90Ckxmk3u8wCHXi5l6EVCeXH9oQ3Ne1wal-uGHSJBv20ZXEoiaZh7CogsPRfs4d2QqKoWAqd0oIuOuviJ_HsEWBnn4gbnK65MNUek_kz5q2F4O-R36Bx1-DHgozlWRBa8Mo3ztc6oqqxdW6b-CL6mYVYkSEEjXgsjzumgxhru8cLDR"

    const val JOURNAL_DETAIL_PHOTO_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuDenJKoO8zrpe8yDmzoA_EHthHvoGYDL1ZYG4qE2gBCnziUEGXolC_0dKva2DcCIyKzlM7LWMq_92SFLNQwHId5DIX65GVjGEbj-_vJInaBS4Zh3TQtff9aa0PDpWXYt5VqpuNHcNUFcnCD2yZ7iLfLnjqVvEbWTcf3LQOGjrVOv9_qQIzACs01MyPsknhi074tUzGynDpPrIXn12E2POB6XlMwkKyoPJ79YK9VvnN2"

    val INITIAL_PROFILE = UserProfile(
        name = "林知夏 / Echo",
        handle = "echo.lin829",
        badge = "专注旅人 · 会员",
        motto = "每一笔记录，都是与时间订下的安静契约。",
        avatarUrl = AVATAR_PROFILE_URL,
        streakDays = 15
    )

    val INITIAL_TODOS = listOf(
        TodoItem("todo-home-1", "研读认知设计系统规范", "10:50 - 11:30", category = TodoCategory.STUDY, priority = TodoPriority.HIGH, completed = false, group = TodoGroup.TODAY, showOnHome = true),
        TodoItem("todo-home-2", "上课：人机交互设计理论", "14:00 - 15:40", category = TodoCategory.STUDY, priority = TodoPriority.MID, completed = false, group = TodoGroup.TODAY, showOnHome = true),
        TodoItem("todo-home-3", "午间轻食与手冲浅烘瑰夏", "12:00 - 13:00", category = TodoCategory.LIFE, priority = TodoPriority.MID, completed = false, group = TodoGroup.TODAY, showOnHome = true),
        TodoItem("todo-1", "产品体验与设计评审", "15:00 - 16:30", category = TodoCategory.WORK, priority = TodoPriority.HIGH, completed = false, group = TodoGroup.TODAY, isFeatured = true),
        TodoItem("todo-2", "默写古诗词与文言文", "10:50 - 11:20", category = TodoCategory.STUDY, priority = TodoPriority.HIGH, completed = false, group = TodoGroup.TODAY),
        TodoItem("todo-3", "完成高等数学微积分作业", "14:00 - 15:30", category = TodoCategory.STUDY, priority = TodoPriority.MID, completed = false, group = TodoGroup.TODAY),
        TodoItem("todo-4", "午餐与手冲咖啡休息", "12:00 - 13:00", category = TodoCategory.LIFE, priority = TodoPriority.MID, completed = false, group = TodoGroup.TODAY),
        TodoItem("todo-5", "记 50 个核心雅思单词", "09:00 - 09:40", category = TodoCategory.STUDY, priority = TodoPriority.LOW, completed = true, group = TodoGroup.TODAY),
        TodoItem("todo-6", "人机交互体验调研报告撰写", "09:30 - 11:30", category = TodoCategory.WORK, priority = TodoPriority.HIGH, completed = false, group = TodoGroup.TOMORROW),
        TodoItem("todo-7", "户外慢跑与体能拉伸", "18:30 - 19:15", category = TodoCategory.LIFE, priority = TodoPriority.MID, completed = false, group = TodoGroup.TOMORROW),
        TodoItem("todo-8", "手帐系统功能架构复盘", "全天规划", dateLabel = "4月20日", category = TodoCategory.WORK, priority = TodoPriority.MID, completed = false, group = TodoGroup.FUTURE),
        TodoItem("todo-9", "书房书架与文具整理归类", "全天规划", dateLabel = "4月21日", category = TodoCategory.LIFE, priority = TodoPriority.LOW, completed = false, group = TodoGroup.FUTURE),
        TodoItem("todo-done-2", "晨间呼吸冥想 15 分钟", "07:30 - 07:45", category = TodoCategory.LIFE, priority = TodoPriority.LOW, completed = true, group = TodoGroup.TODAY),
        TodoItem("todo-done-3", "听力练习与精听复盘", "08:00 - 08:40", category = TodoCategory.STUDY, priority = TodoPriority.MID, completed = true, group = TodoGroup.TODAY),
        TodoItem("todo-done-4", "整理书桌与手帐贴纸", "08:45 - 09:00", category = TodoCategory.LIFE, priority = TodoPriority.LOW, completed = true, group = TodoGroup.TODAY),
        TodoItem("todo-done-5", "同步周报与设计规范文档", "09:45 - 10:15", category = TodoCategory.WORK, priority = TodoPriority.MID, completed = true, group = TodoGroup.TODAY),
        TodoItem("todo-done-6", "准备手冲咖啡豆与温杯", "10:15 - 10:30", category = TodoCategory.LIFE, priority = TodoPriority.LOW, completed = true, group = TodoGroup.TODAY),
        TodoItem("todo-done-7", "阅读《认知心理学》第三章", "昨天 20:00", category = TodoCategory.STUDY, priority = TodoPriority.MID, completed = true, group = TodoGroup.FUTURE),
        TodoItem("todo-done-8", "归档 10 月项目设计稿", "昨天 18:00", category = TodoCategory.WORK, priority = TodoPriority.LOW, completed = true, group = TodoGroup.FUTURE)
    )

    val INITIAL_TIMELINE_NODES = listOf(
        TimelineNode("tl-1", "10:00", "10:00–10:30", "开会", TodoStatus.COMPLETED, isRightSide = true, theme = TimelineTheme.YELLOW),
        TimelineNode("tl-2", "10:30", "10:30–11:00", "上课", TodoStatus.PENDING, isRightSide = true, theme = TimelineTheme.GREEN),
        TimelineNode("tl-3", "11:50", "11:50–12:00", "默写", TodoStatus.IN_PROGRESS, isRightSide = false, theme = TimelineTheme.CYAN),
        TimelineNode("tl-4", "12:00", "12:00–12:30", "午饭", TodoStatus.PENDING, isRightSide = true, theme = TimelineTheme.MINT_BLUE),
        TimelineNode("tl-5", "14:00", "14:00–15:30", "高数作业", TodoStatus.PENDING, isRightSide = true, theme = TimelineTheme.PURPLE)
    )

    val INITIAL_JOURNALS = listOf(
        JournalEntry(
            id = "aug4",
            title = "《日记1》",
            date = "2026年 8月 4日 星期二",
            shortDate = "08-04",
            monthKey = "2026-8",
            dayNum = 4,
            weekdayLabel = "周二",
            time = "17:42",
            mood = "😊",
            moodTag = "心情 · 欣喜愉悦",
            weatherTag = "☀️ 晴朗 28℃",
            tags = listOf("日常", "手冲茶", "静心"),
            content = "今天是立秋前最平静的一天。午后雷阵雨停歇后，整个院子都是青草与泥土的清冽香气。\n\n在工作台前泡了一壶高山乌龙，重温了川端康成的散文。阳光逐渐从桌面偏西，窗框投下长长的影子。忽然觉得，生活里的很多焦虑往往来自于对未来的预设，而真正能握在手中的，不过是此时此刻的热茶与微风。\n\n傍晚去街角买了刚出炉的桂花糕，甜味恰到好处。给明天写下三个心愿：早起散步、读完第二章节、按时吃晚餐。日日是好日。",
            location = "书房 · 静心斋",
            photoUrl = JOURNAL_DETAIL_PHOTO_URL,
            photoCaption = "8月4日 浅野咖啡·银杏树下的手冲时刻",
            photoMeta = "RICOH GR IIIx · 原图直出",
            photoCount = 3
        ),
        JournalEntry(
            id = "aug2",
            title = "雷阵雨后的旧书肆",
            date = "2026年 8月 2日 星期日",
            shortDate = "08-02",
            monthKey = "2026-8",
            dayNum = 2,
            weekdayLabel = "周日",
            time = "20:10",
            mood = "🌧️",
            moodTag = "心情 · 静思慢行",
            weatherTag = "🌧️ 小雨 24℃",
            tags = listOf("阅读", "雨天", "旧书店"),
            content = "突如其来的急雨将我带进了弄堂深处的旧书店。翻开略微泛黄的书页，潮湿的纸墨香气让人格外安心。\n\n雨滴顺着黑瓦屋檐滴滴答答地落进青石盆里，周围的喧嚣瞬间静止下来。买了一本散文选辑，雨停时，天边浮现淡淡的金红色晚霞。",
            location = "思南路 · 旧书肆"
        ),
        JournalEntry(
            id = "nov4",
            title = "秋日午后的银杏树与手冲咖啡",
            date = "2026年 11月 4日 星期三",
            shortDate = "11-04",
            monthKey = "2026-11",
            dayNum = 4,
            weekdayLabel = "今天",
            time = "15:30",
            mood = "🍂",
            moodTag = "日常 · 灵感",
            weatherTag = "🍂 微风 19℃",
            tags = listOf("日常 · 灵感", "手冲咖啡"),
            content = "今天在街角的小店写完了企划案，阳光透过金黄的银杏叶洒在原木长桌上，烘焙耶加雪菲的柑橘香气让整个人松弛下来。文字落在线稿本上，秋日的温度刚刚好。",
            location = "梧桐路 · 浅野咖啡",
            photoUrl = JOURNAL_WEEK_PHOTO_URL,
            photoCaption = "11月4日 浅野咖啡·手冲耶加雪菲",
            photoMeta = "Fujifilm X100V",
            photoCount = 2
        ),
        JournalEntry(
            id = "nov3",
            title = "阅读笔记与随想：《日日是好日》",
            date = "2026年 11月 3日 星期二",
            shortDate = "11-03",
            monthKey = "2026-11",
            dayNum = 3,
            weekdayLabel = "周二",
            time = "21:40",
            mood = "😊",
            moodTag = "读书 · 随想",
            weatherTag = "☀️ 晴朗 21℃",
            tags = listOf("读书 · 随想"),
            content = "雨天听雨，雪天观雪。不必强求所有事情都按既定轨道前行，放下焦虑的瞬间，才真正体会到茶道中“一期一会”的静谧分量。",
            location = "书房 · 静心斋"
        ),
        JournalEntry(
            id = "nov2",
            title = "新的开始，晨跑与计划清单",
            date = "2026年 11月 2日 星期一",
            shortDate = "11-02",
            monthKey = "2026-11",
            dayNum = 2,
            weekdayLabel = "周一",
            time = "08:15",
            mood = "☀️",
            moodTag = "晨间复盘",
            weatherTag = "☀️ 晴朗 17℃",
            tags = listOf("晨间复盘"),
            content = "十一月的第一天，沿着河滨慢跑5公里，微凉的晨风让人格外清醒。本周核心目标：保持规律作息，完成两份季度调研报告。",
            location = "滨江步道"
        )
    )

    val INITIAL_CHAT_SESSIONS = listOf(
        ChatSession(
            id = "chat-1",
            title = "整理今日待办与灵感日记",
            group = "今天",
            timeLabel = "14:28",
            preview = "已为你整理好下午的重心事项，并提炼了专注思绪...",
            messages = listOf(
                ChatMessage(
                    id = "m-1",
                    isUser = false,
                    text = "你好呀！今天过得怎么样？无论是尚未理清的待办日程，还是想静静记下此刻的一抹思绪，我都随时守候在身旁。",
                    timestampLabel = "14:28 · 温暖伴侣"
                ),
                ChatMessage(
                    id = "m-2",
                    isUser = true,
                    text = "帮我把今天下午的会议和待办梳理一下，另外生成一篇关于专注力的小日记。",
                    timestampLabel = "14:30 · 我"
                ),
                ChatMessage(
                    id = "m-3",
                    isUser = false,
                    text = "已为你整理好下午的重心事项，并提炼了这份安宁的专注思绪：",
                    timestampLabel = "14:31 · 智能整理完成",
                    todoCard = ChatCardTodo("产品体验与走查评审", "15:00 - 16:30", TodoCategory.WORK, TodoPriority.HIGH),
                    journalCard = ChatCardJournal(
                        title = "午后专注思绪",
                        excerpt = "午后的光线斜斜铺在厚实质感的信纸上，当杂乱的信息被逐项收纳，内心重获片刻难能可贵的笃定。专注不是逼迫自己隔绝世界，而是从容地为一件事留下饱满呼吸的空间。"
                    )
                )
            )
        ),
        ChatSession(
            id = "chat-2",
            title = "高数微积分复习总结",
            group = "昨天",
            timeLabel = "昨天 21:15",
            preview = "梳理了定积分应用和泰勒级数展开的核心题型思路...",
            messages = listOf(
                ChatMessage(
                    id = "m-2-1",
                    isUser = true,
                    text = "梳理一下定积分应用和泰勒级数展开的核心题型思路，顺便给我列几个复习待办。",
                    timestampLabel = "昨天 21:12 · 我"
                ),
                ChatMessage(
                    id = "m-2-2",
                    isUser = false,
                    text = "已为你归纳微积分与级数展开的核心逻辑：\n1. 平面图形面积与旋转体体积微元法；\n2. 牢记 5 大常用麦克劳林展开式与收敛域。",
                    timestampLabel = "昨天 21:15 · 智能整理完成",
                    todoCard = ChatCardTodo("完成定积分几何综合应用 3 道真题", "19:30 - 20:30", TodoCategory.STUDY, TodoPriority.HIGH)
                )
            )
        ),
        ChatSession(
            id = "chat-3",
            title = "生活反思与日记润色",
            group = "更早",
            timeLabel = "周一 10:12",
            preview = "慢下脚步，在文字中重获清晰的秩序与温柔力量...",
            messages = listOf(
                ChatMessage(
                    id = "m-3-1",
                    isUser = true,
                    text = "帮我润色一下昨晚写的日记，把语气调整得更有疗愈感一些，沉淀一下浮躁的心情。",
                    timestampLabel = "周一 10:10 · 我"
                ),
                ChatMessage(
                    id = "m-3-2",
                    isUser = false,
                    text = "慢下脚步，在文字中重获清晰的秩序与温柔力量。已为你润色如下：",
                    timestampLabel = "周一 10:12 · 温暖伴侣",
                    journalCard = ChatCardJournal(
                        title = "与夜晚的温柔和解",
                        excerpt = "世界或许仓促，但这一刻的你拥有完整的宁静。把焦虑逐一具象在纸端，它们便不再张牙舞爪；每一个深呼吸，都是重新拥抱生活的落笔。"
                    )
                )
            )
        )
    )

    val INITIAL_TRASH_ITEMS = listOf(
        TrashItem(
            id = "trash-item-1",
            type = TrashType.JOURNAL,
            title = "旧书肆的细雨",
            daysLeft = 18,
            originalJournal = JournalEntry(
                id = "restored-old-bookstore",
                title = "旧书肆的细雨",
                date = "2026年 7月 20日 星期一",
                shortDate = "07-20",
                monthKey = "2026-7",
                time = "19:20",
                mood = "🌧️",
                moodTag = "心情 · 静思慢行",
                weatherTag = "🌧️ 细雨 25℃",
                tags = listOf("旧书店", "散步"),
                content = "细雨打湿了石板路，在书架尽头翻到一本老版诗集，字里行间还带着旧时光的温度。",
                location = "梧桐路 · 旧书肆"
            )
        ),
        TrashItem(
            id = "trash-item-2",
            type = TrashType.TODO,
            title = "周末整理书架",
            daysLeft = 26,
            originalTodo = TodoItem(
                id = "restored-bookshelf-todo",
                title = "周末整理书架",
                timeRange = "16:00 - 17:00",
                category = TodoCategory.LIFE,
                priority = TodoPriority.LOW,
                completed = false,
                group = TodoGroup.FUTURE,
                dateLabel = "本周末"
            )
        )
    )

    val CALENDAR_MOOD_MAP: Map<String, Map<Int, CalendarMoodCell>> = mapOf(
        "2026-8" to mapOf(
            2 to CalendarMoodCell("🌧️", "雷阵雨后的旧书肆", "aug2"),
            4 to CalendarMoodCell("😊", "《日记1》", "aug4", isFeatured = true, hasBolt = true),
            12 to CalendarMoodCell("☕", "午后咖啡香", "aug4"),
            20 to CalendarMoodCell("☀️", "明朗晴空与散步", "aug4"),
            28 to CalendarMoodCell("✨", "夏末星光", "aug4")
        ),
        "2026-9" to mapOf(
            3 to CalendarMoodCell("🍃", "秋风初起", "aug4"),
            10 to CalendarMoodCell("📖", "恩师与墨香", "aug4"),
            15 to CalendarMoodCell("🍵", "秋梨热茶", "aug4"),
            25 to CalendarMoodCell("🌕", "中秋望月", "aug4", isFeatured = true)
        ),
        "2026-10" to mapOf(
            1 to CalendarMoodCell("🍂", "秋日漫游记", "aug4", isFeatured = true),
            10 to CalendarMoodCell("📷", "银杏林摄影", "aug4"),
            23 to CalendarMoodCell("🍲", "霜降煮茶", "aug4")
        )
    )

    val MONTH_COUNTS = mapOf(
        1 to "12篇", 2 to "8篇", 3 to "15篇", 4 to "9篇",
        5 to "14篇", 6 to "11篇", 7 to "17篇", 8 to "当前",
        9 to "10篇", 10 to "6篇", 11 to "未到", 12 to "未到"
    )
}
