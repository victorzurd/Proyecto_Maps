package es.uji.wise.maps.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import es.uji.wise.maps.BuildConfig
import es.uji.wise.maps.model.AppState
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.User
import es.uji.wise.maps.repository.AppStateRepository
import es.uji.wise.maps.repository.CrashSafePlaceRepository
import es.uji.wise.maps.repository.CrashSafeRoutePreferencesRepository
import es.uji.wise.maps.repository.CrashSafeRouteRepository
import es.uji.wise.maps.repository.CrashSafeStore
import es.uji.wise.maps.repository.CrashSafeUserRepository
import es.uji.wise.maps.repository.CrashSafeVehicleRepository
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryUserRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.UserRepository
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.AccountDeletionService
import es.uji.wise.maps.service.AppStateService
import es.uji.wise.maps.service.AuthService
import es.uji.wise.maps.service.StartupResult
import es.uji.wise.maps.service.CarRouteCostStrategy
import es.uji.wise.maps.service.CrashRecoveryService
import es.uji.wise.maps.service.CyclingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.FavoriteService
import es.uji.wise.maps.service.MapProvider
import es.uji.wise.maps.service.OpenRouteServiceMapProvider
import es.uji.wise.maps.service.OpenRouteServiceRouteProvider
import es.uji.wise.maps.service.PlaceService
import es.uji.wise.maps.service.RouteCostService
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RoutePreferencesService
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import es.uji.wise.maps.service.WalkingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.pricing.DatosGobFuelPriceAdapter
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import es.uji.wise.maps.service.pricing.ReeElectricityPriceAdapter
import es.uji.wise.maps.ui.auth.AuthViewModel
import es.uji.wise.maps.ui.places.PlacesViewModel
import es.uji.wise.maps.ui.preferences.RoutePreferencesViewModel
import es.uji.wise.maps.ui.routes.RouteViewModel
import es.uji.wise.maps.ui.vehicles.VehiclesViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Contenedor de inyección de dependencias manual de Wise Maps.
 * Centraliza el cableado entre repositorios (en memoria con respaldo local síncrono
 * mediante SharedPreferences, Gson y CrashSafeStore), servicios de dominio y ViewModels.
 */
