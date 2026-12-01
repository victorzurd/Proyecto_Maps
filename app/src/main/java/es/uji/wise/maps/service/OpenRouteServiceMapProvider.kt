package es.uji.wise.maps.service

import okhttp3.Call

@Suppress("UNUSED_PARAMETER")
class OpenRouteServiceMapProvider internal constructor(
    apiKey: String,
    callFactory: Call.Factory?
) : MapProvider {
    constructor(apiKey: String) : this(apiKey, null)

    override suspend fun geocode(toponym: String): List<GeoCoordinates> =
        throw NotImplementedError("HU-06: geocodificación")
}
