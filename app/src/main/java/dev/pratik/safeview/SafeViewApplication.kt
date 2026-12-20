package dev.pratik.safeview

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.pratik.safeview.room.ClimateAlerts
import dev.pratik.safeview.room.ClimateHistory
import javax.inject.Inject

@HiltAndroidApp
class SafeViewApplication : Application() {
    @Inject lateinit var climateHistory: ClimateHistory
    @Inject lateinit var climateAlerts: ClimateAlerts

    override fun onCreate() {
        super.onCreate()
        climateHistory.start()
        climateAlerts.start()
    }
}