package dev.pratik.safeview.alerts

import dev.pratik.safeview.fusion.SafetyState
import dev.pratik.safeview.fusion.Zone

enum class AlertLevel { NONE, WARNING, ALARM }

/** What the operator should feel/hear. Parked = never loud (avoid alarm fatigue). */
fun alertLevel(state: SafetyState): AlertLevel = when {
    !state.machineMoving -> AlertLevel.NONE
    state.zone == Zone.RED -> AlertLevel.ALARM
    state.zone == Zone.YELLOW -> AlertLevel.WARNING
    else -> AlertLevel.NONE
}