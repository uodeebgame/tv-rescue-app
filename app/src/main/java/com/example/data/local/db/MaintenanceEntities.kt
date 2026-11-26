package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "protected_apps")
data class ProtectedAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val addedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "bloatware_backups")
data class BloatwareBackupEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val oemBrand: String,
    val previousState: String,
    val disabledAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tweak_snapshots")
data class TweakSnapshotEntity(
    @PrimaryKey val keyName: String,
    val originalValue: String,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "maintenance_benchmarks")
data class MaintenanceBenchmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val kind: String,
    val metricSummary: String,
    val beforeBytes: Long? = null,
    val afterBytes: Long? = null,
    val scorePercent: Int? = null,
    val recordedAtMillis: Long = System.currentTimeMillis(),
)
