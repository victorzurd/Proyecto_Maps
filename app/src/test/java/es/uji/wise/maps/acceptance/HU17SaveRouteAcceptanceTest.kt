package es.uji.wise.maps.acceptance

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
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class HU17SaveRouteAcceptanceTest {

    private val email = "juan@example.com"
    private lateinit var sessionManager: SessionManager
    private lateinit var routeRepository: InMemoryRouteRepository
    private lateinit var routeService: RouteService

    private val sampleCarRoute = Route(
        origen = "Castellón de la Plana",
        destino = "Valencia",
        movilidad = "coche",
        vehiculo = "Mi Coche",
        criterio = "más rápida",
        distanciaKm = 70.0,
        duracionMin = 55.0,
        trayecto = listOf(
            RouteCoordinate(39.986, -0.051),
            RouteCoordinate(39.469, -0.376)
        ),
        coste = RouteCost(
            valor = 6.72,
            unidad = CostUnit.EUROS,
            precioUnitarioAplicado = 1.60,
            etiquetaUnidadPrecio = "€/l (Gasolina 95 E5)"
        )
    )

    @BeforeEach
    fun setUp() {
        sessionManager = SessionManager(Session(email = email, autenticado = true))
        routeRepository = InMemoryRouteRepository()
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
    fun `E1 valido - guardar una ruta calculada en coche con favorito false y ordenAlta secuencial`() {
        val saved = routeService.saveRoute(sampleCarRoute)

        assertFalse(saved.favorito)
        assertEquals(1, saved.ordenAlta)
        assertEquals("Castellón de la Plana", saved.origen)
        assertEquals("Valencia", saved.destino)
        assertEquals("coche", saved.movilidad)
        assertEquals("Mi Coche", saved.vehiculo)
        assertEquals("más rápida", saved.criterio)
        assertEquals(70.0, saved.distanciaKm)
        assertEquals(55.0, saved.duracionMin)
        assertEquals(6.72, saved.coste?.valor)
        assertEquals(sampleCarRoute.trayecto, saved.trayecto)
        assertEquals(listOf(saved), routeRepository.findAllByUser(email))
    }

    @Test
    fun `E2 invalido - guardar una ruta sin sesion activa`() {
        sessionManager.sesionActiva = null

        assertThrows(UnauthorizedActionException::class.java) {
            routeService.saveRoute(sampleCarRoute)
        }
        assertEquals(emptyList<Route>(), routeRepository.findAllByUser(email))
    }

    @Test
    fun `E3 invalido - guardar cuando no hay ninguna ruta calculada`() {
        val ex = assertThrows(RouteNotCalculatedException::class.java) {
            routeService.saveRoute(null)
        }
        assertEquals("No hay ruta calculada", ex.message)
        assertEquals(emptyList<Route>(), routeRepository.findAllByUser(email))
    }

    @Test
    fun `E4 invalido - rechazar guardar una ruta duplicada con la misma clave de unicidad`() {
        val firstSaved = routeService.saveRoute(sampleCarRoute)
        val duplicateVariant = sampleCarRoute.copy(
            origen = " castellón de la plana ",
            destino = "VALENCIA",
            vehiculo = "mi coche"
        )

        assertThrows(DuplicateRouteException::class.java) {
            routeService.saveRoute(duplicateVariant)
        }
        assertEquals(listOf(firstSaved), routeRepository.findAllByUser(email))
    }

    @Test
    fun `E5 valido - permite guardar la misma ruta con distinto criterio o sin vehiculo a pie`() {
        val first = routeService.saveRoute(sampleCarRoute)
        val shortest = routeService.saveRoute(sampleCarRoute.copy(criterio = "más corta", distanciaKm = 65.0))
        val walking = routeService.saveRoute(
            Route(
                origen = "Castellón de la Plana",
                destino = "Valencia",
                movilidad = "a pie",
                vehiculo = null,
                criterio = "más corta",
                distanciaKm = 64.0,
                duracionMin = 780.0,
                trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(39.469, -0.376)),
                coste = null
            )
        )

        assertEquals(1, first.ordenAlta)
        assertEquals(2, shortest.ordenAlta)
        assertEquals(3, walking.ordenAlta)
        assertEquals(listOf(first, shortest, walking), routeRepository.findAllByUser(email))
    }
}
