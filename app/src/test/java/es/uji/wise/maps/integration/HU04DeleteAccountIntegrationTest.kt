package es.uji.wise.maps.integration

import es.uji.wise.maps.model.AccountDeletionCancelledException
import es.uji.wise.maps.model.AccountDeletionFailedException
import es.uji.wise.maps.model.AppState
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.AppStateRepository
import es.uji.wise.maps.repository.Deletion
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.service.AccountDeletionService
import es.uji.wise.maps.service.AuthService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.SessionStore
import es.uji.wise.maps.testing.HU04Accounts
import es.uji.wise.maps.ui.auth.AuthViewModel
import es.uji.wise.maps.ui.components.BannerKind
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`

class HU04DeleteAccountIntegrationTest {
    private val accounts = HU04Accounts()
    private val juan = accounts.juan
    private val activeSession = Session(juan.email, autenticado = true)
    private val store = mock(SessionStore::class.java)

    @Test
    fun `E4 un fallo al borrar preferencias restaura los catálogos y no toca la sesión`() {
        accounts.saveWithData(juan, defaultRouteType = "más corta")
        val sessions = SessionManager(activeSession, store)
        val preferences = mock(RoutePreferencesRepository::class.java)
        `when`(preferences.deleteDefaultRouteType(juan.email)).thenThrow(IllegalStateException())
        val service = AccountDeletionService(
            accounts.users, accounts.places, accounts.vehicles, accounts.routes, preferences, sessions
        )

        assertThrows(AccountDeletionFailedException::class.java) { service.deleteAccount(true) }

        verify(preferences).deleteDefaultRouteType(juan.email)
        accounts.assertIntact(juan, defaultRouteType = "más corta")
        assertEquals(activeSession, sessions.sesionActiva)
        verifyNoInteractions(store)
    }

    @Test
    fun `el perfil permite cancelar y limpia los datos visibles solo al confirmar`() {
        accounts.saveWithData(juan, defaultRouteType = "más corta")
        val sessions = SessionManager(activeSession, store)
        val profile = AuthViewModel(
            AuthService(accounts.users, sessions), accounts.users, sessions,
            accounts.deletionService(sessions), Dispatchers.Unconfined
        )
        profile.onEmailChange(juan.email)
        profile.deleteAccount(false)
        assertEquals(activeSession, profile.uiState.value.activeSession)
        assertEquals(BannerKind.INFO, profile.uiState.value.banner?.kind)
        verifyNoInteractions(store)

        profile.deleteAccount(true)
        val state = profile.uiState.value
        assertNull(state.activeSession)
        assertNull(state.activeUserName)
        assertEquals("", state.email)
        assertEquals(BannerKind.SUCCESS, state.banner?.kind)
        verify(store).save(null)
    }

    @Test
    fun `E1 eliminar una cuenta sin datos asociados también borra la sesión persistida`() {
        // GIVEN una cuenta recién creada y una sesión recuperada del almacén.
        accounts.users.save(juan)
        `when`(store.load()).thenReturn(activeSession)
        val sessions = SessionManager(sessionStore = store)

        // WHEN Juan confirma el borrado.
        accounts.deletionService(sessions).deleteAccount(confirmed = true)

        // THEN no queda la cuenta ni la sesión en memoria o en el almacén.
        assertNull(accounts.users.findByEmail(juan.email))
        assertNull(sessions.sesionActiva)
        verify(store).save(null)
    }

    @Test
    fun `E2 sin sesión se deniega el borrado aunque se confirme`() {
        assertDeletionDenied(null)
    }

    @Test
    fun `E2 una sesión con el correo correcto pero sin autenticar no autoriza el borrado`() {
        assertDeletionDenied(Session(juan.email, autenticado = false))
    }

    private fun assertDeletionDenied(session: Session?) {
        // GIVEN hay datos guardados pero no hay una sesión autenticada.
        accounts.saveWithData(juan, defaultRouteType = "más corta")
        `when`(store.load()).thenReturn(session)
        val sessions = SessionManager(sessionStore = store)

        // WHEN se confirma la eliminación.
        assertThrows(UnauthorizedActionException::class.java) {
            accounts.deletionService(sessions).deleteAccount(confirmed = true)
        }

        // THEN no se modifica la cuenta ni se escribe en el almacén de sesión.
        accounts.assertIntact(juan, defaultRouteType = "más corta")
        assertEquals(session, sessions.sesionActiva)
        verify(store).load()
        verifyNoMoreInteractions(store)
    }

    @Test
    fun `E3 cancelar no modifica la sesión persistida`() {
        // GIVEN una sesión activa con almacenamiento de sesión.
        accounts.saveWithData(juan, defaultRouteType = "más rápida")
        val sessions = SessionManager(activeSession, store)

        // WHEN Juan cancela la eliminación.
        assertThrows(AccountDeletionCancelledException::class.java) {
            accounts.deletionService(sessions).deleteAccount(confirmed = false)
        }

        // THEN no se intenta cerrar la sesión ni siquiera temporalmente.
        assertEquals(activeSession, sessions.sesionActiva)
        verifyNoInteractions(store)
    }

    @Test
    fun `E4 si falla el borrado de la sesión persistida no queda ningún borrado parcial`() {
        // GIVEN el almacén falla cuando SessionManager intenta persistir el cierre de sesión.
        accounts.saveWithData(juan, defaultRouteType = "más corta")
        val sessions = SessionManager(activeSession, store)
        doThrow(IllegalStateException("Fallo de persistencia")).`when`(store).save(null)

        // WHEN Juan confirma la eliminación y falla la escritura.
        assertThrows(AccountDeletionFailedException::class.java) {
            accounts.deletionService(sessions).deleteAccount(confirmed = true)
        }

        // THEN el fallo se produjo y se conservan la cuenta, los datos y la sesión.
        verify(store).save(null)
        assertEquals(listOf(juan), accounts.users.findAll())
        accounts.assertIntact(juan, defaultRouteType = "más corta")
        assertEquals(activeSession, sessions.sesionActiva)
    }

    @Test
    fun `E1 E4 el borrado de cuenta elimina el AppState cacheado y lo restaura ante rollback`() {
        val cachedState = AppState(
            lugares = emptyList(),
            vehiculos = emptyList(),
            rutasGuardadas = emptyList(),
            tipoRutaDefecto = "más corta",
            movilidadDefecto = "coche",
            lastScreen = "routes",
            savedAtMillis = 123456L
        )
        val states = mutableMapOf(juan.email to cachedState)
        val appStateRepository = object : AppStateRepository {
            override fun load(userEmail: String): AppState? = states[userEmail]
            override fun save(userEmail: String, state: AppState) {
                states[userEmail] = state
            }
            override fun delete(userEmail: String): Deletion {
                val previous = states.remove(userEmail)
                return Deletion { if (previous != null) states[userEmail] = previous }
            }
        }

        // Caso rollback: falla el borrado de la sesión persistida y debe restaurar AppState.
        accounts.saveWithData(juan, defaultRouteType = "más corta")
        val failingStore = mock(SessionStore::class.java)
        doThrow(IllegalStateException("Fallo de persistencia")).`when`(failingStore).save(null)
        val failingSessions = SessionManager(activeSession, failingStore)
        val failingService = AccountDeletionService(
            accounts.users, accounts.places, accounts.vehicles, accounts.routes,
            accounts.preferences, failingSessions, appStateRepository
        )

        assertThrows(AccountDeletionFailedException::class.java) {
            failingService.deleteAccount(confirmed = true)
        }
        assertEquals(cachedState, appStateRepository.load(juan.email))
        accounts.assertIntact(juan, defaultRouteType = "más corta")

        // Caso confirmación correcta: elimina también el AppState cacheado.
        val okStore = mock(SessionStore::class.java)
        val okSessions = SessionManager(activeSession, okStore)
        val okService = AccountDeletionService(
            accounts.users, accounts.places, accounts.vehicles, accounts.routes,
            accounts.preferences, okSessions, appStateRepository
        )

        okService.deleteAccount(confirmed = true)
        assertNull(appStateRepository.load(juan.email))
        assertNull(accounts.users.findByEmail(juan.email))
        verify(okStore).save(null)
    }
}
