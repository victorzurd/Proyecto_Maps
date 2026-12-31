package es.uji.wise.maps.service

import es.uji.wise.maps.model.DestinationPlaceNotFoundException
import es.uji.wise.maps.model.DuplicateRouteException
import es.uji.wise.maps.model.ElementNotFoundException
import es.uji.wise.maps.model.FavoriteSyncException
import es.uji.wise.maps.model.InvalidMobilityException
import es.uji.wise.maps.model.InvalidRouteCriterionException
import es.uji.wise.maps.model.MissingMobilityException
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.OriginPlaceNotFoundException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteNotCalculatedException
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteServiceUnavailableException
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.RouteVehicleNotFoundException
import es.uji.wise.maps.model.SameRoutePlaceException
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.model.SavedRouteNotFoundException
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.VehicleMobilityMismatchException
import es.uji.wise.maps.model.normalizedPlaceName
import es.uji.wise.maps.model.normalizedVehicleName
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.VehicleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * HU-13 validates the request and applies defaults. HU-16 selects the best
 * alternative from the same provider response before publishing the route.
 */
class RouteService(
    private val placeRepository: PlaceRepository,
    private val vehicleRepository: VehicleRepository,
    private val routePreferencesRepository: RoutePreferencesRepository,
    private val sessionManager: SessionManager,
    private val routeProvider: RouteProvider,
    private val mobilityStrategies: MobilityStrategyRegistry = MobilityStrategyRegistry(),
    private val routeStrategies: RouteSelectionStrategyRegistry = RouteSelectionStrategyRegistry(),
    private val routeCostStrategies: RouteCostStrategyRegistry,
    private val routeRepository: RouteRepository = InMemoryRouteRepository()
) {
    private val _routeUpdates = MutableStateFlow<Route?>(null)
    private val savedRouteOrder = FavoriteFirstOrderStrategy<Route>({ it.favorito }, { it.ordenAlta })

    /** Observer stream for map and presentation components that need the latest calculated route. */
    val routeUpdates: StateFlow<Route?> = _routeUpdates.asStateFlow()

    suspend fun getRoute(
        originName: String,
        destinationName: String,
        mobility: String? = null,
        vehicleName: String? = null,
        criterion: String? = null
    ): Route {
        _routeUpdates.value = null
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()

        val selectedTransport = resolveTransport(
            userEmail = session.email,
            mobility = mobility,
            vehicleName = vehicleName,
            criterionWasProvided = criterion != null
        )
        val selectedCriterion = resolveCriterion(session.email, criterion)
        val origin = findPlace(originName, isOrigin = true, userEmail = session.email)
        val destination = findPlace(destinationName, isOrigin = false, userEmail = session.email)
        if (origin.nombre.normalizedPlaceName() == destination.nombre.normalizedPlaceName()) {
            throw SameRoutePlaceException()
        }

        val profile = mobilityStrategies.profileFor(selectedTransport.mode)
            ?: throw InvalidMobilityException()
        val strategy = routeStrategies.strategyFor(selectedCriterion)
            ?: throw InvalidRouteCriterionException()
        val costStrategy = routeCostStrategies.strategyFor(selectedTransport.mode)
            ?: throw InvalidMobilityException()
        if (selectedCriterion == RouteType.CHEAPEST) {
            costStrategy.validateVehicle(selectedTransport.vehicle)
        }
        val request = RouteProviderRequest(
            origin = RouteCoordinate(origin.latitud, origin.longitud),
            destination = RouteCoordinate(destination.latitud, destination.longitud),
            profile = profile,
            preference = strategy.orsPreference,
            includeAlternatives = true
        )

        val candidates = try {
            routeProvider.calculateRoutes(request)
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: RouteNotFoundException) {
            throw ex
        } catch (ex: RouteServiceUnavailableException) {
            throw ex
        } catch (ex: RuntimeException) {
            throw RouteServiceUnavailableException(cause = ex)
        }
        if (candidates.isEmpty()) throw RouteNotFoundException()
        candidates.forEach(::validateCandidate)

        val selected = strategy.select(candidates) { candidate ->
            costStrategy.estimateCost(candidate.distanceMeters / 1000.0, selectedTransport.vehicle)
        }

        // A route request must not publish data into a session that changed while the API was running.
        if (sessionManager.sesionActiva !== session) throw UnauthorizedActionException()

        val result = selected.providerResult
        val route = Route(
            origen = origin.nombre,
            destino = destination.nombre,
            movilidad = selectedTransport.mode.valor,
            vehiculo = selectedTransport.vehicle?.nombre,
            criterio = selectedCriterion.value,
            distanciaKm = result.distanceMeters / 1000.0,
            duracionMin = result.durationSeconds / 60.0,
            trayecto = result.geometry,
            coste = selected.cost,
            rutasEvaluadas = candidates.size
        )
        _routeUpdates.value = route
        return route
    }

    /**
     * HU-17: Guardar una ruta calculada como instantánea independiente.
     */
    fun saveRoute(route: Route? = _routeUpdates.value): Route {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()

        if (route == null ||
            route.origen.isBlank() ||
            route.destino.isBlank() ||
            route.movilidad.isBlank() ||
            route.criterio.isBlank() ||
            !route.distanciaKm.isFinite() || route.distanciaKm <= 0.0 ||
            !route.duracionMin.isFinite() || route.duracionMin <= 0.0 ||
            route.trayecto.isEmpty()
        ) {
            throw RouteNotCalculatedException()
        }

        val existing = routeRepository.findAllByUser(session.email)
        val candidateKey = route.savedKey()
        if (existing.any { it.savedKey() == candidateKey }) {
            throw DuplicateRouteException()
        }

        val nextOrder = (existing.maxOfOrNull { it.ordenAlta } ?: 0) + 1
        val snapshot = route.copy(
            trayecto = route.trayecto.toList(),
            favorito = false,
            ordenAlta = nextOrder
        )
        routeRepository.save(session.email, snapshot)
        return snapshot
    }

    /**
     * HU-18 / HU-20: Consultar exclusivamente las rutas históricas del usuario activo,
     * ordenadas con favoritas primero y orden de alta ascendente.
     * No se recalculan rutas ni costes, y se conserva la instantánea guardada.
     */
    fun getSavedRoutes(): List<Route> {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()

        return savedRouteOrder.sort(routeRepository.findAllByUser(session.email))
    }

    /**
     * HU-20: Alternar el estado favorito de una ruta guardada y devolver la lista ordenada.
     */
    fun toggleFavoriteRoute(key: SavedRouteKey): List<Route> {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()

        return try {
            val existing = routeRepository.findAllByUser(session.email)
                .firstOrNull { it.savedKey() == key }
                ?: throw ElementNotFoundException()
            if (!routeRepository.updateFavorite(session.email, existing.savedKey(), !existing.favorito)) {
                throw ElementNotFoundException()
            }
            savedRouteOrder.sort(routeRepository.findAllByUser(session.email))
        } catch (ex: ElementNotFoundException) {
            throw ex
        } catch (ex: UnauthorizedActionException) {
            throw ex
        } catch (ex: RuntimeException) {
            throw FavoriteSyncException(cause = ex)
        }
    }

    /** HU-19: Elimina únicamente la ruta histórica identificada por su clave completa. */
    fun deleteSavedRoute(key: SavedRouteKey) {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()

        if (!routeRepository.deleteByKey(session.email, key.normalized())) {
            throw SavedRouteNotFoundException()
        }
    }

    private fun resolveTransport(
        userEmail: String,
        mobility: String?,
        vehicleName: String?,
        criterionWasProvided: Boolean
    ): TransportSelection {
        if (mobility == null && vehicleName == null && criterionWasProvided) {
            throw MissingMobilityException()
        }

        val registeredVehicles = vehicleRepository.findAllByUser(userEmail)
        var selectedVehicleName = vehicleName?.trim()?.takeIf(String::isNotEmpty)
        val selectedMode = when {
            mobility != null -> MobilityMode.fromString(mobility)
                ?: throw InvalidMobilityException()
            selectedVehicleName != null -> null
            else -> {
                val defaultMobility = vehicleRepository.findDefaultMobility(userEmail)
                    ?: throw MissingMobilityException()
                val directMode = MobilityMode.fromString(defaultMobility)
                if (directMode != null) {
                    directMode
                } else {
                    selectedVehicleName = defaultMobility.trim()
                    null
                }
            }
        }

        val selectedVehicle = selectedVehicleName?.let { name ->
            val normalizedTarget = name.normalizedVehicleName()
            registeredVehicles.firstOrNull {
                it.nombre.normalizedVehicleName() == normalizedTarget
            } ?: throw RouteVehicleNotFoundException()
        }
        val mode = selectedMode ?: selectedVehicle?.tipo?.let(MobilityMode::fromString)
            ?: throw InvalidMobilityException()

        if (selectedVehicle != null && MobilityMode.fromString(selectedVehicle.tipo) != mode) {
            throw VehicleMobilityMismatchException()
        }
        return TransportSelection(mode = mode, vehicle = selectedVehicle)
    }

    private fun resolveCriterion(userEmail: String, rawCriterion: String?): RouteType {
        val value = rawCriterion
            ?: routePreferencesRepository.findDefaultRouteType(userEmail)
            ?: RouteType.FASTEST.value
        return RouteType.fromValue(value) ?: throw InvalidRouteCriterionException()
    }

    private fun findPlace(name: String, isOrigin: Boolean, userEmail: String): PlaceOfInterest {
        val place = placeRepository.findAllByUser(userEmail)
            .firstOrNull { it.nombre.normalizedPlaceName() == name.normalizedPlaceName() }
        return place ?: if (isOrigin) {
            throw OriginPlaceNotFoundException()
        } else {
            throw DestinationPlaceNotFoundException()
        }
    }

    private fun validateCandidate(candidate: RouteProviderResult) {
        if (!candidate.distanceMeters.isFinite() || candidate.distanceMeters <= 0.0 ||
            !candidate.durationSeconds.isFinite() || candidate.durationSeconds <= 0.0 ||
            candidate.geometry.isEmpty() || candidate.geometry.any { coordinate ->
                !coordinate.latitude.isFinite() || coordinate.latitude !in -90.0..90.0 ||
                    !coordinate.longitude.isFinite() || coordinate.longitude !in -180.0..180.0
            }
        ) {
            throw RouteServiceUnavailableException("El servicio de rutas devolvió datos no válidos")
        }
    }

    private data class TransportSelection(val mode: MobilityMode, val vehicle: Vehicle?)
}
