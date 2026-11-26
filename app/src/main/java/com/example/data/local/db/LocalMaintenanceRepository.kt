package com.example.data.local.db

import kotlinx.coroutines.flow.Flow

class LocalMaintenanceRepository(private val database: TvRescueDatabase) {

    private val protectedAppDao = database.protectedAppDao()
    private val bloatwareBackupDao = database.bloatwareBackupDao()
    private val tweakSnapshotDao = database.tweakSnapshotDao()
    private val benchmarkDao = database.maintenanceBenchmarkDao()

    val protectedAppsFlow: Flow<List<ProtectedAppEntity>> = protectedAppDao.observeAll()
    val bloatwareBackupsFlow: Flow<List<BloatwareBackupEntity>> = bloatwareBackupDao.observeAll()
    val tweakSnapshotsFlow: Flow<List<TweakSnapshotEntity>> = tweakSnapshotDao.observeAll()
    val benchmarksFlow: Flow<List<MaintenanceBenchmarkEntity>> = benchmarkDao.observeRecent()

    suspend fun setAppProtected(packageName: String, label: String, protect: Boolean) {
        if (protect) {
            protectedAppDao.upsert(ProtectedAppEntity(packageName = packageName, label = label))
        } else {
            protectedAppDao.deleteByPackage(packageName)
        }
    }

    suspend fun saveBloatwareBackup(
        packageName: String,
        label: String,
        oemBrand: String,
        previousState: String = "enabled",
    ) {
        bloatwareBackupDao.upsert(
            BloatwareBackupEntity(
                packageName = packageName,
                label = label,
                oemBrand = oemBrand,
                previousState = previousState,
            )
        )
    }

    suspend fun getBloatwareBackupsOnce(): List<BloatwareBackupEntity> = bloatwareBackupDao.getAllOnce()

    suspend fun removeBloatwareBackup(packageName: String) {
        bloatwareBackupDao.deleteByPackage(packageName)
    }

    suspend fun clearBloatwareBackups() {
        bloatwareBackupDao.clearAll()
    }

    suspend fun saveTweakSnapshotIfAbsent(keyName: String, originalValue: String) {
        if (tweakSnapshotDao.getByKey(keyName) == null) {
            tweakSnapshotDao.upsert(
                TweakSnapshotEntity(keyName = keyName, originalValue = originalValue)
            )
        }
    }

    suspend fun getTweakSnapshotsOnce(): List<TweakSnapshotEntity> = tweakSnapshotDao.getAllOnce()

    suspend fun clearTweakSnapshots() {
        tweakSnapshotDao.clearAll()
    }

    suspend fun recordBenchmark(
        kind: String,
        metricSummary: String,
        beforeBytes: Long? = null,
        afterBytes: Long? = null,
        scorePercent: Int? = null,
    ) {
        benchmarkDao.insert(
            MaintenanceBenchmarkEntity(
                kind = kind,
                metricSummary = metricSummary,
                beforeBytes = beforeBytes,
                afterBytes = afterBytes,
                scorePercent = scorePercent,
            )
        )
    }
}
