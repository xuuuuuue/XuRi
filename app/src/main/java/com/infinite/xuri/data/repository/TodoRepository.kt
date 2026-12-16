package com.infinite.xuri.data.repository

import com.infinite.xuri.model.TodoItem

/**
 * 待办数据源抽象。假数据与真实接口共用同一套 UI 模型 TodoItem，
 * 由 FakeTodoRepository / RemoteTodoRepository 双实现，按 BuildConfig.USE_MOCK_DATA 切换。
 */
interface TodoRepository {
    suspend fun getAll(userId: String): Result<List<TodoItem>>
    suspend fun create(userId: String, item: TodoItem): Result<TodoItem>
    suspend fun update(userId: String, item: TodoItem): Result<TodoItem>
    suspend fun delete(userId: String, id: String): Result<Unit>
}
