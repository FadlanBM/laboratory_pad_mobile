package com.example.laboratory_pad.core.di

import android.content.Context
import com.example.laboratory_pad.core.common.DispatcherProvider
import com.example.laboratory_pad.core.common.StandardDispatcherProvider
import com.example.laboratory_pad.core.network.ApiClient
import com.example.laboratory_pad.core.network.LabApiRepository
import com.example.laboratory_pad.core.network.LocalCartStore

/**
 * Kontainer dependensi utama aplikasi untuk menyediakan dispatcher, client API, penyimpanan keranjang lokal, dan repository.
 */
interface AppContainer {
    val dispatchers: DispatcherProvider
    val apiClient: ApiClient
    val localCartStore: LocalCartStore
    val labApiRepository: LabApiRepository
}

/**
 * Implementasi default [AppContainer] yang menginisialisasi dependensi aplikasi secara lazy.
 */
class DefaultAppContainer(
    private val context: Context,
    private val tokenProvider: () -> String? = { null },
    private val userNameProvider: () -> String? = { null }
) : AppContainer {
    override val dispatchers: DispatcherProvider by lazy {
        StandardDispatcherProvider()
    }

    override val apiClient: ApiClient by lazy {
        ApiClient(tokenProvider = tokenProvider)
    }

    override val localCartStore: LocalCartStore by lazy {
        LocalCartStore(context, tokenProvider)
    }

    override val labApiRepository: LabApiRepository by lazy {
        LabApiRepository(apiClient, dispatchers, localCartStore, userNameProvider)
    }
}
