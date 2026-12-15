package es.uji.wise.maps.acceptance

import es.uji.wise.maps.BuildConfig
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.CarRouteCostStrategy
import es.uji.wise.maps.service.CyclingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.OpenRouteServiceRouteProvider
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.WalkingCaloriesRouteCostStrategy
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicReference

/** Acceptance check for HU-13; uses real ORS when -PrunOrsIntegrationTests=true is enabled. */
class HU13GetRouteAcceptanceTest {
    @Test
    fun `E1 obtiene una ruta real entre Castellon y Valencia`() = runBlocking {
        val capturedRequest = AtomicReference<Request>()
        val useLiveOrs = System.getProperty("runOrsIntegrationTests") == "true"
        val routeProvider = if (useLiveOrs) {
            check(BuildConfig.ORS_API_KEY.isNotBlank()) { "Configura ORS_API_KEY en local.properties" }
            OpenRouteServiceRouteProvider(BuildConfig.ORS_API_KEY)
        } else {
            OpenRouteServiceRouteProvider(
                apiKey = "test-key",
                callFactory = fakeOrsDirectionsCallFactory { capturedRequest.set(it) }
            )
        }

        val email = "juan@example.com"
        val places = InMemoryPlaceRepository(
            mapOf(
                email to listOf(
                    PlaceOfInterest("Castellón de la Plana", 39.9864, -0.0513),
                    PlaceOfInterest("Valencia", 39.4699, -0.3763)
                )
            )
        )
        val vehicles = InMemoryVehicleRepository(
            mapOf(email to listOf(Vehicle("Mi Coche", "coche", "gasolina", 6.0)))
        )
        val service = RouteService(
            placeRepository = places,
            vehicleRepository = vehicles,
            routePreferencesRepository = InMemoryRoutePreferencesRepository(),
            sessionManager = SessionManager(Session(email, autenticado = true)),
            routeProvider = routeProvider,
            routeCostStrategies = RouteCostStrategyRegistry(
                listOf(
                    CarRouteCostStrategy(
                        fuelPriceProvider = FuelPriceProvider { 1.50 },
                        electricityPriceProvider = ElectricityPriceProvider { 120.0 },
                        priceCache = EnergyPriceCache()
                    ),
                    CyclingCaloriesRouteCostStrategy(),
                    WalkingCaloriesRouteCostStrategy()
                )
            )
        )

        val route = service.getRoute(
            originName = "Castellón de la Plana",
            destinationName = "Valencia",
            mobility = "coche",
            vehicleName = "Mi Coche",
            criterion = "más rápida"
        )

        if (!useLiveOrs) {
            val request = requireNotNull(capturedRequest.get())
            assertEquals("POST", request.method)
            assertEquals("/openrouteservice/v2/directions/driving-car/geojson", request.url.encodedPath)
        }
        assertEquals("Castellón de la Plana", route.origen)
        assertEquals("Valencia", route.destino)
        assertEquals("coche", route.movilidad)
        assertEquals("Mi Coche", route.vehiculo)
        assertEquals("más rápida", route.criterio)
        assertTrue(route.distanciaKm in 65.0..85.0, "Distancia inesperada: ${route.distanciaKm} km")
        assertTrue(route.duracionMin in 40.0..75.0, "Duración inesperada: ${route.duracionMin} min")
        assertFalse(route.trayecto.isEmpty())
    }

    private fun fakeOrsDirectionsCallFactory(onRequest: (Request) -> Unit): Call.Factory =
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            onRequest(request)
            val body = """
                {
                  "features": [
                    {
                      "geometry": {
                        "coordinates": [
                          [-0.0513, 39.9864],
                          [-0.1850, 39.7500],
                          [-0.3763, 39.4699]
                        ]
                      },
                      "properties": {
                        "summary": {
                          "distance": 74200.0,
                          "duration": 3480.0
                        }
                      }
                    }
                  ]
                }
            """.trimIndent()
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
}
