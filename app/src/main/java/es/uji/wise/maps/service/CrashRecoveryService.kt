package es.uji.wise.maps.service

import es.uji.wise.maps.model.CrashRecoveryResult
import es.uji.wise.maps.model.INCOMPLETE_OPERATION_RECOVERY_MESSAGE
import es.uji.wise.maps.model.PersistenceCommitException
import es.uji.wise.maps.model.UnauthorizedActionException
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
    fun captureSnapshot(userEmail: String): UserStateSnapshot = UserStateSnapshot(
        lugares = placeRepository.findAllByUser(userEmail),
        vehiculos = vehicleRepository.findAllByUser(userEmail),
        rutasGuardadas = routeRepository.findAllByUser(userEmail),
        tipoRutaDefecto = routePreferencesRepository.findDefaultRouteType(userEmail),
        movilidadDefecto = vehicleRepository.findDefaultMobility(userEmail)
    )

    @Synchronized
    fun applySnapshot(userEmail: String, snapshot: UserStateSnapshot) {
        placeRepository.deleteAllByUser(userEmail)
        snapshot.lugares.forEach { placeRepository.save(userEmail, it) }

        vehicleRepository.deleteAllByUser(userEmail)
        snapshot.vehiculos.forEach { vehicleRepository.save(userEmail, it) }
        snapshot.movilidadDefecto?.let { vehicleRepository.saveDefaultMobility(userEmail, it) }

        routeRepository.deleteAllByUser(userEmail)
        snapshot.rutasGuardadas.forEach { routeRepository.save(userEmail, it) }

        routePreferencesRepository.deleteDefaultRouteType(userEmail)
        snapshot.tipoRutaDefecto?.let { routePreferencesRepository.saveDefaultRouteType(userEmail, it) }
    }

    @Synchronized
    fun <T> recordMutation(userEmail: String, operationName: String, mutation: () -> T): T {
        val before = store.loadConfirmedState(userEmail) ?: captureSnapshot(userEmail)
        store.beginOperation(userEmail, operationName)
        val result = try {
            mutation()
        } catch (ex: RuntimeException) {
            runCatching { store.clearIncompleteOperation(userEmail) }
            throw ex
        }
        val after = captureSnapshot(userEmail)
        try {
            store.commitConfirmedState(userEmail, after)
            store.clearIncompleteOperation(userEmail)
        } catch (ex: PersistenceCommitException) {
            applySnapshot(userEmail, before)
            throw ex
        } catch (ex: RuntimeException) {
            applySnapshot(userEmail, before)
            throw PersistenceCommitException(cause = ex)
        }
        return result
    }

    @Synchronized
    fun hydrateUsers() {
        val target = userRepository ?: return
        val persisted = store.loadUsers() ?: return
        val existingEmails = target.findAll().map { it.email.lowercase() }.toSet()
        persisted.forEach { user ->
            if (user.email.lowercase() !in existingEmails) {
                target.save(user)
            }
        }
    }

    @Synchronized
    fun recoverAfterRestart(): CrashRecoveryResult {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()

        val email = session.email
        val hadIncomplete = store.hasIncompleteOperation(email)
        val confirmed = store.loadConfirmedState(email)
        val restoredState = if (confirmed != null) {
            applySnapshot(email, confirmed)
            confirmed
        } else {
            captureSnapshot(email)
        }
        if (hadIncomplete) {
            store.clearIncompleteOperation(email)
        }
        return CrashRecoveryResult(
            state = restoredState,
            discardedIncompleteOperation = hadIncomplete,
            recoveryMessage = if (hadIncomplete) INCOMPLETE_OPERATION_RECOVERY_MESSAGE else null
        )
    }
}
