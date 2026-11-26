package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProtectedAppEntity::class,
        BloatwareBackupEntity::class,
        TweakSnapshotEntity::class,
        MaintenanceBenchmarkEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TvRescueDatabase : RoomDatabase() {
    abstract fun protectedAppDao(): ProtectedAppDao
    abstract fun bloatwareBackupDao(): BloatwareBackupDao
    abstract fun tweakSnapshotDao(): TweakSnapshotDao
    abstract fun maintenanceBenchmarkDao(): MaintenanceBenchmarkDao

    companion object {
        @Volatile
        private var instance: TvRescueDatabase? = null

        fun getInstance(context: Context): TvRescueDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TvRescueDatabase::class.java,
                    "tv_rescue_maintenance.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
