package es.uji.wise.maps.repository

import android.content.Context

class AndroidRoutePreferencesRepository(context: Context) : RoutePreferencesRepository {
    private val preferences = context.applicationContext.getSharedPreferences(
        "wise_maps_route_preferences",
        Context.MODE_PRIVATE
    )

    override fun findDefaultRouteType(userEmail: String): String? =
        preferences.getString(userEmail, null)

    override fun saveDefaultRouteType(userEmail: String, routeType: String) {
        preferences.edit().putString(userEmail, routeType).apply()
    }
}
