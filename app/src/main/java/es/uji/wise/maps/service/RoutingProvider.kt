package es.uji.wise.maps.service

import es.uji.wise.maps.model.RouteCoordinate

data class RouteProviderRequest(
    val origin: RouteCoordinate,
    val destination: RouteCoordinate,
    val profile: String,
    val preference: String,
    val includeAlternatives: Boolean = true
)

data class RouteProviderResult(
    val distanceMeters: Double,
    val durationSeconds: Double,
    val geometry: List<RouteCoordinate>
)

/** Domain-facing port for route calculation. */
fun interface RouteProvider {
    suspend fun calculateRoutes(request: RouteProviderRequest): List<RouteProviderResult>
}
