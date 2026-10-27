package com.example.laboratory_pad.feature.student.domain.usecase

import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.feature.student.domain.model.Student
import com.example.laboratory_pad.feature.student.domain.repository.StudentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddStudentUseCaseTest {

    private class FakeStudentRepository : StudentRepository {
        val registeredStudents = mutableListOf<Triple<String, String, String>>()

        override fun observeStudents(): Flow<List<Student>> = flowOf(emptyList())

        override suspend fun addStudent(nis: String, name: String, className: String): Resource<Unit> {
            registeredStudents.add(Triple(nis, name, className))
            return Resource.Success(Unit)
        }

        override suspend fun deleteStudent(id: Long): Resource<Unit> = Resource.Success(Unit)
    }

    @Test
    fun `invoke with blank NIS returns Error without calling repository`() = runTest {
        val fakeRepo = FakeStudentRepository()
        val useCase = AddStudentUseCase(fakeRepo)

        val result = useCase("   ", "Ahmad Dahlan", "XII-RPL-1")

        assertTrue(result is Resource.Error)
        assertEquals("NIS/NIM siswa wajib diisi", (result as Resource.Error).message)
        assertEquals(0, fakeRepo.registeredStudents.size)
    }

    @Test
    fun `invoke with blank Name returns Error without calling repository`() = runTest {
        val fakeRepo = FakeStudentRepository()
        val useCase = AddStudentUseCase(fakeRepo)

        val result = useCase("12345", "   ", "XII-RPL-1")

        assertTrue(result is Resource.Error)
        assertEquals("Nama siswa wajib diisi", (result as Resource.Error).message)
        assertEquals(0, fakeRepo.registeredStudents.size)
    }

    @Test
    fun `invoke with blank Class returns Error without calling repository`() = runTest {
        val fakeRepo = FakeStudentRepository()
        val useCase = AddStudentUseCase(fakeRepo)

        val result = useCase("12345", "Ahmad Dahlan", "   ")

        assertTrue(result is Resource.Error)
        assertEquals("Kelas/Kelompok wajib diisi", (result as Resource.Error).message)
        assertEquals(0, fakeRepo.registeredStudents.size)
    }

    @Test
    fun `invoke with valid fields trims input and delegates to repository`() = runTest {
        val fakeRepo = FakeStudentRepository()
        val useCase = AddStudentUseCase(fakeRepo)

        val result = useCase("  109283  ", "  Siti Fatimah  ", "  XII-TKJ-2  ")

        assertTrue(result is Resource.Success)
        assertEquals(1, fakeRepo.registeredStudents.size)
        assertEquals("109283", fakeRepo.registeredStudents[0].first)
        assertEquals("Siti Fatimah", fakeRepo.registeredStudents[0].second)
        assertEquals("XII-TKJ-2", fakeRepo.registeredStudents[0].third)
    }
}
