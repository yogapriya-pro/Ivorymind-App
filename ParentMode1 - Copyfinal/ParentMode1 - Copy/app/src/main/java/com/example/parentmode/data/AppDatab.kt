package com.example.parentmode.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.parentmode.dao.AppUsageDao
import com.example.parentmode.models.AppUsageEntity

@Database(entities = [AppUsageEntity::class], version = 1)
abstract class AppDatab : RoomDatabase() {

    abstract fun appUsageDao(): AppUsageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatab? = null

        fun getDatabase(context: Context): AppDatab {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatab::class.java,
                    "usage_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}