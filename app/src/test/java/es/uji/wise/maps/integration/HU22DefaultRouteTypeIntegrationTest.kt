package es.uji.wise.maps.integration

import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.service.RoutePreferencesService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions

class HU22DefaultRouteTypeIntegrationTest {
    private val email = "juan@example.com"
    private val repository = mock(RoutePreferencesRepository::class.java)
    private val sessions = SessionManager(Session(email, autenticado = true))
    private val service = RoutePreferencesService(repository, sessions)

    @Test
    fun `guarda el criterio para el usuario de la sesion activa`() {
        `when`(repository.findDefaultRouteType(email)).thenReturn("más rápida")

        service.setDefaultRouteType("más corta")

        verify(repository).findDefaultRouteType(email)
        verify(repository).saveDefaultRouteType(email, "más corta")
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `seleccionar el mismo criterio evita otra escritura`() {
        `when`(repository.findDefaultRouteType(email)).thenReturn("más rápida")

        service.setDefaultRouteType("más rápida")

        verify(repository).findDefaultRouteType(email)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `una sesion no autenticada no accede al repositorio`() {
        sessions.sesionActiva = Session(email, autenticado = false)

        assertThrows(UnauthorizedActionException::class.java) {
            service.setDefaultRouteType("más económica")
        }
        verifyNoInteractions(repository)
    }
}
