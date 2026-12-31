package es.uji.wise.maps.integration

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.ElementNotFoundException
import es.uji.wise.maps.model.FavoriteSyncException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.FavoriteService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class HU20FavoritesIntegrationTest {

    private val email = "juan@example.com"
    private val placeRepo = mock(PlaceRepository::class.java)
    private val vehicleRepo = mock(VehicleRepository::class.java)
    private val routeRepo = mock(RouteRepository::class.java)
    private val sessionManager = SessionManager(Session(email = email, autenticado = true))
    private val service = FavoriteService(placeRepo, vehicleRepo, routeRepo, sessionManager)

    @Test
    fun `delega updateFavorite en repositorio de lugares y devuelve lista ordenada`() {
        val castellon = PlaceOfInterest("Castellón", 39.986, -0.051, favorito = false, ordenAlta = 1)
        val madrid = PlaceOfInterest("Madrid", 40.4168, -3.7038, favorito = false, ordenAlta = 2)
        `when`(placeRepo.findAllByUser(email))
            .thenReturn(listOf(castellon, madrid))
            .thenReturn(listOf(castellon, madrid.copy(favorito = true)))
        `when`(placeRepo.updateFavorite(email, "Madrid", true)).thenReturn(true)

        val result = service.togglePlaceFavorite("Madrid")

        verify(placeRepo).updateFavorite(email, "Madrid", true)
        assertEquals(listOf(madrid.copy(favorito = true), castellon), result)
        verifyNoInteractions(vehicleRepo, routeRepo)
    }

    @Test
    fun `delega updateFavorite en repositorio de vehiculos y desmarca favorito`() {
        val car = Vehicle("Mi Coche", "coche", "combustible", 6.0, favorito = false, ordenAlta = 1)
        val tesla = Vehicle("Tesla", "coche", "electricidad", 15.0, favorito = true, ordenAlta = 2)
        `when`(vehicleRepo.findAllByUser(email))
            .thenReturn(listOf(car, tesla))
            .thenReturn(listOf(car, tesla.copy(favorito = false)))
        `when`(vehicleRepo.updateFavorite(email, "Tesla", false)).thenReturn(true)

        val result = service.toggleVehicleFavorite("Tesla")

        verify(vehicleRepo).updateFavorite(email, "Tesla", false)
        assertEquals(listOf(car, tesla.copy(favorito = false)), result)
        verifyNoInteractions(placeRepo, routeRepo)
    }

    @Test
    fun `delega updateFavorite en repositorio de rutas guardadas y preserva datos`() {
        val r1 = Route(
            origen = "Castellón", destino = "Valencia", movilidad = "coche", vehiculo = "Mi Coche",
            criterio = "más rápida", distanciaKm = 70.0, duracionMin = 55.0,
            trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(39.469, -0.376)),
            coste = RouteCost(6.72, CostUnit.EUROS), favorito = false, ordenAlta = 1
        )
        val r2 = r1.copy(destino = "Benicàssim", movilidad = "bicicleta", vehiculo = null, ordenAlta = 2)
        `when`(routeRepo.findAllByUser(email))
            .thenReturn(listOf(r1, r2))
            .thenReturn(listOf(r1, r2.copy(favorito = true)))
        `when`(routeRepo.updateFavorite(email, r2.savedKey(), true)).thenReturn(true)

        val result = service.toggleRouteFavorite(r2.savedKey())

        verify(routeRepo).updateFavorite(email, r2.savedKey(), true)
        assertEquals(listOf(r2.copy(favorito = true), r1), result)
        verifyNoInteractions(placeRepo, vehicleRepo)
    }

    @Test
    fun `E4 invalido - fallo de conexion al actualizar favorito lanza FavoriteSyncException`() {
        val madrid = PlaceOfInterest("Madrid", 40.4168, -3.7038, favorito = false, ordenAlta = 1)
        `when`(placeRepo.findAllByUser(email)).thenReturn(listOf(madrid))
        doThrow(IllegalStateException("Connection timeout"))
            .`when`(placeRepo)
            .updateFavorite(email, "Madrid", true)

        assertThrows(FavoriteSyncException::class.java) {
            service.setPlaceFavorite("Madrid", true)
        }
    }

    @Test
    fun `E4 invalido - fallo de conexion al leer elementos lanza FavoriteSyncException`() {
        doThrow(IllegalStateException("Network unavailable"))
            .`when`(vehicleRepo)
            .findAllByUser(email)

        assertThrows(FavoriteSyncException::class.java) {
            service.setVehicleFavorite("Tesla", true)
        }
    }

    @Test
    fun `E3 invalido - elemento ausente no llama a updateFavorite`() {
        `when`(placeRepo.findAllByUser(email)).thenReturn(emptyList())

        val error = assertThrows(ElementNotFoundException::class.java) {
            service.setPlaceFavorite("Inexistente", true)
        }

        assertEquals("Elemento no encontrado", error.message)
        verify(placeRepo, never()).updateFavorite(email, "Inexistente", true)
    }

    @Test
    fun `sin sesion activa no interactua con ningun repositorio`() {
        sessionManager.sesionActiva = null

        assertThrows(UnauthorizedActionException::class.java) {
            service.setPlaceFavorite("Valencia", true)
        }
        assertThrows(UnauthorizedActionException::class.java) {
            service.setVehicleFavorite("Tesla", true)
        }
        assertThrows(UnauthorizedActionException::class.java) {
            service.getOrderedSavedRoutes()
        }
        verifyNoInteractions(placeRepo, vehicleRepo, routeRepo)
    }
}
