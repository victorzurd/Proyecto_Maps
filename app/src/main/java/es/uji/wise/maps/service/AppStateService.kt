package es.uji.wise.maps.service

import es.uji.wise.maps.model.AppState
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.AppStateRepository

sealed interface StartupResult {
    data class Restored(val state: AppState) : StartupResult
    data object LoginRequired : StartupResult
}

class AppStateService(
    private val repository: AppStateRepository,
    private val sessionManager: SessionManager
) {
    fun closeNormally(state: AppState) {
        val email = authenticatedEmail() ?: throw UnauthorizedActionException()
        repository.save(email, state)
    }

    // La última copia local es la fuente de restauración con y sin conexión.
    fun start(
        @Suppress("UNUSED_PARAMETER") online: Boolean? = null,
        initialState: AppState = AppState(emptyList(), emptyList(), emptyList(), null, null)
    ): StartupResult {
        val email = authenticatedEmail() ?: return StartupResult.LoginRequired
        return StartupResult.Restored(repository.load(email) ?: initialState)
    }

    private fun authenticatedEmail(): String? =
        sessionManager.sesionActiva?.takeIf { it.autenticado }?.email
}