class WiseAppContainer private constructor(
    rawUserRepository: UserRepository,
    rawPlaceRepository: PlaceRepository,
    rawVehicleRepository: VehicleRepository,
    val sessionManager: SessionManager,
    mapProvider: MapProvider,
    routeProvider: RouteProvider,
    fuelPriceProvider: FuelPriceProvider,
    electricityPriceProvider: ElectricityPriceProvider,
    energyPriceCache: EnergyPriceCache,
    rawRoutePreferencesRepository: RoutePreferencesRepository,
    rawRouteRepository: RouteRepository,
    appStateRepository: AppStateRepository?,
    val crashSafeStore: CrashSafeStore?,
    @Suppress("UNUSED_PARAMETER") internalMarker: Unit
) {
    constructor(
        includeDemoAccount: Boolean = true,
        userRepository: UserRepository = InMemoryUserRepository(
            initialUsers = if (!includeDemoAccount) emptyList() else listOf(
                User("Juan Pérez", "juan@example.com", "Pass1234")
            )
        ),
        placeRepository: PlaceRepository = InMemoryPlaceRepository(
            initialPlaces = if (!includeDemoAccount) emptyMap() else mapOf(
                "juan@example.com" to listOf(
                    PlaceOfInterest(
                        nombre = "Universitat Jaume I",
                        latitud = 39.9945,
                        longitud = -0.0688,
                        favorito = true,
                        ordenAlta = 1
                    ),
                    PlaceOfInterest(
                        nombre = "Castellón de la Plana",
                        latitud = 39.9864,
                        longitud = -0.0513,
                        favorito = false,
                        ordenAlta = 2
                    ),
                    PlaceOfInterest(
                        nombre = "Valencia",
                        latitud = 39.4699,
                        longitud = -0.3763,
                        favorito = true,
                        ordenAlta = 3
                    )
                )
            )
        ),
        vehicleRepository: VehicleRepository = InMemoryVehicleRepository(),
        sessionManager: SessionManager = SessionManager(),
        mapProvider: MapProvider = OpenRouteServiceMapProvider(BuildConfig.ORS_API_KEY),
        routeProvider: RouteProvider = OpenRouteServiceRouteProvider(BuildConfig.ORS_API_KEY),
        fuelPriceProvider: FuelPriceProvider = DatosGobFuelPriceAdapter(),
        electricityPriceProvider: ElectricityPriceProvider = ReeElectricityPriceAdapter(),
        energyPriceCache: EnergyPriceCache = EnergyPriceCache.instance,
        routePreferencesRepository: RoutePreferencesRepository = InMemoryRoutePreferencesRepository(),
        routeRepository: RouteRepository = InMemoryRouteRepository(),
        appStateRepository: AppStateRepository? = null,
        crashSafeStore: CrashSafeStore? = null
    ) : this(
        rawUserRepository = userRepository,
        rawPlaceRepository = placeRepository,
        rawVehicleRepository = vehicleRepository,
        sessionManager = sessionManager,
        mapProvider = mapProvider,
        routeProvider = routeProvider,
        fuelPriceProvider = fuelPriceProvider,
        electricityPriceProvider = electricityPriceProvider,
        energyPriceCache = energyPriceCache,
        rawRoutePreferencesRepository = routePreferencesRepository,
        rawRouteRepository = routeRepository,
        appStateRepository = appStateRepository,
        crashSafeStore = crashSafeStore,
        internalMarker = Unit
    )

    private val _recoveryMessage = MutableStateFlow<String?>(null)
    val recoveryMessage: StateFlow<String?> = _recoveryMessage.asStateFlow()

    val crashRecoveryService: CrashRecoveryService? = crashSafeStore?.let { store ->
        CrashRecoveryService(
            store = store,
            placeRepository = rawPlaceRepository,
            vehicleRepository = rawVehicleRepository,
            routeRepository = rawRouteRepository,
            routePreferencesRepository = rawRoutePreferencesRepository,
            sessionManager = sessionManager,
            userRepository = rawUserRepository
        )
    }

    val userRepository: UserRepository =
        if (crashSafeStore != null) CrashSafeUserRepository(rawUserRepository, crashSafeStore) else rawUserRepository
    val placeRepository: PlaceRepository =
        if (crashRecoveryService != null) CrashSafePlaceRepository(rawPlaceRepository, crashRecoveryService) else rawPlaceRepository
    val vehicleRepository: VehicleRepository =
        if (crashRecoveryService != null) CrashSafeVehicleRepository(rawVehicleRepository, crashRecoveryService) else rawVehicleRepository
    val routePreferencesRepository: RoutePreferencesRepository =
        if (crashRecoveryService != null) CrashSafeRoutePreferencesRepository(rawRoutePreferencesRepository, crashRecoveryService) else rawRoutePreferencesRepository
    val routeRepository: RouteRepository =
        if (crashRecoveryService != null) CrashSafeRouteRepository(rawRouteRepository, crashRecoveryService) else rawRouteRepository

    private val persistence = appStateRepository?.let { AppStateService(it, sessionManager) }
    private val restoredUsers = mutableMapOf<String, AppPresentation>()
    private val current = MutableStateFlow(AppPresentation())
    val presentation = current.asStateFlow()

    fun selectDestination(destination: WiseDestination) {
        val email = sessionManager.sesionActiva?.takeIf { it.autenticado }?.email ?: return
        val previous = restoredUsers[email] ?: return
        current.value = previous.copy(destination = destination)
        restoredUsers[email] = current.value
    }

    init {
        crashRecoveryService?.hydrateUsers()
        onSessionActiveChanged()
        restoreAppState()
    }

    fun onSessionActiveChanged() {
        val recovery = crashRecoveryService ?: return
        if (sessionManager.sesionActiva?.autenticado == true) {
            val result = recovery.recoverAfterRestart()
            if (result.recoveryMessage != null) {
                _recoveryMessage.value = result.recoveryMessage
            }
        }
    }

    fun dismissRecoveryMessage() {
        _recoveryMessage.value = null
    }

    // Los repositorios viven durante todo el proceso, incluso al rotar o cambiar de cuenta.
    fun restoreAppState() {
        val email = sessionManager.sesionActiva?.takeIf { it.autenticado }?.email
        if (email == null) {
            restoredUsers.clear()
            current.value = AppPresentation()
            return
        }
        restoredUsers[email]?.let {
            current.value = it
            return
        }

        val initial = snapshot(email)
        val result = persistence?.start(initialState = initial)
        val state = (result as? StartupResult.Restored)?.state ?: initial
        val hasCrashSafeSnapshot = crashSafeStore?.loadConfirmedState(email) != null
        if (!hasCrashSafeSnapshot && state != initial) {
            // Una copia vacía también sustituye los lugares de demostración.
            initial.lugares.forEach { placeRepository.deleteByName(email, it.nombre) }
            state.lugares.forEach { placeRepository.save(email, it) }
            state.vehiculos.forEach { vehicleRepository.save(email, it) }
            state.rutasGuardadas.forEach { routeRepository.save(email, it) }
            state.movilidadDefecto?.let { vehicleRepository.saveDefaultMobility(email, it) }
            state.tipoRutaDefecto?.let { routePreferencesRepository.saveDefaultRouteType(email, it) }
        }
        current.value = state.presentation()
        restoredUsers[email] = current.value
    }

    fun saveAppState() {
        val email = sessionManager.sesionActiva?.takeIf { it.autenticado }?.email ?: return
        val service = persistence ?: return
        val previous = restoredUsers[email] ?: return
        val state = snapshot(email).copy(
            lastScreen = previous.destination.name,
            savedAtMillis = System.currentTimeMillis()
        )
        service.closeNormally(state)
        current.value = state.presentation()
        restoredUsers[email] = current.value
    }

    private fun snapshot(email: String) = AppState(
        lugares = placeRepository.findAllByUser(email),
        vehiculos = vehicleRepository.findAllByUser(email),
        rutasGuardadas = routeRepository.findAllByUser(email),
        tipoRutaDefecto = routePreferencesRepository.findDefaultRouteType(email),
        movilidadDefecto = vehicleRepository.findDefaultMobility(email)
    )

    val authService: AuthService = AuthService(userRepository, sessionManager)
    val accountDeletionService = AccountDeletionService(
        userRepository, placeRepository, vehicleRepository, routeRepository,
        routePreferencesRepository, sessionManager, appStateRepository = appStateRepository
    )
    val placeService: PlaceService = PlaceService(placeRepository, sessionManager, mapProvider)
    val vehicleService: VehicleService = VehicleService(vehicleRepository, sessionManager)
    val routeCostService: RouteCostService = RouteCostService(
        sessionManager = sessionManager,
        fuelPriceProvider = fuelPriceProvider,
        electricityPriceProvider = electricityPriceProvider,
        priceCache = energyPriceCache
    )
    val routePreferencesService = RoutePreferencesService(routePreferencesRepository, sessionManager)
    val favoriteService = FavoriteService(
        placeRepository = placeRepository,
        vehicleRepository = vehicleRepository,
        routeRepository = routeRepository,
        sessionManager = sessionManager
    )
    val routeService: RouteService = RouteService(
        placeRepository = placeRepository,
        vehicleRepository = vehicleRepository,
        routePreferencesRepository = routePreferencesRepository,
        sessionManager = sessionManager,
        routeProvider = routeProvider,
        routeCostStrategies = RouteCostStrategyRegistry(
            listOf(
                CarRouteCostStrategy(
                    fuelPriceProvider = fuelPriceProvider,
                    electricityPriceProvider = electricityPriceProvider,
                    priceCache = energyPriceCache
                ),
                CyclingCaloriesRouteCostStrategy(),
                WalkingCaloriesRouteCostStrategy()
            )
        ),
        routeRepository = routeRepository
    )

    val routePreferencesViewModelFactory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RoutePreferencesViewModel(routePreferencesService, vehicleService) as T
    }

    val routeViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RouteViewModel(
                routeService = routeService,
                routeCostService = routeCostService,
                vehicleRepository = vehicleRepository,
                routePreferencesRepository = routePreferencesRepository,
                sessionManager = sessionManager
            ) as T
        }
    }

    val authViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(
                authService = authService,
                accountDeletionService = accountDeletionService,
                userRepository = userRepository,
                sessionManager = sessionManager
            ) as T
        }
    }

    val placesViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlacesViewModel(
                placeService = placeService,
                sessionManager = sessionManager
            ) as T
        }
    }

    val vehiclesViewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VehiclesViewModel(
                vehicleService = vehicleService,
                sessionManager = sessionManager
            ) as T
        }
    }
}

/**
 * Grafo de aplicación retenido en memoria durante la vida del proceso para
 * preservar usuarios, lugares y sesión activa ante rotaciones de pantalla.
 */
object WiseAppGraph {
    @Volatile
    private var instance: WiseAppContainer? = null

    val container: WiseAppContainer
        get() = getOrCreate { WiseAppContainer() }

    fun getOrCreate(factory: () -> WiseAppContainer): WiseAppContainer {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: factory().also { instance = it }
        }
    }
}
