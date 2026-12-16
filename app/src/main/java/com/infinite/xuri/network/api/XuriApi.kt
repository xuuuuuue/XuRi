package com.infinite.xuri.network.api

import com.infinite.xuri.network.dto.ChatMessageDto
import com.infinite.xuri.network.dto.ChatRequestDto
import com.infinite.xuri.network.dto.ChatResponseDto
import com.infinite.xuri.network.dto.ChatSessionDto
import com.infinite.xuri.network.dto.DeleteResponseDto
import com.infinite.xuri.network.dto.HealthResponseDto
import com.infinite.xuri.network.dto.JournalCreateRequest
import com.infinite.xuri.network.dto.JournalResponseDto
import com.infinite.xuri.network.dto.JournalUpdateRequest
import com.infinite.xuri.network.dto.TodoCreateRequest
import com.infinite.xuri.network.dto.TodoResponseDto
import com.infinite.xuri.network.dto.TodoUpdateRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * 序日后端 (FastAPI) 的 Retrofit 接口定义。
 * 与后端 main.py 注册的路由一一对应：/xuri/todos、/xuri/journals、/xuri/chat、/xuri/health。
 */
interface XuriApi {

    @GET("xuri/health")
    suspend fun health(): HealthResponseDto

    // —— 待办 ——
    @GET("xuri/todos/{userId}")
    suspend fun getTodos(@Path("userId") userId: String): List<TodoResponseDto>

    @POST("xuri/todos")
    suspend fun createTodo(@Body body: TodoCreateRequest): TodoResponseDto

    @PUT("xuri/todos/{todoId}")
    suspend fun updateTodo(@Path("todoId") todoId: String, @Body body: TodoUpdateRequest): TodoResponseDto

    @DELETE("xuri/todos/{todoId}")
    suspend fun deleteTodo(@Path("todoId") todoId: String): DeleteResponseDto

    // —— 日记 ——
    @GET("xuri/journals/{userId}")
    suspend fun getJournals(@Path("userId") userId: String): List<JournalResponseDto>

    @POST("xuri/journals")
    suspend fun createJournal(@Body body: JournalCreateRequest): JournalResponseDto

    @PUT("xuri/journals/{journalId}")
    suspend fun updateJournal(@Path("journalId") journalId: String, @Body body: JournalUpdateRequest): JournalResponseDto

    @DELETE("xuri/journals/{journalId}")
    suspend fun deleteJournal(@Path("journalId") journalId: String): DeleteResponseDto

    // —— AI 对话（统一走规范路径 /xuri/chat；后端 /api/chat 别名保留不动）——
    @POST("xuri/chat")
    suspend fun chat(@Body body: ChatRequestDto): ChatResponseDto

    // —— 聊天会话（后端持久化，Android 以后端为准）——
    @GET("xuri/chat/sessions/{userId}")
    suspend fun getChatSessions(@Path("userId") userId: String): List<ChatSessionDto>

    @GET("xuri/chat/sessions/{sessionId}/messages")
    suspend fun getChatMessages(@Path("sessionId") sessionId: String): List<ChatMessageDto>

    @DELETE("xuri/chat/sessions/{sessionId}")
    suspend fun deleteChatSession(@Path("sessionId") sessionId: String): DeleteResponseDto
}
