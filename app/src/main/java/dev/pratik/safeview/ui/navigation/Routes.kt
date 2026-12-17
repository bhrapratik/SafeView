package dev.pratik.safeview.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe routes: a typo is a compile error, not a runtime crash.
@Serializable
data object HomeRoute
@Serializable
data object MachineRoute
@Serializable
data object RoomRoute
@Serializable
data object ConnectRoute