package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class, ScriptLineEntity::class, TakeEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VocalisDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun scriptLineDao(): ScriptLineDao
    abstract fun takeDao(): TakeDao

    companion object {
        @Volatile
        private var INSTANCE: VocalisDatabase? = null

        fun getInstance(context: Context): VocalisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VocalisDatabase::class.java,
                    "vocalis_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
