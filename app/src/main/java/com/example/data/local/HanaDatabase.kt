package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatMessageEntity::class,
        MemoryItemEntity::class,
        ReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HanaDatabase : RoomDatabase() {
    abstract fun hanaDao(): HanaDao

    companion object {
        @Volatile
        private var INSTANCE: HanaDatabase? = null

        fun getInstance(context: Context): HanaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HanaDatabase::class.java,
                    "hana_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
