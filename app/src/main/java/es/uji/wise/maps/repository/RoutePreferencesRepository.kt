package es.uji.wise.maps.repository

import java.util.concurrent.ConcurrentHashMap

interface RoutePreferencesRepository {
    fun deleteDefaultRouteType(userEmail: String): Deletion
    fun findDefaultRouteType(userEmail: String): String?
    fun saveDefaultRouteType(userEmail: String, routeType: String)
}

class InMemoryRoutePreferencesRepository(
    initialRouteTypes: Map<String, String> = emptyMap()
) : RoutePreferencesRepository {
    private val routeTypes = ConcurrentHashMap(initialRouteTypes)

    override fun deleteDefaultRouteType(userEmail: String): Deletion {
        val previous = routeTypes.remove(userEmail)
        return Deletion { if (previous != null) routeTypes[userEmail] = previous }
    }

    override fun findDefaultRouteType(userEmail: String): String? = routeTypes[userEmail]

    override fun saveDefaultRouteType(userEmail: String, routeType: String) {
        routeTypes[userEmail] = routeType
    }
}
