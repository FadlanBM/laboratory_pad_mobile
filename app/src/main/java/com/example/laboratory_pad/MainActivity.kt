package com.example.laboratory_pad

import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.laboratory_pad.databinding.ActivityMainBinding
import com.example.laboratory_pad.feature.student.presentation.list.StudentAdapter
import com.example.laboratory_pad.feature.student.presentation.list.StudentListUiEvent
import com.example.laboratory_pad.feature.student.presentation.list.StudentListViewModel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: StudentListViewModel by viewModels {
        StudentListViewModel.Factory((application as LaboratoryPadApp).container)
    }
    private val adapter by lazy {
        StudentAdapter(onDelete = viewModel::deleteStudent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupViews()
        observeState()
    }
    private fun setupViews() {
        binding.studentsRecyclerView.adapter = adapter

        binding.addStudentButton.setOnClickListener {
            val nis = binding.nisInput.text?.toString().orEmpty()
            val name = binding.nameInput.text?.toString().orEmpty()
            val className = binding.classInput.text?.toString().orEmpty()

            if (nis.isBlank()) {
                binding.nisLayout.error = "NIS siswa wajib diisi"
                return@setOnClickListener
            }
            binding.nisLayout.error = null

            if (name.isBlank()) {
                binding.nameLayout.error = "Nama siswa wajib diisi"
                return@setOnClickListener
            }
            binding.nameLayout.error = null

            if (className.isBlank()) {
                binding.classLayout.error = "Kelas/Kelompok lab wajib diisi"
                return@setOnClickListener
            }
            binding.classLayout.error = null

            viewModel.addStudent(nis, name, className)
            binding.nisInput.text?.clear()
            binding.nameInput.text?.clear()
            binding.classInput.text?.clear()
            binding.nisInput.requestFocus()
        }
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        binding.progressBar.isVisible = state.isLoading
                        val showEmpty = !state.isLoading && state.students.isEmpty()
                        binding.emptyView.isVisible = showEmpty
                        binding.studentsRecyclerView.isVisible = !showEmpty
                        adapter.submitList(state.students)

                        if (state.errorMessage != null) {
                            Toast.makeText(this@MainActivity, state.errorMessage, Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                launch {
                    viewModel.uiEvent.collect { event ->
                        when (event) {
                            is StudentListUiEvent.ShowMessage -> {
                                Toast.makeText(this@MainActivity, event.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
    }
}
