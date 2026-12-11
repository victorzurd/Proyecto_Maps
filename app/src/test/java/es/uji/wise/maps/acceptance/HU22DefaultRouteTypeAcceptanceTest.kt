package es.uji.wise.maps.acceptance

import es.uji.wise.maps.model.InvalidRouteCriterionException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.service.RoutePreferencesService
import es.uji.wise.maps.service.SessionManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HU22DefaultRouteTypeAcceptanceTest {
    private val email = "juan@example.com"
    private val otherEmail = "ana@example.com"
    private val repository = InMemoryRoutePreferencesRepository(
        mapOf(email to "más rápida", otherEmail to "más corta")
    )
    private val sessions = SessionManager(Session(email, autenticado = true))
    private val service = RoutePreferencesService(repository, sessions)

    @Test
    fun `E1 guarda el nuevo criterio en el perfil del usuario autenticado`() {
        service.setDefaultRouteType("más económica")

        assertEquals("más económica", repository.findDefaultRouteType(email))
        assertEquals("más corta", repository.findDefaultRouteType(otherEmail))
    }

    @Test
    fun `E2 conserva el criterio cuando ya esta seleccionado`() {
        service.setDefaultRouteType("más rápida")

        assertEquals("más rápida", repository.findDefaultRouteType(email))
    }

    @Test
    fun `E3 rechaza un criterio no permitido y conserva el anterior`() {
        val error = assertThrows(InvalidRouteCriterionException::class.java) {
            service.setDefaultRouteType("panorámica")
        }

        assertEquals("Criterio de ruta no válido", error.message)
        assertEquals("más rápida", repository.findDefaultRouteType(email))
    }
}
