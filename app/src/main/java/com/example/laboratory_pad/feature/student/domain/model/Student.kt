package com.example.laboratory_pad.feature.student.domain.model

data class Student(
    val id: Long = 0,
    val nis: String,
    val name: String,
    val className: String,
    val registeredAt: Long
)
