package es.uji.wise.maps.ui.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uji.wise.maps.model.DestinationPlaceNotFoundException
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
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteServiceUnavailableException
import es.uji.wise.maps.model.RouteSummary
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.RouteVehicleNotFoundException
import es.uji.wise.maps.model.SameRoutePlaceException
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
    val criterion: RouteType = RouteType.FASTEST,
    val useDefaultPreferences: Boolean = false,
    val defaultMobility: String? = null,
    val defaultCriterion: RouteType? = null,
    val route: Route? = null,
    val isCalculating: Boolean = false,
    val banner: StatusBanner? = null
)

/** State and actions for HU-13 route requests and their presentation (with HU-14 car cost & HU-22 preferences). */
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

    fun onSessionChanged(isAuthenticated: Boolean) {
        calculationJob?.cancel()
        if (!isAuthenticated) {
            _uiState.value = RouteUiState()
            return
        }

        _uiState.value = RouteUiState()
        refreshPreferences(applyToSelection = true)
    }

    fun refreshPreferences(applyToSelection: Boolean = false) {
        val email = sessionManager.sesionActiva
            ?.takeIf { it.autenticado }
            ?.email
            ?: return
        val defaultMobility = runCatching { vehicleRepository.findDefaultMobility(email) }.getOrNull()
        val storedRouteType = runCatching { routePreferencesRepository.findDefaultRouteType(email) }.getOrNull()
        val defaultCriterion = storedRouteType?.let(RouteType::fromValue) ?: RouteType.FASTEST

        _uiState.update { state ->
            val preferencesChanged =
                !defaultMobility.equals(state.defaultMobility, ignoreCase = true) ||
                    defaultCriterion != state.defaultCriterion
            val updated = state.copy(
                defaultMobility = defaultMobility,
                defaultCriterion = defaultCriterion
            )
            if (applyToSelection || preferencesChanged) {
                val matchedVehicle = defaultMobility?.let { preferred ->
                    val target = preferred.normalizedVehicleName()
                    runCatching { vehicleRepository.findAllByUser(email) }
                        .getOrDefault(emptyList())
                        .firstOrNull { it.nombre.normalizedVehicleName() == target }
                }
                val resolvedMobility = defaultMobility?.let(MobilityMode::fromString)
                    ?: matchedVehicle?.tipo?.let(MobilityMode::fromString)
                    ?: MobilityMode.COCHE
                updated.copy(
                    mobility = resolvedMobility,
                    vehicleName = matchedVehicle?.nombre
                        ?: if (resolvedMobility == MobilityMode.COCHE) state.vehicleName else null,
                    criterion = defaultCriterion
                )
            } else {
                updated
            }
        }
    }

    fun onPlacesChanged(places: List<PlaceOfInterest>) {
        val names = places.map { it.nombre }
        _uiState.update { state ->
            val origin = state.originName.takeIf { it in names }
                ?: places.firstOrNull()?.nombre.orEmpty()
            val destination = state.destinationName.takeIf { it in names }
                ?: places.firstOrNull { it.nombre != origin }?.nombre
                ?: origin
            val selectionChanged = origin != state.originName || destination != state.destinationName
            state.copy(
                originName = origin,
                destinationName = destination,
                route = state.route.takeUnless { selectionChanged },
                isCalculating = if (selectionChanged) false else state.isCalculating,
                banner = if (selectionChanged) null else state.banner
            )
        }
    }

    fun onVehiclesChanged(vehicles: List<Vehicle>) {
        _uiState.update { state ->
            if (state.mobility != MobilityMode.COCHE) return@update state
            val cars = vehicles.filter { MobilityMode.fromString(it.tipo) == MobilityMode.COCHE }
            val preferredCar = state.defaultMobility?.let { preferred ->
                cars.firstOrNull { it.nombre.equals(preferred, ignoreCase = true) }?.nombre
            }
            val selectedVehicle = state.vehicleName?.takeIf { selected ->
                cars.any { it.nombre.equals(selected, ignoreCase = true) }
            } ?: preferredCar ?: cars.firstOrNull()?.nombre
            if (selectedVehicle == state.vehicleName) state else state.copy(vehicleName = selectedVehicle)
        }
    }

    fun onOriginSelected(value: String) = updateSelection { it.copy(originName = value) }

    fun onDestinationSelected(value: String) = updateSelection { it.copy(destinationName = value) }

    fun swapPlaces() = updateSelection {
        it.copy(originName = it.destinationName, destinationName = it.originName)
    }

    fun onMobilitySelected(value: MobilityMode) = updateSelection { state ->
        state.copy(
            mobility = value,
            vehicleName = if (value == MobilityMode.COCHE) state.vehicleName else null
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
        if (!request.useDefaultPreferences &&
            request.mobility == MobilityMode.COCHE &&
            request.criterion == RouteType.CHEAPEST &&
            request.vehicleName == null
        ) {
            showError("Selecciona un coche para calcular la ruta más económica.")
            return
        }

        calculationJob?.cancel()
        _uiState.update { it.copy(route = null, isCalculating = true, banner = null) }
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
                    it.copy(route = routeForUi, isCalculating = false, banner = null)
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

    private fun updateSelection(transform: (RouteUiState) -> RouteUiState) {
        calculationJob?.cancel()
        _uiState.update { current ->
            transform(current).copy(route = null, isCalculating = false, banner = null)
        }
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
