package es.uji.wise.maps.model

import java.util.Locale

data class PlaceOfInterest(
    val nombre: String,
    val latitud: Double,
    val longitud: Double,
    val favorito: Boolean = false,
    val ordenAlta: Int = 1
)

internal fun String.normalizedPlaceName(): String = trim().lowercase(Locale.ROOT)

