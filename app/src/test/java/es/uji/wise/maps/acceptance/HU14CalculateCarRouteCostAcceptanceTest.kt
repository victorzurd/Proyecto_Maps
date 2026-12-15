package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.InvalidVehicleForCostException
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.math.RoundingMode

class HU14CalculateCarRouteCostAcceptanceTest {

    private lateinit var sessionManager: SessionManager
    private lateinit var cache: EnergyPriceCache

    @BeforeEach
    fun setUp() {
        sessionManager = SessionManager(Session(email = "juan@example.com", autenticado = true))
        cache = EnergyPriceCache()
    }

    @Test
    fun `E1 valido - calcular coste de ruta en coche de gasolina`() {
        val precioGasolina = 1.65
        val fuelProvider = FuelPriceProvider { precioGasolina }
        val electricProvider = ElectricityPriceProvider { 120.0 }
        val service = RouteCostService(sessionManager, fuelProvider, electricProvider, cache)

        val coche = Vehicle(
            nombre = "Mi Coche",
            tipo = "coche",
            tipoEnergia = "gasolina",
            consumoMedio = 6.0
        )
        val ruta = RouteSummary(distanciaKm = 100.0, vehiculo = coche)

        val coste = service.calculateCarRouteCost(ruta)

        val esperado = BigDecimal.valueOf((100.0 / 100.0) * 6.0 * precioGasolina)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
        assertTrue(coste.valor > 0.0)
        assertEquals(esperado, coste.valor)
        assertEquals(CostUnit.EUROS, coste.unidad)
    }

    @Test
    fun `E2 invalido - calcular coste sin ruta calculada`() {
        val service = RouteCostService(
            sessionManager = sessionManager,
            fuelPriceProvider = FuelPriceProvider { 1.60 },
            electricityPriceProvider = ElectricityPriceProvider { 120.0 },
            priceCache = cache
        )

        val ex = assertThrows(RouteNotCalculatedException::class.java) {
            service.calculateCarRouteCost(null)
        }
        assertEquals("No hay ruta calculada", ex.message)
    }

    @Test
    fun `E3 invalido - coche sin consumo medio definido`() {
        val service = RouteCostService(
            sessionManager = sessionManager,
            fuelPriceProvider = FuelPriceProvider { 1.60 },
            electricityPriceProvider = ElectricityPriceProvider { 120.0 },
            priceCache = cache
        )
        val cocheSinConsumo = Vehicle(
            nombre = "Coche Incompleto",
            tipo = "coche",
            tipoEnergia = "gasolina",
            consumoMedio = null
        )

        assertThrows(InvalidVehicleForCostException::class.java) {
            service.calculateCarRouteCost(RouteSummary(distanciaKm = 100.0, vehiculo = cocheSinConsumo))
        }
    }

    @Test
    fun `E4 valido - calcular coste de ruta en coche electrico`() {
        val precioElecMWh = 140.0
        val service = RouteCostService(
            sessionManager = sessionManager,
            fuelPriceProvider = FuelPriceProvider { 1.60 },
            electricityPriceProvider = ElectricityPriceProvider { precioElecMWh },
            priceCache = cache
        )
        val electrico = Vehicle(
            nombre = "Tesla Model 3",
            tipo = "coche",
            tipoEnergia = "electricidad",
            consumoMedio = 15.0
        )

        val coste = service.calculateCarRouteCost(RouteSummary(distanciaKm = 100.0, vehiculo = electrico))

        val esperado = BigDecimal.valueOf((100.0 / 100.0) * 15.0 * (precioElecMWh / 1000.0))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
        assertTrue(coste.valor > 0.0)
        assertEquals(esperado, coste.valor)
        assertEquals(CostUnit.EUROS, coste.unidad)
    }

    @Test
    fun `E5 invalido - vehiculo no es un coche`() {
        val service = RouteCostService(
            sessionManager = sessionManager,
            fuelPriceProvider = FuelPriceProvider { 1.60 },
            electricityPriceProvider = ElectricityPriceProvider { 120.0 },
            priceCache = cache
        )
        val bici = Vehicle(
            nombre = "Mi Bici",
            tipo = "bicicleta",
            tipoEnergia = null,
            consumoMedio = null
        )

        assertThrows(InvalidVehicleForCostException::class.java) {
            service.calculateCarRouteCost(RouteSummary(distanciaKm = 25.0, vehiculo = bici))
        }
    }

    @Test
    fun `E6 invalido - servicio de precios de energia no disponible`() {
        val service = RouteCostService(
            sessionManager = sessionManager,
            fuelPriceProvider = FuelPriceProvider { throw EnergyPriceUnavailableException() },
            electricityPriceProvider = ElectricityPriceProvider { throw EnergyPriceUnavailableException() },
            priceCache = cache
        )
        val coche = Vehicle(
            nombre = "Mi Coche",
            tipo = "coche",
            tipoEnergia = "gasolina",
            consumoMedio = 6.0
        )

        assertThrows(EnergyPriceUnavailableException::class.java) {
            service.calculateCarRouteCost(RouteSummary(distanciaKm = 100.0, vehiculo = coche))
        }
    }
}
