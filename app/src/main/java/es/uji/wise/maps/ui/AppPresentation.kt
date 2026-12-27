package es.uji.wise.maps.ui

import es.uji.wise.maps.model.AppState

data class SaveSummary(val timestamp: Long, val places: Int, val vehicles: Int, val routes: Int)

data class AppPresentation(
    val destination: WiseDestination = WiseDestination.ACCOUNT,
    val lastSave: SaveSummary? = null
)

internal fun AppState.presentation() = AppPresentation(
    destination = WiseDestination.entries.find { it.name == lastScreen } ?: WiseDestination.MAP,
    lastSave = savedAtMillis?.let {
        SaveSummary(it, lugares.size, vehiculos.size, rutasGuardadas.size)
    }
)
