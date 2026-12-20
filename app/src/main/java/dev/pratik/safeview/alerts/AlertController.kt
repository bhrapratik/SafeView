package dev.pratik.safeview.alerts

import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Applies an alert level to all outputs (phone + Arduino buzzer).
 * Called ONLY when the level or mute changes (distinctUntilChanged upstream).
 */
class AlertController @Inject constructor(
    private val phone: PhoneAlerts,
    private val sensors: SensorRepository,
    @ApplicationScope private val scope: CoroutineScope
) {
    fun apply(level: AlertLevel, muted: Boolean) {
        when (level) {
            AlertLevel.ALARM -> {
                phone.alarmVibrationOn()                       // always: haptics are never muted
                if (muted) {
                    phone.soundOff()
                    sensors.setAlarm(false)
                } else {
                    phone.alarmSoundOn()
                    sensors.setAlarm(true)                     // heartbeat keeps buzzer going
                }
            }
            AlertLevel.WARNING -> {
                phone.stopAll()
                sensors.setAlarm(false)
                phone.warningPulse()
                if (!muted) scope.launch { sensors.chirp() }
            }
            AlertLevel.NONE -> stopAll()
        }
    }

    fun stopAll() {
        phone.stopAll()
        sensors.setAlarm(false)
    }

    fun release() {
        stopAll()
        phone.release()
    }
}