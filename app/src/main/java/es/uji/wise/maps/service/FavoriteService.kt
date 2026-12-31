package es.uji.wise.maps.service

import es.uji.wise.maps.model.ElementNotFoundException
import es.uji.wise.maps.model.FavoriteSyncException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.normalizedPlaceName
import es.uji.wise.maps.model.normalizedVehicleName
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.VehicleRepository

/**
 * HU-20: Fachada de dominio para marcar/desmarcar favoritos en lugares, vehículos
 * y rutas guardadas manteniendo la ordenación favoritos-primero.
 */
class FavoriteService(
    private val placeRepository: PlaceRepository,
    private val vehicleRepository: VehicleRepository,
    private val routeRepository: RouteRepository,
    private val sessionManager: SessionManager
) {
    private val placeOrder = FavoriteFirstOrderStrategy<PlaceOfInterest>({ it.favorito }, { it.ordenAlta })
    private val vehicleOrder = FavoriteFirstOrderStrategy<Vehicle>({ it.favorito }, { it.ordenAlta })
    private val routeOrder = FavoriteFirstOrderStrategy<Route>({ it.favorito }, { it.ordenAlta })

    fun setPlaceFavorite(nombre: String, favorito: Boolean): List<PlaceOfInterest> {
        val email = authenticatedEmail()
        val target = nombre.normalizedPlaceName()
        if (target.isEmpty()) throw ElementNotFoundException()
        return syncOperation {
            val current = placeRepository.findAllByUser(email)
            val existing = current.firstOrNull { it.nombre.normalizedPlaceName() == target }
                ?: throw ElementNotFoundException()
            if (!placeRepository.updateFavorite(email, existing.nombre, favorito)) {
                throw ElementNotFoundException()
            }
            placeOrder.sort(placeRepository.findAllByUser(email))
        }
    }

    fun togglePlaceFavorite(nombre: String): List<PlaceOfInterest> {
        val email = authenticatedEmail()
        val target = nombre.normalizedPlaceName()
        if (target.isEmpty()) throw ElementNotFoundException()
        return syncOperation {
            val existing = placeRepository.findAllByUser(email)
                .firstOrNull { it.nombre.normalizedPlaceName() == target }
                ?: throw ElementNotFoundException()
            if (!placeRepository.updateFavorite(email, existing.nombre, !existing.favorito)) {
                throw ElementNotFoundException()
            }
            placeOrder.sort(placeRepository.findAllByUser(email))
        }
    }

    fun setVehicleFavorite(nombre: String, favorito: Boolean): List<Vehicle> {
        val email = authenticatedEmail()
        val target = nombre.normalizedVehicleName()
        if (target.isEmpty()) throw ElementNotFoundException()
        return syncOperation {
            val existing = vehicleRepository.findAllByUser(email)
                .firstOrNull { it.nombre.normalizedVehicleName() == target }
                ?: throw ElementNotFoundException()
            if (!vehicleRepository.updateFavorite(email, existing.nombre, favorito)) {
                throw ElementNotFoundException()
            }
            vehicleOrder.sort(vehicleRepository.findAllByUser(email))
        }
    }

    fun toggleVehicleFavorite(nombre: String): List<Vehicle> {
        val email = authenticatedEmail()
        val target = nombre.normalizedVehicleName()
        if (target.isEmpty()) throw ElementNotFoundException()
        return syncOperation {
            val existing = vehicleRepository.findAllByUser(email)
                .firstOrNull { it.nombre.normalizedVehicleName() == target }
                ?: throw ElementNotFoundException()
            if (!vehicleRepository.updateFavorite(email, existing.nombre, !existing.favorito)) {
                throw ElementNotFoundException()
            }
            vehicleOrder.sort(vehicleRepository.findAllByUser(email))
        }
    }

    fun setRouteFavorite(key: SavedRouteKey, favorito: Boolean): List<Route> {
        val email = authenticatedEmail()
        return syncOperation {
            val existing = routeRepository.findAllByUser(email)
                .firstOrNull { it.savedKey() == key }
                ?: throw ElementNotFoundException()
            if (!routeRepository.updateFavorite(email, existing.savedKey(), favorito)) {
                throw ElementNotFoundException()
            }
            routeOrder.sort(routeRepository.findAllByUser(email))
        }
    }

    fun toggleRouteFavorite(key: SavedRouteKey): List<Route> {
        val email = authenticatedEmail()
        return syncOperation {
            val existing = routeRepository.findAllByUser(email)
                .firstOrNull { it.savedKey() == key }
                ?: throw ElementNotFoundException()
            if (!routeRepository.updateFavorite(email, existing.savedKey(), !existing.favorito)) {
                throw ElementNotFoundException()
            }
            routeOrder.sort(routeRepository.findAllByUser(email))
        }
    }

    fun getOrderedSavedRoutes(): List<Route> {
        val email = authenticatedEmail()
        return syncOperation {
            routeOrder.sort(routeRepository.findAllByUser(email))
        }
    }

    private fun authenticatedEmail(): String {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) throw UnauthorizedActionException()
        return session.email
    }

    private fun <T> syncOperation(block: () -> T): T = try {
        block()
    } catch (ex: ElementNotFoundException) {
        throw ex
    } catch (ex: UnauthorizedActionException) {
        throw ex
    } catch (ex: FavoriteSyncException) {
        throw ex
    } catch (ex: RuntimeException) {
        throw FavoriteSyncException(cause = ex)
    }
}
