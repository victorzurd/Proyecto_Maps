package es.uji.wise.maps.model

data class AppState(
    val lugares: List<PlaceOfInterest>,
    val vehiculos: List<Vehicle>,
    val rutasGuardadas: List<Route>,
    val tipoRutaDefecto: String?,
    val movilidadDefecto: String?,
    val lastScreen: String? = null,
    val savedAtMillis: Long? = null
)
