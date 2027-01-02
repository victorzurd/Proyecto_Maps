package es.uji.wise.maps.ui.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uji.wise.maps.model.DestinationPlaceNotFoundException
import es.uji.wise.maps.model.DuplicateRouteException
import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.InvalidMobilityException
import es.uji.wise.maps.model.InvalidRouteCriterionException
import es.uji.wise.maps.model.InvalidRouteVehicleConsumptionException
import es.uji.wise.maps.model.InvalidRouteVehicleEnergyException
import es.uji.wise.maps.model.MissingMobilityException
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.OriginPlaceNotFoundException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteNotCalculatedException
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteServiceUnavailableException
import es.uji.wise.maps.model.RouteSummary
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.RouteVehicleNotFoundException
import es.uji.wise.maps.model.SameRoutePlaceException
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.model.SavedRouteNotFoundException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.VehicleMobilityMismatchException
import es.uji.wise.maps.model.normalizedVehicleName
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.RouteCostService
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.components.StatusBanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RouteUiState(
    val originName: String = "",
    val destinationName: String = "",
    val mobility: MobilityMode = MobilityMode.COCHE,
    val vehicleName: String? = null,
    val vehicles: List<Vehicle> = emptyList(),
    val criterion: RouteType = RouteType.FASTEST,
    val useDefaultPreferences: Boolean = false,
    val defaultMobility: String? = null,
    val defaultCriterion: RouteType? = null,
    val route: Route? = null,
    val isRouteSaved: Boolean = false,
    val isCalculating: Boolean = false,
    val banner: StatusBanner? = null,
    val savedRoutes: List<Route> = emptyList(),
    val selectedSavedRoute: Route? = null,
    val savedRoutesError: String? = null,
    val savedRoutePendingDeletion: Route? = null,
    val savedRoutesBanner: StatusBanner? = null
) {
    val cars get() = vehicles.filter { MobilityMode.fromString(it.tipo) == MobilityMode.COCHE }
    val defaultVehicle get() = vehicles.firstOrNull { it.nombre.equals(defaultMobility, ignoreCase = true) }
    val defaultMode get() = (defaultVehicle?.tipo ?: defaultMobility)?.let(MobilityMode::fromString)
    val activeMode get() = if (useDefaultPreferences) defaultMode else mobility
    val activeCriterion get() = if (useDefaultPreferences) defaultCriterion ?: RouteType.FASTEST else criterion
    val requiresCar get() = activeMode == MobilityMode.COCHE && activeCriterion == RouteType.CHEAPEST

    val carProblem: String?
        get() {
            if (!requiresCar) return null
            val name = if (useDefaultPreferences) defaultMobility else vehicleName
            val car = cars.firstOrNull { it.nombre.equals(name, ignoreCase = true) }
                ?: return "Selecciona un coche para calcular la ruta más económica."
            val consumption = car.consumoMedio
            return when {
                consumption == null || !consumption.isFinite() || consumption <= 0.0 ->
                    "Indica un consumo medio positivo para «${car.nombre}» en Vehículos."
                car.tipoEnergia.isNullOrBlank() -> "Indica el tipo de energía de «${car.nombre}» en Vehículos."
                else -> null
            }
        }
}

