package com.infinite.xuri.data.repository.fake

import com.infinite.xuri.data.InitialData
import com.infinite.xuri.data.repository.JournalRepository
import com.infinite.xuri.model.JournalEntry

/**
 * 假数据实现：create/update 原样返回传入对象，由 ViewModel 继续承担内存列表与本地持久化，
 * 与改动前行为完全一致（保留 InitialData.INITIAL_JOURNALS 假数据）。
 */
class FakeJournalRepository : JournalRepository {
    override suspend fun getAll(userId: String): Result<List<JournalEntry>> =
        Result.success(InitialData.INITIAL_JOURNALS)

    override suspend fun create(userId: String, entry: JournalEntry): Result<JournalEntry> =
        Result.success(entry)

    override suspend fun update(userId: String, entry: JournalEntry): Result<JournalEntry> =
        Result.success(entry)

    override suspend fun delete(userId: String, id: String): Result<Unit> =
        Result.success(Unit)
}
