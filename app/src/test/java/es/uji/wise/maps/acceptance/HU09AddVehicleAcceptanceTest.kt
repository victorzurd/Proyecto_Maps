package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.DuplicateVehicleException
import es.uji.wise.maps.model.InvalidConsumptionException
import es.uji.wise.maps.model.InvalidVehicleTypeException
import es.uji.wise.maps.model.ReservedVehicleNameException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU09AddVehicleAcceptanceTest {

    @Test
    fun `E1 Valido - Alta exitosa de bicicleta`() {
        // GIVEN un usuario autenticado con la lista de vehículos:
        //       vehiculos = [{"nombre": "Mi Coche", "tipo": "coche"}]
        val email = "juan@example.com"
        val initialVehicles = listOf(
            Vehicle("Mi Coche", "coche", favorito = false, ordenAlta = 1)
        )
        val vehicleRepository = InMemoryVehicleRepository(mapOf(email to initialVehicles))
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN el usuario da de alta un nuevo vehículo: {"nombre": "Mi Bicicleta", "tipo": "bicicleta"}
        vehicleService.addVehicle("Mi Bicicleta", "bicicleta")

        // THEN la lista de vehículos se actualiza a:
        //      [{"nombre": "Mi Coche", "tipo": "coche"}, {"nombre": "Mi Bicicleta", "tipo": "bicicleta"}]
        val expected = listOf(
            Vehicle("Mi Coche", "coche", favorito = false, ordenAlta = 1),
            Vehicle("Mi Bicicleta", "bicicleta", favorito = false, ordenAlta = 2)
        )
        assertEquals(expected, vehicleRepository.findAllByUser(email))
    }

    @Test
    fun `E2 Invalido - Falta de autenticacion`() {
        // GIVEN un entorno sin sesión activa
        val vehicleRepository = InMemoryVehicleRepository()
        val sessionManager = SessionManager(initialSession = null)
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN intenta dar de alta un vehículo
        val ex = assertThrows(UnauthorizedActionException::class.java) {
            vehicleService.addVehicle("Mi Bicicleta", "bicicleta")
        }

        // THEN se rechaza el alta por falta de autenticación
        assertEquals("Acción no autorizada", ex.message)
    }

    @Test
    fun `E3 Invalido - Tipo de vehiculo no valido`() {
        // GIVEN un usuario autenticado
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = InMemoryVehicleRepository()
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN intenta dar de alta un vehículo con tipo desconocido
        val ex = assertThrows(InvalidVehicleTypeException::class.java) {
            vehicleService.addVehicle("Mi Barco", "barco")
        }

        // THEN se rechaza el alta
        assertEquals("Tipo de vehículo no válido", ex.message)
    }

    @Test
    fun `E4 Invalido - Alta con nombre duplicado`() {
        // GIVEN un usuario autenticado con la lista de vehículos:
        //       vehiculos = [{"nombre": "Mi Coche", "tipo": "coche"}]
        val email = "juan@example.com"
        val initialVehicles = listOf(
            Vehicle("Mi Coche", "coche", favorito = false, ordenAlta = 1)
        )
        val vehicleRepository = InMemoryVehicleRepository(mapOf(email to initialVehicles))
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN el usuario intenta dar de alta un nuevo vehículo con el mismo nombre
        val ex = assertThrows(DuplicateVehicleException::class.java) {
            vehicleService.addVehicle("Mi Coche", "bicicleta")
        }

        // THEN el sistema rechaza el alta e informa "Ya existe un vehículo con ese nombre"
        assertEquals("Ya existe un vehículo con ese nombre", ex.message)
        assertEquals(initialVehicles, vehicleRepository.findAllByUser(email))
    }

    @Test
    fun `E5 Valido - Alta exitosa de coche electrico con energia y consumo`() {
        // GIVEN un usuario autenticado
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = InMemoryVehicleRepository()
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN da de alta un coche eléctrico con energía y consumo
        vehicleService.addVehicle(
            nombre = "Tesla Model 3",
            tipo = "coche",
            tipoEnergia = "electricidad",
            consumoMedio = 14.5
        )

        // THEN se da de alta con sus datos correspondientes
        val expected = listOf(
            Vehicle(
                nombre = "Tesla Model 3",
                tipo = "coche",
                tipoEnergia = "electricidad",
                consumoMedio = 14.5,
                favorito = false,
                ordenAlta = 1
            )
        )
        assertEquals(expected, vehicleRepository.findAllByUser(email))
    }

    @Test
    fun `E6 Invalido - Consumo no positivo`() {
        // GIVEN un usuario autenticado
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = InMemoryVehicleRepository()
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN intenta dar de alta con consumo menor o igual a 0
        val ex = assertThrows(InvalidConsumptionException::class.java) {
            vehicleService.addVehicle(
                nombre = "Mi Coche",
                tipo = "coche",
                tipoEnergia = "combustible",
                consumoMedio = -5.0
            )
        }

        // THEN se rechaza el alta
        assertEquals("Consumo no válido", ex.message)
    }

    @Test
    fun `E7 Invalido - Nombre reservado`() {
        // GIVEN un usuario autenticado
        val email = "juan@example.com"
        val sessionManager = SessionManager(Session(email = email, autenticado = true))
        val vehicleRepository = InMemoryVehicleRepository()
        val vehicleService = VehicleService(vehicleRepository, sessionManager)

        // WHEN intenta dar de alta con nombre reservado ("bicicleta" o "a pie")
        val ex = assertThrows(ReservedVehicleNameException::class.java) {
            vehicleService.addVehicle(nombre = "bicicleta", tipo = "bicicleta")
        }

        // THEN se rechaza el alta por nombre reservado
        assertEquals("Nombre reservado", ex.message)
    }
}
