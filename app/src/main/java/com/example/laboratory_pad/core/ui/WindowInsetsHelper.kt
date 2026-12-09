package com.example.laboratory_pad.core.ui

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Menerapkan padding otomatis pada [View] agar konten tidak tertutup oleh system bars maupun keyboard (IME).
 */
fun View.applySystemBarsAndImeInsets() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        v.setPadding(
            systemBars.left,
            systemBars.top,
            systemBars.right,
            maxOf(systemBars.bottom, ime.bottom)
        )
        insets
    }
}
