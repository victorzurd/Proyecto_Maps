package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU10ListVehiclesAcceptanceTest {

    @Test
    fun `E1 Valido - Consultar vehiculos registrados con ordenacion`() {
        // GIVEN un usuario autenticado con los siguientes vehículos registrados:
        //       vehiculos = [
        //         {"nombre": "Mi Coche", "tipo": "coche", "favorito": false, "orden_alta": 1},
        //         {"nombre": "Tesla", "tipo": "coche", "favorito": true, "orden_alta": 2},
        //         {"nombre": "Mi Bicicleta", "tipo": "bicicleta", "favorito": false, "orden_alta": 3}
        //       ]
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = InMemoryVehicleRepository(
            mapOf(
                email to listOf(
                    Vehicle("Mi Coche", "coche", favorito = false, ordenAlta = 1),
                    Vehicle("Tesla", "coche", favorito = true, ordenAlta = 2),
                    Vehicle("Mi Bicicleta", "bicicleta", favorito = false, ordenAlta = 3)
                )
            )
        )
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN el usuario consulta sus vehículos
        val resultado = vehicleService.getVehicles()

        // THEN el sistema muestra la lista ordenada (favoritos primero, y el resto por orden de alta):
        //      [
        //        {"nombre": "Tesla", "tipo": "coche", "favorito": true, "orden_alta": 2},
        //        {"nombre": "Mi Coche", "tipo": "coche", "favorito": false, "orden_alta": 1},
        //        {"nombre": "Mi Bicicleta", "tipo": "bicicleta", "favorito": false, "orden_alta": 3}
        //      ]
        val esperado = listOf(
            Vehicle("Tesla", "coche", favorito = true, ordenAlta = 2),
            Vehicle("Mi Coche", "coche", favorito = false, ordenAlta = 1),
            Vehicle("Mi Bicicleta", "bicicleta", favorito = false, ordenAlta = 3)
        )
        assertEquals(esperado, resultado)
    }

    @Test
    fun `E2 Valido - Consultar lista vacia de vehiculos`() {
        // GIVEN un usuario autenticado sin vehículos
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = InMemoryVehicleRepository()
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN consulta sus vehículos
        val resultado = vehicleService.getVehicles()

        // THEN se muestra una lista vacía
        assertEquals(emptyList<Vehicle>(), resultado)
    }

    @Test
    fun `E3 Invalido - Consultar vehiculos sin autenticacion`() {
        // GIVEN un entorno sin sesión activa: sesion_activa = null
        val sessionManager = SessionManager(initialSession = null)
        val vehicleRepository = InMemoryVehicleRepository()
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN se solicita consultar la lista de vehículos
        // THEN el sistema rechaza la petición e informa "Acción no autorizada"
        val ex = assertThrows(UnauthorizedActionException::class.java) {
            vehicleService.getVehicles()
        }
        assertEquals("Acción no autorizada", ex.message)
    }
}
