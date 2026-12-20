package dev.pratik.safeview.room

data class ClimateLimits(
    val enabled: Boolean = false,
    val maxTempC: Float = 26f,
    val maxHumidityPct: Float = 60f
) {
    fun withMaxTemp(v: Float) = copy(maxTempC = v.coerceIn(18f, 35f))
    fun withMaxHumidity(v: Float) = copy(maxHumidityPct = v.coerceIn(30f, 90f))
}

enum class LimitBreach { TEMP_HIGH, HUMIDITY_HIGH }

/** Tracks breaches with hysteresis. Returns only breaches that JUST started (rising edge). */
class LimitWatcher(
    private val hysteresisC: Float = 0.5f,
    private val hysteresisPct: Float = 2f
) {
    var active: Set<LimitBreach> = emptySet()
        private set

    fun update(tempC: Float?, humidityPct: Float?, limits: ClimateLimits): Set<LimitBreach> {
        if (!limits.enabled) { active = emptySet(); return emptySet() }

        val next = buildSet {
            if (stillOrNew(LimitBreach.TEMP_HIGH, tempC, limits.maxTempC, hysteresisC)) add(LimitBreach.TEMP_HIGH)
            if (stillOrNew(LimitBreach.HUMIDITY_HIGH, humidityPct, limits.maxHumidityPct, hysteresisPct)) add(LimitBreach.HUMIDITY_HIGH)
        }
        val started = next - active
        active = next
        return started
    }

    fun reset() { active = emptySet() }

    private fun stillOrNew(b: LimitBreach, value: Float?, max: Float, hyst: Float): Boolean = when {
        value == null -> b in active                 // no new data: keep what we had
        b in active -> value > max - hyst            // already breached: clear only below max − hysteresis
        else -> value > max                          // not breached: enter only above max
    }
}