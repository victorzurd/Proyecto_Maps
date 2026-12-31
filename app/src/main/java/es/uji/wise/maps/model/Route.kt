package es.uji.wise.maps.model

import java.util.Locale

/** A coordinate in the domain's latitude/longitude order. */
data class RouteCoordinate(val latitude: Double, val longitude: Double)

/** Normalized uniqueness key for saved routes (HU-17). */
data class SavedRouteKey(
    val origen: String,
    val destino: String,
    val movilidad: String,
    val criterio: String,
    val vehiculo: String
) {
    fun normalized(): SavedRouteKey = SavedRouteKey(
        origen = origen.trim().lowercase(Locale.ROOT),
        destino = destino.trim().lowercase(Locale.ROOT),
        movilidad = movilidad.trim().lowercase(Locale.ROOT),
        criterio = criterio.trim().lowercase(Locale.ROOT),
        vehiculo = vehiculo.trim().lowercase(Locale.ROOT)
    )
}

/** Route data returned by HU-13 and persisted as an independent snapshot in HU-17. */
data class Route(
    val origen: String,
    val destino: String,
    val movilidad: String,
    val vehiculo: String?,
    val criterio: String,
    val distanciaKm: Double,
    val duracionMin: Double,
    val trayecto: List<RouteCoordinate>,
    val coste: RouteCost? = null,
    val rutasEvaluadas: Int = 1,
    val favorito: Boolean = false,
    val ordenAlta: Int = 0
) {
    fun savedKey(): SavedRouteKey = SavedRouteKey(
        origen = origen,
        destino = destino,
        movilidad = movilidad,
        criterio = criterio,
        vehiculo = vehiculo.orEmpty()
    ).normalized()
}

enum class MobilityMode(val valor: String) {
    COCHE("coche"),
    BICICLETA("bicicleta"),
    A_PIE("a pie");

    companion object {
        fun fromString(value: String): MobilityMode? = entries.firstOrNull {
            it.valor.equals(value.trim(), ignoreCase = true)
        }
    }
}
