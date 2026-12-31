package es.uji.wise.maps.repository

import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.SavedRouteKey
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
        val userUndo = delegate.deleteByEmail(userEmail)
        val stateUndo = try {
            store.deleteUserState(userEmail)
        } catch (ex: RuntimeException) {
            try {
                userUndo.restore()
            } catch (rollbackEx: RuntimeException) {
                ex.addSuppressed(rollbackEx)
            }
            throw ex
        }
        try {
            store.commitUsers(delegate.findAll())
        } catch (ex: RuntimeException) {
            try {
                stateUndo.restore()
            } catch (rollbackEx: RuntimeException) {
                ex.addSuppressed(rollbackEx)
            }
            try {
                userUndo.restore()
            } catch (rollbackEx: RuntimeException) {
                ex.addSuppressed(rollbackEx)
            }
            throw ex
        }
        return Deletion {
            userUndo.restore()
            stateUndo.restore()
            store.commitUsers(delegate.findAll())
        }
    }

    override fun findAll(): List<User> = delegate.findAll()

    override fun findByEmail(email: String): User? = delegate.findByEmail(email)

    override fun save(user: User) {
        delegate.save(user)
        try {
            store.commitUsers(delegate.findAll())
        } catch (ex: RuntimeException) {
            delegate.deleteByEmail(user.email)
            throw ex
        }
    }
}

class CrashSafePlaceRepository(
    private val delegate: PlaceRepository,
    private val recovery: CrashRecoveryService
) : PlaceRepository {
    override fun deleteAllByUser(userEmail: String): Deletion =
        recovery.recordMutation(userEmail, "place:deleteAllByUser") {
            val undo = delegate.deleteAllByUser(userEmail)
            Deletion {
                recovery.recordMutation(userEmail, "place:restoreAllByUser") {
                    undo.restore()
                }
            }
        }

    override fun findAllByUser(userEmail: String): List<PlaceOfInterest> =
        delegate.findAllByUser(userEmail)

    override fun save(userEmail: String, place: PlaceOfInterest) {
        recovery.recordMutation(userEmail, "place:save") {
            delegate.save(userEmail, place)
        }
    }

    override fun deleteByName(userEmail: String, nombre: String): Boolean =
        recovery.recordMutation(userEmail, "place:deleteByName") {
            delegate.deleteByName(userEmail, nombre)
        }

    override fun updateFavorite(userEmail: String, nombre: String, favorito: Boolean): Boolean =
        recovery.recordMutation(userEmail, "place:updateFavorite") {
            delegate.updateFavorite(userEmail, nombre, favorito)
        }
}

class CrashSafeVehicleRepository(
    private val delegate: VehicleRepository,
    private val recovery: CrashRecoveryService
) : VehicleRepository {
    override fun deleteAllByUser(userEmail: String): Deletion =
        recovery.recordMutation(userEmail, "vehicle:deleteAllByUser") {
            val undo = delegate.deleteAllByUser(userEmail)
            Deletion {
                recovery.recordMutation(userEmail, "vehicle:restoreAllByUser") {
                    undo.restore()
                }
            }
        }

    override fun findAllByUser(userEmail: String): List<Vehicle> =
        delegate.findAllByUser(userEmail)

    override fun save(userEmail: String, vehicle: Vehicle) {
        recovery.recordMutation(userEmail, "vehicle:save") {
            delegate.save(userEmail, vehicle)
        }
    }

    override fun update(userEmail: String, current: Vehicle, updated: Vehicle): Boolean =
        recovery.recordMutation(userEmail, "vehicle:update") {
            delegate.update(userEmail, current, updated)
        }

    override fun findDefaultMobility(userEmail: String): String? =
        delegate.findDefaultMobility(userEmail)

    override fun saveDefaultMobility(userEmail: String, mobility: String) {
        recovery.recordMutation(userEmail, "vehicle:saveDefaultMobility") {
            delegate.saveDefaultMobility(userEmail, mobility)
        }
    }

    override fun deleteByName(userEmail: String, nombre: String): Boolean =
        recovery.recordMutation(userEmail, "vehicle:deleteByName") {
            delegate.deleteByName(userEmail, nombre)
        }

    override fun updateFavorite(userEmail: String, nombre: String, favorito: Boolean): Boolean =
        recovery.recordMutation(userEmail, "vehicle:updateFavorite") {
            delegate.updateFavorite(userEmail, nombre, favorito)
        }
}

class CrashSafeRouteRepository(
    private val delegate: RouteRepository,
    private val recovery: CrashRecoveryService
) : RouteRepository {
    override fun deleteAllByUser(userEmail: String): Deletion =
        recovery.recordMutation(userEmail, "route:deleteAllByUser") {
            val undo = delegate.deleteAllByUser(userEmail)
            Deletion {
                recovery.recordMutation(userEmail, "route:restoreAllByUser") {
                    undo.restore()
                }
            }
        }

    override fun findAllByUser(userEmail: String): List<Route> =
        delegate.findAllByUser(userEmail)

    override fun save(userEmail: String, route: Route) {
        recovery.recordMutation(userEmail, "route:save") {
            delegate.save(userEmail, route)
        }
    }

    override fun deleteByKey(userEmail: String, key: SavedRouteKey): Boolean =
        recovery.recordMutation(userEmail, "route:deleteByKey") {
            delegate.deleteByKey(userEmail, key)
        }

    override fun updateFavorite(userEmail: String, key: SavedRouteKey, favorito: Boolean): Boolean =
        recovery.recordMutation(userEmail, "route:updateFavorite") {
            delegate.updateFavorite(userEmail, key, favorito)
        }
}

class CrashSafeRoutePreferencesRepository(
    private val delegate: RoutePreferencesRepository,
    private val recovery: CrashRecoveryService
) : RoutePreferencesRepository {
    override fun deleteDefaultRouteType(userEmail: String): Deletion =
        recovery.recordMutation(userEmail, "preferences:deleteDefaultRouteType") {
            val undo = delegate.deleteDefaultRouteType(userEmail)
            Deletion {
                recovery.recordMutation(userEmail, "preferences:restoreDefaultRouteType") {
                    undo.restore()
                }
            }
        }

    override fun findDefaultRouteType(userEmail: String): String? =
        delegate.findDefaultRouteType(userEmail)

    override fun saveDefaultRouteType(userEmail: String, routeType: String) {
        recovery.recordMutation(userEmail, "preferences:saveDefaultRouteType") {
            delegate.saveDefaultRouteType(userEmail, routeType)
        }
    }
}
