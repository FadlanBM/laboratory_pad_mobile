package com.example.laboratory_pad

import android.app.Application
import com.example.laboratory_pad.core.di.AppContainer
import com.example.laboratory_pad.core.di.DefaultAppContainer

class LaboratoryPadApp : Application() {
    val container: AppContainer by lazy {
        DefaultAppContainer(this)
    }
}
