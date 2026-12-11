package es.uji.wise.maps.repository

import java.util.concurrent.ConcurrentHashMap

interface RoutePreferencesRepository {
    fun findDefaultRouteType(userEmail: String): String?
    fun saveDefaultRouteType(userEmail: String, routeType: String)
}

class InMemoryRoutePreferencesRepository(
    initialRouteTypes: Map<String, String> = emptyMap()
) : RoutePreferencesRepository {
    private val routeTypes = ConcurrentHashMap(initialRouteTypes)

    override fun findDefaultRouteType(userEmail: String): String? = routeTypes[userEmail]

    override fun saveDefaultRouteType(userEmail: String, routeType: String) {
        routeTypes[userEmail] = routeType
    }
}
