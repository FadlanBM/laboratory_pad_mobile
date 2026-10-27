package com.example.laboratory_pad.core.di

import android.content.Context
import androidx.room.Room
import com.example.laboratory_pad.core.common.DispatcherProvider
import com.example.laboratory_pad.core.common.StandardDispatcherProvider
import com.example.laboratory_pad.core.database.AppDatabase
import com.example.laboratory_pad.feature.student.data.datasource.local.StudentDao
import com.example.laboratory_pad.feature.student.data.repository.StudentRepositoryImpl
import com.example.laboratory_pad.feature.student.domain.repository.StudentRepository
import com.example.laboratory_pad.feature.student.domain.usecase.AddStudentUseCase
import com.example.laboratory_pad.feature.student.domain.usecase.DeleteStudentUseCase
import com.example.laboratory_pad.feature.student.domain.usecase.GetStudentsUseCase

interface AppContainer {
    val dispatchers: DispatcherProvider
    val database: AppDatabase
    val studentDao: StudentDao
    val studentRepository: StudentRepository
    val getStudentsUseCase: GetStudentsUseCase
    val addStudentUseCase: AddStudentUseCase
    val deleteStudentUseCase: DeleteStudentUseCase
}

class DefaultAppContainer(private val context: Context) : AppContainer {
    override val dispatchers: DispatcherProvider by lazy {
        StandardDispatcherProvider()
    }

    override val database: AppDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "laboratory_pad.db"
        ).build()
    }

    override val studentDao: StudentDao by lazy {
        database.studentDao()
    }

    override val studentRepository: StudentRepository by lazy {
        StudentRepositoryImpl(studentDao)
    }

    override val getStudentsUseCase: GetStudentsUseCase by lazy {
        GetStudentsUseCase(studentRepository)
    }

    override val addStudentUseCase: AddStudentUseCase by lazy {
        AddStudentUseCase(studentRepository)
    }

    override val deleteStudentUseCase: DeleteStudentUseCase by lazy {
        DeleteStudentUseCase(studentRepository)
    }
}
