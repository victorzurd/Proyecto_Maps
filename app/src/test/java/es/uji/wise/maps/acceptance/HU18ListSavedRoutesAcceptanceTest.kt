package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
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
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU18ListSavedRoutesAcceptanceTest {

    private val email = "juan@example.com"
    private val otherEmail = "maria@example.com"
    private val car = Route(
        origen = "Castellón de la Plana",
        destino = "Valencia",
        movilidad = "coche",
        vehiculo = "Mi Coche",
        criterio = "más rápida",
        distanciaKm = 70.0,
        duracionMin = 55.0,
        trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(39.469, -0.376)),
        coste = RouteCost(6.72, CostUnit.EUROS, 1.60, "€/l"),
        rutasEvaluadas = 3,
        favorito = false,
        ordenAlta = 1
    )
    private val bike = Route(
        origen = "Castellón de la Plana",
        destino = "Benicàssim",
        movilidad = "bicicleta",
        vehiculo = null,
        criterio = "más corta",
        distanciaKm = 14.0,
        duracionMin = 45.0,
        trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(40.054, 0.063)),
        coste = RouteCost(294.0, CostUnit.KCAL),
        rutasEvaluadas = 2,
        favorito = true,
        ordenAlta = 2
    )

    private fun service(
        repository: InMemoryRouteRepository,
        session: Session? = Session(email = email, autenticado = true)
    ) = RouteService(
        placeRepository = InMemoryPlaceRepository(),
        vehicleRepository = InMemoryVehicleRepository(),
        routePreferencesRepository = InMemoryRoutePreferencesRepository(),
        sessionManager = SessionManager(session),
        routeProvider = RouteProvider { error("No se debe recalcular una ruta guardada") },
        routeCostStrategies = RouteCostStrategyRegistry(emptyList()),
        routeRepository = repository
    )

    @Test
    fun `E1 valido - consulta rutas completas con favoritos primero y orden de alta`() {
        // GIVEN rutas históricas completas, desordenadas y de distintos usuarios.
        val walk = bike.copy(destino = "UJI", movilidad = "a pie", coste = null, favorito = false, ordenAlta = 4)
        val favoriteCar = car.copy(destino = "Madrid", favorito = true, ordenAlta = 3)
        val original = listOf(walk, favoriteCar, car, bike)
        val repository = InMemoryRouteRepository(mapOf(email to original, otherEmail to listOf(car.copy(destino = "Alicante"))))

        // WHEN el usuario consulta sus rutas.
        val result = service(repository).getSavedRoutes()

        // THEN solo aparecen sus rutas, ordenadas y sin modificar los datos almacenados.
        assertEquals(listOf(bike, favoriteCar, car, walk), result)
        assertEquals(original, repository.findAllByUser(email))
    }

    @Test
    fun `E2 valido - consulta vacia aunque otro usuario tenga rutas`() {
        // GIVEN el usuario autenticado no tiene rutas, pero otro usuario sí.
        val repository = InMemoryRouteRepository(mapOf(otherEmail to listOf(car)))

        // WHEN consulta sus rutas.
        val result = service(repository).getSavedRoutes()
        // THEN el listado está vacío.
        assertEquals(emptyList<Route>(), result)
    }

    @Test
    fun `E3 invalido - consulta sin autenticacion`() {
        // GIVEN no hay sesión activa y existen rutas guardadas.
        val repository = InMemoryRouteRepository(mapOf(email to listOf(car)))
        // WHEN se solicita el listado, THEN se rechaza la consulta.
        val exception = assertThrows(UnauthorizedActionException::class.java) {
            service(repository, session = null).getSavedRoutes()
        }

        assertEquals("Acción no autorizada", exception.message)
        assertEquals(listOf(car), repository.findAllByUser(email))
    }

    @Test
    fun `E4 valido - recupera el trayecto historico completo sin recalcular`() {
        // GIVEN una ruta histórica y un proveedor que no debe ser invocado.
        val repository = InMemoryRouteRepository(mapOf(email to listOf(car)))

        // WHEN se recupera la ruta.
        val recovered = service(repository).getSavedRoutes().single()

        // THEN conserva el trayecto y el coste históricos.
        assertEquals(car, recovered)
        assertEquals(car.trayecto, recovered.trayecto)
        assertEquals(car.coste, recovered.coste)
    }
}
