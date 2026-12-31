package es.uji.wise.maps.service

import es.uji.wise.maps.model.CrashRecoveryResult
import es.uji.wise.maps.model.UserStateSnapshot
import es.uji.wise.maps.repository.CrashSafeStore
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.UserRepository
import es.uji.wise.maps.repository.VehicleRepository

/**
 * HU-24: Coordina la escritura inmediata confirmada y la recuperación determinista
 * tras un cierre abrupto (crash, corte de luz o Force Stop) sin depender de callbacks
 * de cierre como onStop/onDestroy.
 */
class CrashRecoveryService(
    private val store: CrashSafeStore,
    private val placeRepository: PlaceRepository,
    private val vehicleRepository: VehicleRepository,
    private val routeRepository: RouteRepository,
    private val routePreferencesRepository: RoutePreferencesRepository,
    private val sessionManager: SessionManager,
    private val userRepository: UserRepository? = null
) {
    fun captureSnapshot(userEmail: String): UserStateSnapshot {
        TODO("HU-24 RED phase")
    }

    fun applySnapshot(userEmail: String, snapshot: UserStateSnapshot) {
        TODO("HU-24 RED phase")
    }

    fun <T> recordMutation(userEmail: String, operationName: String, mutation: () -> T): T {
        TODO("HU-24 RED phase")
    }

    fun hydrateUsers() {
        TODO("HU-24 RED phase")
    }

    fun recoverAfterRestart(): CrashRecoveryResult {
        TODO("HU-24 RED phase")
    }
}
