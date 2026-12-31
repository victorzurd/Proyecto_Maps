package es.uji.wise.maps.testing

import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryUserRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.AccountDeletionService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals

internal class HU04Accounts {
    val juan = User("Juan Pérez", "juan@example.com", "Pass1234")
    val maria = User("María Gómez", "maria@example.com", "Segura123")
    val users = InMemoryUserRepository()
    val places = InMemoryPlaceRepository()
    val vehicles = InMemoryVehicleRepository()
    val routes = InMemoryRouteRepository()
    val preferences = InMemoryRoutePreferencesRepository()

    private val valencia = PlaceOfInterest("Valencia", 39.4699, -0.3763)
    private val madrid = PlaceOfInterest("Madrid", 40.4168, -3.7038, ordenAlta = 2)
    private val car = Vehicle("Mi Coche", "coche", "combustible", 6.0)
    private val route = Route(
        origen = valencia.nombre,
        destino = madrid.nombre,
        movilidad = "coche",
        vehiculo = car.nombre,
        criterio = "más corta",
        distanciaKm = 355.0,
        duracionMin = 215.0,
        trayecto = listOf(
            RouteCoordinate(valencia.latitud, valencia.longitud),
            RouteCoordinate(madrid.latitud, madrid.longitud)
        ),
        ordenAlta = 1
    )

    fun deletionService(sessions: SessionManager) =
        AccountDeletionService(users, places, vehicles, routes, preferences, sessions)

    fun saveWithData(user: User, defaultRouteType: String) {
        users.save(user)
        places.save(user.email, valencia)
        places.save(user.email, madrid)
        vehicles.save(user.email, car)
        routes.save(user.email, route)
        vehicles.saveDefaultMobility(user.email, car.nombre)
        preferences.saveDefaultRouteType(user.email, defaultRouteType)
    }

    fun assertIntact(user: User, defaultRouteType: String) {
        assertEquals(user, users.findByEmail(user.email))
        assertEquals(listOf(valencia, madrid), places.findAllByUser(user.email))
        assertEquals(listOf(car), vehicles.findAllByUser(user.email))
        assertEquals(listOf(route), routes.findAllByUser(user.email))
        assertEquals(car.nombre, vehicles.findDefaultMobility(user.email))
        assertEquals(defaultRouteType, preferences.findDefaultRouteType(user.email))
    }
}
