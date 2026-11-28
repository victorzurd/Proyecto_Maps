package es.uji.wise.maps.integration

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

/** HU-10 integration tests: VehicleService with SessionManager and mocked VehicleRepository. */
class HU10ListVehiclesIntegrationTest {

    @Test
    fun `E1 Valido - usuario autenticado consulta vehiculos y los ordena con favoritos primero`() {
        val email = "juan@example.com"
        val session = Session(email = email, autenticado = true)
        val sessionManager = SessionManager(session)
        val vehicleRepository = mock(VehicleRepository::class.java)

        val v1 = Vehicle("Mi Coche", "coche", favorito = false, ordenAlta = 1)
        val v2 = Vehicle("Tesla", "coche", favorito = true, ordenAlta = 2)
        val v3 = Vehicle("Mi Bici", "bicicleta", favorito = false, ordenAlta = 3)

        `when`(vehicleRepository.findAllByUser(email)).thenReturn(listOf(v1, v2, v3))

        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        val resultado = vehicleService.getVehicles()

        verify(vehicleRepository).findAllByUser(email)
        val esperado = listOf(v2, v1, v3)
        assertEquals(esperado, resultado)
    }

    @Test
    fun `E2 Invalido - sin sesion activa lanza excepcion y no accede al repositorio`() {
        val sessionManager = SessionManager(null)
        val vehicleRepository = mock(VehicleRepository::class.java)
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        val ex = assertThrows(UnauthorizedActionException::class.java) {
            vehicleService.getVehicles()
        }

        assertEquals("Acción no autorizada", ex.message)
        verifyNoInteractions(vehicleRepository)
    }
}
