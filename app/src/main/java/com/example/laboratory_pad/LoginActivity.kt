package com.example.laboratory_pad

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.ui.applySystemBarsAndImeInsets
import com.example.laboratory_pad.databinding.ActivityLoginBinding
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private companion object {
        const val TAG = "LoginActivity"
    }

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.loginRoot.applySystemBarsAndImeInsets()

        setupActions()
    }

    private fun setupActions() {
        binding.btnLogin.setOnClickListener {
            val nisn = binding.etAccount.text?.toString().orEmpty().trim()
            val password = binding.etPassword.text?.toString().orEmpty()
            binding.layoutAccount.error = if (nisn.isEmpty()) "NISN wajib diisi" else null
            binding.layoutPassword.error = if (password.isEmpty()) "Kata sandi wajib diisi" else null
            if (nisn.isEmpty() || password.isEmpty()) return@setOnClickListener

            binding.btnLogin.isEnabled = false
            val app = application as LaboratoryPadApp
            Log.d(TAG, "Attempting login for nisn=$nisn")
            lifecycleScope.launch {
                val result = app.container.labApiRepository.login(nisn, password)
                binding.btnLogin.isEnabled = true
                when (result) {
                    is Resource.Success -> {
                        val (user, token) = result.data
                        Log.i(TAG, "Login succeeded for nama=${user.nama}, role=${user.role}")
                        app.authToken = token
                        app.userName = user.nama
                        startActivity(
                            Intent(this@LoginActivity, MainActivity::class.java)
                                .putExtra(MainActivity.EXTRA_USER_NAME, user.nama)
                        )
                        finish()
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Login error: ${result.message}", result.cause)
                        Toast.makeText(this@LoginActivity, result.message, Toast.LENGTH_LONG).show()
                    }
                    is Resource.Loading -> Unit
                }
            }
        }

        binding.tvForgotPassword.setOnClickListener {
            Toast.makeText(this, "Silakan hubungi admin laboratorium untuk reset password.", Toast.LENGTH_LONG).show()
        }
    }
}
