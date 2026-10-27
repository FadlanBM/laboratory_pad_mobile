package com.example.laboratory_pad.feature.student.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.laboratory_pad.core.common.DispatcherProvider
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.di.AppContainer
import com.example.laboratory_pad.feature.student.domain.usecase.AddStudentUseCase
import com.example.laboratory_pad.feature.student.domain.usecase.DeleteStudentUseCase
import com.example.laboratory_pad.feature.student.domain.usecase.GetStudentsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StudentListViewModel(
    private val getStudentsUseCase: GetStudentsUseCase,
    private val addStudentUseCase: AddStudentUseCase,
    private val deleteStudentUseCase: DeleteStudentUseCase,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentListUiState())
    val uiState: StateFlow<StudentListUiState> = _uiState.asStateFlow()

    private val _uiEvent = Channel<StudentListUiEvent>(Channel.BUFFERED)
    val uiEvent: Flow<StudentListUiEvent> = _uiEvent.receiveAsFlow()

    init {
        observeStudents()
    }

    private fun observeStudents() {
        viewModelScope.launch {
            getStudentsUseCase()
                .flowOn(dispatchers.io)
                .catch { cause ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = cause.localizedMessage ?: "Gagal memuat data siswa"
                        )
                    }
                }
                .collect { list ->
                    _uiState.update {
                        it.copy(students = list, isLoading = false, errorMessage = null)
                    }
                }
        }
    }

    fun addStudent(nis: String, name: String, className: String) {
        viewModelScope.launch(dispatchers.io) {
            when (val result = addStudentUseCase(nis, name, className)) {
                is Resource.Success -> _uiEvent.send(
                    StudentListUiEvent.ShowMessage("Data siswa berhasil ditambahkan")
                )
                is Resource.Error -> _uiEvent.send(StudentListUiEvent.ShowMessage(result.message))
                is Resource.Loading -> Unit
            }
        }
    }

    fun deleteStudent(id: Long) {
        viewModelScope.launch(dispatchers.io) {
            when (val result = deleteStudentUseCase(id)) {
                is Resource.Success -> _uiEvent.send(
                    StudentListUiEvent.ShowMessage("Data siswa berhasil dihapus")
                )
                is Resource.Error -> _uiEvent.send(StudentListUiEvent.ShowMessage(result.message))
                is Resource.Loading -> Unit
            }
        }
    }

    class Factory(
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(StudentListViewModel::class.java)) {
                "ViewModel yang tidak didukung: ${modelClass.name}"
            }
            return StudentListViewModel(
                getStudentsUseCase = container.getStudentsUseCase,
                addStudentUseCase = container.addStudentUseCase,
                deleteStudentUseCase = container.deleteStudentUseCase,
                dispatchers = container.dispatchers
            ) as T
        }
    }
}
