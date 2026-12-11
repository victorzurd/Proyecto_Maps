package es.uji.wise.maps.repository

interface RoutePreferencesRepository {
    fun findDefaultRouteType(userEmail: String): String?
    fun saveDefaultRouteType(userEmail: String, routeType: String)
}

class InMemoryRoutePreferencesRepository(
    initialRouteTypes: Map<String, String> = emptyMap()
) : RoutePreferencesRepository {
    private val routeTypes = initialRouteTypes.toMutableMap()

    override fun findDefaultRouteType(userEmail: String): String? = routeTypes[userEmail]

    override fun saveDefaultRouteType(userEmail: String, routeType: String): Unit = TODO("HU-22")
}
