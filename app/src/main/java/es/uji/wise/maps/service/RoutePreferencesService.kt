package es.uji.wise.maps.service

import es.uji.wise.maps.model.InvalidRouteCriterionException
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.RoutePreferencesRepository

class RoutePreferencesService(
    private val repository: RoutePreferencesRepository,
    private val sessionManager: SessionManager
) {
    fun getDefaultRouteType(): RouteType = getDefaultRouteTypeFor(authenticatedEmail())

    @Synchronized
    fun setDefaultRouteType(routeType: String) {
        val email = authenticatedEmail()
        val selected = RouteType.fromValue(routeType) ?: throw InvalidRouteCriterionException()
        if (selected == getDefaultRouteTypeFor(email)) return

        repository.saveDefaultRouteType(email, selected.value)
    }

    private fun getDefaultRouteTypeFor(email: String): RouteType =
        RouteType.fromValue(repository.findDefaultRouteType(email)) ?: RouteType.FASTEST

    private fun authenticatedEmail(): String =
        sessionManager.sesionActiva?.takeIf { it.autenticado }?.email
            ?: throw UnauthorizedActionException()
}
