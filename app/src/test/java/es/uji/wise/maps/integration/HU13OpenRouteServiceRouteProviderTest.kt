package es.uji.wise.maps.integration

import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteServiceUnavailableException
import es.uji.wise.maps.service.OpenRouteServiceRouteProvider
import es.uji.wise.maps.service.RouteProviderRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicReference

class HU13OpenRouteServiceRouteProviderTest {
    @Test
    fun `envia una peticion GeoJSON con coordenadas lon lat y convierte las alternativas`() = runBlocking {
        val captured = AtomicReference<Request>()
        val provider = provider(
            status = 200,
            body = """
                {
                  "features": [
                    {
                      "geometry": {"coordinates": [[-0.0513, 39.9864], [-0.2, 39.8], [-0.3763, 39.4699]]},
                      "properties": {"summary": {"distance": 74000, "duration": 3480}}
                    },
                    {
                      "geometry": {"coordinates": [[-0.0513, 39.9864], [-0.3763, 39.4699]]},
                      "properties": {"summary": {"distance": 76000, "duration": 3600}}
                    }
                  ]
                }
            """.trimIndent()
        ) { captured.set(it) }

        val routes = provider.calculateRoutes(
            RouteProviderRequest(
                origin = RouteCoordinate(39.9864, -0.0513),
                destination = RouteCoordinate(39.4699, -0.3763),
                profile = "driving-car",
                preference = "recommended",
                includeAlternatives = true
            )
        )

        assertEquals(2, routes.size)
        assertEquals(74000.0, routes.first().distanceMeters)
        assertEquals(3480.0, routes.first().durationSeconds)
        assertEquals(RouteCoordinate(39.9864, -0.0513), routes.first().geometry.first())
        assertEquals(RouteCoordinate(39.4699, -0.3763), routes.first().geometry.last())

        val request = captured.get()
        assertEquals("POST", request.method)
        assertEquals("api.heigit.org", request.url.host)
        assertEquals("/openrouteservice/v2/directions/driving-car/geojson", request.url.encodedPath)
        assertEquals("test-key", request.header("Authorization"))
        val body = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
        assertTrue(body.contains("\"coordinates\":[[-0.0513,39.9864],[-0.3763,39.4699]]"))
        assertTrue(body.contains("\"preference\":\"recommended\""))
        assertTrue(body.contains("\"alternative_routes\""))
    }

    @Test
    fun `distingue la ausencia de rutas de un fallo del proveedor`() {
        val noRoute = provider(status = 200, body = """{"features": []}""")
        val noRouteError = provider(
            status = 404,
            body = """{"error":{"code":2009,"message":"Route could not be found between locations."}}"""
        )
        val unavailable = provider(status = 503, body = """{"error":"down"}""")
        val request = RouteProviderRequest(
            RouteCoordinate(39.9, -0.1),
            RouteCoordinate(39.4, -0.3),
            "driving-car",
            "fastest"
        )

        assertThrows(RouteNotFoundException::class.java) {
            runBlocking { noRoute.calculateRoutes(request) }
        }
        assertThrows(RouteNotFoundException::class.java) {
            runBlocking { noRouteError.calculateRoutes(request) }
        }
        assertThrows(RouteServiceUnavailableException::class.java) {
            runBlocking { unavailable.calculateRoutes(request) }
        }
    }

    @Test
    fun `rechaza la clave ausente sin emitir una peticion`() {
        var calls = 0
        val provider = OpenRouteServiceRouteProvider(" ", fakeCallFactory(200, "{}") { calls++ })

        assertThrows(RouteServiceUnavailableException::class.java) {
            runBlocking {
                provider.calculateRoutes(
                    RouteProviderRequest(
                        RouteCoordinate(39.9, -0.1),
                        RouteCoordinate(39.4, -0.3),
                        "driving-car",
                        "fastest"
                    )
                )
            }
        }
        assertEquals(0, calls)
    }

    private fun provider(status: Int, body: String, onRequest: (Request) -> Unit = {}) =
        OpenRouteServiceRouteProvider("test-key", fakeCallFactory(status, body, onRequest))

    private fun fakeCallFactory(status: Int, body: String, onRequest: (Request) -> Unit): Call.Factory =
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            onRequest(request)
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("Test response")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
}
