package es.uji.wise.maps.integration

import es.uji.wise.maps.model.InvalidDefaultMobilityException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.CarRouteCostStrategy
import es.uji.wise.maps.service.CyclingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteProviderResult
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import es.uji.wise.maps.service.WalkingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions

/** HU-21 integration tests: VehicleService with SessionManager, mocked VehicleRepository, and RouteService. */
class HU21DefaultMobilityIntegrationTest {

    private val email = "juan@example.com"
    private val tesla = Vehicle(nombre = "Tesla", tipo = "coche", tipoEnergia = "electricidad", consumoMedio = 16.0)

    @Test
    fun `establecer vehiculo registrado guarda el nombre canonico en el repositorio`() {
        val repository = mock(VehicleRepository::class.java)
        `when`(repository.findAllByUser(email)).thenReturn(listOf(tesla))
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        val result = service.setDefaultMobility("  tesla ")

        assertEquals("Tesla", result)
        verify(repository).findAllByUser(email)
        verify(repository).saveDefaultMobility(email, "Tesla")
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `establecer modo general valido guarda directamente sin consultar vehiculos`() {
        val repository = mock(VehicleRepository::class.java)
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        val result = service.setDefaultMobility("A PIE")

        assertEquals("a pie", result)
        verify(repository).saveDefaultMobility(email, "a pie")
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `rechazar vehiculo inexistente no guarda nada en el repositorio`() {
        val repository = mock(VehicleRepository::class.java)
        `when`(repository.findAllByUser(email)).thenReturn(listOf(tesla))
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        assertThrows(InvalidDefaultMobilityException::class.java) {
            service.setDefaultMobility("Moto")
        }

        verify(repository).findAllByUser(email)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `rechazar valor vacio o nulo no interactua con el repositorio`() {
        val repository = mock(VehicleRepository::class.java)
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        assertThrows(InvalidDefaultMobilityException::class.java) {
            service.setDefaultMobility("   ")
        }
        assertThrows(InvalidDefaultMobilityException::class.java) {
            service.setDefaultMobility(null)
        }

        verifyNoInteractions(repository)
    }

    @Test
    fun `sin sesion autenticada no interactua con el repositorio`() {
        val repository = mock(VehicleRepository::class.java)
        val sessionManager = SessionManager(Session(email, autenticado = false))
        val service = VehicleService(repository, sessionManager)

        assertThrows(UnauthorizedActionException::class.java) {
            service.setDefaultMobility("a pie")
        }
        assertThrows(UnauthorizedActionException::class.java) {
            service.getDefaultMobility()
        }

        verifyNoInteractions(repository)
    }

    @Test
    fun `el transporte por defecto guardado desde VehicleService se aplica al calcular ruta en RouteService`() = runBlocking {
        val placeRepository = InMemoryPlaceRepository(
            mapOf(
                email to listOf(
                    PlaceOfInterest("Origen", 39.99, -0.06),
                    PlaceOfInterest("Destino", 39.98, -0.05)
                )
            )
        )
        val vehicleRepository = InMemoryVehicleRepository(mapOf(email to listOf(tesla)))
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val vehicleService = VehicleService(vehicleRepository, sessionManager)
        val routeService = RouteService(
            placeRepository = placeRepository,
            vehicleRepository = vehicleRepository,
            routePreferencesRepository = InMemoryRoutePreferencesRepository(),
            sessionManager = sessionManager,
            routeProvider = RouteProvider {
                listOf(
                    RouteProviderResult(
                        distanceMeters = 5000.0,
                        durationSeconds = 900.0,
                        geometry = listOf(RouteCoordinate(39.99, -0.06), RouteCoordinate(39.98, -0.05))
                    )
                )
            },
            routeCostStrategies = RouteCostStrategyRegistry(
                listOf(
                    CarRouteCostStrategy(
                        fuelPriceProvider = FuelPriceProvider { 1.5 },
                        electricityPriceProvider = ElectricityPriceProvider { 120.0 },
                        priceCache = EnergyPriceCache()
                    ),
                    CyclingCaloriesRouteCostStrategy(),
                    WalkingCaloriesRouteCostStrategy()
                )
            )
        )

        vehicleService.setDefaultMobility("Tesla")
        val carRoute = routeService.getRoute("Origen", "Destino")
        assertEquals("coche", carRoute.movilidad)
        assertEquals("Tesla", carRoute.vehiculo)

        vehicleService.setDefaultMobility("a pie")
        val walkingRoute = routeService.getRoute("Origen", "Destino")
        assertEquals("a pie", walkingRoute.movilidad)
        assertEquals(null, walkingRoute.vehiculo)
    }
}
