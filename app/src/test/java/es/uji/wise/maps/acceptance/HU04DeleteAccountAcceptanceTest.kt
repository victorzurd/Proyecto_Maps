package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.AccountDeletionCancelledException
import es.uji.wise.maps.model.InvalidCredentialsException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.service.AuthService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.testing.HU04Accounts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HU04DeleteAccountAcceptanceTest {
    private val accounts = HU04Accounts()
    private val juan = accounts.juan
    private val maria = accounts.maria
    private val activeSession = Session(juan.email, autenticado = true)
    private val sessions = SessionManager(activeSession)
    private val service = accounts.deletionService(sessions)

    @Test
    fun `E1 al confirmar se eliminan solo la cuenta y los datos de Juan y se cierra su sesión`() {
        // GIVEN Juan y María tienen lugares, vehículos y rutas con los mismos nombres.
        accounts.saveWithData(juan, defaultRouteType = "más corta")
        accounts.saveWithData(maria, defaultRouteType = "más rápida")

        // WHEN Juan confirma la eliminación de su cuenta.
        service.deleteAccount(confirmed = true)

        // THEN desaparecen la cuenta, los datos y las dos preferencias de Juan.
        assertEquals(listOf(maria), accounts.users.findAll())
        assertTrue(accounts.places.findAllByUser(juan.email).isEmpty())
        assertTrue(accounts.vehicles.findAllByUser(juan.email).isEmpty())
        assertTrue(accounts.routes.findAllByUser(juan.email).isEmpty())
        assertNull(accounts.vehicles.findDefaultMobility(juan.email))
        assertNull(accounts.preferences.findDefaultRouteType(juan.email))
        accounts.assertIntact(maria, defaultRouteType = "más rápida")

        // AND la sesión se cierra y las credenciales anteriores ya no permiten entrar.
        assertNull(sessions.sesionActiva)
        val auth = AuthService(accounts.users, sessions)
        assertThrows(InvalidCredentialsException::class.java) {
            auth.login(juan.email, requireNotNull(juan.password))
        }
        assertNull(sessions.sesionActiva)
    }

    @Test
    fun `E3 cancelar conserva la cuenta, todos sus datos y la sesión activa`() {
        // GIVEN Juan tiene una sesión activa y datos guardados.
        accounts.saveWithData(juan, defaultRouteType = "más rápida")

        // WHEN solicita eliminar su cuenta pero cancela la confirmación.
        val cancellation = assertThrows(AccountDeletionCancelledException::class.java) {
            service.deleteAccount(confirmed = false)
        }

        // THEN se informa de la cancelación y no cambia ningún dato.
        assertEquals("Operación cancelada. La cuenta permanece activa.", cancellation.message)
        assertEquals(listOf(juan), accounts.users.findAll())
        accounts.assertIntact(juan, defaultRouteType = "más rápida")
        assertEquals(activeSession, sessions.sesionActiva)
    }
}
