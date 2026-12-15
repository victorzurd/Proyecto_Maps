package es.uji.wise.maps.integration

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.InvalidBodyWeightException
import es.uji.wise.maps.model.InvalidMobilityForCaloriesException
import es.uji.wise.maps.model.InvalidRouteDistanceException
import es.uji.wise.maps.model.RouteNotCalculatedException
import es.uji.wise.maps.model.RouteSummary
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.service.RouteCostService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions

/** HU-15 integration tests: calorie cost facade and strategies with mocked external providers. */
class HU15CalculateCaloriesIntegrationTest {

    private lateinit var fuelProvider: FuelPriceProvider
    private lateinit var electricProvider: ElectricityPriceProvider
    private lateinit var sessionManager: SessionManager
    private lateinit var service: RouteCostService

    @BeforeEach
    fun setUp() {
        fuelProvider = mock(FuelPriceProvider::class.java)
        electricProvider = mock(ElectricityPriceProvider::class.java)
        sessionManager = SessionManager(Session(email = "juan@example.com", autenticado = true))
        service = RouteCostService(
            sessionManager = sessionManager,
            fuelPriceProvider = fuelProvider,
            electricityPriceProvider = electricProvider,
            priceCache = EnergyPriceCache()
        )
    }

    @Test
    fun `calcula calorias a pie aplicando peso predeterminado sin consultar APIs externas`() {
        val resultado = service.calculateCaloriesRouteCost(
            route = RouteSummary(distanciaKm = 5.0),
            mobility = "a pie"
        )

        assertEquals(175.0, resultado.valor)
        assertEquals(CostUnit.KCAL, resultado.unidad)
        verifyNoInteractions(fuelProvider, electricProvider)
    }

    @Test
    fun `calcula calorias en bicicleta redondeando a dos decimales con HALF_UP`() {
        val bici = Vehicle(nombre = "Bici Urbana", tipo = "bicicleta")

        // 7.35 * 70 * 0.3 = 154.35
        val resultado = service.calculateCaloriesRouteCost(
            route = RouteSummary(distanciaKm = 7.35, vehiculo = bici)
        )

        assertEquals(154.35, resultado.valor)
        assertEquals(CostUnit.KCAL, resultado.unidad)
        verifyNoInteractions(fuelProvider, electricProvider)
    }

    @Test
    fun `rechaza calculo sin sesion activa`() {
        sessionManager.sesionActiva = null

        assertThrows(UnauthorizedActionException::class.java) {
            service.calculateCaloriesRouteCost(RouteSummary(distanciaKm = 5.0), mobility = "a pie")
        }
        verifyNoInteractions(fuelProvider, electricProvider)
    }

    @Test
    fun `rechaza calculo cuando no existe ruta o distancia no es positiva`() {
        assertThrows(RouteNotCalculatedException::class.java) {
            service.calculateCaloriesRouteCost(route = null, mobility = "a pie")
        }
        assertThrows(InvalidRouteDistanceException::class.java) {
            service.calculateCaloriesRouteCost(RouteSummary(distanciaKm = 0.0), mobility = "bicicleta")
        }
        verifyNoInteractions(fuelProvider, electricProvider)
    }

    @Test
    fun `rechaza peso no positivo y modo coche`() {
        assertThrows(InvalidBodyWeightException::class.java) {
            service.calculateCaloriesRouteCost(
                route = RouteSummary(distanciaKm = 5.0),
                mobility = "a pie",
                weightKg = -60.0
            )
        }
        assertThrows(InvalidMobilityForCaloriesException::class.java) {
            service.calculateCaloriesRouteCost(
                route = RouteSummary(distanciaKm = 5.0),
                mobility = "coche"
            )
        }
        verifyNoInteractions(fuelProvider, electricProvider)
    }
}
