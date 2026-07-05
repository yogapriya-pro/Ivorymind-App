package com.example.parentmode.migrations

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.parentmode.converters.ApUsageConverters
import com.example.parentmode.dao.ApUsageDao
import com.example.parentmode.models.ApUsage

@Database(
    entities = [ApUsage::class],
    version = 1,
    exportSchema = true
)

@TypeConverters(ApUsageConverters::class)
abstract class ApUsageDatabase: RoomDatabase() {


    abstract fun appUsageDao(): ApUsageDao

    companion object {

        @Volatile
        private var INSTANCE: ApUsageDatabase? = null

        fun getDatabase(context: Context): ApUsageDatabase {
            // if the INSTANCE is not null, then return it,
            // if it is, then create the database
            if (INSTANCE == null) {
                synchronized(this) {
                    // Pass the database to the INSTANCE
                    INSTANCE = buildDatabase(context)
                }
            }
            // Return database.
            return INSTANCE!!
        }

        private fun buildDatabase(context: Context): ApUsageDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ApUsageDatabase::class.java,
                "app_usage_database"
            )
                .build()
        }
    }
}
