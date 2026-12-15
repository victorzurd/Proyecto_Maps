package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.InvalidDefaultMobilityException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU21DefaultMobilityAcceptanceTest {

    private val email = "juan@example.com"
    private val otherEmail = "ana@example.com"
    private val miCoche = Vehicle(nombre = "Mi Coche", tipo = "coche", tipoEnergia = "combustible", consumoMedio = 6.2, ordenAlta = 1)
    private val tesla = Vehicle(nombre = "Tesla", tipo = "coche", tipoEnergia = "electricidad", consumoMedio = 16.0, ordenAlta = 2)

    @Test
    fun `E1 establece un vehiculo existente como transporte por defecto cuando no habia ninguno`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(miCoche, tesla)),
            initialDefaultMobility = mapOf(otherEmail to "a pie")
        )
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        val result = service.setDefaultMobility("Mi Coche")

        assertEquals("Mi Coche", result)
        assertEquals("Mi Coche", repository.findDefaultMobility(email))
        assertEquals("Mi Coche", service.getDefaultMobility())
        assertEquals("a pie", repository.findDefaultMobility(otherEmail))
    }

    @Test
    fun `E2 sustituye el vehiculo por defecto anterior por otro vehiculo existente`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(miCoche, tesla)),
            initialDefaultMobility = mapOf(email to "Mi Coche")
        )
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        val result = service.setDefaultMobility("  tesla  ")

        assertEquals("Tesla", result)
        assertEquals("Tesla", repository.findDefaultMobility(email))
        assertEquals("Tesla", service.getDefaultMobility())
    }

    @Test
    fun `E3 sustituye un vehiculo por defecto por un modo general valido`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(miCoche, tesla)),
            initialDefaultMobility = mapOf(email to "Mi Coche")
        )
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        val walkingResult = service.setDefaultMobility("a pie")
        assertEquals("a pie", walkingResult)
        assertEquals("a pie", repository.findDefaultMobility(email))

        val cyclingResult = service.setDefaultMobility("Bicicleta")
        assertEquals("bicicleta", cyclingResult)
        assertEquals("bicicleta", repository.findDefaultMobility(email))
    }

    @Test
    fun `E4 rechaza un vehiculo o modo no valido y conserva la preferencia anterior`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(miCoche, tesla)),
            initialDefaultMobility = mapOf(email to "Mi Coche")
        )
        val sessionManager = SessionManager(Session(email, autenticado = true))
        val service = VehicleService(repository, sessionManager)

        val unknownError = assertThrows(InvalidDefaultMobilityException::class.java) {
            service.setDefaultMobility("Moto")
        }
        assertEquals("Vehículo o modo de transporte no válido", unknownError.message)
        assertEquals("Mi Coche", repository.findDefaultMobility(email))

        val blankError = assertThrows(InvalidDefaultMobilityException::class.java) {
            service.setDefaultMobility("   ")
        }
        assertEquals("Vehículo o modo de transporte no válido", blankError.message)
        assertEquals("Mi Coche", repository.findDefaultMobility(email))
    }

    @Test
    fun `E5 rechaza establecer o consultar el transporte por defecto sin sesion autenticada`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(miCoche)),
            initialDefaultMobility = mapOf(email to "Mi Coche")
        )
        val sessionManager = SessionManager(null)
        val service = VehicleService(repository, sessionManager)

        assertThrows(UnauthorizedActionException::class.java) {
            service.setDefaultMobility("a pie")
        }
        assertThrows(UnauthorizedActionException::class.java) {
            service.getDefaultMobility()
        }
        assertEquals("Mi Coche", repository.findDefaultMobility(email))
    }
}
