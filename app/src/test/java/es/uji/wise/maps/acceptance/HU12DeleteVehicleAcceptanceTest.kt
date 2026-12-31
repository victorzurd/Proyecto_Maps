package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.VehicleNotFoundException
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU12DeleteVehicleAcceptanceTest {
    private val email = "juan@example.com"
    private val car = Vehicle("Mi Coche", "coche", ordenAlta = 1)
    private val bike = Vehicle("Mi Bicicleta", "bicicleta", ordenAlta = 2)

    @Test
    fun `E1 E4 E5 elimina vehiculo resetea movilidad por defecto y conserva ruta historica`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(car, bike)),
            initialDefaultMobility = mapOf(email to car.nombre)
        )
        val routeRepository = InMemoryRouteRepository()
        val sessions = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessions)

        val historicalRoute = Route(
            origen = "Castellón de la Plana",
            destino = "Valencia",
            movilidad = "coche",
            vehiculo = "Mi Coche",
            criterio = "más rápida",
            distanciaKm = 70.0,
            duracionMin = 55.0,
            trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(39.469, -0.376)),
            coste = RouteCost(valor = 6.72, unidad = CostUnit.EUROS)
        )
        routeRepository.save(email, historicalRoute)

        service.deleteVehicle("Mi Coche")

        assertEquals(listOf(bike), service.getVehicles())
        assertNull(repository.findDefaultMobility(email))
        assertEquals(listOf(historicalRoute), routeRepository.findAllByUser(email))
        assertEquals("Mi Coche", historicalRoute.vehiculo)
        assertEquals(RouteCost(6.72, CostUnit.EUROS), historicalRoute.coste)
    }

    @Test
    fun `E2 rechaza la eliminacion de un vehiculo inexistente`() {
        val repository = InMemoryVehicleRepository(mapOf(email to listOf(car)))
        val sessions = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessions)

        val error = assertThrows(VehicleNotFoundException::class.java) {
            service.deleteVehicle("Mi Bicicleta")
        }

        assertEquals("Vehículo no encontrado", error.message)
        assertEquals(listOf(car), service.getVehicles())
    }

    @Test
    fun `E3 rechaza la eliminacion sin autenticacion`() {
        val repository = InMemoryVehicleRepository(mapOf(email to listOf(car, bike)))
        val sessions = SessionManager(Session(email, autenticado = false))
        val service = VehicleService(repository, sessions)

        assertThrows(UnauthorizedActionException::class.java) {
            service.deleteVehicle("Mi Coche")
        }

        assertEquals(listOf(car, bike), repository.findAllByUser(email))
    }
}
