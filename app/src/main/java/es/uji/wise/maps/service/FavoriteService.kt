package es.uji.wise.maps.service

import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.model.Vehicle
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
    fun setPlaceFavorite(nombre: String, favorito: Boolean): List<PlaceOfInterest> {
        TODO("HU-20 RED phase")
    }

    fun togglePlaceFavorite(nombre: String): List<PlaceOfInterest> {
        TODO("HU-20 RED phase")
    }

    fun setVehicleFavorite(nombre: String, favorito: Boolean): List<Vehicle> {
        TODO("HU-20 RED phase")
    }

    fun toggleVehicleFavorite(nombre: String): List<Vehicle> {
        TODO("HU-20 RED phase")
    }

    fun setRouteFavorite(key: SavedRouteKey, favorito: Boolean): List<Route> {
        TODO("HU-20 RED phase")
    }

    fun toggleRouteFavorite(key: SavedRouteKey): List<Route> {
        TODO("HU-20 RED phase")
    }

    fun getOrderedSavedRoutes(): List<Route> {
        TODO("HU-20 RED phase")
    }
}
