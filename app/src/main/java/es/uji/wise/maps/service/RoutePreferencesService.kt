package es.uji.wise.maps.service

import es.uji.wise.maps.repository.RoutePreferencesRepository

class RoutePreferencesService(
    private val repository: RoutePreferencesRepository,
    private val sessionManager: SessionManager
) {
    fun setDefaultRouteType(routeType: String): Unit = TODO("HU-22")
}
