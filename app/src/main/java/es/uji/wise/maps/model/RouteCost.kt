package es.uji.wise.maps.model

import java.text.Normalizer
import java.util.Locale

/**
 * Tipos de carburante soportados frente a la API de datos.gob.es.
 */
enum class FuelType(val apiFieldName: String, val label: String) {
    GASOLINA_95("Precio Gasolina 95 E5", "Gasolina 95 E5"),
    GASOLINA_98("Precio Gasolina 98 E5", "Gasolina 98 E5"),
    GASOLEO_A("Precio Gasoleo A", "Gasóleo A");

    companion object {
        fun fromEnergyString(raw: String?): FuelType? {
            val normalized = raw
                ?.trim()
                ?.lowercase(Locale.ROOT)
                ?.let { Normalizer.normalize(it, Normalizer.Form.NFD) }
                ?.replace(Regex("\\p{Mn}+"), "")
                ?: return null
            return when (normalized) {
                "gasolina", "gasolina 95", "gasolina 95 e5", "gasolina 95 e10", "combustible" -> GASOLINA_95
                "gasolina 98", "gasolina 98 e5" -> GASOLINA_98
                "diesel", "gasoleo", "gasoleo a", "gasoleo a habitual" -> GASOLEO_A
                else -> null
            }
        }
    }
}

enum class CostUnit(val symbol: String) {
    EUROS("€"),
    KCAL("kcal")
}

/**
 * Resumen de ruta calculada necesario para estimar su coste (HU-14 / HU-15).
 */
data class RouteSummary(
    val distanciaKm: Double,
    val duracionMin: Double = 0.0,
    val vehiculo: Vehicle? = null
)

/**
 * Resultado del cálculo de coste de una ruta, redondeado a 2 decimales.
 */
data class RouteCost(
    val valor: Double,
    val unidad: CostUnit,
    val precioUnitarioAplicado: Double = 0.0,
    val etiquetaUnidadPrecio: String = unidad.symbol
)
