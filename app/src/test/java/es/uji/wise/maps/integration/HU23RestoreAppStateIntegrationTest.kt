package es.uji.wise.maps.integration

import android.content.SharedPreferences
import es.uji.wise.maps.model.AppState
import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.AndroidAppStateRepository
import es.uji.wise.maps.repository.AppStateRepository
import es.uji.wise.maps.service.AppStateService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.StartupResult
import es.uji.wise.maps.ui.WiseAppContainer
import es.uji.wise.maps.ui.WiseDestination
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.anyString
import org.mockito.Mockito.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions

class HU23RestoreAppStateIntegrationTest {
    private val cache = mock(AppStateRepository::class.java)
    private val email = "juan@example.com"
    private val sessions = SessionManager(Session(email, autenticado = true))
    private val service = AppStateService(cache, sessions)
    private val empty = AppState(emptyList(), emptyList(), emptyList(), null, null)

    @Test
    fun `una sesion caducada no puede leer ni sobrescribir la cache`() {
        sessions.sesionActiva = Session(email, autenticado = false)

        assertEquals(StartupResult.LoginRequired, service.start(online = true))
        assertThrows(UnauthorizedActionException::class.java) { service.closeNormally(empty) }
        verifyNoInteractions(cache)
    }

    @Test
    fun `sin conexion se recupera solo la copia del usuario activo`() {
        val saved = empty.copy(tipoRutaDefecto = "más corta")
        `when`(cache.load(email)).thenReturn(saved)

        assertEquals(StartupResult.Restored(saved), service.start(online = false))
        sessions.sesionActiva = Session("ana@example.com", autenticado = true)
        assertEquals(StartupResult.Restored(empty), service.start(online = false))
    }

    @Test
    fun `al recrear el contenedor se restauran los repositorios sin duplicar ni reponer lugares borrados`() {
        val preferences = mock(SharedPreferences::class.java)
        val editor = mock(SharedPreferences.Editor::class.java)
        var json: String? = null
        `when`(preferences.edit()).thenReturn(editor)
        `when`(preferences.getString(email, null)).thenAnswer { json }
        `when`(editor.putString(eq(email), anyString())).thenAnswer {
            json = it.getArgument<String>(1)
            editor
        }
        fun open() = WiseAppContainer(
            sessionManager = SessionManager(Session(email, autenticado = true)),
            appStateRepository = AndroidAppStateRepository(preferences)
        )
        val first = open()
        val place = PlaceOfInterest("Madrid", 40.4168, -3.7038, favorito = true)
        val bike = Vehicle("Mi bici", "bicicleta")
        val route = Route(
            origen = "Valencia", destino = "Madrid", movilidad = "bicicleta",
            vehiculo = bike.nombre, criterio = "más corta",
            distanciaKm = 350.0, duracionMin = 1050.0,
            trayecto = listOf(RouteCoordinate(39.4699, -0.3763), RouteCoordinate(40.4168, -3.7038)),
            coste = RouteCost(8750.0, CostUnit.KCAL), favorito = true, ordenAlta = 1
        )
        first.placeRepository.findAllByUser(email).forEach {
            first.placeRepository.deleteByName(email, it.nombre)
        }
        first.placeRepository.save(email, place)
        first.vehicleRepository.save(email, bike)
        first.routeRepository.save(email, route)
        first.vehicleRepository.saveDefaultMobility(email, bike.nombre)
        first.routePreferencesRepository.saveDefaultRouteType(email, "más corta")
        first.selectDestination(WiseDestination.PLACES)
        first.saveAppState()

        val reopened = open()
        reopened.restoreAppState()

        assertEquals(listOf(place), reopened.placeRepository.findAllByUser(email))
        assertEquals(listOf(bike), reopened.vehicleRepository.findAllByUser(email))
        assertEquals(listOf(route), reopened.routeRepository.findAllByUser(email))
        assertEquals(bike.nombre, reopened.vehicleRepository.findDefaultMobility(email))
        assertEquals("más corta", reopened.routePreferencesRepository.findDefaultRouteType(email))
        val restored = reopened.presentation.value
        assertEquals(WiseDestination.PLACES, restored.destination)
        val copy = requireNotNull(restored.lastSave)
        assertTrue(copy.timestamp > 0)
        assertEquals(1, copy.places)
        assertEquals(1, copy.vehicles)
        assertEquals(1, copy.routes)

        reopened.sessionManager.sesionActiva = null
        reopened.restoreAppState()
        assertEquals(WiseDestination.ACCOUNT, reopened.presentation.value.destination)
        assertEquals(null, reopened.presentation.value.lastSave)
        reopened.sessionManager.sesionActiva = Session("ana@example.com", autenticado = true)
        reopened.restoreAppState()
        assertEquals(WiseDestination.MAP, reopened.presentation.value.destination)
        assertEquals(null, reopened.presentation.value.lastSave)
    }
}
