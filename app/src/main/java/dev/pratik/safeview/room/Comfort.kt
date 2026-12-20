package dev.pratik.safeview.room

enum class TempBand { COLD, COOL, COMFORT, WARM, HOT }
enum class HumidityBand { DRY, COMFORT, HUMID }
enum class ComfortLevel { GOOD, FAIR, POOR, UNKNOWN }

/** Typical indoor thresholds; tweak freely. */
data class ComfortConfig(
    val coldBelowC: Float = 18f,
    val coolBelowC: Float = 20f,
    val warmAboveC: Float = 24f,
    val hotAboveC: Float = 26f,
    val dryBelowPct: Float = 30f,
    val humidAbovePct: Float = 60f
)

data class Comfort(
    val temp: TempBand?,
    val humidity: HumidityBand?,
    val level: ComfortLevel
)

fun assessComfort(tempC: Float?, humidityPct: Float?, cfg: ComfortConfig = ComfortConfig()): Comfort {
    val t = tempC?.let {
        when {
            it < cfg.coldBelowC -> TempBand.COLD
            it < cfg.coolBelowC -> TempBand.COOL
            it > cfg.hotAboveC -> TempBand.HOT
            it > cfg.warmAboveC -> TempBand.WARM
            else -> TempBand.COMFORT
        }
    }
    val h = humidityPct?.let {
        when {
            it < cfg.dryBelowPct -> HumidityBand.DRY
            it > cfg.humidAbovePct -> HumidityBand.HUMID
            else -> HumidityBand.COMFORT
        }
    }
    val level = when {
        t == null && h == null -> ComfortLevel.UNKNOWN
        t == TempBand.COLD || t == TempBand.HOT -> ComfortLevel.POOR          // temperature extremes matter most
        t == TempBand.COOL || t == TempBand.WARM -> ComfortLevel.FAIR
        h != null && h != HumidityBand.COMFORT -> ComfortLevel.FAIR
        else -> ComfortLevel.GOOD
    }
    return Comfort(t, h, level)
}