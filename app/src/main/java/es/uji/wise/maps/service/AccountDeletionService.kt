package es.uji.wise.maps.service

import es.uji.wise.maps.model.AccountDeletionCancelledException
import es.uji.wise.maps.model.AccountDeletionFailedException
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.AppStateRepository
import es.uji.wise.maps.repository.Deletion
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.UserRepository
import es.uji.wise.maps.repository.VehicleRepository

/** HU-04. La cuenta que se elimina se determina a partir de la sesión activa. */
class AccountDeletionService(
    private val userRepository: UserRepository,
    private val placeRepository: PlaceRepository,
    private val vehicleRepository: VehicleRepository,
    private val routeRepository: RouteRepository,
    private val routePreferencesRepository: RoutePreferencesRepository,
    private val sessionManager: SessionManager,
    private val appStateRepository: AppStateRepository? = null
) {
    @Synchronized
    fun deleteAccount(confirmed: Boolean) {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()
        if (!confirmed) throw AccountDeletionCancelledException()
        val email = session.email
        val changes = mutableListOf<Deletion>()
        try {
            changes += placeRepository.deleteAllByUser(email)
            changes += vehicleRepository.deleteAllByUser(email)
            changes += routeRepository.deleteAllByUser(email)
            changes += routePreferencesRepository.deleteDefaultRouteType(email)
            changes += userRepository.deleteByEmail(email)
            appStateRepository?.let { changes += it.delete(email) }
            sessionManager.clearDeletedAccount(session)
        } catch (failure: Exception) {
            for (change in changes.asReversed()) {
                try {
                    change.restore()
                } catch (rollbackFailure: Exception) {
                    failure.addSuppressed(rollbackFailure)
                }
            }
            throw AccountDeletionFailedException(failure)
        }
    }
}
