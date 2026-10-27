package com.example.laboratory_pad.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.laboratory_pad.feature.student.data.datasource.local.StudentDao
import com.example.laboratory_pad.feature.student.data.datasource.local.StudentEntity

@Database(entities = [StudentEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun studentDao(): StudentDao
}
