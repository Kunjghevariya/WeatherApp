package com.example.ads

import android.app.Application
import com.example.BuildConfig

class WeatherFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AdDiagnosticStore.markProcessCreated()
        AdDiagnosticStore.initSession(this)
        AdDiagnosticStore.recordStartupEvent(
            "WF_ADS",
            "app_process_created version=${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) qa=${BuildConfig.QA_BUILD_ID}"
        )
    }
}
