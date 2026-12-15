package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.DuplicateVehicleException
import es.uji.wise.maps.model.InvalidVehicleDataException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.VehicleNotFoundException
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU11UpdateVehicleAcceptanceTest {
    private val email = "juan@example.com"
    private val otherEmail = "ana@example.com"
    private val car = Vehicle("Mi Coche", "coche", favorito = true)
    private val bike = Vehicle("Mi Bicicleta", "bicicleta", ordenAlta = 2)
    private val repository = InMemoryVehicleRepository(
        initialVehicles = mapOf(email to listOf(car, bike), otherEmail to listOf(car)),
        initialDefaultMobility = mapOf(email to car.nombre, otherEmail to car.nombre)
    )
    private val sessions = SessionManager(Session(email, autenticado = true))
    private val service = VehicleService(repository, sessions)

    @Test
    fun `E1 E6 actualiza los datos y la preferencia del vehiculo por defecto`() {
        // GIVEN a signed-in user whose default mobility is Mi Coche
        // WHEN the user renames it and updates the energy and consumption
        val updated = service.updateVehicle(car.nombre, "Coche Familiar", "electricidad", 17.5)

        // THEN the same vehicle is updated and only that user's preference follows the rename
        val expected = car.copy(nombre = "Coche Familiar", tipoEnergia = "electricidad", consumoMedio = 17.5)
        assertEquals(expected, updated)
        assertEquals(listOf(expected, bike), service.getVehicles())
        assertEquals(expected.nombre, repository.findDefaultMobility(email))
        assertEquals(listOf(car), repository.findAllByUser(otherEmail))
        assertEquals(car.nombre, repository.findDefaultMobility(otherEmail))
    }

    @Test
    fun `E2 rechaza la modificacion sin autenticacion`() {
        sessions.sesionActiva = null

        assertThrows(UnauthorizedActionException::class.java) {
            service.updateVehicle(car.nombre, "Otro nombre", null, null)
        }
        assertEquals(listOf(car, bike), repository.findAllByUser(email))
        assertEquals(car.nombre, repository.findDefaultMobility(email))
    }

    @Test
    fun `E3 informa de que el vehiculo no existe en la cuenta activa`() {
        sessions.sesionActiva = Session(otherEmail, autenticado = true)

        val error = assertThrows(VehicleNotFoundException::class.java) {
            service.updateVehicle(bike.nombre, "Otro nombre", null, null)
        }
        assertEquals("Vehículo no encontrado", error.message)
        assertEquals(listOf(car), service.getVehicles())
        assertEquals(listOf(car, bike), repository.findAllByUser(email))
    }

    @Test
    fun `E4 rechaza un nombre vacio`() {
        assertThrows(InvalidVehicleDataException::class.java) {
            service.updateVehicle(car.nombre, "  ", null, null)
        }
        assertEquals(listOf(car, bike), service.getVehicles())
        assertEquals(car.nombre, repository.findDefaultMobility(email))
    }

    @Test
    fun `E5 rechaza el nombre normalizado de otro vehiculo`() {
        assertThrows(DuplicateVehicleException::class.java) {
            service.updateVehicle(car.nombre, "  mi BICICLETA ", null, null)
        }
        assertEquals(listOf(car, bike), service.getVehicles())
        assertEquals(car.nombre, repository.findDefaultMobility(email))
    }

    @Test
    fun `editar otro vehiculo conserva la movilidad por defecto`() {
        val updated = service.updateVehicle(bike.nombre, "Bici Urbana", null, null)

        assertEquals(listOf(car, bike.copy(nombre = "Bici Urbana")), service.getVehicles())
        assertEquals("Bici Urbana", updated.nombre)
        assertEquals(car.nombre, repository.findDefaultMobility(email))
    }
}
