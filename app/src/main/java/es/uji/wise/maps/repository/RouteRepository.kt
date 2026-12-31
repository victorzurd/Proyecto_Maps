package es.uji.wise.maps.repository

import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.SavedRouteKey

/**
 * Repositorio desacoplado (Patrón Repository) para la persistencia de rutas guardadas (HU-17..HU-19).
 */
interface RouteRepository {
    fun deleteAllByUser(userEmail: String): Deletion
    fun findAllByUser(userEmail: String): List<Route>
    fun save(userEmail: String, route: Route)
    fun deleteByKey(userEmail: String, key: SavedRouteKey): Boolean
    fun updateFavorite(userEmail: String, key: SavedRouteKey, favorito: Boolean): Boolean
}
