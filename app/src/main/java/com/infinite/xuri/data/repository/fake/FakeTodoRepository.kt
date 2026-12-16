package com.infinite.xuri.data.repository.fake

import com.infinite.xuri.data.InitialData
import com.infinite.xuri.data.repository.TodoRepository
import com.infinite.xuri.model.TodoItem

/**
 * 假数据实现：create/update 原样返回传入对象，由 ViewModel 继续承担内存列表与本地持久化，
 * 与改动前行为完全一致（保留 InitialData.INITIAL_TODOS 假数据）。
 */
class FakeTodoRepository : TodoRepository {
    override suspend fun getAll(userId: String): Result<List<TodoItem>> =
        Result.success(InitialData.INITIAL_TODOS)

    override suspend fun create(userId: String, item: TodoItem): Result<TodoItem> =
        Result.success(item)

    override suspend fun update(userId: String, item: TodoItem): Result<TodoItem> =
        Result.success(item)

    override suspend fun delete(userId: String, id: String): Result<Unit> =
        Result.success(Unit)
}
