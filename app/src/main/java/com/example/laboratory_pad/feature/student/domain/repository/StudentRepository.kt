package com.example.laboratory_pad.feature.student.domain.repository

import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.feature.student.domain.model.Student
import kotlinx.coroutines.flow.Flow

interface StudentRepository {
    fun observeStudents(): Flow<List<Student>>
    suspend fun addStudent(nis: String, name: String, className: String): Resource<Unit>
    suspend fun deleteStudent(id: Long): Resource<Unit>
}
