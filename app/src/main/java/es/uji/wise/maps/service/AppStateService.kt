package es.uji.wise.maps.service

import es.uji.wise.maps.model.AppState
import es.uji.wise.maps.repository.AppStateRepository

sealed interface StartupResult {
    data class Restored(val state: AppState) : StartupResult
    data object LoginRequired : StartupResult
}

class AppStateService(
    private val repository: AppStateRepository,
    private val sessionManager: SessionManager
) {
    fun closeNormally(state: AppState): Unit = TODO("HU-23: guardar el estado al cerrar")

    fun start(online: Boolean): StartupResult = TODO("HU-23: restaurar el estado al iniciar")
}
