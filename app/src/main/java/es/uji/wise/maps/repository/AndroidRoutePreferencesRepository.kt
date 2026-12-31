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

    override fun deleteDefaultRouteType(userEmail: String): Deletion {
        val previous = findDefaultRouteType(userEmail) ?: return Deletion {}
        val undo = Deletion { check(preferences.edit().putString(userEmail, previous).commit()) }
        if (!preferences.edit().remove(userEmail).commit()) {
            undo.restore()
            error("No se pudo borrar la preferencia de ruta")
        }
        return undo
    }
}
