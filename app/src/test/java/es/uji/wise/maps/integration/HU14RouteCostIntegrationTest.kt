package es.uji.wise.maps.integration

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.model.InvalidRouteDistanceException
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
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class HU14RouteCostIntegrationTest {

    private lateinit var fuelProvider: FuelPriceProvider
    private lateinit var electricProvider: ElectricityPriceProvider
    private lateinit var sessionManager: SessionManager
    private var fakeNowMillis: Long = 1_000_000L
    private lateinit var cache: EnergyPriceCache
    private lateinit var service: RouteCostService

    @BeforeEach
    fun setUp() {
        fuelProvider = mock(FuelPriceProvider::class.java)
        electricProvider = mock(ElectricityPriceProvider::class.java)
        sessionManager = SessionManager(Session(email = "juan@example.com", autenticado = true))
        fakeNowMillis = 1_000_000L
        cache = EnergyPriceCache(
            ttlMillis = EnergyPriceCache.DEFAULT_TTL_MILLIS,
            clock = { fakeNowMillis }
        )
        service = RouteCostService(sessionManager, fuelProvider, electricProvider, cache)
    }

    @Test
    fun `calcula el coste exacto al centimo en gasolina usando mock de FuelPriceProvider`() {
        `when`(fuelProvider.getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)).thenReturn(1.60)
        val coche = Vehicle("Mi Coche", "coche", "gasolina", 6.0)

        val resultado = service.calculateCarRouteCost(RouteSummary(distanciaKm = 100.0, vehiculo = coche))

        assertEquals(9.60, resultado.valor)
        assertEquals(CostUnit.EUROS, resultado.unidad)
        assertEquals(1.60, resultado.precioUnitarioAplicado)
        verify(fuelProvider, times(1)).getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)
        verifyNoInteractions(electricProvider)
    }

    @Test
    fun `redondea a dos decimales con HALF_UP en distancias y consumos decimales`() {
        `when`(fuelProvider.getAverageFuelPriceEurPerLiter(FuelType.GASOLEO_A)).thenReturn(1.579)
        val diesel = Vehicle("Coche Diesel", "coche", "diesel", 5.8)

        // (137.5 / 100) * 5.8 * 1.579 = 12.592525 -> 12.59
        val resultado = service.calculateCarRouteCost(RouteSummary(distanciaKm = 137.5, vehiculo = diesel))

        assertEquals(12.59, resultado.valor)
        verify(fuelProvider, times(1)).getAverageFuelPriceEurPerLiter(FuelType.GASOLEO_A)
    }

    @Test
    fun `calcula el coste exacto en coche electrico usando mock de ElectricityPriceProvider`() {
        `when`(electricProvider.getAverageElectricityPriceEurPerMWh()).thenReturn(120.0)
        val electrico = Vehicle("EV", "coche", "electricidad", 15.0)

        // (100 / 100) * 15.0 * (120.0 / 1000) = 1.80
        val resultado = service.calculateCarRouteCost(RouteSummary(distanciaKm = 100.0, vehiculo = electrico))

        assertEquals(1.80, resultado.valor)
        assertEquals(CostUnit.EUROS, resultado.unidad)
        assertEquals(120.0, resultado.precioUnitarioAplicado)
        verify(electricProvider, times(1)).getAverageElectricityPriceEurPerMWh()
        verifyNoInteractions(fuelProvider)
    }

    @Test
    fun `la cache Singleton evita llamadas repetidas dentro del TTL de 30 minutos y refresca al expirar`() {
        `when`(fuelProvider.getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)).thenReturn(1.60, 1.70)
        val coche = Vehicle("Mi Coche", "coche", "gasolina", 6.0)
        val ruta = RouteSummary(distanciaKm = 100.0, vehiculo = coche)

        val primero = service.calculateCarRouteCost(ruta)
        fakeNowMillis += 10L * 60L * 1000L // +10 min (aún vigente)
        val segundo = service.calculateCarRouteCost(ruta)

        assertEquals(9.60, primero.valor)
        assertEquals(9.60, segundo.valor)
        verify(fuelProvider, times(1)).getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)

        fakeNowMillis += 25L * 60L * 1000L // total +35 min (expirado)
        val tercero = service.calculateCarRouteCost(ruta)

        assertEquals(10.20, tercero.valor)
        verify(fuelProvider, times(2)).getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)
    }

    @Test
    fun `rechaza el calculo sin sesion activa sin invocar proveedores externos`() {
        sessionManager.sesionActiva = null
        val coche = Vehicle("Mi Coche", "coche", "gasolina", 6.0)

        assertThrows(UnauthorizedActionException::class.java) {
            service.calculateCarRouteCost(RouteSummary(distanciaKm = 100.0, vehiculo = coche))
        }
        verifyNoInteractions(fuelProvider)
        verifyNoInteractions(electricProvider)
    }

    @Test
    fun `rechaza distancia menor o igual a cero sin invocar proveedores externos`() {
        val coche = Vehicle("Mi Coche", "coche", "gasolina", 6.0)

        assertThrows(InvalidRouteDistanceException::class.java) {
            service.calculateCarRouteCost(RouteSummary(distanciaKm = 0.0, vehiculo = coche))
        }
        verifyNoInteractions(fuelProvider)
        verifyNoInteractions(electricProvider)
    }

    @Test
    fun `propaga EnergyPriceUnavailableException cuando falla el proveedor de electricidad`() {
        `when`(electricProvider.getAverageElectricityPriceEurPerMWh())
            .thenThrow(EnergyPriceUnavailableException())
        val electrico = Vehicle("EV", "coche", "electricidad", 15.0)

        assertThrows(EnergyPriceUnavailableException::class.java) {
            service.calculateCarRouteCost(RouteSummary(distanciaKm = 50.0, vehiculo = electrico))
        }
    }
}
