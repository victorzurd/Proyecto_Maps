package es.uji.wise.maps.integration

import es.uji.wise.maps.model.DuplicatePlaceException
import es.uji.wise.maps.model.GeocodingUnavailableException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.ToponymNotFoundException
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.service.GeoCoordinates
import es.uji.wise.maps.service.PlaceService
import es.uji.wise.maps.service.SessionManager
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU06AddPlaceByToponymIntegrationTest {
    private val email = "juan@example.com"
    private val existing = PlaceOfInterest("Castellón de la Plana", 39.986, -0.051)
    private val repository = InMemoryPlaceRepository(mapOf(email to listOf(existing)))
    private val sessions = SessionManager(Session(email = email, autenticado = true))
    private val valencia = GeoCoordinates(39.4699, -0.3763)

    @Test
    fun `E1 guarda el nombre introducido con las coordenadas resueltas`() {
        val service = PlaceService(repository, sessions) { query ->
            assertEquals("Valencia", query)
            listOf(valencia)
        }

        val saved = runBlocking { service.addPlaceByToponym("Valencia") }

        val expected = PlaceOfInterest("Valencia", 39.4699, -0.3763, favorito = false, ordenAlta = 2)
        assertEquals(expected, saved)
        assertEquals(listOf(existing, expected), repository.findAllByUser(email))
    }

    @Test
    fun `E2 previsualiza el primer resultado y guarda el nombre elegido`() {
        val service = PlaceService(repository, sessions) {
            listOf(valencia, GeoCoordinates(10.169, -67.952))
        }

        val preview = runBlocking { service.resolveToponym("Valencia") }
        assertEquals(listOf(existing), repository.findAllByUser(email))
        val saved = service.addPlaceByCoordinates("Centro Histórico", preview.latitud, preview.longitud)

        assertEquals(
            PlaceOfInterest("Centro Histórico", 39.4699, -0.3763, ordenAlta = 2),
            saved
        )
    }

    @Test
    fun `E3 rechaza un toponimo sin coincidencias`() {
        val service = PlaceService(repository, sessions) { emptyList() }

        assertThrows(ToponymNotFoundException::class.java) {
            runBlocking { service.addPlaceByToponym("CiudadFantasma99") }
        }
        assertEquals(listOf(existing), repository.findAllByUser(email))
    }

    @Test
    fun `E4 informa del fallo del proveedor sin guardar`() {
        val service = PlaceService(repository, sessions) { throw GeocodingUnavailableException() }

        assertThrows(GeocodingUnavailableException::class.java) {
            runBlocking { service.addPlaceByToponym("Valencia") }
        }
        assertEquals(listOf(existing), repository.findAllByUser(email))
    }

    @Test
    fun `E5 rechaza el nombre duplicado aunque cambie la grafia`() {
        val service = PlaceService(repository, sessions) { listOf(valencia) }

        assertThrows(DuplicatePlaceException::class.java) {
            runBlocking { service.addPlaceByToponym(" castellón de la plana ") }
        }
        assertEquals(listOf(existing), repository.findAllByUser(email))
    }

    @Test
    fun `E6 requiere autenticacion antes de consultar al proveedor`() {
        sessions.sesionActiva = null
        val service = PlaceService(repository, sessions) { error("Consulta sin autenticar") }

        assertThrows(UnauthorizedActionException::class.java) {
            runBlocking { service.addPlaceByToponym("Valencia") }
        }
        assertEquals(listOf(existing), repository.findAllByUser(email))
    }

    @Test
    fun `descarta el resultado si cambia la cuenta durante la consulta`() {
        val otherEmail = "ana@example.com"
        val service = PlaceService(repository, sessions) {
            sessions.sesionActiva = Session(email = otherEmail, autenticado = true)
            listOf(valencia)
        }

        assertThrows(UnauthorizedActionException::class.java) {
            runBlocking { service.addPlaceByToponym("Valencia") }
        }
        assertEquals(listOf(existing), repository.findAllByUser(email))
        assertEquals(emptyList<PlaceOfInterest>(), repository.findAllByUser(otherEmail))
    }
}
