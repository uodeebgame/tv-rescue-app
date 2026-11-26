package com.example.data.system

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class OwnCacheMeasurement(
    val totalBytes: Long,
    val fileCount: Int,
)

data class OwnCacheResult(
    val beforeBytes: Long,
    val deletedBytes: Long,
    val failures: Int,
    val filesScanned: Int = 0,
    val filesDeleted: Int = 0,
)

data class CacheCleanProgress(
    val currentPath: String,
    val filesScanned: Int,
    val filesDeleted: Int,
    val bytesDeleted: Long,
)

class OwnCacheCleaner(private val context: Context) {

    suspend fun measureCache(): OwnCacheMeasurement = withContext(Dispatchers.IO) {
        var totalBytes = 0L
        var fileCount = 0
        cacheRoots().forEach { root ->
            if (root.exists()) {
                root.walkTopDown().forEach { file ->
                    if (file.isFile) {
                        totalBytes += file.length()
                        fileCount++
                    }
                }
            }
        }
        OwnCacheMeasurement(totalBytes = totalBytes, fileCount = fileCount)
    }

    suspend fun measureCacheBytes(): Long = measureCache().totalBytes

    suspend fun clear(
        onProgress: ((CacheCleanProgress) -> Unit)? = null,
    ): OwnCacheResult = withContext(Dispatchers.IO) {
        val before = measureCache()
        var deletedBytes = 0L
        var filesDeleted = 0
        var failures = 0
        var scannedSoFar = 0

        cacheRoots().forEach { root ->
            if (root.exists()) {
                onProgress?.invoke(
                    CacheCleanProgress(
                        currentPath = root.name,
                        filesScanned = scannedSoFar,
                        filesDeleted = filesDeleted,
                        bytesDeleted = deletedBytes,
                    )
                )
                root.walkBottomUp().forEach { file ->
                    if (file != root && file.exists()) {
                        val isFile = file.isFile
                        val size = if (isFile) file.length() else 0L
                        if (isFile) scannedSoFar++
                        if (file.delete()) {
                            if (isFile) {
                                deletedBytes += size
                                filesDeleted++
                            }
                        } else {
                            failures++
                        }
                        if (isFile) {
                            onProgress?.invoke(
                                CacheCleanProgress(
                                    currentPath = "${root.name}/${file.name}",
                                    filesScanned = scannedSoFar,
                                    filesDeleted = filesDeleted,
                                    bytesDeleted = deletedBytes,
                                )
                            )
                        }
                    }
                }
            }
        }

        OwnCacheResult(
            beforeBytes = before.totalBytes,
            deletedBytes = deletedBytes,
            failures = failures,
            filesScanned = before.fileCount,
            filesDeleted = filesDeleted,
        )
    }

    private fun cacheRoots(): List<File> =
        listOfNotNull(
            context.cacheDir,
            context.externalCacheDir,
            context.codeCacheDir,
        ).distinctBy { it.absolutePath }
}
