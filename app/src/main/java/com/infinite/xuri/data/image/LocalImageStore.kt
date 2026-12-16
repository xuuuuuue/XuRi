package com.infinite.xuri.data.image

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 日记图片本地存储：
 * 选图/拍照得到的临时 content:// URI 复制到私有目录 filesDir/journal_images/，
 * 返回 file:// URI 供 Room / 本地持久化保存与 Coil 预览，避免临时授权失效。
 */
class LocalImageStore(context: Context) {
    private val appContext = context.applicationContext

    suspend fun persistLocal(uriString: String): String? = withContext(Dispatchers.IO) {
        val imagesDir = File(appContext.filesDir, "journal_images").apply { mkdirs() }

        // 网络地址保持原样
        if (uriString.startsWith("http://") || uriString.startsWith("https://")) {
            return@withContext uriString
        }

        // 已是私有目录内的本地文件，直接返回 file:// URI
        val existing = toFile(uriString)
        if (existing != null && existing.exists() &&
            existing.parentFile?.canonicalPath == imagesDir.canonicalPath
        ) {
            return@withContext Uri.fromFile(existing).toString()
        }

        // 复制到私有目录
        val ext = resolveExtension(uriString)
        val dest = File(imagesDir, "journal_${UUID.randomUUID()}.$ext")
        runCatching {
            val uri = Uri.parse(uriString)
            val input = appContext.contentResolver.openInputStream(uri)
                ?: (existing?.inputStream())
                ?: return@withContext null
            input.use { inp ->
                dest.outputStream().use { out -> inp.copyTo(out) }
            }
            Uri.fromFile(dest).toString()
        }.getOrNull()
    }

    private fun toFile(uriString: String): File? {
        val path = when {
            uriString.startsWith("file://") -> Uri.parse(uriString).path
            uriString.startsWith("content://") -> null
            else -> uriString
        }
        return path?.let { File(it) }
    }

    private fun resolveExtension(uriString: String): String {
        if (uriString.startsWith("content://")) {
            val mime = runCatching {
                appContext.contentResolver.getType(Uri.parse(uriString))
            }.getOrNull()
            return when (mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                else -> "jpg"
            }
        }
        val name = toFile(uriString)?.name ?: ""
        return name.substringAfterLast('.', "").takeIf { it.isNotBlank() } ?: "jpg"
    }
}
