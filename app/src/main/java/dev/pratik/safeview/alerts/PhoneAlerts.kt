package dev.pratik.safeview.alerts

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Phone-side alert outputs. One instance per Machine screen (unscoped) → released in onCleared. */
class PhoneAlerts @Inject constructor(@ApplicationContext context: Context) {

    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        else
            @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)

    // STREAM_ALARM: uses the alarm volume, plays even when media is muted
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_ALARM, 100)
    } catch (e: RuntimeException) {          // audio system can refuse (rare) → vibration still works
        Log.w("PhoneAlerts", "No ToneGenerator", e)
        null
    }

    /** One short buzz + beep (entering YELLOW). */
    fun warningPulse() {
        vibrator.vibrate(VibrationEffect.createOneShot(150, VibrationEffect.DEFAULT_AMPLITUDE))
        tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
    }

    /** Repeating vibration pattern: 400 ms on, 200 ms off, forever (repeat index 0). */
    fun alarmVibrationOn() {
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200), 0))
    }

    /** Continuous alarm tone until stopped. */
    fun alarmSoundOn() {
        tone?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK)
    }

    fun soundOff() { tone?.stopTone() }

    fun stopAll() {
        vibrator.cancel()
        tone?.stopTone()
    }

    fun release() {
        stopAll()
        tone?.release()
    }
}