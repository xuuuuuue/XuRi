package com.infinite.xuri.data.repository.remote

import com.infinite.xuri.data.repository.JournalRepository
import com.infinite.xuri.model.JournalEntry
import com.infinite.xuri.network.RetrofitClient
import com.infinite.xuri.network.api.XuriApi

/**
 * 真实接口实现：调用 FastAPI /xuri/journals，并在本层完成 DTO → UI 模型 (JournalEntry) 映射。
 */
class RemoteJournalRepository(private val api: XuriApi = RetrofitClient.api) : JournalRepository {

    override suspend fun getAll(userId: String): Result<List<JournalEntry>> =
        safeCall { api.getJournals(userId).map { it.toJournalEntry() } }

    override suspend fun create(userId: String, entry: JournalEntry): Result<JournalEntry> =
        safeCall { api.createJournal(entry.toCreateRequest(userId)).toJournalEntry() }

    override suspend fun update(userId: String, entry: JournalEntry): Result<JournalEntry> =
        safeCall { api.updateJournal(entry.id, entry.toUpdateRequest()).toJournalEntry() }

    override suspend fun delete(userId: String, id: String): Result<Unit> =
        safeCall { api.deleteJournal(id); Unit }
}
