package com.example.laboratory_pad.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Penyedia [CoroutineDispatcher] untuk memisahkan eksekusi thread UI, IO, dan komputasi.
 */
interface DispatcherProvider {
    val main: CoroutineDispatcher
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

/**
 * Implementasi standar [DispatcherProvider] menggunakan [Dispatchers] bawaan Kotlin Coroutines.
 */
class StandardDispatcherProvider : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
