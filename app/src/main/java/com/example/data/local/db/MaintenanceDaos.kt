package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProtectedAppDao {
    @Query("SELECT * FROM protected_apps ORDER BY label ASC")
    fun observeAll(): Flow<List<ProtectedAppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProtectedAppEntity)

    @Query("DELETE FROM protected_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}

@Dao
interface BloatwareBackupDao {
    @Query("SELECT * FROM bloatware_backups ORDER BY disabledAtMillis DESC")
    fun observeAll(): Flow<List<BloatwareBackupEntity>>

    @Query("SELECT * FROM bloatware_backups")
    suspend fun getAllOnce(): List<BloatwareBackupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BloatwareBackupEntity)

    @Query("DELETE FROM bloatware_backups WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM bloatware_backups")
    suspend fun clearAll()
}

@Dao
interface TweakSnapshotDao {
    @Query("SELECT * FROM tweak_snapshots")
    fun observeAll(): Flow<List<TweakSnapshotEntity>>

    @Query("SELECT * FROM tweak_snapshots")
    suspend fun getAllOnce(): List<TweakSnapshotEntity>

    @Query("SELECT * FROM tweak_snapshots WHERE keyName = :keyName LIMIT 1")
    suspend fun getByKey(keyName: String): TweakSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TweakSnapshotEntity)

    @Query("DELETE FROM tweak_snapshots WHERE keyName = :keyName")
    suspend fun deleteByKey(keyName: String)

    @Query("DELETE FROM tweak_snapshots")
    suspend fun clearAll()
}

@Dao
interface MaintenanceBenchmarkDao {
    @Query("SELECT * FROM maintenance_benchmarks ORDER BY recordedAtMillis DESC LIMIT 30")
    fun observeRecent(): Flow<List<MaintenanceBenchmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MaintenanceBenchmarkEntity)

    @Query("DELETE FROM maintenance_benchmarks")
    suspend fun clearAll()
}
