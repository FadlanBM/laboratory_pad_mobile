package com.example.laboratory_pad.feature.student.data.mapper

import com.example.laboratory_pad.feature.student.data.datasource.local.StudentEntity
import com.example.laboratory_pad.feature.student.domain.model.Student
import org.junit.Assert.assertEquals
import org.junit.Test

class StudentMapperTest {

    @Test
    fun `StudentEntity toDomain maps fields accurately`() {
        val entity = StudentEntity(
            id = 55L,
            nis = "2024001",
            name = "Budi Santoso",
            className = "Laboratorium Kimia A",
            registeredAt = 1710000000000L
        )

        val domain = entity.toDomain()

        assertEquals(55L, domain.id)
        assertEquals("2024001", domain.nis)
        assertEquals("Budi Santoso", domain.name)
        assertEquals("Laboratorium Kimia A", domain.className)
        assertEquals(1710000000000L, domain.registeredAt)
    }

    @Test
    fun `Student toEntity maps fields accurately`() {
        val domain = Student(
            id = 88L,
            nis = "2024002",
            name = "Rina Astuti",
            className = "Laboratorium Fisika B",
            registeredAt = 1710000060000L
        )

        val entity = domain.toEntity()

        assertEquals(88L, entity.id)
        assertEquals("2024002", entity.nis)
        assertEquals("Rina Astuti", entity.name)
        assertEquals("Laboratorium Fisika B", entity.className)
        assertEquals(1710000060000L, entity.registeredAt)
    }
}
