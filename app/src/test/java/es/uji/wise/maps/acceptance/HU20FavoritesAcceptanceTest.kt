package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.ElementNotFoundException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.FavoriteService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HU20FavoritesAcceptanceTest {

    private val email = "juan@example.com"
    private val otherEmail = "maria@example.com"

    private fun buildService(
        places: Map<String, List<PlaceOfInterest>> = emptyMap(),
        vehicles: Map<String, List<Vehicle>> = emptyMap(),
        routes: Map<String, List<Route>> = emptyMap(),
        session: Session? = Session(email = email, autenticado = true)
    ): Triple<FavoriteService, SessionManager, Triple<InMemoryPlaceRepository, InMemoryVehicleRepository, InMemoryRouteRepository>> {
        val placeRepo = InMemoryPlaceRepository(places)
        val vehicleRepo = InMemoryVehicleRepository(vehicles)
        val routeRepo = InMemoryRouteRepository(routes)
        val sessionManager = SessionManager(session)
        val service = FavoriteService(placeRepo, vehicleRepo, routeRepo, sessionManager)
        return Triple(service, sessionManager, Triple(placeRepo, vehicleRepo, routeRepo))
    }

    private fun sampleRoutes(): Pair<Route, Route> {
        val route1 = Route(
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
        val route2 = Route(
            origen = "Castellón de la Plana",
            destino = "Benicàssim",
            movilidad = "bicicleta",
            vehiculo = null,
            criterio = "más corta",
            distanciaKm = 14.0,
            duracionMin = 45.0,
            trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(40.054, 0.063)),
            coste = RouteCost(294.0, CostUnit.KCAL),
            favorito = false,
            ordenAlta = 2
        )
        return route1 to route2
    }

    @Test
    fun `E1 valido - marcar lugar como favorito lo mueve al principio respetando el orden de alta`() {
        val castellon = PlaceOfInterest("Castellón de la Plana", 39.986, -0.051, favorito = false, ordenAlta = 1)
        val valencia = PlaceOfInterest("Valencia", 39.469, -0.376, favorito = false, ordenAlta = 2)
        val madrid = PlaceOfInterest("Madrid", 40.4168, -3.7038, favorito = false, ordenAlta = 3)
        val (service, _, _) = buildService(places = mapOf(email to listOf(castellon, valencia, madrid)))

        val afterMadrid = service.setPlaceFavorite("Madrid", true)
        assertEquals(listOf("Madrid", "Castellón de la Plana", "Valencia"), afterMadrid.map { it.nombre })
        assertTrue(afterMadrid.first().favorito)

        val afterCastellon = service.setPlaceFavorite("Castellón de la Plana", true)
        assertEquals(listOf("Castellón de la Plana", "Madrid", "Valencia"), afterCastellon.map { it.nombre })
        assertEquals(listOf(true, true, false), afterCastellon.map { it.favorito })
    }

    @Test
    fun `E2 valido - desmarcar vehiculo favorito restaura su posicion por orden de alta`() {
        val miCoche = Vehicle("Mi Coche", "coche", "combustible", 6.0, favorito = false, ordenAlta = 1)
        val tesla = Vehicle("Tesla", "coche", "electricidad", 15.0, favorito = true, ordenAlta = 2)
        val bici = Vehicle("Mi Bicicleta", "bicicleta", favorito = false, ordenAlta = 3)
        val (service, _, _) = buildService(vehicles = mapOf(email to listOf(miCoche, tesla, bici)))

        val updated = service.toggleVehicleFavorite("Tesla")
        assertEquals(listOf("Mi Coche", "Tesla", "Mi Bicicleta"), updated.map { it.nombre })
        assertFalse(updated[1].favorito)
    }

    @Test
    fun `E3 invalido - marcar elemento inexistente lanza Elemento no encontrado sin alterar listas`() {
        val castellon = PlaceOfInterest("Castellón de la Plana", 39.986, -0.051, favorito = false, ordenAlta = 1)
        val valencia = PlaceOfInterest("Valencia", 39.469, -0.376, favorito = false, ordenAlta = 2)
        val coche = Vehicle("Mi Coche", "coche", "combustible", 6.0, favorito = false, ordenAlta = 1)
        val (route1, _) = sampleRoutes()
        val (service, _, repos) = buildService(
            places = mapOf(email to listOf(castellon, valencia)),
            vehicles = mapOf(email to listOf(coche)),
            routes = mapOf(email to listOf(route1))
        )

        val placeError = assertThrows(ElementNotFoundException::class.java) {
            service.setPlaceFavorite("Madrid", true)
        }
        assertEquals("Elemento no encontrado", placeError.message)
        assertEquals(listOf(castellon, valencia), repos.first.findAllByUser(email))

        val vehicleError = assertThrows(ElementNotFoundException::class.java) {
            service.toggleVehicleFavorite("Moto")
        }
        assertEquals("Elemento no encontrado", vehicleError.message)
        assertEquals(listOf(coche), repos.second.findAllByUser(email))

        val missingKey = SavedRouteKey("a", "b", "coche", "más rápida", "otro")
        val routeError = assertThrows(ElementNotFoundException::class.java) {
            service.toggleRouteFavorite(missingKey)
        }
        assertEquals("Elemento no encontrado", routeError.message)
        assertEquals(listOf(route1), repos.third.findAllByUser(email))
    }

    @Test
    fun `E5 valido - marcar y desmarcar ruta guardada preserva datos historicos y reordena`() {
        val (route1, route2) = sampleRoutes()
        val otherUserRoute = route1.copy(destino = "Alicante")
        val (service, _, repos) = buildService(
            routes = mapOf(email to listOf(route1, route2), otherEmail to listOf(otherUserRoute))
        )

        val marked = service.toggleRouteFavorite(route2.savedKey())
        assertEquals(listOf(route2.copy(favorito = true), route1), marked)
        assertEquals(route2.trayecto, marked.first().trayecto)
        assertEquals(route2.coste, marked.first().coste)
        assertEquals(listOf(otherUserRoute), repos.third.findAllByUser(otherEmail))

        val unmarked = service.toggleRouteFavorite(route2.savedKey())
        assertEquals(listOf(route1, route2), unmarked)
    }

    @Test
    fun `sin autenticacion rechaza operaciones de favoritos en lugares vehiculos y rutas`() {
        val (route1, _) = sampleRoutes()
        val (service, sessionManager, _) = buildService(session = null)

        assertEquals("Acción no autorizada", assertThrows(UnauthorizedActionException::class.java) {
            service.togglePlaceFavorite("Valencia")
        }.message)
        assertEquals("Acción no autorizada", assertThrows(UnauthorizedActionException::class.java) {
            service.toggleVehicleFavorite("Mi Coche")
        }.message)
        assertEquals("Acción no autorizada", assertThrows(UnauthorizedActionException::class.java) {
            service.toggleRouteFavorite(route1.savedKey())
        }.message)

        sessionManager.sesionActiva = Session(email = email, autenticado = false)
        assertThrows(UnauthorizedActionException::class.java) {
            service.getOrderedSavedRoutes()
        }
    }
}
