package dev.pratik.safeview.room

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

// Top-level delegate = exactly ONE DataStore for this file in the whole process
private val Context.climateDataStore: DataStore<Preferences> by preferencesDataStore(name = "climate_limits")

@Singleton
class ClimateLimitsStore @Inject constructor(@ApplicationContext context: Context) {

    private val store = context.climateDataStore

    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val MAX_TEMP = floatPreferencesKey("max_temp_c")
        val MAX_HUM = floatPreferencesKey("max_humidity_pct")
    }

    val limits: Flow<ClimateLimits> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }   // corrupt/unreadable file → defaults
        .map { it.toLimits() }

    suspend fun update(transform: (ClimateLimits) -> ClimateLimits) {
        store.edit { p ->                                     // atomic read-modify-write
            val next = transform(p.toLimits())
            p[Keys.ENABLED] = next.enabled
            p[Keys.MAX_TEMP] = next.maxTempC
            p[Keys.MAX_HUM] = next.maxHumidityPct
        }
    }

    private fun Preferences.toLimits() = ClimateLimits(
        enabled = this[Keys.ENABLED] ?: false,
        maxTempC = this[Keys.MAX_TEMP] ?: 26f,
        maxHumidityPct = this[Keys.MAX_HUM] ?: 60f
    )
}