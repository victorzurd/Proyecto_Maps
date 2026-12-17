package es.uji.wise.maps.integration

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.model.InvalidRouteCriterionException
import es.uji.wise.maps.model.InvalidRouteVehicleConsumptionException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteSummary
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteProviderRequest
import es.uji.wise.maps.service.RouteProviderResult
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import es.uji.wise.maps.ui.WiseAppContainer
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions

class HU16OptimalRouteIntegrationTest {
    private val email = "juan@example.com"
    private val origin = RouteCoordinate(39.9864, -0.0513)
    private val destination = RouteCoordinate(39.4699, -0.3763)
    private val places = listOf(
        PlaceOfInterest("Castellón", origin.latitude, origin.longitude),
        PlaceOfInterest("Valencia", destination.latitude, destination.longitude)
    )
    private val directions = mock(RouteProvider::class.java)
    private val fuel = mock(FuelPriceProvider::class.java)
    private val electricity = mock(ElectricityPriceProvider::class.java)
    private val app = WiseAppContainer(
        placeRepository = InMemoryPlaceRepository(mapOf(email to places)),
        sessionManager = SessionManager(Session(email, autenticado = true)),
        routeProvider = directions,
        fuelPriceProvider = fuel,
        electricityPriceProvider = electricity,
        energyPriceCache = EnergyPriceCache()
    )
    private val service = app.routeService

    @Test
    fun `E1 compara todas las alternativas y publica el trayecto más rápido`() = runBlocking {
        val request = request("fastest")
        val fastest = candidate(74_000.0, 3300.0, -0.18)
        `when`(directions.calculateRoutes(request)).thenReturn(
            listOf(candidate(70_000.0, 3600.0), fastest, candidate(72_000.0, 3400.0))
        )

        val route = service.getRoute("Castellón", "Valencia", "coche", criterion = "más rápida")

        assertEquals(55.0, route.duracionMin)
        assertEquals(74.0, route.distanciaKm)
        assertEquals(fastest.geometry, route.trayecto)
        assertEquals(route, service.routeUpdates.value)
        verify(directions).calculateRoutes(request)
        verifyNoMoreInteractions(directions)
        verifyNoInteractions(fuel, electricity)
    }

    @Test
    fun `E2 la ruta más corta desempata por duración aunque otra ruta sea más rápida`() = runBlocking {
        `when`(directions.calculateRoutes(request("shortest"))).thenReturn(
            listOf(candidate(74_000.0, 3300.0), candidate(70_000.0, 3900.0), candidate(70_000.0, 3600.0))
        )

        val route = service.getRoute("Castellón", "Valencia", "coche", criterion = " MÁS CORTA ")

        assertEquals("más corta", route.criterio)
        assertEquals(70.0, route.distanciaKm)
        assertEquals(60.0, route.duracionMin)
        verifyNoInteractions(fuel, electricity)
    }

    @Test
    fun `E3 usa un solo precio y desempata a igualdad de céntimos por duración`() = runBlocking {
        val car = app.vehicleService.addVehicle("Mi coche", "coche", "gasolina", 6.0)
        app.vehicleService.setDefaultMobility(car.nombre)
        app.routePreferencesService.setDefaultRouteType("más económica")
        `when`(fuel.getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)).thenReturn(1.60)
        // 70 km y 70,01 km cuestan 6,72 €. La alternativa de 74 km es más rápida pero más cara.
        `when`(directions.calculateRoutes(request("recommended"))).thenReturn(
            listOf(candidate(74_000.0, 3300.0), candidate(70_000.0, 3900.0), candidate(70_010.0, 3600.0))
        )

        val route = service.getRoute("Castellón", "Valencia")

