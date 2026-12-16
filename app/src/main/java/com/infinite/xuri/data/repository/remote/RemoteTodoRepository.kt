package com.infinite.xuri.data.repository.remote

import com.infinite.xuri.data.repository.TodoRepository
import com.infinite.xuri.model.TodoItem
import com.infinite.xuri.network.RetrofitClient
import com.infinite.xuri.network.api.XuriApi

/**
 * 真实接口实现：调用 FastAPI /xuri/todos，并在本层完成 DTO → UI 模型 (TodoItem) 映射。
 */
class RemoteTodoRepository(private val api: XuriApi = RetrofitClient.api) : TodoRepository {

    override suspend fun getAll(userId: String): Result<List<TodoItem>> =
        safeCall { api.getTodos(userId).map { it.toTodoItem() } }

    override suspend fun create(userId: String, item: TodoItem): Result<TodoItem> =
        safeCall { api.createTodo(item.toCreateRequest(userId)).toTodoItem() }

    override suspend fun update(userId: String, item: TodoItem): Result<TodoItem> =
        safeCall { api.updateTodo(item.id, item.toUpdateRequest()).toTodoItem() }

    override suspend fun delete(userId: String, id: String): Result<Unit> =
        safeCall { api.deleteTodo(id); Unit }
}
