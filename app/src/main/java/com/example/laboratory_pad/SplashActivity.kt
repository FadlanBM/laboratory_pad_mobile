package com.example.laboratory_pad

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_splash)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.splash_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val progressBar = findViewById<android.widget.ProgressBar>(R.id.splash_progress_bar)
        val loadingStatus = findViewById<android.widget.TextView>(R.id.tv_loading_status)
        progressBar.progress = 0

        lifecycleScope.launch {
            val durationMillis = 2_000L
            val frameDelayMillis = 20L
            val steps = (durationMillis / frameDelayMillis).toInt()

            repeat(steps) { step ->
                val fraction = (step + 1).toFloat() / steps
                progressBar.progress = (fraction * 100).toInt()
                loadingStatus.text = when {
                    fraction < 0.35f -> "Menyiapkan sistem inventaris..."
                    fraction < 0.70f -> "Memuat data laboratorium..."
                    fraction < 1f -> "Hampir selesai..."
                    else -> "Siap!"
                }
                delay(frameDelayMillis)
            }

            val app = application as LaboratoryPadApp
            val nextIntent = if (!app.authToken.isNullOrBlank()) {
                Intent(this@SplashActivity, MainActivity::class.java).apply {
                    app.userName?.let { putExtra(MainActivity.EXTRA_USER_NAME, it) }
                }
            } else {
                Intent(this@SplashActivity, LoginActivity::class.java)
            }
            startActivity(nextIntent)
            finish()
        }
    }
}
