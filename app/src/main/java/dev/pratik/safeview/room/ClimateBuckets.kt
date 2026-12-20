package dev.pratik.safeview.room

data class ClimatePoint(val startMs: Long, val tempC: Float?, val humidityPct: Float?)

enum class ClimateMetric(val unit: String) {
    TEMPERATURE("°C"), HUMIDITY("%");
    fun of(p: ClimatePoint): Float? = when (this) { TEMPERATURE -> p.tempC; HUMIDITY -> p.humidityPct }
}

enum class HistoryRange(val ms: Long, val label: String) {
    HOUR(60 * 60_000L, "1 h"), DAY(24 * 60 * 60_000L, "24 h")
}

/** Averages samples into fixed time buckets and keeps only the last [windowMs]. Not thread-safe: one writer. */
class ClimateBuckets(
    private val bucketMs: Long = 60_000L,
    private val windowMs: Long = HistoryRange.DAY.ms
) {
    private class Acc(val startMs: Long) {
        var tSum = 0.0; var tN = 0
        var hSum = 0.0; var hN = 0
        fun toPoint() = ClimatePoint(
            startMs,
            if (tN > 0) (tSum / tN).toFloat() else null,
            if (hN > 0) (hSum / hN).toFloat() else null
        )
    }

    private val buckets = ArrayDeque<Acc>()

    /** Returns true if anything changed. */
    fun add(nowMs: Long, tempC: Float?, humidityPct: Float?): Boolean {
        if (tempC == null && humidityPct == null) return trim(nowMs)
        val start = nowMs - nowMs % bucketMs
        val acc = buckets.lastOrNull()?.takeIf { it.startMs == start }
            ?: Acc(start).also { buckets.addLast(it) }
        tempC?.let { acc.tSum += it; acc.tN++ }
        humidityPct?.let { acc.hSum += it; acc.hN++ }
        trim(nowMs)
        return true
    }

    /** Drops buckets older than the window. Returns true if any were removed. */
    fun trim(nowMs: Long): Boolean {
        var removed = false
        while (buckets.isNotEmpty() && buckets.first().startMs < nowMs - windowMs) {
            buckets.removeFirst(); removed = true
        }
        return removed
    }

    fun points(): List<ClimatePoint> = buckets.map { it.toPoint() }
}