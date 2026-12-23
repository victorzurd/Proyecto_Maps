package es.uji.wise.maps.integration

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.DuplicateRouteException
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.RouteNotCalculatedException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class HU17SaveRouteIntegrationTest {

    private val email = "juan@example.com"
    private lateinit var routeRepository: RouteRepository
    private lateinit var sessionManager: SessionManager
    private lateinit var routeService: RouteService

    private val calculatedRoute = Route(
        origen = "Castellón de la Plana",
        destino = "Valencia",
        movilidad = "coche",
        vehiculo = "Mi Coche",
        criterio = "más rápida",
        distanciaKm = 70.0,
        duracionMin = 55.0,
        trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(39.469, -0.376)),
        coste = RouteCost(6.72, CostUnit.EUROS, 1.60, "€/l (Gasolina 95 E5)")
    )

    @BeforeEach
    fun setUp() {
        routeRepository = mock(RouteRepository::class.java)
        sessionManager = SessionManager(Session(email = email, autenticado = true))
        routeService = RouteService(
            placeRepository = InMemoryPlaceRepository(),
            vehicleRepository = InMemoryVehicleRepository(),
            routePreferencesRepository = InMemoryRoutePreferencesRepository(),
            sessionManager = sessionManager,
            routeProvider = RouteProvider { emptyList() },
            routeCostStrategies = RouteCostStrategyRegistry(emptyList()),
            routeRepository = routeRepository
        )
    }

    @Test
    fun `guarda la ruta con ordenAlta incremental y favorito false invocando RouteRepository`() {
        val existing = calculatedRoute.copy(criterio = "más corta", ordenAlta = 4)
        `when`(routeRepository.findAllByUser(email)).thenReturn(listOf(existing))

        val saved = routeService.saveRoute(calculatedRoute)

        assertFalse(saved.favorito)
        assertEquals(5, saved.ordenAlta)
        verify(routeRepository, times(1)).findAllByUser(email)
        verify(routeRepository, times(1)).save(email, saved)
    }

    @Test
    fun `detecta duplicado en RouteRepository y no intenta persistir de nuevo`() {
        val existing = calculatedRoute.copy(ordenAlta = 1)
        `when`(routeRepository.findAllByUser(email)).thenReturn(listOf(existing))

        assertThrows(DuplicateRouteException::class.java) {
            routeService.saveRoute(calculatedRoute)
        }
        verify(routeRepository, times(1)).findAllByUser(email)
        verify(routeRepository, never()).save(email, existing)
    }

    @Test
    fun `sin sesion activa lanza UnauthorizedActionException sin tocar RouteRepository`() {
        sessionManager.sesionActiva = null

        assertThrows(UnauthorizedActionException::class.java) {
            routeService.saveRoute(calculatedRoute)
        }
        verifyNoInteractions(routeRepository)
    }

    @Test
    fun `sin ruta calculada o con datos incompletos lanza RouteNotCalculatedException sin tocar RouteRepository`() {
        assertThrows(RouteNotCalculatedException::class.java) {
            routeService.saveRoute(null)
        }
        assertThrows(RouteNotCalculatedException::class.java) {
            routeService.saveRoute(calculatedRoute.copy(trayecto = emptyList()))
        }
        verifyNoInteractions(routeRepository)
    }

    @Test
    fun `detecta duplicado en rutas a pie sin vehiculo`() {
        val walk = Route(
            origen = "UJI",
            destino = "Centro",
            movilidad = "a pie",
            vehiculo = null,
            criterio = "más corta",
            distanciaKm = 3.2,
            duracionMin = 38.0,
            trayecto = listOf(RouteCoordinate(39.994, -0.068), RouteCoordinate(39.986, -0.051)),
            ordenAlta = 1
        )
        `when`(routeRepository.findAllByUser(email)).thenReturn(listOf(walk))

        assertThrows(DuplicateRouteException::class.java) {
            routeService.saveRoute(walk.copy(origen = " uji ", destino = "CENTRO"))
        }
    }
}
