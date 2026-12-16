package com.infinite.xuri.data.repository.remote

import kotlinx.coroutines.CancellationException

/**
 * 将 suspend 调用包装为 Result，吞掉普通异常但保留协程取消信号。
 * 这样 Retrofit 的 IOException / HttpException 都会落到 Result.failure 由 ViewModel 处理。
 */
suspend fun <T> safeCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
