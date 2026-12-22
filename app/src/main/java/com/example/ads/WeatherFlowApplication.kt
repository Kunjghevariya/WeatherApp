package com.example.ads

import android.app.Application
import java.io.File

class WeatherFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AdConfig.validateProductionConfig()
        // Remove only the retired QA report on upgrade, preserving rewards and user settings.
        val oldReport = File(dataDir, "shared_prefs/wf_ad_diag_session.xml")
        if (oldReport.exists()) deleteSharedPreferences("wf_ad_diag_session")
    }
}
