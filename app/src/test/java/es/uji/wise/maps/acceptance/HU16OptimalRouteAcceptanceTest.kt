package es.uji.wise.maps.acceptance

import es.uji.wise.maps.BuildConfig
import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.InvalidRouteCriterionException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.service.OpenRouteServiceRouteProvider
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteProviderResult
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.pricing.DatosGobFuelPriceAdapter
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import es.uji.wise.maps.testing.orsTestClient
import es.uji.wise.maps.ui.WiseAppContainer
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.math.RoundingMode

class HU16OptimalRouteAcceptanceTest {
    private val useLiveServices = System.getProperty("runOrsIntegrationTests") == "true"
    private val email = "juan@example.com"
    private val origin = PlaceOfInterest("Castellón de la Plana", 39.9864, -0.0513)
    private val destination = PlaceOfInterest("Valencia", 39.4699, -0.3763)

    @Test
    fun `E1 selecciona la ruta de menor duración entre Castellón y Valencia`() = runBlocking {
        // GIVEN el servicio devuelve alternativas para la misma petición del usuario.
        val ors = directionsProvider()
        lateinit var candidates: List<RouteProviderResult>
        val service = routeService { request ->
            ors.calculateRoutes(request).also { candidates = it }
        }

        // WHEN el usuario pide la ruta más rápida.
        val route = service.getRoute(origin.nombre, destination.nombre, "coche", criterion = "más rápida")

        // THEN se compara con todas las candidatas de esa respuesta, sin repetir la consulta.
        assertTrue(candidates.size >= 2, "E1 requiere al menos dos alternativas")
        assertEquals(candidates.size, route.rutasEvaluadas)
        assertEquals("más rápida", route.criterio)
        assertEquals(candidates.minOf { it.durationSeconds } / 60.0, route.duracionMin)
        assertTrue(candidates.any {
            it.durationSeconds / 60.0 == route.duracionMin &&
                it.distanceMeters / 1000.0 == route.distanciaKm && it.geometry == route.trayecto
        })
        assertEquals(route, service.routeUpdates.value)
    }

    @Test
    fun `E3 calcula la ruta económica con el precio de gasolina del coche de combustible`() = runBlocking {
        // GIVEN un coche de combustible con consumo de 6 l/100 km y caché vacía.
        val app = WiseAppContainer(
            placeRepository = InMemoryPlaceRepository(mapOf(email to listOf(origin, destination))),
            sessionManager = SessionManager(Session(email, autenticado = true)),
            routeProvider = directionsProvider(),
            fuelPriceProvider = if (useLiveServices) DatosGobFuelPriceAdapter() else FuelPriceProvider { 1.60 },
            energyPriceCache = EnergyPriceCache()
        )
        val car = app.vehicleService.addVehicle("Urbano", "coche", "combustible", 6.0)

        // WHEN se elige la ruta más económica.
        val route = app.routeService.getRoute(origin.nombre, destination.nombre, "coche", car.nombre, "más económica")

        // THEN el coste en euros corresponde al precio por litro aplicado a la ruta elegida.
        val cost = requireNotNull(route.coste)
        assertEquals(CostUnit.EUROS, cost.unidad)
        assertTrue(cost.precioUnitarioAplicado.isFinite() && cost.precioUnitarioAplicado > 0.0)
        val expected = BigDecimal.valueOf(route.distanciaKm / 100.0 * 6.0 * cost.precioUnitarioAplicado)
            .setScale(2, RoundingMode.HALF_UP).toDouble()
        assertEquals(expected, cost.valor)
        if (!useLiveServices) assertEquals(6.72, cost.valor)
    }

    @Test
    fun `E4 rechaza el criterio más bonita sin seleccionar ninguna ruta`() {
        // GIVEN un usuario autenticado con dos lugares registrados.
        val service = routeService(directionsProvider())

        // WHEN recibe un criterio que no está permitido.
        val error = assertThrows(InvalidRouteCriterionException::class.java) {
            runBlocking {
                service.getRoute(origin.nombre, destination.nombre, "coche", criterion = "más bonita")
            }
        }

        // THEN se informa del motivo y no se publica una ruta.
        assertEquals("Criterio de ruta no válido", error.message)
        assertNull(service.routeUpdates.value)
    }

    private fun routeService(provider: RouteProvider) = WiseAppContainer(
        placeRepository = InMemoryPlaceRepository(mapOf(email to listOf(origin, destination))),
        sessionManager = SessionManager(Session(email, autenticado = true)),
        routeProvider = provider
    ).routeService

    private fun directionsProvider(): RouteProvider {
        if (useLiveServices) {
            check(BuildConfig.ORS_API_KEY.isNotBlank()) { "Configura ORS_API_KEY en local.properties" }
            return OpenRouteServiceRouteProvider(BuildConfig.ORS_API_KEY)
        }
        val body = """
            {"features": [
              {
                "geometry": {"coordinates": [[-0.0513,39.9864],[-0.2,39.8],[-0.3763,39.4699]]},
                "properties": {"summary": {"distance": 70000, "duration": 3720}}
              },
              {
                "geometry": {"coordinates": [[-0.0513,39.9864],[-0.18,39.7],[-0.3763,39.4699]]},
                "properties": {"summary": {"distance": 74000, "duration": 3300}}
              }
            ]}
        """.trimIndent()
        return OpenRouteServiceRouteProvider("test-key", orsTestClient(200, body))
    }
}
