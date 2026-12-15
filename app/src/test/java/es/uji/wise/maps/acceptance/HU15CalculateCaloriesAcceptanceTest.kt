package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.InvalidBodyWeightException
import es.uji.wise.maps.model.InvalidMobilityForCaloriesException
import es.uji.wise.maps.model.RouteNotCalculatedException
import es.uji.wise.maps.model.RouteSummary
import es.uji.wise.maps.model.Session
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

class HU15CalculateCaloriesAcceptanceTest {

    private lateinit var sessionManager: SessionManager
    private lateinit var service: RouteCostService

    @BeforeEach
    fun setUp() {
        sessionManager = SessionManager(Session(email = "juan@example.com", autenticado = true))
        service = RouteCostService(
            sessionManager = sessionManager,
            fuelPriceProvider = FuelPriceProvider { 1.60 },
            electricityPriceProvider = ElectricityPriceProvider { 120.0 },
            priceCache = EnergyPriceCache()
        )
    }

    @Test
    fun `E1 Valido - Calcular calorias a pie con peso predeterminado`() {
        // GIVEN un usuario autenticado con una ruta de 5 km y movilidad "a pie" y peso 70 kg
        val ruta = RouteSummary(distanciaKm = 5.0)

        // WHEN el usuario solicita el coste energético de la ruta
        val resultado = service.calculateCaloriesRouteCost(
            route = ruta,
            mobility = "a pie",
            weightKg = 70.0
        )

        // THEN se calculan las calorías: 5 * 70 * 0.5 = 175 kcal
        assertEquals(175.0, resultado.valor)
        assertEquals(CostUnit.KCAL, resultado.unidad)
    }

    @Test
    fun `E2 Valido - Calcular calorias en bicicleta con peso predeterminado`() {
        // GIVEN un usuario autenticado con una ruta de 10 km en bicicleta y peso 70 kg
        val bici = Vehicle(nombre = "Mi Bici", tipo = "bicicleta")
        val ruta = RouteSummary(distanciaKm = 10.0, vehiculo = bici)

        // WHEN solicita el coste energético aplicando el peso predeterminado
        val resultado = service.calculateCaloriesRouteCost(route = ruta)

        // THEN se calculan las calorías: 10 * 70 * 0.3 = 210 kcal
        assertEquals(210.0, resultado.valor)
        assertEquals(CostUnit.KCAL, resultado.unidad)
    }

    @Test
    fun `E3 Invalido - Calcular calorias sin ruta calculada`() {
        // GIVEN un usuario autenticado sin ninguna ruta calculada y peso 70 kg
        // WHEN el usuario solicita el coste energético de la ruta
        val ex = assertThrows(RouteNotCalculatedException::class.java) {
            service.calculateCaloriesRouteCost(route = null, mobility = "a pie", weightKg = 70.0)
        }

        // THEN no se calculan las calorías y se informa "No hay ruta calculada"
        assertEquals("No hay ruta calculada", ex.message)
    }

    @Test
    fun `E4 Invalido - Calcular calorias con movilidad en coche`() {
        // GIVEN un usuario autenticado con una ruta y modo "coche"
        val coche = Vehicle(nombre = "Mi Coche", tipo = "coche", tipoEnergia = "gasolina", consumoMedio = 6.0)
        val ruta = RouteSummary(distanciaKm = 10.0, vehiculo = coche)

        // WHEN intenta calcular calorías con modo coche
        val ex = assertThrows(InvalidMobilityForCaloriesException::class.java) {
            service.calculateCaloriesRouteCost(route = ruta, mobility = "coche")
        }

        // THEN se rechaza el cálculo
        assertEquals("El cálculo de calorías solo aplica a rutas a pie o en bicicleta", ex.message)
    }

    @Test
    fun `E5 Invalido - Calcular calorias con peso no positivo`() {
        // GIVEN un usuario autenticado con una ruta a pie y peso <= 0
        val ruta = RouteSummary(distanciaKm = 5.0)

        // WHEN intenta calcular calorías con peso 0 kg
        val ex = assertThrows(InvalidBodyWeightException::class.java) {
            service.calculateCaloriesRouteCost(route = ruta, mobility = "a pie", weightKg = 0.0)
        }

        // THEN se rechaza el cálculo
        assertEquals("El peso corporal debe ser mayor que 0", ex.message)
    }
}
