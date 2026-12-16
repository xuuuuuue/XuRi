package com.infinite.xuri.data.repository

import com.infinite.xuri.model.JournalEntry

/**
 * 日记数据源抽象。假数据与真实接口共用同一套 UI 模型 JournalEntry，
 * 由 FakeJournalRepository / RemoteJournalRepository 双实现，按 BuildConfig.USE_MOCK_DATA 切换。
 */
interface JournalRepository {
    suspend fun getAll(userId: String): Result<List<JournalEntry>>
    suspend fun create(userId: String, entry: JournalEntry): Result<JournalEntry>
    suspend fun update(userId: String, entry: JournalEntry): Result<JournalEntry>
    suspend fun delete(userId: String, id: String): Result<Unit>
}
