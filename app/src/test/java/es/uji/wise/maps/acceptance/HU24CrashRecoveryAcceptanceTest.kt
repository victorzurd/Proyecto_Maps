package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.INCOMPLETE_OPERATION_RECOVERY_MESSAGE
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.CrashSafePlaceRepository
import es.uji.wise.maps.repository.CrashSafeRoutePreferencesRepository
import es.uji.wise.maps.repository.CrashSafeRouteRepository
import es.uji.wise.maps.repository.CrashSafeStore
import es.uji.wise.maps.repository.CrashSafeUserRepository
import es.uji.wise.maps.repository.CrashSafeVehicleRepository
import es.uji.wise.maps.repository.InMemoryCrashSafeStore
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryUserRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.CrashRecoveryService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.SessionStore
import es.uji.wise.maps.ui.WiseAppContainer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HU24CrashRecoveryAcceptanceTest {

    private class MemorySessionStore : SessionStore {
        private var stored: Session? = null
        override fun load(): Session? = stored
        override fun save(session: Session?) {
            stored = session
        }
    }

    private fun openApp(
        crashSafeStore: CrashSafeStore,
        sessionStore: SessionStore
    ): WiseAppContainer = WiseAppContainer(
        includeDemoAccount = false,
        sessionManager = SessionManager(sessionStore = sessionStore),
        crashSafeStore = crashSafeStore
    )

    @Test
    fun `E1 valido - tras cierre involuntario recupera el estado completo confirmado sin onStop`() {
        val store = InMemoryCrashSafeStore()
        val sessionStore = MemorySessionStore()
        val email = "juan@example.com"

        val firstRun = openApp(store, sessionStore)
        firstRun.authService.register("Juan Pérez", email, "Pass1234")
        firstRun.authService.login(email, "Pass1234")
        val place = firstRun.placeService.addPlaceByCoordinates("Castellón de la Plana", 39.986, -0.051)
        val tesla = firstRun.vehicleService.addVehicle("Tesla", "coche", "electricidad", 15.0)
        val route = Route(
            origen = "Castellón de la Plana",
            destino = "Valencia",
            movilidad = "coche",
            vehiculo = "Tesla",
            criterio = "más rápida",
            distanciaKm = 70.0,
            duracionMin = 55.0,
            trayecto = listOf(RouteCoordinate(39.986, -0.051), RouteCoordinate(39.469, -0.376)),
            coste = RouteCost(2.10, CostUnit.EUROS),
            favorito = false,
            ordenAlta = 1
        )
        firstRun.routeService.saveRoute(route)
        firstRun.routePreferencesService.setDefaultRouteType("más rápida")
        firstRun.vehicleService.setDefaultMobility("Tesla")

        // Simulamos un corte abrupto (sin llamar a ningún callback de guardado al cierre)
        val reopened = openApp(store, sessionStore)

        assertEquals(Session(email = email, autenticado = true), reopened.sessionManager.sesionActiva)
        assertNotNull(reopened.userRepository.findByEmail(email))
        assertEquals(listOf(place), reopened.placeRepository.findAllByUser(email))
        assertEquals(listOf(tesla), reopened.vehicleRepository.findAllByUser(email))
        assertEquals(listOf(route), reopened.routeRepository.findAllByUser(email))
        assertEquals(RouteType.FASTEST, reopened.routePreferencesService.getDefaultRouteType())
        assertEquals("Tesla", reopened.vehicleRepository.findDefaultMobility(email))
        assertNull(reopened.recoveryMessage.value)
    }

    @Test
    fun `E2 invalido - descarta operacion multi-entidad sin confirmar y muestra mensaje de recuperacion`() {
        val store = InMemoryCrashSafeStore()
        val sessionStore = MemorySessionStore()
        val email = "juan@example.com"

        val firstRun = openApp(store, sessionStore)
        firstRun.authService.register("Juan Pérez", email, "Pass1234")
        firstRun.authService.login(email, "Pass1234")
        val initialCar = firstRun.vehicleService.addVehicle("Mi Coche", "coche", "combustible", 6.0)
        firstRun.vehicleService.setDefaultMobility("Mi Coche")

        // Simulamos una operación de renombrado que queda interrumpida antes de confirmarse
        store.beginOperation(email, "updateVehicle:Mi Coche->Coche Familiar")

        val reopened = openApp(store, sessionStore)
        assertEquals(listOf(initialCar), reopened.vehicleRepository.findAllByUser(email))
        assertEquals("Mi Coche", reopened.vehicleRepository.findDefaultMobility(email))
        assertEquals(INCOMPLETE_OPERATION_RECOVERY_MESSAGE, reopened.recoveryMessage.value)
        assertFalse(store.hasIncompleteOperation(email))

        // En un reinicio posterior limpio ya no debe repetirse el aviso
        val thirdRun = openApp(store, sessionStore)
        assertNull(thirdRun.recoveryMessage.value)
        assertEquals(listOf(initialCar), thirdRun.vehicleRepository.findAllByUser(email))
    }

    @Test
    fun `E3 valido - modificacion confirmada inmediatamente antes del corte se restaura integra`() {
        val store = InMemoryCrashSafeStore()
        val sessionStore = MemorySessionStore()
        val email = "juan@example.com"

        val firstRun = openApp(store, sessionStore)
        firstRun.authService.register("Juan Pérez", email, "Pass1234")
        firstRun.authService.login(email, "Pass1234")
        firstRun.vehicleService.addVehicle("Mi Coche", "coche", "combustible", 6.0)
        firstRun.vehicleService.setDefaultMobility("Mi Coche")
        val renamed = firstRun.vehicleService.updateVehicle("Mi Coche", "Coche Familiar", "combustible", 6.0)

        // Corte abrupto inmediatamente después de la escritura confirmada
        val reopened = openApp(store, sessionStore)
        assertEquals(listOf(renamed), reopened.vehicleRepository.findAllByUser(email))
        assertEquals("Coche Familiar", reopened.vehicleRepository.findDefaultMobility(email))
        assertNull(reopened.recoveryMessage.value)
    }

    @Test
    fun `reapertura sin sesion no expone datos y aisla cuentas entre usuarios`() {
        val store = InMemoryCrashSafeStore()
        val sessionStore = MemorySessionStore()
        val userA = "ana@example.com"
        val userB = "luis@example.com"

        val rawUsers = InMemoryUserRepository()
        val rawPlaces = InMemoryPlaceRepository()
        val rawVehicles = InMemoryVehicleRepository()
        val rawRoutes = InMemoryRouteRepository()
        val rawPrefs = InMemoryRoutePreferencesRepository()
        val sessions = SessionManager(sessionStore = sessionStore)
        val recovery = CrashRecoveryService(store, rawPlaces, rawVehicles, rawRoutes, rawPrefs, sessions, rawUsers)
        val placeRepo = CrashSafePlaceRepository(rawPlaces, recovery)
        val userRepo = CrashSafeUserRepository(rawUsers, store)

        val placeA = PlaceOfInterest("Casa Ana", 39.98, -0.05, ordenAlta = 1)
        sessions.sesionActiva = Session(userA, autenticado = true)
        placeRepo.save(userA, placeA)
        userRepo.save(es.uji.wise.maps.model.User("Ana", userA, "Pass1234"))

        // Reinicio sin sesión activa
        val loggedOutSessions = SessionManager()
        val loggedOutRecovery = CrashRecoveryService(
            store, InMemoryPlaceRepository(), InMemoryVehicleRepository(),
            InMemoryRouteRepository(), InMemoryRoutePreferencesRepository(), loggedOutSessions
        )
        assertThrows(UnauthorizedActionException::class.java) {
            loggedOutRecovery.recoverAfterRestart()
        }

        // Usuario B nunca recibe los datos de Usuario A
        val userBSessions = SessionManager(Session(userB, autenticado = true))
        val userBPlaces = InMemoryPlaceRepository()
        val userBRecovery = CrashRecoveryService(
            store, userBPlaces, InMemoryVehicleRepository(),
            InMemoryRouteRepository(), InMemoryRoutePreferencesRepository(), userBSessions
        )
        val resultB = userBRecovery.recoverAfterRestart()
        assertTrue(resultB.state.lugares.isEmpty())
        assertTrue(userBPlaces.findAllByUser(userA).isEmpty())
        assertTrue(userBPlaces.findAllByUser(userB).isEmpty())
    }
}
