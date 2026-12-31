package es.uji.wise.maps.integration

import android.content.SharedPreferences
import es.uji.wise.maps.model.PersistenceCommitException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.UserStateSnapshot
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.AndroidCrashSafeStore
import es.uji.wise.maps.repository.CrashSafePlaceRepository
import es.uji.wise.maps.repository.CrashSafeRoutePreferencesRepository
import es.uji.wise.maps.repository.CrashSafeStore
import es.uji.wise.maps.repository.CrashSafeVehicleRepository
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.service.CrashRecoveryService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class HU24CrashRecoveryIntegrationTest {

    private val email = "juan@example.com"

    @Test
    fun `mutaciones en repositorios confirman inmediatamente en CrashSafeStore`() {
        val mockStore = mock(CrashSafeStore::class.java)
        val rawPlaces = InMemoryPlaceRepository()
        val rawVehicles = InMemoryVehicleRepository()
        val rawRoutes = InMemoryRouteRepository()
        val rawPrefs = InMemoryRoutePreferencesRepository()
        val sessions = SessionManager(Session(email, autenticado = true))
        val recovery = CrashRecoveryService(mockStore, rawPlaces, rawVehicles, rawRoutes, rawPrefs, sessions)

        val places = CrashSafePlaceRepository(rawPlaces, recovery)
        val prefs = CrashSafeRoutePreferencesRepository(rawPrefs, recovery)

        val uji = PlaceOfInterest("UJI", 39.9945, -0.0688, ordenAlta = 1)
        places.save(email, uji)
        prefs.saveDefaultRouteType(email, "más corta")

        verify(mockStore).beginOperation(eq(email), eq("place:save"))
        verify(mockStore).beginOperation(eq(email), eq("preferences:saveDefaultRouteType"))
        verify(mockStore).commitConfirmedState(
            eq(email),
            eq(UserStateSnapshot(lugares = listOf(uji), tipoRutaDefecto = null))
        )
        verify(mockStore).commitConfirmedState(
            eq(email),
            eq(UserStateSnapshot(lugares = listOf(uji), tipoRutaDefecto = "más corta"))
        )
    }

    @Test
    fun `si falla commitConfirmedState se revierte el estado en memoria atomicamente`() {
        val mockStore = mock(CrashSafeStore::class.java)
        val initialCar = Vehicle("Mi Coche", "coche", "combustible", 6.0, ordenAlta = 1)
        val rawPlaces = InMemoryPlaceRepository()
        val rawVehicles = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(initialCar)),
            initialDefaultMobility = mapOf(email to "Mi Coche")
        )
        val rawRoutes = InMemoryRouteRepository()
        val rawPrefs = InMemoryRoutePreferencesRepository()
        val sessions = SessionManager(Session(email, autenticado = true))
        val recovery = CrashRecoveryService(mockStore, rawPlaces, rawVehicles, rawRoutes, rawPrefs, sessions)
        val vehicles = CrashSafeVehicleRepository(rawVehicles, recovery)
        val vehicleService = VehicleService(vehicles, sessions)

        `when`(mockStore.loadConfirmedState(email)).thenReturn(
            UserStateSnapshot(vehiculos = listOf(initialCar), movilidadDefecto = "Mi Coche")
        )
        doThrow(PersistenceCommitException("Corte de energia durante commit"))
            .`when`(mockStore)
            .commitConfirmedState(eqString(email), anySnapshot())

        assertThrows(PersistenceCommitException::class.java) {
            vehicleService.updateVehicle("Mi Coche", "Coche Familiar", "combustible", 6.0)
        }

        // El estado en memoria vuelve al último confirmado
        assertEquals(listOf(initialCar), rawVehicles.findAllByUser(email))
        assertEquals("Mi Coche", rawVehicles.findDefaultMobility(email))
        verify(mockStore, never()).clearIncompleteOperation(email)
    }

    @Test
    fun `AndroidCrashSafeStore usa commit sincrono y nunca apply`() {
        val prefs = mock(SharedPreferences::class.java)
        val editor = mock(SharedPreferences.Editor::class.java)
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.putBoolean(anyString(), org.mockito.ArgumentMatchers.anyBoolean())).thenReturn(editor)
        `when`(editor.remove(anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(true)

        val store = AndroidCrashSafeStore(prefs)
        store.beginOperation(email, "rename")
        store.commitConfirmedState(email, UserStateSnapshot(movilidadDefecto = "Tesla"))
        store.clearIncompleteOperation(email)

        verify(editor, org.mockito.Mockito.atLeast(3)).commit()
        verify(editor, never()).apply()
    }

    @Test
    fun `AndroidCrashSafeStore lanza PersistenceCommitException si commit devuelve false`() {
        val prefs = mock(SharedPreferences::class.java)
        val editor = mock(SharedPreferences.Editor::class.java)
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.remove(anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(false)

        val store = AndroidCrashSafeStore(prefs)
        assertThrows(PersistenceCommitException::class.java) {
            store.commitConfirmedState(email, UserStateSnapshot(movilidadDefecto = "Tesla"))
        }
    }

    @Test
    fun `recoverAfterRestart sin sesion no interactua con el almacen`() {
        val mockStore = mock(CrashSafeStore::class.java)
        val recovery = CrashRecoveryService(
            store = mockStore,
            placeRepository = InMemoryPlaceRepository(),
            vehicleRepository = InMemoryVehicleRepository(),
            routeRepository = InMemoryRouteRepository(),
            routePreferencesRepository = InMemoryRoutePreferencesRepository(),
            sessionManager = SessionManager(sessionStore = null)
        )

        assertThrows(UnauthorizedActionException::class.java) {
            recovery.recoverAfterRestart()
        }
        verifyNoInteractions(mockStore)
    }

    @Test
    fun `recoverAfterRestart limpia el marcador de operacion incompleta`() {
        val mockStore = mock(CrashSafeStore::class.java)
        val confirmed = UserStateSnapshot(movilidadDefecto = "Mi Coche")
        `when`(mockStore.hasIncompleteOperation(email)).thenReturn(true)
        `when`(mockStore.loadConfirmedState(email)).thenReturn(confirmed)

        val recovery = CrashRecoveryService(
            store = mockStore,
            placeRepository = InMemoryPlaceRepository(),
            vehicleRepository = InMemoryVehicleRepository(),
            routeRepository = InMemoryRouteRepository(),
            routePreferencesRepository = InMemoryRoutePreferencesRepository(),
            sessionManager = SessionManager(Session(email, autenticado = true))
        )

        val result = recovery.recoverAfterRestart()

        assertTrue(result.discardedIncompleteOperation)
        assertEquals(confirmed, result.state)
        verify(mockStore).clearIncompleteOperation(email)
    }

    private fun anySnapshot(): UserStateSnapshot {
        any(UserStateSnapshot::class.java)
        return UserStateSnapshot()
    }

    private fun eqString(value: String): String {
        eq(value)
        return value
    }
}
