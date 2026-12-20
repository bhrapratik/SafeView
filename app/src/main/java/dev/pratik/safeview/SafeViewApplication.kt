package dev.pratik.safeview

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.pratik.safeview.room.ClimateHistory
import javax.inject.Inject

@HiltAndroidApp
class SafeViewApplication : Application() {

    @Inject
    lateinit var climateHistory: ClimateHistory

    override fun onCreate() {
        super.onCreate()                 // Hilt injects the fields here
        climateHistory.start()
    }
}