        assertEquals("más económica", route.criterio)
        assertEquals(car.nombre, route.vehiculo)
        assertEquals(70.01, route.distanciaKm)
        assertEquals(60.0, route.duracionMin)
        assertEquals(6.72, route.coste?.valor)
        assertEquals(CostUnit.EUROS, route.coste?.unidad)
        assertEquals(1.60, route.coste?.precioUnitarioAplicado)
        verify(fuel).getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)
        verifyNoInteractions(electricity)
    }

    @ParameterizedTest
    @CsvSource("a pie, foot-walking", "bicicleta, cycling-regular")
    fun `E3 minimiza las calorías con el mismo cálculo que HU-15`(mode: String, profile: String) = runBlocking {
        `when`(directions.calculateRoutes(request("recommended", profile))).thenReturn(
            listOf(candidate(75_000.0, 6300.0), candidate(70_123.0, 6900.0))
        )

        val route = service.getRoute("Castellón", "Valencia", mode, criterion = "más económica")

        assertEquals(70.123, route.distanciaKm)
        assertEquals(app.routeCostService.calculateCaloriesRouteCost(RouteSummary(70.123), mode), route.coste)
        verifyNoInteractions(fuel, electricity)
    }

    @Test
    fun `E3 si falla el precio eléctrico no publica una ruta como económica`() {
        val car = app.vehicleService.addVehicle("Eléctrico", "coche", "electricidad", 18.0)
        runBlocking {
            `when`(directions.calculateRoutes(request("recommended"))).thenReturn(listOf(candidate(70_000.0, 3600.0)))
        }
        `when`(electricity.getAverageElectricityPriceEurPerMWh()).thenThrow(EnergyPriceUnavailableException())

        assertThrows(EnergyPriceUnavailableException::class.java) {
            runBlocking { service.getRoute("Castellón", "Valencia", "coche", car.nombre, "más económica") }
        }
        assertNull(service.routeUpdates.value)
        verifyNoInteractions(fuel)
    }

    @Test
    fun `E4 un criterio inválido se rechaza antes de consultar servicios externos`() {
        assertThrows(InvalidRouteCriterionException::class.java) {
            runBlocking { service.getRoute("Castellón", "Valencia", "coche", criterion = "más bonita") }
        }
        verifyNoInteractions(directions, fuel, electricity)
    }

    @Test
    fun `E5 una lista vacía no reutiliza la ruta de la consulta anterior`() {
        val request = request("shortest")
        runBlocking {
            `when`(directions.calculateRoutes(request))
                .thenReturn(listOf(candidate(70_000.0, 3600.0)), emptyList())
            val onlyRoute = service.getRoute("Castellón", "Valencia", "coche", criterion = "más corta")
            assertEquals(1, onlyRoute.rutasEvaluadas)
            assertEquals(onlyRoute, service.routeUpdates.value)
        }

        assertThrows(RouteNotFoundException::class.java) {
            runBlocking { service.getRoute("Castellón", "Valencia", "coche", criterion = "más corta") }
        }
        assertNull(service.routeUpdates.value)
        verifyNoInteractions(fuel, electricity)
    }

    @Test
    fun `E6 con igual duración gana la menor distancia y en empate total se respeta el orden de ORS`() = runBlocking {
        val winner = candidate(70_000.0, 3600.0, -0.18)
        `when`(directions.calculateRoutes(request("fastest"))).thenReturn(
            listOf(candidate(74_000.0, 3600.0), winner, candidate(70_000.0, 3600.0, -0.21))
        )

        val route = service.getRoute("Castellón", "Valencia", "coche", criterion = "más rápida")

        assertEquals(70.0, route.distanciaKm)
        assertEquals(winner.geometry, route.trayecto)
        verifyNoInteractions(fuel, electricity)
    }

    @Test
    fun `E7 rechaza un coche sin consumo antes de pedir rutas o precios`() {
        val car = app.vehicleService.addVehicle("Mi coche", "coche", "gasolina", consumoMedio = null)

        assertThrows(InvalidRouteVehicleConsumptionException::class.java) {
            runBlocking { service.getRoute("Castellón", "Valencia", "coche", car.nombre, "más económica") }
        }
        assertNull(service.routeUpdates.value)
        verifyNoInteractions(directions, fuel, electricity)
    }

    private fun request(preference: String, profile: String = "driving-car") =
        RouteProviderRequest(origin, destination, profile, preference, includeAlternatives = true)

    private fun candidate(meters: Double, seconds: Double, viaLongitude: Double = -0.2) =
        RouteProviderResult(meters, seconds, listOf(origin, RouteCoordinate(39.75, viaLongitude), destination))
}
