package es.uji.wise.maps.integration

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.DestinationPlaceNotFoundException
import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.model.InvalidMobilityException
import es.uji.wise.maps.model.MissingMobilityException
import es.uji.wise.maps.model.OriginPlaceNotFoundException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteServiceUnavailableException
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.RouteVehicleNotFoundException
import es.uji.wise.maps.model.SameRoutePlaceException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.CarRouteCostStrategy
import es.uji.wise.maps.service.CyclingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteProviderRequest
import es.uji.wise.maps.service.RouteProviderResult
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.WalkingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** HU-13 integration tests: domain facade and repositories with mocked routing and pricing providers. */
class HU13RouteServiceIntegrationTest {
    private val userEmail = "juan@example.com"
    private val origin = PlaceOfInterest("Castellón de la Plana", 39.9864, -0.0513)
    private val destination = PlaceOfInterest("Valencia", 39.4699, -0.3763)
    private val firstGeometry = listOf(
        RouteCoordinate(origin.latitud, origin.longitud),
        RouteCoordinate(39.8, -0.2),
        RouteCoordinate(destination.latitud, destination.longitud)
    )

    private val car = Vehicle(
        nombre = "Mi Coche",
        tipo = "coche",
        tipoEnergia = "combustible",
        consumoMedio = 5.0
    )

    @Test
    fun `E1 ruta valida conserva los datos y solicita el perfil correspondiente`() = runBlocking {
        val providerCalls = AtomicInteger()
        val captured = AtomicReference<RouteProviderRequest>()
        val fixture = fixture(provider = RouteProvider { request ->
            providerCalls.incrementAndGet()
            captured.set(request)
            listOf(
                result(distanceKm = 74.0, durationMin = 58.0),
                result(distanceKm = 70.0, durationMin = 62.0)
            )
        })

        val route = fixture.service.getRoute(
            originName = origin.nombre,
            destinationName = destination.nombre,
            mobility = "coche",
            vehicleName = "Mi Coche",
            criterion = "más rápida"
        )

        assertEquals("Castellón de la Plana", route.origen)
        assertEquals("Valencia", route.destino)
        assertEquals("coche", route.movilidad)
        assertEquals("Mi Coche", route.vehiculo)
        assertEquals("más rápida", route.criterio)
        assertEquals(74.0, route.distanciaKm)
        assertEquals(58.0, route.duracionMin)
        assertEquals(firstGeometry, route.trayecto)
        assertNull(route.coste)
        assertEquals("driving-car", captured.get().profile)
        assertEquals("fastest", captured.get().preference)
        assertEquals(1, providerCalls.get())
        assertEquals(route, fixture.service.routeUpdates.value)
    }

    @Test
    fun `E2 requiere autenticacion y no consulta el servicio de rutas mockeado`() {
        val mockedProvider = mock(RouteProvider::class.java)
        val fixture = fixture(authenticated = false, provider = mockedProvider)

        assertThrows(UnauthorizedActionException::class.java) {
            runBlocking { fixture.service.getRoute(origin.nombre, destination.nombre, "coche") }
        }
        verifyNoInteractions(mockedProvider)
    }

    @Test
    fun `E3 rechaza un origen que no pertenece al usuario sin invocar RouteProvider`() {
        val mockedProvider = mock(RouteProvider::class.java)
        val fixture = fixture(provider = mockedProvider)

        assertThrows(OriginPlaceNotFoundException::class.java) {
            runBlocking { fixture.service.getRoute("Madrid", destination.nombre, "coche") }
        }
        verifyNoInteractions(mockedProvider)
    }

    @Test
    fun `E4 rechaza un destino que no pertenece al usuario`() {
        val calls = AtomicInteger()
        val fixture = fixture(provider = RouteProvider { calls.incrementAndGet(); listOf(result()) })

        assertThrows(DestinationPlaceNotFoundException::class.java) {
            runBlocking { fixture.service.getRoute(origin.nombre, "Alicante", "coche") }
        }
        assertEquals(0, calls.get())
    }

    @Test
    fun `E5 rechaza una movilidad desconocida antes de llamar al proveedor`() {
        val calls = AtomicInteger()
        val fixture = fixture(provider = RouteProvider { calls.incrementAndGet(); listOf(result()) })

        assertThrows(InvalidMobilityException::class.java) {
            runBlocking { fixture.service.getRoute(origin.nombre, destination.nombre, "patinete") }
        }
        assertEquals(0, calls.get())
    }

    @Test
    fun `E6 rechaza origen y destino iguales sin llamar al proveedor`() {
        val calls = AtomicInteger()
        val fixture = fixture(provider = RouteProvider { calls.incrementAndGet(); listOf(result()) })

        val error = assertThrows(SameRoutePlaceException::class.java) {
            runBlocking { fixture.service.getRoute(destination.nombre, destination.nombre, "coche") }
        }

        assertEquals("El origen y el destino no pueden ser el mismo lugar", error.message)
        assertEquals(0, calls.get())
    }

