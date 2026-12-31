package es.uji.wise.maps.repository

import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.service.CrashRecoveryService

/**
 * Decoradores write-through (HU-24) que confirman cada mutación inmediatamente
 * en [CrashSafeStore] sin esperar a callbacks de ciclo de vida.
 */
class CrashSafeUserRepository(
    private val delegate: UserRepository,
    private val store: CrashSafeStore
) : UserRepository {
    override fun deleteByEmail(userEmail: String): Deletion {
        TODO("HU-24 RED phase")
    }

    override fun findAll(): List<User> = delegate.findAll()

    override fun findByEmail(email: String): User? = delegate.findByEmail(email)

    override fun save(user: User) {
        TODO("HU-24 RED phase")
    }
}

class CrashSafePlaceRepository(
    private val delegate: PlaceRepository,
    private val recovery: CrashRecoveryService
) : PlaceRepository {
    override fun deleteAllByUser(userEmail: String): Deletion {
        TODO("HU-24 RED phase")
    }

    override fun findAllByUser(userEmail: String): List<PlaceOfInterest> =
        delegate.findAllByUser(userEmail)

    override fun save(userEmail: String, place: PlaceOfInterest) {
        TODO("HU-24 RED phase")
    }

    override fun deleteByName(userEmail: String, nombre: String): Boolean {
        TODO("HU-24 RED phase")
    }
}

class CrashSafeVehicleRepository(
    private val delegate: VehicleRepository,
    private val recovery: CrashRecoveryService
) : VehicleRepository {
    override fun deleteAllByUser(userEmail: String): Deletion {
        TODO("HU-24 RED phase")
    }

    override fun findAllByUser(userEmail: String): List<Vehicle> =
        delegate.findAllByUser(userEmail)

    override fun save(userEmail: String, vehicle: Vehicle) {
        TODO("HU-24 RED phase")
    }

    override fun update(userEmail: String, current: Vehicle, updated: Vehicle): Boolean {
        TODO("HU-24 RED phase")
    }

    override fun findDefaultMobility(userEmail: String): String? =
        delegate.findDefaultMobility(userEmail)

    override fun saveDefaultMobility(userEmail: String, mobility: String) {
        TODO("HU-24 RED phase")
    }

    override fun deleteByName(userEmail: String, nombre: String): Boolean {
        TODO("HU-24 RED phase")
    }
}

class CrashSafeRouteRepository(
    private val delegate: RouteRepository,
    private val recovery: CrashRecoveryService
) : RouteRepository {
    override fun deleteAllByUser(userEmail: String): Deletion {
        TODO("HU-24 RED phase")
    }

    override fun findAllByUser(userEmail: String): List<Route> =
        delegate.findAllByUser(userEmail)

    override fun save(userEmail: String, route: Route) {
        TODO("HU-24 RED phase")
    }
}

class CrashSafeRoutePreferencesRepository(
    private val delegate: RoutePreferencesRepository,
    private val recovery: CrashRecoveryService
) : RoutePreferencesRepository {
    override fun deleteDefaultRouteType(userEmail: String): Deletion {
        TODO("HU-24 RED phase")
    }

    override fun findDefaultRouteType(userEmail: String): String? =
        delegate.findDefaultRouteType(userEmail)

    override fun saveDefaultRouteType(userEmail: String, routeType: String) {
        TODO("HU-24 RED phase")
    }
}
