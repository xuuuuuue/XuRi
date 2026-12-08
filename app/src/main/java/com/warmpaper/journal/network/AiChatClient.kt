package com.warmpaper.journal.network

import com.warmpaper.journal.BuildConfig
import com.warmpaper.journal.model.ChatCardJournal
import com.warmpaper.journal.model.ChatCardTodo
import com.warmpaper.journal.model.ChatMessage
import com.warmpaper.journal.model.TodoCategory
import com.warmpaper.journal.model.TodoPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AiChatResult(
    val reply: String,
    val suggestedTodo: ChatCardTodo? = null,
    val suggestedJournal: ChatCardJournal? = null
)

object AiChatClient {
    suspend fun sendMessage(
        message: String,
        history: List<ChatMessage>
    ): Result<AiChatResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("${BuildConfig.API_BASE_URL.trimEnd('/')}/api/chat")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            val historyArray = JSONArray()
            history.takeLast(6).forEach { msg ->
                historyArray.put(
                    JSONObject().apply {
                        put("role", if (msg.isUser) "user" else "ai")
                        put("text", msg.text)
                    }
                )
            }

            val payload = JSONObject().apply {
                put("message", message)
                put("history", historyArray)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            val json = JSONObject(body)

            if (code !in 200..299) {
                throw IllegalStateException(json.optString("error", "请求失败 ($code)"))
            }

            val reply = json.optString("reply", "收到你的心意了，我会一直陪伴在旁。")

            val todoObj = json.optJSONObject("suggestedTodo")
            val suggestedTodo = todoObj?.let { obj ->
                val catLabel = obj.optString("category", "工作")
                val cat = TodoCategory.entries.firstOrNull { it.label == catLabel } ?: TodoCategory.WORK
                val prio = when (obj.optString("priority", "mid").lowercase()) {
                    "high" -> TodoPriority.HIGH
                    "low" -> TodoPriority.LOW
                    else -> TodoPriority.MID
                }
                ChatCardTodo(
                    title = obj.optString("title", "新建手账待办"),
                    timeSlot = obj.optString("timeSlot", "15:00 - 16:00"),
                    category = cat,
                    priority = prio
                )
            }

            val journalObj = json.optJSONObject("suggestedJournal")
            val suggestedJournal = journalObj?.let { obj ->
                ChatCardJournal(
                    title = obj.optString("title", "随笔草稿"),
                    excerpt = obj.optString("excerpt", "")
                )
            }

            AiChatResult(
                reply = reply,
                suggestedTodo = suggestedTodo,
                suggestedJournal = suggestedJournal
            )
        }
    }
}