    @Test
    fun `E7 convierte un fallo del proveedor en servicio no disponible`() {
        val fixture = fixture(provider = RouteProvider { throw RouteServiceUnavailableException() })

        assertThrows(RouteServiceUnavailableException::class.java) {
            runBlocking { fixture.service.getRoute(origin.nombre, destination.nombre, "coche") }
        }
        assertNull(fixture.service.routeUpdates.value)
    }

    @Test
    fun `E8 propaga que no se ha encontrado ninguna ruta`() {
        val fixture = fixture(provider = RouteProvider { throw RouteNotFoundException() })

        assertThrows(RouteNotFoundException::class.java) {
            runBlocking { fixture.service.getRoute(origin.nombre, destination.nombre, "coche") }
        }
        assertNull(fixture.service.routeUpdates.value)
    }

    @Test
    fun `E9 aplica movilidad y criterio por defecto desde VehicleRepository y RoutePreferencesRepository`() = runBlocking {
        val captured = AtomicReference<RouteProviderRequest>()
        val fixture = fixture(
            defaultMobility = "Mi Coche",
            defaultRouteType = RouteType.SHORTEST.value,
            provider = RouteProvider { request ->
                captured.set(request)
                listOf(result(distanceKm = 74.0, durationMin = 58.0), result(distanceKm = 70.0, durationMin = 62.0))
            }
        )

        val route = fixture.service.getRoute(origin.nombre, destination.nombre)

        assertEquals("coche", route.movilidad)
        assertEquals("Mi Coche", route.vehiculo)
        assertEquals("más corta", route.criterio)
        assertEquals(70.0, route.distanciaKm)
        assertEquals("shortest", captured.get().preference)
    }

    @Test
    fun `E10 requiere movilidad cuando el criterio se ha indicado`() {
        val calls = AtomicInteger()
        val fixture = fixture(provider = RouteProvider { calls.incrementAndGet(); listOf(result()) })

        assertThrows(MissingMobilityException::class.java) {
            runBlocking {
                fixture.service.getRoute(
                    origin.nombre,
                    destination.nombre,
                    mobility = null,
                    criterion = "más rápida"
                )
            }
        }
        assertEquals(0, calls.get())
    }

    @Test
    fun `la ruta mas economica en coche usa Mockito sobre FuelPriceProvider con cache Singleton`() = runBlocking<Unit> {
        val mockedFuelProvider = mock(FuelPriceProvider::class.java)
        `when`(mockedFuelProvider.getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)).thenReturn(2.0)

        val fixture = fixture(
            provider = RouteProvider {
                listOf(
                    result(distanceKm = 50.0, durationMin = 70.0),
                    result(distanceKm = 65.0, durationMin = 50.0)
                )
            },
            vehicles = listOf(car),
            fuelPriceProvider = mockedFuelProvider
        )

        val route = fixture.service.getRoute(
            origin.nombre,
            destination.nombre,
            mobility = "coche",
            vehicleName = "Mi Coche",
            criterion = "más económica"
        )

