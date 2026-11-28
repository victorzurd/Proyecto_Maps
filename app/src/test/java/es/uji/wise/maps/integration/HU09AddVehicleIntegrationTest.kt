package es.uji.wise.maps.integration

import es.uji.wise.maps.model.DuplicateVehicleException
import es.uji.wise.maps.model.InvalidConsumptionException
import es.uji.wise.maps.model.InvalidVehicleTypeException
import es.uji.wise.maps.model.ReservedVehicleNameException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions

/** HU-09 integration tests: VehicleService with SessionManager and mocked VehicleRepository. */
class HU09AddVehicleIntegrationTest {

    @Test
    fun `E1 Valido - usuario autenticado guarda vehiculo correctamente`() {
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = mock(VehicleRepository::class.java)

        val existing = listOf(Vehicle("Mi Coche", "coche", ordenAlta = 1))
        `when`(vehicleRepository.findAllByUser(email)).thenReturn(existing)

        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        val result = vehicleService.addVehicle("Mi Bici", "bicicleta")

        val expected = Vehicle(
            nombre = "Mi Bici",
            tipo = "bicicleta",
            favorito = false,
            ordenAlta = 2
        )
        assertEquals(expected, result)
        verify(vehicleRepository).findAllByUser(email)
        verify(vehicleRepository).save(email, expected)
    }

    @Test
    fun `E2 Invalido - sin sesion activa no interactua con repositorio`() {
        val sessionManager = SessionManager(null)
        val vehicleRepository = mock(VehicleRepository::class.java)
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        assertThrows(UnauthorizedActionException::class.java) {
            vehicleService.addVehicle("Mi Bici", "bicicleta")
        }

        verifyNoInteractions(vehicleRepository)
    }

    @Test
    fun `E3 Invalido - tipo invalido no interactua con repositorio`() {
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = mock(VehicleRepository::class.java)
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        assertThrows(InvalidVehicleTypeException::class.java) {
            vehicleService.addVehicle("Mi Patinete", "patinete")
        }

        verifyNoInteractions(vehicleRepository)
    }

    @Test
    fun `E4 Invalido - nombre duplicado no guarda en repositorio`() {
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = mock(VehicleRepository::class.java)

        val existing = listOf(Vehicle("Mi Bici", "bicicleta", ordenAlta = 1))
        `when`(vehicleRepository.findAllByUser(email)).thenReturn(existing)

        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        assertThrows(DuplicateVehicleException::class.java) {
            vehicleService.addVehicle("mi bici", "coche")
        }

        verify(vehicleRepository).findAllByUser(email)
    }

    @Test
    fun `E6 Invalido - consumo menor o igual a cero no interactua con repositorio`() {
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = mock(VehicleRepository::class.java)
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        assertThrows(InvalidConsumptionException::class.java) {
            vehicleService.addVehicle("Mi Coche", "coche", "combustible", 0.0)
        }

        verifyNoInteractions(vehicleRepository)
    }

    @Test
    fun `E7 Invalido - nombre reservado no interactua con repositorio`() {
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = mock(VehicleRepository::class.java)
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        assertThrows(ReservedVehicleNameException::class.java) {
            vehicleService.addVehicle("A pie", "bicicleta")
        }

        verifyNoInteractions(vehicleRepository)
    }
}
