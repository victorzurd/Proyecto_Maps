package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.PlaceNotFoundException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.service.PlaceService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU08DeletePlaceAcceptanceTest {
    private val email = "juan@example.com"
    private val otherEmail = "ana@example.com"
    private val castellon = PlaceOfInterest("Castellón de la Plana", 39.986, -0.051)
    private val valencia = PlaceOfInterest("Valencia", 39.469, -0.376, ordenAlta = 2)

    @Test
    fun `E1 elimina el unico lugar del usuario y conserva el homonimo de otra cuenta`() {
        val repository = InMemoryPlaceRepository(
            mapOf(email to listOf(valencia), otherEmail to listOf(valencia))
        )
        val service = PlaceService(repository, SessionManager(Session(email, autenticado = true)))

        service.deletePlace("  VALENCIA  ")

        assertEquals(emptyList<PlaceOfInterest>(), service.getPlaces())
        assertEquals(listOf(valencia), repository.findAllByUser(otherEmail))
        assertThrows(PlaceNotFoundException::class.java) { service.deletePlace("Valencia") }
    }

    @Test
    fun `E2 rechaza un nombre inexistente y conserva el catalogo`() {
        val repository = InMemoryPlaceRepository(mapOf(email to listOf(castellon)))
        val service = PlaceService(repository, SessionManager(Session(email, autenticado = true)))

        val error = assertThrows(PlaceNotFoundException::class.java) {
            service.deletePlace("LugarInexistente")
        }

        assertEquals("Lugar de interés no encontrado", error.message)
        assertEquals(listOf(castellon), service.getPlaces())
    }

    @Test
    fun `E3 rechaza el borrado sin autenticacion`() {
        val repository = InMemoryPlaceRepository(mapOf(email to listOf(valencia)))
        val service = PlaceService(repository, SessionManager())

        assertThrows(UnauthorizedActionException::class.java) { service.deletePlace("Valencia") }

        assertEquals(listOf(valencia), repository.findAllByUser(email))
    }

    @Test
    fun `E4 conserva las rutas guardadas historicas tras eliminar un lugar`() {
        val repository = InMemoryPlaceRepository(mapOf(email to listOf(castellon, valencia)))
        val routeRepository = InMemoryRouteRepository()
        val historicalRoute = Route(
            origen = castellon.nombre,
            destino = valencia.nombre,
            movilidad = "coche",
            vehiculo = "Mi Coche",
            criterio = "más rápida",
            distanciaKm = 70.0,
            duracionMin = 55.0,
            trayecto = listOf(
                RouteCoordinate(castellon.latitud, castellon.longitud),
                RouteCoordinate(valencia.latitud, valencia.longitud)
            ),
            coste = RouteCost(valor = 6.72, unidad = CostUnit.EUROS),
            ordenAlta = 1
        )
        routeRepository.save(email, historicalRoute)
        val service = PlaceService(repository, SessionManager(Session(email, autenticado = true)))

        service.deletePlace(valencia.nombre)

        assertEquals(listOf(castellon), service.getPlaces())
        assertEquals(listOf(historicalRoute), routeRepository.findAllByUser(email))
    }
}
