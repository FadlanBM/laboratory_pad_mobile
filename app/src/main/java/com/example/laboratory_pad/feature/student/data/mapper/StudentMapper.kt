package com.example.laboratory_pad.feature.student.data.mapper

import com.example.laboratory_pad.feature.student.data.datasource.local.StudentEntity
import com.example.laboratory_pad.feature.student.domain.model.Student

fun StudentEntity.toDomain(): Student = Student(
    id = id,
    nis = nis,
    name = name,
    className = className,
    registeredAt = registeredAt
)

fun Student.toEntity(): StudentEntity = StudentEntity(
    id = id,
    nis = nis,
    name = name,
    className = className,
    registeredAt = registeredAt
)
