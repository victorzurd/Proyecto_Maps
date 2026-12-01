package es.uji.wise.maps.integration

import es.uji.wise.maps.model.GeocodingUnavailableException
import es.uji.wise.maps.service.GeoCoordinates
import es.uji.wise.maps.testing.orsTestProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicReference

class HU06OpenRouteServiceMapProviderTest {
    @Test
    fun `envia el toponimo a Pelias e interpreta el orden GeoJSON`() {
        val request = AtomicReference<Request>()
        val provider = orsTestProvider(
            status = 200,
            body = """{"features":[{"geometry":{"coordinates":[-0.3763,39.4699]}}]}"""
        ) { request.set(it) }

        assertEquals(
            listOf(GeoCoordinates(39.4699, -0.3763)),
            runBlocking { provider.geocode("València, España") }
        )
        val url = request.get().url
        assertEquals("api.heigit.org", url.host)
        assertEquals("/pelias/v1/search", url.encodedPath)
        assertEquals("València, España", url.queryParameter("text"))
        assertEquals("1", url.queryParameter("size"))
        assertEquals("test-key", url.queryParameter("api_key"))
        assertEquals("39.9945", url.queryParameter("focus.point.lat"))
        assertEquals("-0.0688", url.queryParameter("focus.point.lon"))
    }

    @Test
    fun `distingue la ausencia de coincidencias de un fallo HTTP`() {
        val empty = orsTestProvider(status = 200, body = """{"features":[]}""")
        val unavailable = orsTestProvider(status = 503, body = """{"error":"unavailable"}""")

        assertEquals(emptyList<GeoCoordinates>(), runBlocking { empty.geocode("València, España") })
        assertThrows(GeocodingUnavailableException::class.java) {
            runBlocking { unavailable.geocode("València, España") }
        }
    }
}
