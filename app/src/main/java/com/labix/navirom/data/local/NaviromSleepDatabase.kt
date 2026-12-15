package com.labix.navirom.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Sleep and sticker data live in their own database so the bedtime log can be kept off
 * Android backup and device transfer without touching the existing music database.
 */
@Database(
    entities = [
        NfcStickerEntity::class,
        SleepTriggerEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NaviromSleepDatabase : RoomDatabase() {
    abstract fun nfcStickerDao(): NfcStickerDao
    abstract fun sleepTriggerEventDao(): SleepTriggerEventDao

    companion object {
        const val DATABASE_NAME = "navirom_sleep.db"

        @Volatile
        private var INSTANCE: NaviromSleepDatabase? = null

        fun getDatabase(context: Context): NaviromSleepDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NaviromSleepDatabase::class.java,
                    DATABASE_NAME
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
