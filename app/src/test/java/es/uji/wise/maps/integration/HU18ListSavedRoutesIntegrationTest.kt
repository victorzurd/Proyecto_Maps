package es.uji.wise.maps.integration

import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`

class HU18ListSavedRoutesIntegrationTest {
    private val email = "juan@example.com"
    private val sessionManager = SessionManager(Session(email = email, autenticado = true))
    private val routes = mock(RouteRepository::class.java)
    private val provider = mock(RouteProvider::class.java)
    private val places = mock(PlaceRepository::class.java)
    private val vehicles = mock(VehicleRepository::class.java)
    private val preferences = mock(RoutePreferencesRepository::class.java)
    private val service = RouteService(
        placeRepository = places,
        vehicleRepository = vehicles,
        routePreferencesRepository = preferences,
        sessionManager = sessionManager,
        routeProvider = provider,
        routeCostStrategies = RouteCostStrategyRegistry(emptyList()),
        routeRepository = routes
    )
    private val first = Route(
        origen = "UJI", destino = "Centro", movilidad = "a pie", vehiculo = null,
        criterio = "más corta", distanciaKm = 3.2, duracionMin = 38.0,
        trayecto = listOf(RouteCoordinate(39.994, -0.068), RouteCoordinate(39.986, -0.051)),
        ordenAlta = 1
    )

    @Test
    fun `consulta solo el repositorio de rutas del usuario activo conservando datos y orden`() {
        val favorite = first.copy(destino = "Estación", favorito = true, ordenAlta = 3)
        val second = first.copy(destino = "Parque", ordenAlta = 2)
        `when`(routes.findAllByUser(email)).thenReturn(listOf(second, first, favorite))

        assertEquals(listOf(favorite, first, second), service.getSavedRoutes())
        verify(routes).findAllByUser(email)
        verifyNoMoreInteractions(routes)
        verifyNoInteractions(provider, places, vehicles, preferences)
    }

    @Test
    fun `devuelve una lista vacia sin invocar proveedores externos`() {
        `when`(routes.findAllByUser(email)).thenReturn(emptyList())

        assertEquals(emptyList<Route>(), service.getSavedRoutes())
        verify(routes).findAllByUser(email)
        verifyNoMoreInteractions(routes)
        verifyNoInteractions(provider, places, vehicles, preferences)
    }

    @Test
    fun `sin sesion o sin autenticacion rechaza la consulta sin acceder a dependencias`() {
        sessionManager.sesionActiva = null
        assertThrows(UnauthorizedActionException::class.java) { service.getSavedRoutes() }
        sessionManager.sesionActiva = Session(email = email, autenticado = false)
        assertThrows(UnauthorizedActionException::class.java) { service.getSavedRoutes() }

        verifyNoInteractions(routes, provider, places, vehicles, preferences)
    }
}
