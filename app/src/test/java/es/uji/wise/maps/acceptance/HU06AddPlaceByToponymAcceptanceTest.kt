package es.uji.wise.maps.acceptance

import es.uji.wise.maps.BuildConfig
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.ToponymNotFoundException
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.service.OpenRouteServiceMapProvider
import es.uji.wise.maps.service.PlaceService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.testing.orsTestProvider
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class HU06AddPlaceByToponymAcceptanceTest {
    private val email = "juan@example.com"
    private val initialPlaces = listOf(
        PlaceOfInterest("Castellón de la Plana", 39.986, -0.051)
    )
    private val placeRepository = InMemoryPlaceRepository(mapOf(email to initialPlaces))
    private val sessionManager = SessionManager(Session(email = email, autenticado = true))
    private fun placeService(toponym: String, response: String): PlaceService {
        val provider = if (System.getProperty("runOrsIntegrationTests") == "true") {
            check(BuildConfig.ORS_API_KEY.isNotBlank()) { "Configura ORS_API_KEY en local.properties" }
            OpenRouteServiceMapProvider(BuildConfig.ORS_API_KEY)
        } else {
            orsTestProvider(status = 200, body = response) { request ->
                if (request.url.queryParameter("text") != toponym) {
                    throw IOException("Se esperaba una consulta para $toponym")
                }
            }
        }
        return PlaceService(placeRepository, sessionManager, provider)
    }

    @Test
    fun `E1 Valido - Alta exitosa de lugar por toponimo`() {
        // GIVEN un usuario autenticado con Castellón de la Plana guardado
        // y el servicio de geocodificación disponible
        val placeService = placeService(
            "Valencia",
            """{"features":[{"geometry":{"coordinates":[-0.3763,39.4699]}}]}"""
        )

        // WHEN solicita el alta de Valencia
        runBlocking { placeService.addPlaceByToponym("Valencia") }

        // THEN se conserva el lugar anterior y se guarda Valencia con coordenadas plausibles
        val savedPlaces = placeRepository.findAllByUser(email)
        assertEquals(2, savedPlaces.size)
        assertTrue(initialPlaces.single() in savedPlaces)
        val valencia = savedPlaces.single { it.nombre == "Valencia" }
        assertTrue(valencia.latitud in 39.40..39.55, "Latitud de Valencia: ${valencia.latitud}")
        assertTrue(valencia.longitud in -0.45..-0.30, "Longitud de Valencia: ${valencia.longitud}")
    }

    @Test
    fun `E3 Invalido - Toponimo inexistente`() {
        // GIVEN un usuario autenticado con Castellón de la Plana guardado
        // y un topónimo que no tiene resultados en el servicio de geocodificación
        val placeService = placeService("CiudadFantasma99", """{"features":[]}""")

        // WHEN intenta dar de alta CiudadFantasma99
        val exception = assertThrows(ToponymNotFoundException::class.java) {
            runBlocking { placeService.addPlaceByToponym("CiudadFantasma99") }
        }

        // THEN se informa del error y se conservan los lugares guardados
        assertEquals("Topónimo no encontrado", exception.message)
        assertEquals(initialPlaces, placeRepository.findAllByUser(email))
    }
}
