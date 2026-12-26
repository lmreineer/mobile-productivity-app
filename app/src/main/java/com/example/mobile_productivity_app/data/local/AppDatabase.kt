package com.example.mobile_productivity_app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [TaskEntity::class], version = 1, exportSchema = true)
@TypeConverters(DateConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: open(context, "tasks.db").also { instance = it }
            }

        internal fun open(context: Context, filename: String): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, filename)
                .build()
    }
}
