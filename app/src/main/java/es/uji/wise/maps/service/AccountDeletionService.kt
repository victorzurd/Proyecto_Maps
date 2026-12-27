package es.uji.wise.maps.service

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
    private val sessionManager: SessionManager
) {
    fun deleteAccount(confirmed: Boolean) {
        throw NotImplementedError("HU-04: eliminación de cuenta pendiente")
    }
}
