package dev.pratik.safeview.ui.camera

import dev.pratik.safeview.fusion.SafetyState
import dev.pratik.safeview.fusion.Trigger
import dev.pratik.safeview.fusion.Zone
import java.util.Locale

/** Big word: CLEAR / CAUTION / STOP. */
fun zoneHeadline(s: SafetyState): String = when (s.zone) {
    Zone.GREEN -> "CLEAR"
    Zone.YELLOW -> "CAUTION"
    Zone.RED -> if (s.machineMoving) "STOP" else "DANGER"
}
internal fun formatDistance(mm: Int): String =
    if (mm < 1000) "${(mm + 5) / 10} cm"
    else String.format(Locale.getDefault(), "%.1f m", mm / 1000f)

/** Detail: what and how far, e.g. "Person · 0.4 m". null when nothing to say. */
fun zoneDetail(s: SafetyState): String? {
    if (s.zone == Zone.GREEN) return null
    val worst = s.objects.filter { it.zone == s.zone }.maxByOrNull { it.detection.box.height }
    val what = worst?.detection?.label?.replaceFirstChar { it.titlecase(Locale.ROOT) }
        ?: if (Trigger.DISTANCE in s.triggers) "Object" else null

    val distance = s.distanceMm?.takeIf { Trigger.DISTANCE in s.triggers }?.let(::formatDistance)
    return listOfNotNull(what, distance).joinToString(" · ").ifEmpty { null }
}

/** Status pill text: "STOP · Person · 0.4 m". */
fun zoneStatus(s: SafetyState): String =
    listOfNotNull(zoneHeadline(s), zoneDetail(s)).joinToString(" · ")