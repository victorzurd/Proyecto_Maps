package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.model.SavedRouteNotFoundException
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

class HU19DeleteSavedRouteAcceptanceTest {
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
        favorito = true,
        ordenAlta = 2
    )

    private fun service(
        repository: InMemoryRouteRepository,
        session: Session? = Session(email, autenticado = true)
    ) = RouteService(
        placeRepository = InMemoryPlaceRepository(),
        vehicleRepository = InMemoryVehicleRepository(),
        routePreferencesRepository = InMemoryRoutePreferencesRepository(),
        sessionManager = SessionManager(session),
        routeProvider = RouteProvider { error("Eliminar una ruta guardada no debe recalcularla") },
        routeCostStrategies = RouteCostStrategyRegistry(emptyList()),
        routeRepository = repository
    )

    @Test
    fun `E1 valido - elimina la ruta de Castellon a Valencia y conserva la otra`() {
        // GIVEN el usuario autenticado ha guardado las dos rutas del enunciado.
        val repository = InMemoryRouteRepository(mapOf(email to listOf(car, bike)))
        val service = service(repository)

        // WHEN elimina la ruta en coche por su clave completa.
        service.deleteSavedRoute(car.savedKey())

        // THEN solo queda la ruta en bicicleta, con todos sus datos intactos.
        assertEquals(listOf(bike), repository.findAllByUser(email))
        assertEquals(listOf(bike), service.getSavedRoutes())
    }

    @Test
    fun `E2 invalido - la ruta solicitada no existe y el listado no cambia`() {
        // GIVEN solo hay una ruta en bicicleta.
        val repository = InMemoryRouteRepository(mapOf(email to listOf(bike)))
        val service = service(repository)

        // WHEN solicita eliminar una ruta en coche que no está guardada.
        val exception = assertThrows(SavedRouteNotFoundException::class.java) {
            service.deleteSavedRoute(car.savedKey().copy(vehiculo = ""))
        }

        // THEN se informa del error exigido y no se modifica el listado.
        assertEquals("Ruta guardada no encontrada", exception.message)
        assertEquals(listOf(bike), repository.findAllByUser(email))
    }

    @Test
    fun `E3 invalido - sin autenticacion no se elimina ninguna ruta`() {
        // GIVEN rutas guardadas y ninguna sesión autenticada.
        val repository = InMemoryRouteRepository(mapOf(email to listOf(car, bike)))
        val sessions = listOf(null, Session(email, autenticado = false))

        // WHEN se intenta eliminar sin sesión o con sesión no autenticada.
        sessions.forEach { session ->
            val exception = assertThrows(UnauthorizedActionException::class.java) {
                service(repository, session).deleteSavedRoute(car.savedKey())
            }

            // THEN se rechaza la operación sin modificar el repositorio.
            assertEquals("Acción no autorizada", exception.message)
            assertEquals(listOf(car, bike), repository.findAllByUser(email))
        }
    }

    @Test
    fun `extra valido - elimina la unica ruta aunque sea favorita y se puede guardar otra vez`() {
        // GIVEN una única ruta guardada marcada como favorita.
        val repository = InMemoryRouteRepository(mapOf(email to listOf(bike)))
        val service = service(repository)

        // WHEN se elimina.
        service.deleteSavedRoute(bike.savedKey())

        // THEN la lista queda vacía; la clave queda disponible para un nuevo guardado.
        assertEquals(emptyList<Route>(), service.getSavedRoutes())
        val saved = service.saveRoute(bike)
        assertEquals(listOf(saved), service.getSavedRoutes())
    }

    @Test
    fun `extra valido - distingue vehiculo criterio movilidad y sentido de la ruta`() {
        // GIVEN cinco rutas similares con claves distintas, aunque compartan origen y destino.
        val otherCar = car.copy(vehiculo = "Otro Coche", ordenAlta = 3)
        val otherCriterion = car.copy(criterio = "más corta", ordenAlta = 4)
        val reverse = car.copy(origen = car.destino, destino = car.origen, ordenAlta = 5)
        val otherMode = car.copy(movilidad = "a pie", vehiculo = null, coste = null, ordenAlta = 6)
        val survivors = listOf(otherCar, otherCriterion, reverse, otherMode)
        val repository = InMemoryRouteRepository(mapOf(email to (listOf(car) + survivors)))
        val service = service(repository)

        // WHEN se elimina la clave exacta con las mismas reglas de normalización que al guardar.
        service.deleteSavedRoute(SavedRouteKey("  CASTELLÓN DE LA PLANA ", " VALENCIA ", " COCHE ", " MÁS RÁPIDA ", " MI COCHE "))

        // THEN solo se elimina la ruta solicitada.
        assertEquals(survivors, repository.findAllByUser(email))
    }

    @Test
    fun `extra invalido - una clave parcialmente correcta o ya eliminada no borra otras rutas`() {
        // GIVEN una ruta en coche y otra en bicicleta.
        val repository = InMemoryRouteRepository(mapOf(email to listOf(car, bike)))
        val service = service(repository)

        // WHEN se intenta eliminar con vehículo incorrecto.
        assertThrows(SavedRouteNotFoundException::class.java) {
            service.deleteSavedRoute(car.savedKey().copy(vehiculo = "otro coche"))
        }
        assertEquals(listOf(car, bike), repository.findAllByUser(email))

        // WHEN se elimina la ruta real y se repite la eliminación.
        service.deleteSavedRoute(car.savedKey())
        val exception = assertThrows(SavedRouteNotFoundException::class.java) {
            service.deleteSavedRoute(car.savedKey())
        }

        // THEN no se toca la otra ruta.
        assertEquals("Ruta guardada no encontrada", exception.message)
        assertEquals(listOf(bike), repository.findAllByUser(email))
    }

    @Test
    fun `extra valido - elimina exclusivamente la ruta del usuario activo aunque otro tenga la misma clave`() {
        // GIVEN dos usuarios con rutas de clave idéntica.
        val repository = InMemoryRouteRepository(
            mapOf(email to listOf(car), otherEmail to listOf(car, bike))
        )
        val service = service(repository)

        // WHEN el usuario activo elimina su ruta.
        service.deleteSavedRoute(car.savedKey())

        // THEN tampoco podrá borrar la del otro usuario con un segundo intento.
        assertEquals(emptyList<Route>(), service.getSavedRoutes())
        assertThrows(SavedRouteNotFoundException::class.java) { service.deleteSavedRoute(car.savedKey()) }
        assertEquals(listOf(car, bike), repository.findAllByUser(otherEmail))
    }
}
