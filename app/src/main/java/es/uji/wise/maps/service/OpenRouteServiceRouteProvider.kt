package es.uji.wise.maps.service

import okhttp3.Call
import okhttp3.OkHttpClient

/** Adapter that converts ORS GeoJSON coordinates, units, and DTOs to the routing port. */
class OpenRouteServiceRouteProvider internal constructor(
    private val apiKey: String,
    private val callFactory: Call.Factory
) : RouteProvider {
    constructor(apiKey: String) : this(apiKey, OkHttpClient())

    override suspend fun calculateRoutes(request: RouteProviderRequest): List<RouteProviderResult> {
        throw UnsupportedOperationException("Not implemented yet")
    }
}
