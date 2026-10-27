package com.example.laboratory_pad.feature.student.domain.usecase

import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.feature.student.domain.repository.StudentRepository

class AddStudentUseCase(
    private val repository: StudentRepository
) {
    suspend operator fun invoke(nis: String, name: String, className: String): Resource<Unit> {
        val trimmedNis = nis.trim()
        val trimmedName = name.trim()
        val trimmedClass = className.trim()

        if (trimmedNis.isBlank()) return Resource.Error("NIS/NIM siswa wajib diisi")
        if (trimmedName.isBlank()) return Resource.Error("Nama siswa wajib diisi")
        if (trimmedClass.isBlank()) return Resource.Error("Kelas/Kelompok wajib diisi")

        return repository.addStudent(trimmedNis, trimmedName, trimmedClass)
    }
}

class DeleteStudentUseCase(
    private val repository: StudentRepository
) {
    suspend operator fun invoke(id: Long): Resource<Unit> = repository.deleteStudent(id)
}
