package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StarredFileEntity::class,
        RecentFileEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        TransferHistoryEntity::class,
        VaultItemEntity::class,
        MediaResumeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NexFileODatabase : RoomDatabase() {
    abstract fun starredDao(): StarredDao
    abstract fun recentDao(): RecentDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun transferHistoryDao(): TransferHistoryDao
    abstract fun vaultDao(): VaultDao
    abstract fun mediaResumeDao(): MediaResumeDao

    companion object {
        @Volatile
        private var INSTANCE: NexFileODatabase? = null

        fun getInstance(context: Context): NexFileODatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexFileODatabase::class.java,
                    "nexfileo.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
