package com.example.laboratory_pad.feature.student.data.repository

import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.LabApiRepository
import com.example.laboratory_pad.feature.student.data.datasource.local.StudentDao
import com.example.laboratory_pad.feature.student.data.datasource.local.StudentEntity
import com.example.laboratory_pad.feature.student.data.mapper.toDomain
import com.example.laboratory_pad.feature.student.domain.model.Student
import com.example.laboratory_pad.feature.student.domain.repository.StudentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class StudentRepositoryImpl(
    private val studentDao: StudentDao,
    private val labApiRepository: LabApiRepository? = null
) : StudentRepository {
    override fun observeStudents(): Flow<List<Student>> =
        studentDao.getAllStudents().map { list -> list.map(StudentEntity::toDomain) }

    override suspend fun addStudent(nis: String, name: String, className: String): Resource<Unit> {
        return try {
            val remoteRes = labApiRepository?.createStudent(nis, name, className)
            if (remoteRes is Resource.Error) {
                return remoteRes
            }
            val registeredAt = if (remoteRes is Resource.Success) {
                remoteRes.data.registeredAt
            } else {
                System.currentTimeMillis()
            }
            studentDao.insertStudent(
                StudentEntity(
                    nis = nis,
                    name = name,
                    className = className,
                    registeredAt = registeredAt
                )
            )
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Gagal menyimpan data siswa", e)
        }
    }

    override suspend fun deleteStudent(id: Long): Resource<Unit> = try {
        labApiRepository?.deleteStudent(id)
        studentDao.deleteStudentById(id)
        Resource.Success(Unit)
    } catch (e: Exception) {
        Resource.Error(e.localizedMessage ?: "Gagal menghapus data siswa", e)
    }
}
