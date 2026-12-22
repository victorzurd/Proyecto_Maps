package es.uji.wise.maps.model

/** A coordinate in the domain's latitude/longitude order. */
data class RouteCoordinate(val latitude: Double, val longitude: Double)

/** Route data returned by HU-13, with distances and durations in user-facing units. */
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
    val rutasEvaluadas: Int = 1
)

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
