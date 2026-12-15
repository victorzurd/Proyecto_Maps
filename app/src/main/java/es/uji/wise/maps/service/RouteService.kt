package es.uji.wise.maps.service

import es.uji.wise.maps.model.Route
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * HU-13 facade: validates the active user's route request, applies defaults,
 * selects a route strategy, and translates provider data to the domain model.
 */
class RouteService(
    private val placeRepository: PlaceRepository,
    private val vehicleRepository: VehicleRepository,
    private val routePreferencesRepository: RoutePreferencesRepository,
    private val sessionManager: SessionManager,
    private val routeProvider: RouteProvider,
    private val mobilityStrategies: MobilityStrategyRegistry = MobilityStrategyRegistry(),
    private val routeStrategies: RouteSelectionStrategyRegistry = RouteSelectionStrategyRegistry(),
    private val routeCostStrategies: RouteCostStrategyRegistry
) {
    private val _routeUpdates = MutableStateFlow<Route?>(null)

    /** Observer stream for map and presentation components that need the latest calculated route. */
    val routeUpdates: StateFlow<Route?> = _routeUpdates.asStateFlow()

    suspend fun getRoute(
        originName: String,
        destinationName: String,
        mobility: String? = null,
        vehicleName: String? = null,
        criterion: String? = null
    ): Route {
        throw UnsupportedOperationException("Not implemented yet")
    }
}
