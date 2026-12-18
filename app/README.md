ban# 序日（XuRi）Android 客户端

序日是一款温暖的「手账式」记录应用：日记、待办与 AI 助手三者联动。本目录为 Android 前端（Jetpack Compose），通过 Retrofit 对接 FastAPI 后端。

## 功能概览

| 模块 | 说明 |
|---|---|
| 首页（今日） | 日期/节气天气展示、当日待办概览、**今日灵感**卡片（文字 + 图片 + 心情标签 + 定位）、最近日记入口 |
| 日记 | 日 / 周 / 月 / 详情 四种视图；新建与编辑（标题、正文、心情标签、天气标签、图片、定位）；按月历格子展示心情；支持从 AI 卡片跳转编辑 |
| 待办 | 首页 / 时间轴 / 分类 三种视图；状态流转（未完成 → 进行中 → 已完成 → 已取消）、优先级、自定义分类标签、左滑编辑、AI 卡片定位滚动 |
| AI 助手 | 会话列表与历史（后端持久化）、多轮对话（请求/响应式，携带最近 6 条历史）、回复中的待办/日记建议卡片可一键保存；支持重命名与删除会话 |
| 我的 | 用户资料、本地设置、回收站（恢复 / 永久删除 / 清空） |
| 全局 | 底部五 Tab 导航（首页 / 日记 / AI助手 / 待办 / 我的），暖色手账风格主题（`ui/theme/Theme.kt`） |

## 技术栈

- **语言 / 构建**：Kotlin 2.0.21，AGP 8.7.3，Gradle 8.9，JDK 17
- **UI**：Jetpack Compose（BOM 2024.12.01）+ Material 3 + material-icons-extended
- **图片加载**：Coil 2.7.0
- **网络**：Retrofit 2.11.0 + OkHttp 4.12.0 + Gson 2.11.0
- **本地存储**：Room 2.6.1（KSP）缓存聊天会话与消息；SharedPreferences 保存偏好；应用私有目录保存日记图片
- **系统能力**：定位（`LocationManager` + Geocoder）、相册/相机图片选择（`content://` URI 持久化拷贝）

- `minSdk = 26`，`targetSdk / compileSdk = 35`
- `applicationId = com.warmpaper.journal`，`namespace = com.infinite.xuri`

## 目录结构

```
app/
├── build.gradle.kts                 # 模块配置、BuildConfig 字段（API_BASE_URL / USE_MOCK_DATA）、依赖
└── src/main/
    ├── AndroidManifest.xml          # 权限：INTERNET、ACCESS_FINE/COARSE_LOCATION；允许明文 HTTP
    ├── res/                         # 资源（应用名「序日」、主题）
    └── java/com/infinite/xuri/
        ├── MainActivity.kt          # 入口 Activity：启用 EdgeToEdge，挂载 AppViewModel + MainScreen
        ├── ui/
        │   ├── MainScreen.kt        # 根界面：底部导航 + 各页面切换 + 新建/编辑待办弹窗等公共组件
        │   ├── theme/Theme.kt       # 暖色手账主题 WarmColors / WarmPaperJournalTheme
        │   └── screens/
        │       ├── HomeScreen.kt    # 首页（今日灵感卡片等）
        │       ├── JournalScreen.kt # 日记页（日/周/月/详情视图、编辑器）
        │       ├── TodoScreen.kt    # 待办页（列表、时间轴、分类、左滑编辑）
        │       ├── AiChatScreen.kt  # AI 对话页（会话历史、消息、建议卡片）
        │       └── ProfileScreen.kt # 我的页（资料、回收站、设置）
        ├── model/
        │   ├── AppModels.kt         # UI 模型：TabId、TodoItem、JournalEntry、ChatMessage、ChatSession 等
        │   └── TodoSchedule.kt      # 待办时间格式化、冲突检测、节气/天气等纯函数工具
        ├── data/
        │   ├── AppConfig.kt         # CURRENT_USER_ID（联调测试用户，默认 user_01，不登录）
        │   ├── AppViewModel.kt      # 全局状态与业务逻辑（唯一 ViewModel，Compose State 驱动 UI）
        │   ├── InitialData.kt       # 假数据（USE_MOCK_DATA=true 时使用）
        │   ├── repository/          # Repository 接口 + fake/（本地假实现）+ remote/（Retrofit 实现）+ Mappers
        │   ├── local/               # Room：AppDatabase、ChatDao、ChatSessionEntity、ChatMessageEntity
        │   ├── image/LocalImageStore.kt      # 日记图片拷贝到私有目录 filesDir/journal_images/
        │   └── location/DeviceLocationHelper.kt # 定位 + 逆地理编码，获取当前位置描述
        └── network/
            ├── RetrofitClient.kt    # Retrofit 单例（debug 开启 OkHttp BODY 日志）
            ├── api/XuriApi.kt       # 后端接口定义
            ├── dto/                 # 请求/响应 DTO（Todo/Journal/Chat/Common）
            └── AiChatClient.kt      # 旧版 HttpURLConnection 对话客户端（当前无引用）
```

