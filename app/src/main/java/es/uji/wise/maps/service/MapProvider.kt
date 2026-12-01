package es.uji.wise.maps.service

data class GeoCoordinates(val latitude: Double, val longitude: Double)

/** Returns matches ordered by the provider's relevance. */
fun interface MapProvider {
    suspend fun geocode(toponym: String): List<GeoCoordinates>
}
