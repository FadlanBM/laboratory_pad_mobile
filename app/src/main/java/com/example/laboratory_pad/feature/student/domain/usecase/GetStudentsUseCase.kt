package com.example.laboratory_pad.feature.student.domain.usecase

import com.example.laboratory_pad.feature.student.domain.model.Student
import com.example.laboratory_pad.feature.student.domain.repository.StudentRepository
import kotlinx.coroutines.flow.Flow

class GetStudentsUseCase(
    private val repository: StudentRepository
) {
    operator fun invoke(): Flow<List<Student>> = repository.observeStudents()
}
