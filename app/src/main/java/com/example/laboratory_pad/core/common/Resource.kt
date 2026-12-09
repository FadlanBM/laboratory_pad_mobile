package com.example.laboratory_pad.core.common

/**
 * Pembungkus status hasil operasi asinkron (sukses, gagal dengan pesan error, atau sedang memuat).
 */
sealed interface Resource<out T> {
    data class Success<out T>(val data: T) : Resource<T>
    data class Error(val message: String, val cause: Throwable? = null) : Resource<Nothing>
    data object Loading : Resource<Nothing>
}
