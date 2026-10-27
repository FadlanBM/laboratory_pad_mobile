package com.example.laboratory_pad

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.laboratory_pad.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.loginRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupActions()
    }

    private fun setupActions() {
        binding.btnLogin.setOnClickListener {
            val account = binding.etAccount.text?.toString().orEmpty().trim()
            val password = binding.etPassword.text?.toString().orEmpty()

            if (account.isEmpty()) {
                binding.layoutAccount.error = "NIM, NIP, atau Email wajib diisi"
                binding.etAccount.requestFocus()
                return@setOnClickListener
            }
            binding.layoutAccount.error = null

            if (password.isEmpty()) {
                binding.layoutPassword.error = "Kata sandi wajib diisi"
                binding.etPassword.requestFocus()
                return@setOnClickListener
            }
            binding.layoutPassword.error = null

            // Berhasil login -> Navigasi ke MainActivity
            Toast.makeText(this, "Login berhasil, selamat datang!", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
        }

        binding.tvForgotPassword.setOnClickListener {
            Toast.makeText(this, "Silakan hubungi admin laboratorium untuk reset password.", Toast.LENGTH_LONG).show()
        }

        binding.tvHelpdesk.setOnClickListener {
            Toast.makeText(this, "Menghubungkan ke Helpdesk Lab Sains & Komputasi...", Toast.LENGTH_SHORT).show()
        }
    }
}
