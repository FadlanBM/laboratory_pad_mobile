package com.example.laboratory_pad

import android.app.Application
import android.content.Context
import com.example.laboratory_pad.core.di.AppContainer
import com.example.laboratory_pad.core.di.DefaultAppContainer

class LaboratoryPadApp : Application() {

    private val sessionPrefs by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var authToken: String?
        get() = sessionPrefs.getString(KEY_AUTH_TOKEN, null)?.takeIf { it.isNotBlank() }
        set(value) {
            sessionPrefs.edit().apply {
                if (value.isNullOrBlank()) {
                    remove(KEY_AUTH_TOKEN)
                } else {
                    putString(KEY_AUTH_TOKEN, value)
                }
            }.apply()
        }

    var userName: String?
        get() = sessionPrefs.getString(KEY_USER_NAME, null)?.takeIf { it.isNotBlank() }
        set(value) {
            sessionPrefs.edit().apply {
                if (value.isNullOrBlank()) {
                    remove(KEY_USER_NAME)
                } else {
                    putString(KEY_USER_NAME, value)
                }
            }.apply()
        }

    fun clearSession() {
        localCartStoreOrNull()?.clearCart()
        sessionPrefs.edit()
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_USER_NAME)
            .apply()
    }

    private fun localCartStoreOrNull() = runCatching { container.localCartStore }.getOrNull()

    val container: AppContainer by lazy {
        DefaultAppContainer(
            context = this,
            tokenProvider = { authToken },
            userNameProvider = { userName }
        )
    }

    private companion object {
        const val PREFS_NAME = "laboratory_pad_session"
        const val KEY_AUTH_TOKEN = "auth_token"
        const val KEY_USER_NAME = "user_name"
    }
}
