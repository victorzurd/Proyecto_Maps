package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.AppState
import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.AppStateRepository
import es.uji.wise.maps.service.AppStateService
import es.uji.wise.maps.service.StartupResult
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.SessionStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class HU23RestoreAppStateAcceptanceTest {
    private val session = Session("juan@example.com", autenticado = true)
    private val sessionStore = object : SessionStore {
        private var stored: Session? = null
        override fun load() = stored
        override fun save(session: Session?) { stored = session }
    }
    private val cache = object : AppStateRepository {
        private val states = mutableMapOf<String, AppState>()
        override fun load(userEmail: String) = states[userEmail]
        override fun save(userEmail: String, state: AppState) { states[userEmail] = state }
    }

    @Test
    fun `E1 tras un cierre normal recupera la sesion y el estado completo en el mismo orden`() {
        // Dado un usuario autenticado con sus datos y preferencias
        val sessions = SessionManager(sessionStore = sessionStore)
        sessions.sesionActiva = session
        val app = AppStateService(cache, sessions)

        // Cuando cierra normalmente y vuelve a abrir con conexión
        app.closeNormally(completeState())
        val restartedSessions = SessionManager(sessionStore = sessionStore)
        val result = AppStateService(cache, restartedSessions).start(online = true)

        // Entonces conserva también los favoritos, el orden, el coste y el trayecto
        assertEquals(session, restartedSessions.sesionActiva)
        assertEquals(StartupResult.Restored(completeState()), result)
    }

    @Test
    fun `E4 sin sesion solicita iniciar sesion y no carga datos ni preferencias de la cache`() {
        // Dada una caché de una sesión anterior y ninguna sesión activa
        cache.save(session.email, completeState())
        val sessions = SessionManager(sessionStore = sessionStore)
        assertNull(sessions.sesionActiva)

        // Cuando se inicia la aplicación con conexión
        val result = AppStateService(cache, sessions).start(online = true)

        // Entonces solo se solicita iniciar sesión, sin exponer estado privado
        assertEquals(StartupResult.LoginRequired, result)
        assertNull(sessions.sesionActiva)
    }

    private fun completeState() = AppState(
        lugares = listOf(
            PlaceOfInterest("Madrid", 40.4168, -3.7038, favorito = true, ordenAlta = 2),
            PlaceOfInterest("Valencia", 39.4699, -0.3763, ordenAlta = 1)
        ),
        vehiculos = listOf(Vehicle("Mi Coche", "coche", "gasolina", 6.0, favorito = true)),
        rutasGuardadas = listOf(
            Route(
                origen = "Valencia",
                destino = "Madrid",
                movilidad = "coche",
                vehiculo = "Mi Coche",
                criterio = "más rápida",
                distanciaKm = 350.0,
                duracionMin = 210.0,
                coste = RouteCost(33.60, CostUnit.EUROS),
                trayecto = listOf(
                    RouteCoordinate(39.4699, -0.3763),
                    RouteCoordinate(40.4168, -3.7038)
                ),
                favorito = true,
                ordenAlta = 1
            )
        ),
        tipoRutaDefecto = "más corta",
        movilidadDefecto = "Mi Coche"
    )
}