## 架构与数据流

```
Compose UI (screens/) ── 事件回调 ──▶ AppViewModel ──▶ Repository 接口
        ▲                                  │            ├─ Fake*Repository（假数据）
        └──── Compose State ───────────────┘            └─ Remote*Repository ──▶ XuriApi (Retrofit) ──▶ FastAPI 后端
                                           │
                                           └─ ChatDao (Room) 本地聊天缓存 / SharedPreferences / LocalImageStore
```

- **单 ViewModel**：`AppViewModel` 持有全部页面状态（`mutableStateOf`），UI 只通过回调触发操作，不直接访问网络或数据库。
- **数据源分流**：`BuildConfig.USE_MOCK_DATA` 决定使用 `Fake*Repository` 还是 `Remote*Repository`，二者共用同一套 UI 模型（`TodoItem` / `JournalEntry` / `ChatMessage`）；`USE_MOCK_DATA=false` 时走真实后端。
- **聊天持久化**：以后端 `chat_sessions` / `chat_messages` 为准，Room 仅作本地缓存；新建会话由前端生成 UUID 草稿，首次发送带入同一 `session_id` 由后端建会话；发送消息时仅带当前会话最近 6 条作 history。
- **图片**：`LocalImageStore` 将相册/相机返回的临时 `content://` URI 复制到应用私有目录保存，网络图片地址原样透传。

## 后端接口（`network/api/XuriApi.kt`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `xuri/health` | 健康检查 |
| GET | `xuri/todos/{userId}` | 获取用户待办列表 |
| POST / PUT / DELETE | `xuri/todos`、`xuri/todos/{todoId}` | 新建 / 更新 / 删除待办 |
| GET | `xuri/journals/{userId}` | 获取用户日记列表 |
| POST / PUT / DELETE | `xuri/journals`、`xuri/journals/{journalId}` | 新建 / 更新 / 删除日记 |
| POST | `xuri/chat` | AI 对话（返回回复文本 + 可选 todo/journal 建议卡片） |
| GET | `xuri/chat/sessions/{userId}` | 会话列表 |
| GET | `xuri/chat/sessions/{sessionId}/messages` | 会话消息（按时间升序） |
| DELETE | `xuri/chat/sessions/{sessionId}` | 删除会话 |

后端本身不提供登录，待办/日记按路径中的 `{user_id}` 做数据隔离；联调时修改 `data/AppConfig.kt` 的 `CURRENT_USER_ID`（如 `user_01` / `user_02`）即可切换测试用户。

## 配置

`app/build.gradle.kts` 中的 `buildConfigField`：

| 字段 | debug | release |
|---|---|---|
| `API_BASE_URL` | `http://10.0.2.2:8000/`（模拟器访问宿主机） | Cloud Run 线上地址 |
| `USE_MOCK_DATA` | `false`（走真实接口） | `false` |

- **模拟器**：`10.0.2.2` 即宿主机局域网地址，直接可用。
- **真机**：把 `API_BASE_URL` 改为电脑局域网 IP（并确保后端 `--host 0.0.0.0` 监听），或执行 `adb reverse tcp:8000 tcp:8000` 后用 `http://127.0.0.1:8000/`。
- Manifest 已开启 `usesCleartextTraffic="true"` 以允许 debug 阶段的 HTTP 联调。

本机后端启动方式（FastAPI）：

```bash
cd /Users/cissy/PycharmProjects/XuRi   # 后端仓库
uvicorn XuRi.main:app --host 0.0.0.0 --port 8000 --reload
```

## 构建与运行

```bash
cd /Users/cissy/AndroidStudioProjects/XuRi/android

# 命令行构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug

# 安装到已连接的设备 / 模拟器
./gradlew :app:installDebug
```

也可直接用 Android Studio 打开 `android` 根目录并运行 `app` 配置。需要 JDK 17 与 Android SDK 35。

## 权限说明

| 权限 | 用途 |
|---|---|
| `INTERNET` | 访问后端接口与加载网络图片 |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | 为日记/今日灵感卡片获取当前位置文字描述（运行时动态申请，拒绝不影响其他功能） |

## 已知限制 / 待接入

- **图片上传**：日记图片目前仅本地持久化（`LocalImageStore`），未接入 Firebase Storage 直传——缺少 `google-services.json` 客户端配置；跨设备同步前需补上。
- **会话重命名**：后端无重命名接口，重命名仅本地生效，重启后可能回退为后端标题。
- **AI 建议日记卡片**：`ChatCardJournal.id` 字段已预留，需后端在 `suggestedJournal` 中返回 `id` 才能精确去重/编辑已有日记。
- **无登录体系**：当前固定测试用户 `user_01`；`ProfileScreen` 的个人资料与回收站为本地状态/假数据。
