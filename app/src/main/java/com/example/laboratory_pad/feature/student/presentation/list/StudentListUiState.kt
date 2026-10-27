package com.example.laboratory_pad.feature.student.presentation.list

import com.example.laboratory_pad.feature.student.domain.model.Student

data class StudentListUiState(
    val students: List<Student> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

sealed interface StudentListUiEvent {
    data class ShowMessage(val message: String) : StudentListUiEvent
}