/** Selección de la ruta óptima y presentación del resultado de HU-13 a HU-16. */
class RouteViewModel(
    private val routeService: RouteService,
    private val routeCostService: RouteCostService,
    private val vehicleRepository: VehicleRepository,
    private val routePreferencesRepository: RoutePreferencesRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(RouteUiState())
    val uiState: StateFlow<RouteUiState> = _uiState.asStateFlow()
    private var calculationJob: Job? = null
    private var deletionSession: Session? = null

    fun onSessionChanged(isAuthenticated: Boolean) {
        calculationJob?.cancel()
        deletionSession = null
        if (!isAuthenticated) {
            _uiState.value = RouteUiState()
            return
        }

        _uiState.value = RouteUiState()
        refreshPreferences(applyToSelection = true)
        refreshSavedRoutes()
    }

    fun refreshPreferences(applyToSelection: Boolean = false) {
        val email = sessionManager.sesionActiva
            ?.takeIf { it.autenticado }
            ?.email
            ?: return
        val defaultMobility = runCatching { vehicleRepository.findDefaultMobility(email) }.getOrNull()
        val storedRouteType = runCatching { routePreferencesRepository.findDefaultRouteType(email) }.getOrNull()
        val defaultCriterion = storedRouteType?.let(RouteType::fromValue) ?: RouteType.FASTEST

        val vehicles = runCatching { vehicleRepository.findAllByUser(email) }.getOrDefault(emptyList())
        updateSelection { state ->
            val preferencesChanged =
                !defaultMobility.equals(state.defaultMobility, ignoreCase = true) ||
                    defaultCriterion != state.defaultCriterion
            val updated = state.copy(
                defaultMobility = defaultMobility,
                defaultCriterion = defaultCriterion,
                vehicles = vehicles
            )
            if (applyToSelection || preferencesChanged) {
                val resolvedMobility = updated.defaultMode ?: MobilityMode.COCHE
                updated.copy(
                    mobility = resolvedMobility,
                    vehicleName = updated.defaultVehicle?.nombre
                        ?: if (resolvedMobility == MobilityMode.COCHE) state.vehicleName else null,
                    useDefaultPreferences = state.useDefaultPreferences && updated.defaultMode != null,
                    criterion = defaultCriterion
                )
            } else {
                updated
            }
        }
    }

    fun onPlacesChanged(places: List<PlaceOfInterest>) {
        val names = places.map { it.nombre }
        updateSelection { state ->
            val origin = state.originName.takeIf { it in names }
                ?: places.firstOrNull()?.nombre.orEmpty()
            val destination = state.destinationName.takeIf { it in names }
                ?: places.firstOrNull { it.nombre != origin }?.nombre
                ?: origin
            state.copy(originName = origin, destinationName = destination)
        }
    }

    fun onVehiclesChanged(vehicles: List<Vehicle>) {
        updateSelection { state ->
            val updated = state.copy(vehicles = vehicles)
            val cars = updated.cars
            val selected = cars.firstOrNull { it.nombre.equals(state.vehicleName, ignoreCase = true) }
                ?: cars.firstOrNull { it.nombre.equals(state.defaultMobility, ignoreCase = true) }
                ?: cars.firstOrNull()
            updated.copy(
                vehicleName = if (state.mobility == MobilityMode.COCHE) selected?.nombre
                    else state.vehicleName?.takeIf { name -> vehicles.any { it.nombre == name } },
                useDefaultPreferences = state.useDefaultPreferences && updated.defaultMode != null
            )
        }
    }

    fun onOriginSelected(value: String) = updateSelection { it.copy(originName = value) }

    fun onDestinationSelected(value: String) = updateSelection { it.copy(destinationName = value) }

    fun swapPlaces() = updateSelection {
        it.copy(originName = it.destinationName, destinationName = it.originName)
    }

    fun onMobilitySelected(value: MobilityMode) = updateSelection { state ->
        if (value == state.mobility) return@updateSelection state
        state.copy(
            mobility = value,
            vehicleName = if (value == MobilityMode.COCHE) {
                state.cars.firstOrNull { it.nombre == state.defaultMobility }?.nombre
                    ?: state.cars.firstOrNull()?.nombre
            } else null
        )
    }

    fun onVehicleSelected(value: String?) = updateSelection { it.copy(vehicleName = value) }

    fun onCriterionSelected(value: RouteType) = updateSelection { it.copy(criterion = value) }

    fun onUseDefaultPreferencesChanged(value: Boolean) = updateSelection {
        it.copy(useDefaultPreferences = value)
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun calculateRoute() {
        val request = _uiState.value
        if (request.originName.isBlank() || request.destinationName.isBlank()) {
            showError("Añade al menos dos lugares de interés para calcular una ruta.")
            return
        }
        if (request.originName.equals(request.destinationName, ignoreCase = true)) {
            showError("El origen y el destino no pueden ser el mismo lugar.")
            return
        }
        request.carProblem?.let { message ->
            showError(message)
            return
        }

        calculationJob?.cancel()
        _uiState.update { it.copy(route = null, isRouteSaved = false, isCalculating = true, banner = null) }
        calculationJob = viewModelScope.launch {
            try {
                val calculated = routeService.getRoute(
                    originName = request.originName,
                    destinationName = request.destinationName,
                    mobility = request.mobility.valor.takeUnless { request.useDefaultPreferences },
                    vehicleName = request.vehicleName.takeUnless { request.useDefaultPreferences },
                    criterion = request.criterion.value.takeUnless { request.useDefaultPreferences }
                )

                val email = sessionManager.sesionActiva?.takeIf { it.autenticado }?.email
                val routeCost = when {
                    calculated.coste != null -> calculated.coste
                    calculated.movilidad == MobilityMode.COCHE.valor &&
                        calculated.vehiculo != null &&
                        email != null -> {
                        val target = calculated.vehiculo.normalizedVehicleName()
                        val car = vehicleRepository.findAllByUser(email).firstOrNull {
                            it.nombre.normalizedVehicleName() == target
                        }
                        car?.let {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    routeCostService.calculateCarRouteCost(
                                        RouteSummary(calculated.distanciaKm, calculated.duracionMin, it)
                                    )
                                }.getOrNull()
                            }
                        }
                    }
                    calculated.movilidad == MobilityMode.A_PIE.valor ||
                        calculated.movilidad == MobilityMode.BICICLETA.valor -> {
                        runCatching {
                            routeCostService.calculateCaloriesRouteCost(
                                route = RouteSummary(calculated.distanciaKm, calculated.duracionMin),
                                mobility = calculated.movilidad
                            )
                        }.getOrNull()
                    }
                    else -> null
                }
                val routeForUi = if (routeCost != null && calculated.coste == null) {
                    calculated.copy(coste = routeCost)
                } else {
                    calculated
                }

                _uiState.update {
                    it.copy(route = routeForUi, isRouteSaved = false, isCalculating = false, banner = null)
                }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: RuntimeException) {
                _uiState.update {
                    it.copy(
                        route = null,
                        isCalculating = false,
                        banner = StatusBanner(routeErrorMessage(ex), BannerKind.ERROR)
                    )
                }
            }
        }
    }

    fun refreshSavedRoutes() {
        try {
            val routes = routeService.getSavedRoutes()
            _uiState.update { state ->
                val selectedKey = state.selectedSavedRoute?.savedKey()
                state.copy(
                    savedRoutes = routes,
                    selectedSavedRoute = routes.firstOrNull { it.savedKey() == selectedKey },
                    isRouteSaved = state.route?.savedKey()?.let { key ->
                        routes.any { it.savedKey() == key }
                    } ?: false,
                    savedRoutesError = null
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    savedRoutes = emptyList(),
                    selectedSavedRoute = null,
                    savedRoutesError = if (ex is UnauthorizedActionException) {
                        "Acción no autorizada"
                    } else {
                        "No se pudieron consultar las rutas guardadas."
                    }
                )
            }
        }
    }

    fun selectSavedRoute(key: SavedRouteKey) {
        // La selección siempre se resuelve dentro del listado del usuario activo.
        refreshSavedRoutes()
        _uiState.update { state ->
            state.copy(selectedSavedRoute = state.savedRoutes.firstOrNull { it.savedKey() == key })
        }
    }

    fun closeSavedRoute() {
        cancelSavedRouteDeletion()
        _uiState.update { it.copy(selectedSavedRoute = null) }
    }

    fun requestSavedRouteDeletion(key: SavedRouteKey) {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) {
            cancelSavedRouteDeletion()
            showSavedRoutesError(UnauthorizedActionException().message.orEmpty())
            return
        }

        val route = _uiState.value.savedRoutes.firstOrNull { it.savedKey() == key.normalized() }
        if (route == null) {
            cancelSavedRouteDeletion()
            showSavedRoutesError(SavedRouteNotFoundException().message.orEmpty())
            return
        }

        deletionSession = session
        _uiState.update { it.copy(savedRoutePendingDeletion = route, savedRoutesBanner = null) }
    }

    fun cancelSavedRouteDeletion() {
        deletionSession = null
        _uiState.update { it.copy(savedRoutePendingDeletion = null) }
    }

    fun confirmSavedRouteDeletion() {
        val route = _uiState.value.savedRoutePendingDeletion ?: return
        val ownerSession = deletionSession
        cancelSavedRouteDeletion()

        // Una confirmación pendiente no puede actuar sobre una sesión distinta.
        if (ownerSession?.autenticado != true || sessionManager.sesionActiva !== ownerSession) {
            onSessionChanged(sessionManager.sesionActiva?.autenticado == true)
            showSavedRoutesError(UnauthorizedActionException().message.orEmpty())
            return
        }

        val key = route.savedKey()
        try {
            routeService.deleteSavedRoute(key)
            refreshSavedRoutes()
            _uiState.update { state ->
                val deletedCurrentRoute = state.route?.savedKey() == key
                state.copy(
                    isRouteSaved = state.isRouteSaved && !deletedCurrentRoute,
                    banner = state.banner.takeUnless { deletedCurrentRoute },
                    savedRoutesBanner = StatusBanner("Ruta eliminada correctamente.", BannerKind.SUCCESS)
                )
            }
        } catch (ex: SavedRouteNotFoundException) {
            refreshSavedRoutes()
            showSavedRoutesError(ex.message.orEmpty())
        } catch (ex: UnauthorizedActionException) {
            refreshSavedRoutes()
            showSavedRoutesError(ex.message.orEmpty())
        } catch (ex: RuntimeException) {
            showSavedRoutesError("No se pudo eliminar la ruta guardada.")
        }
    }

    fun dismissSavedRoutesBanner() {
        _uiState.update { it.copy(savedRoutesBanner = null) }
    }

    private fun showSavedRoutesError(message: String) {
        _uiState.update { it.copy(savedRoutesBanner = StatusBanner(message, BannerKind.ERROR)) }
    }

    fun saveCurrentRoute() {
        val currentRoute = _uiState.value.route
        try {
            val saved = routeService.saveRoute(currentRoute)
            _uiState.update {
                it.copy(
                    route = saved,
                    isRouteSaved = true,
                    banner = StatusBanner(
                        message = "Ruta \"${saved.origen} → ${saved.destino}\" guardada correctamente.",
                        kind = BannerKind.SUCCESS
                    )
                )
            }
            refreshSavedRoutes()
        } catch (ex: DuplicateRouteException) {
            _uiState.update {
                it.copy(
                    isRouteSaved = true,
                    banner = StatusBanner(
                        message = ex.message ?: "Esta ruta ya está guardada.",
                        kind = BannerKind.INFO
                    )
                )
            }
            refreshSavedRoutes()
        } catch (ex: RouteNotCalculatedException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No hay ruta calculada.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        } catch (ex: UnauthorizedActionException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = "Inicia sesión para guardar rutas.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo guardar la ruta.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    fun toggleSavedRouteFavorite(key: SavedRouteKey) {
        try {
            val updatedList = routeService.toggleFavoriteRoute(key)
            val updatedRoute = updatedList.firstOrNull { it.savedKey() == key }
            val message = if (updatedRoute?.favorito == true) {
                "Ruta añadida a favoritos."
            } else {
                "Ruta quitada de favoritos."
            }
            val feedback = StatusBanner(message = message, kind = BannerKind.SUCCESS)
            _uiState.update { state ->
                state.copy(
                    savedRoutes = updatedList,
                    selectedSavedRoute = state.selectedSavedRoute?.let { sel ->
                        if (sel.savedKey() == key && updatedRoute != null) updatedRoute else sel
                    },
                    route = if (state.route?.savedKey() == key && updatedRoute != null) {
                        updatedRoute
                    } else {
                        state.route
                    },
                    banner = feedback,
                    savedRoutesBanner = feedback
                )
            }
        } catch (ex: RuntimeException) {
            val feedback = StatusBanner(
                message = ex.message ?: "No se pudo actualizar el favorito de la ruta.",
                kind = BannerKind.ERROR
            )
            _uiState.update {
                it.copy(
                    banner = feedback,
                    savedRoutesBanner = feedback
                )
            }
        }
    }

    private fun updateSelection(transform: (RouteUiState) -> RouteUiState) {
        val current = _uiState.value
        val updated = transform(current)
        if (updated == current) return
        calculationJob?.cancel()
        _uiState.value = updated.copy(route = null, isRouteSaved = false, isCalculating = false, banner = null)
    }

    private fun showError(message: String) {
        _uiState.update {
            it.copy(route = null, isCalculating = false, banner = StatusBanner(message, BannerKind.ERROR))
        }
    }

    private fun routeErrorMessage(error: RuntimeException): String = when (error) {
        is UnauthorizedActionException -> "Inicia sesión para calcular una ruta."
        is OriginPlaceNotFoundException -> "El lugar de origen ya no está en tus lugares guardados."
        is DestinationPlaceNotFoundException -> "El lugar de destino ya no está en tus lugares guardados."
        is SameRoutePlaceException -> "El origen y el destino no pueden ser el mismo lugar."
        is MissingMobilityException -> "No hay una movilidad predeterminada. Elige cómo quieres viajar."
        is InvalidMobilityException -> "El modo de movilidad seleccionado no es válido."
        is InvalidRouteCriterionException -> "El criterio de ruta seleccionado no es válido."
        is RouteVehicleNotFoundException -> "Selecciona un vehículo registrado para esta ruta."
        is VehicleMobilityMismatchException -> "El vehículo seleccionado no corresponde a esta movilidad."
        is InvalidRouteVehicleConsumptionException -> "Revisa el consumo medio del coche en Vehículos."
        is InvalidRouteVehicleEnergyException -> "Indica el tipo de energía del coche en Vehículos."
        is EnergyPriceUnavailableException -> "No se pudo consultar el precio actual de la energía."
        is RouteNotFoundException -> "No se encontró una ruta entre esos lugares para esta movilidad."
        is RouteServiceUnavailableException -> error.message
            ?.takeIf { it.isNotBlank() && it != "Servicio de rutas no disponible" }
            ?: "El servicio de rutas no está disponible. Inténtalo de nuevo más tarde."
        else -> error.message?.takeIf(String::isNotBlank) ?: "No se pudo calcular la ruta."
    }
}