        assertEquals(50.0, route.distanciaKm)
        assertEquals(5.0, route.coste?.valor)
        assertEquals(CostUnit.EUROS, route.coste?.unidad)
        assertEquals("recommended", fixture.lastRequest.get().preference)
        verify(mockedFuelProvider, times(1)).getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)
    }

    @Test
    fun `la ruta mas economica en coche electrico convierte MWh a euros`() = runBlocking<Unit> {
        val electricCar = Vehicle(
            nombre = "Mi Coche eléctrico",
            tipo = "coche",
            tipoEnergia = "electricidad",
            consumoMedio = 18.0
        )
        val mockedElectricityProvider = mock(ElectricityPriceProvider::class.java)
        `when`(mockedElectricityProvider.getAverageElectricityPriceEurPerMWh()).thenReturn(100.0)

        val fixture = fixture(
            provider = RouteProvider { listOf(result(distanceKm = 100.0)) },
            vehicles = listOf(electricCar),
            electricityPriceProvider = mockedElectricityProvider
        )

        val route = fixture.service.getRoute(
            origin.nombre,
            destination.nombre,
            mobility = "coche",
            vehicleName = electricCar.nombre,
            criterion = "más económica"
        )

        assertEquals(1.8, route.coste?.valor)
        assertEquals(CostUnit.EUROS, route.coste?.unidad)
        verify(mockedElectricityProvider, times(1)).getAverageElectricityPriceEurPerMWh()
    }

    @Test
    fun `la ruta mas economica en bicicleta compara calorias`() = runBlocking {
        val fixture = fixture(provider = RouteProvider {
            listOf(result(distanceKm = 20.0), result(distanceKm = 12.0))
        })

        val route = fixture.service.getRoute(
            origin.nombre,
            destination.nombre,
            mobility = "bicicleta",
            criterion = "más económica"
        )

        assertEquals("cycling-regular", fixture.lastRequest.get().profile)
        assertEquals(12.0, route.distanciaKm)
        assertEquals(252.0, route.coste?.valor)
        assertEquals(CostUnit.KCAL, route.coste?.unidad)
    }

    @Test
    fun `la ruta mas economica a pie calcula calorias sin vehiculo`() = runBlocking {
        val fixture = fixture(provider = RouteProvider {
            listOf(result(distanceKm = 7.0), result(distanceKm = 5.0))
        })

        val route = fixture.service.getRoute(
            origin.nombre,
            destination.nombre,
            mobility = "a pie",
            criterion = "más económica"
        )

        assertEquals("foot-walking", fixture.lastRequest.get().profile)
        assertEquals(175.0, route.coste?.valor)
        assertEquals(CostUnit.KCAL, route.coste?.unidad)
        assertNull(route.vehiculo)
    }

    @Test
    fun `la economia en coche informa si faltan datos o precio oficial`() {
        val noVehicle = fixture(provider = RouteProvider { listOf(result()) })
        assertThrows(RouteVehicleNotFoundException::class.java) {
            runBlocking {
                noVehicle.service.getRoute(origin.nombre, destination.nombre, "coche", criterion = "más económica")
            }
        }

        val noPrice = fixture(
            provider = RouteProvider { listOf(result()) },
            vehicles = listOf(car),
            fuelPriceProvider = FuelPriceProvider { throw EnergyPriceUnavailableException() }
        )
        assertThrows(EnergyPriceUnavailableException::class.java) {
            runBlocking {
                noPrice.service.getRoute(
                    origin.nombre,
                    destination.nombre,
                    mobility = "coche",
                    vehicleName = car.nombre,
                    criterion = "más económica"
                )
            }
        }
    }

    @Test
    fun `descarta el resultado si cambia la sesion durante la llamada externa`() {
        val sessions = SessionManager(Session(userEmail, true))
        val provider = RouteProvider {
            sessions.sesionActiva = Session("ana@example.com", true)
            listOf(result())
        }
        val fixture = fixture(sessionManager = sessions, provider = provider)

        assertThrows(UnauthorizedActionException::class.java) {
            runBlocking { fixture.service.getRoute(origin.nombre, destination.nombre, "coche") }
        }
        assertNull(fixture.service.routeUpdates.value)
    }

    private fun fixture(
        authenticated: Boolean = true,
        defaultMobility: String? = null,
        defaultRouteType: String = RouteType.FASTEST.value,
        vehicles: List<Vehicle> = listOf(car),
        provider: RouteProvider,
        fuelPriceProvider: FuelPriceProvider = FuelPriceProvider { 1.5 },
        electricityPriceProvider: ElectricityPriceProvider = ElectricityPriceProvider { 100.0 },
        places: List<PlaceOfInterest> = listOf(origin, destination),
        sessionManager: SessionManager = SessionManager(
            if (authenticated) Session(userEmail, true) else Session(userEmail, false)
        )
    ): Fixture {
        val capturedRequest = AtomicReference<RouteProviderRequest>()
        val observedProvider = RouteProvider { request ->
            capturedRequest.set(request)
            provider.calculateRoutes(request)
        }
        val placeRepository = InMemoryPlaceRepository(mapOf(userEmail to places))
        val vehicleRepository = InMemoryVehicleRepository(
            initialVehicles = mapOf(userEmail to vehicles),
            initialDefaultMobility = defaultMobility?.let { mapOf(userEmail to it) } ?: emptyMap()
        )
        val routePreferencesRepository = InMemoryRoutePreferencesRepository(
            mapOf(userEmail to defaultRouteType)
        )
        val service = RouteService(
            placeRepository = placeRepository,
            vehicleRepository = vehicleRepository,
            routePreferencesRepository = routePreferencesRepository,
            sessionManager = sessionManager,
            routeProvider = observedProvider,
            routeCostStrategies = RouteCostStrategyRegistry(
                listOf(
                    CarRouteCostStrategy(
                        fuelPriceProvider = fuelPriceProvider,
                        electricityPriceProvider = electricityPriceProvider,
                        priceCache = EnergyPriceCache()
                    ),
                    CyclingCaloriesRouteCostStrategy(),
                    WalkingCaloriesRouteCostStrategy()
                )
            )
        )
        return Fixture(service, capturedRequest)
    }

    private fun result(distanceKm: Double = 74.0, durationMin: Double = 58.0) =
        RouteProviderResult(
            distanceMeters = distanceKm * 1000.0,
            durationSeconds = durationMin * 60.0,
            geometry = firstGeometry
        )

    private data class Fixture(
        val service: RouteService,
        val lastRequest: AtomicReference<RouteProviderRequest>
    )
}
