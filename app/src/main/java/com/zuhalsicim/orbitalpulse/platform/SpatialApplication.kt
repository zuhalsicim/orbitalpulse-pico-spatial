package com.zuhalsicim.orbitalpulse.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.zuhalsicim.orbitalpulse.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
