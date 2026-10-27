package com.example.laboratory_pad.feature.student.data.datasource.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nis: String,
    val name: String,
    val className: String,
    val registeredAt: Long
)
