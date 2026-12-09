package es.uji.wise.maps.model

/**
 * Tipos de carburante soportados frente a la API de datos.gob.es.
 */
enum class FuelType(val apiFieldName: String, val label: String) {
    GASOLINA_95("Precio Gasolina 95 E5", "Gasolina 95 E5"),
    GASOLINA_98("Precio Gasolina 98 E5", "Gasolina 98 E5"),
    GASOLEO_A("Precio Gasoleo A", "Gasóleo A");

    companion object {
        fun fromEnergyString(raw: String?): FuelType? {
            val normalized = raw?.trim()?.lowercase() ?: return null
            return when (normalized) {
                "gasolina", "gasolina 95", "combustible" -> GASOLINA_95
                "gasolina 98" -> GASOLINA_98
                "diesel", "diésel", "gasoleo", "gasóleo", "gasoleo a", "gasóleo a" -> GASOLEO_A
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
    val precioUnitarioAplicado: Double,
    val etiquetaUnidadPrecio: String
)
