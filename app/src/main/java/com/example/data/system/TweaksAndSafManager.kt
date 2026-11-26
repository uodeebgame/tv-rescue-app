package com.example.data.system

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.Settings
import com.example.data.local.db.LocalMaintenanceRepository
import com.example.data.shell.CapabilityTier
import com.example.data.shell.PrivilegedShellGateway
import com.example.domain.model.AnimationScaleOption
import com.example.domain.model.SafJunkFile
import com.example.domain.model.SafJunkKind
import com.example.domain.model.SafJunkSummary
import com.example.domain.model.SpeedUpTweaksState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TweaksAndSafManager(
    private val context: Context,
    private val privilegedShell: PrivilegedShellGateway,
    private val maintenanceRepo: LocalMaintenanceRepository,
) {

    suspend fun readTweaksState(hasSnapshotBackup: Boolean): SpeedUpTweaksState = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val w = runCatching { Settings.Global.getFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val t = runCatching { Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val a = runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val status = privilegedShell.status.value
        val canWriteDirectly = status.hasWriteSecureSettings || status.tier != CapabilityTier.TIER_0_STANDARD
        SpeedUpTweaksState(
            windowScale = w,
            transitionScale = t,
            animatorScale = a,
            hasSnapshotBackup = hasSnapshotBackup,
            canWriteSettingsDirectly = canWriteDirectly,
        )
    }

    suspend fun applyAnimationPreset(option: AnimationScaleOption): Boolean = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val curW = runCatching { Settings.Global.getFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val curT = runCatching { Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val curA = runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f) }.getOrDefault(1.0f)

        maintenanceRepo.saveTweakSnapshotIfAbsent(Settings.Global.WINDOW_ANIMATION_SCALE, curW.toString())
        maintenanceRepo.saveTweakSnapshotIfAbsent(Settings.Global.TRANSITION_ANIMATION_SCALE, curT.toString())
        maintenanceRepo.saveTweakSnapshotIfAbsent(Settings.Global.ANIMATOR_DURATION_SCALE, curA.toString())

        val valueStr = option.value.toString()
        val directOk = runCatching {
            val a = Settings.Global.putFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, option.value)
            val b = Settings.Global.putFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, option.value)
            val c = Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, option.value)
            a && b && c
        }.getOrDefault(false)
        if (directOk) return@withContext true

        val r1 = privilegedShell.putGlobalSetting("window_animation_scale", valueStr)
        val r2 = privilegedShell.putGlobalSetting("transition_animation_scale", valueStr)
        val r3 = privilegedShell.putGlobalSetting("animator_duration_scale", valueStr)
        r1.success && r2.success && r3.success
    }

    suspend fun restoreAnimationSnapshots(): Boolean = withContext(Dispatchers.IO) {
        val snapshots = maintenanceRepo.getTweakSnapshotsOnce()
        if (snapshots.isEmpty()) return@withContext false

        var anyApplied = false
        for (snap in snapshots) {
            val floatVal = snap.originalValue.toFloatOrNull() ?: 1.0f
            val directOk = runCatching {
                Settings.Global.putFloat(context.contentResolver, snap.keyName, floatVal)
            }.getOrDefault(false)
            if (directOk) {
                anyApplied = true
            } else {
                val res = privilegedShell.putGlobalSetting(snap.keyName, snap.originalValue)
                if (res.success) anyApplied = true
            }
        }
        if (anyApplied) {
            maintenanceRepo.clearTweakSnapshots()
        }
        anyApplied
    }

    /**
     * Play-safe Storage Access Framework (SAF) directory audit:
     * scans only the user-authorized document tree without MANAGE_EXTERNAL_STORAGE.
     */
    suspend fun scanSafTree(treeUri: Uri): SafJunkSummary = withContext(Dispatchers.IO) {
        val found = mutableListOf<SafJunkFile>()
        var apkCount = 0
        var tempCount = 0
        var emptyCount = 0
        var totalBytes = 0L

        fun walk(parentDocId: String, depth: Int) {
            if (depth > 4 || found.size >= 160) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
            )
            var childCounter = 0
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    childCounter++
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: docId
                    val mime = cursor.getString(2).orEmpty()
                    val size = cursor.getLong(3).coerceAtLeast(0L)
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val subBefore = found.size
                        walk(docId, depth + 1)
                        val subChildrenCount = countDirectChildren(treeUri, docId)
                        if (subChildrenCount == 0 && found.size == subBefore) {
                            emptyCount++
                            found += SafJunkFile(
                                uriString = docUri.toString(),
                                name = name,
                                kind = SafJunkKind.EMPTY_DIR,
                                sizeBytes = 0L,
                            )
                        }
                    } else {
                        val lower = name.lowercase()
                        when {
                            lower.endsWith(".apk") -> {
                                apkCount++
                                totalBytes += size
                                found += SafJunkFile(
                                    uriString = docUri.toString(),
                                    name = name,
                                    kind = SafJunkKind.APK,
                                    sizeBytes = size,
                                )
                            }
                            lower.endsWith(".tmp") || lower.endsWith(".log") || lower.endsWith(".bak") -> {
                                tempCount++
                                totalBytes += size
                                found += SafJunkFile(
                                    uriString = docUri.toString(),
                                    name = name,
                                    kind = SafJunkKind.TEMP_OR_LOG,
                                    sizeBytes = size,
                                )
                            }
                        }
                    }
                }
            }
        }

        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        walk(rootDocId, 0)

        val displayName = treeUri.lastPathSegment?.substringAfterLast(':') ?: "Selected Folder"
        SafJunkSummary(
            treeUriString = treeUri.toString(),
            treeDisplayName = displayName,
            apkCount = apkCount,
            tempOrLogCount = tempCount,
            emptyDirCount = emptyCount,
            totalReclaimableBytes = totalBytes,
            files = found.sortedByDescending { it.sizeBytes },
        )
    }

    suspend fun deleteSafFiles(files: List<SafJunkFile>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (file in files) {
            val ok = runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(file.uriString))
            }.getOrDefault(false)
            if (ok) deleted++
        }
        deleted
    }

    private fun countDirectChildren(treeUri: Uri, docId: String): Int {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        return runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null,
            )?.use { it.count } ?: -1
        }.getOrDefault(-1)
    }
}
