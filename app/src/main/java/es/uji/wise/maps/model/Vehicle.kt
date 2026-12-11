package es.uji.wise.maps.model

import java.util.Locale

internal fun String.normalizedVehicleName(): String = trim().lowercase(Locale.ROOT)

enum class TipoVehiculo(val valor: String) {
    COCHE("coche"),
    BICICLETA("bicicleta"),
    A_PIE("a pie");

    companion object {
        fun fromString(tipo: String): TipoVehiculo? =
            entries.find { it.valor.equals(tipo.trim(), ignoreCase = true) }
    }
}

enum class TipoEnergia(val valor: String) {
    COMBUSTIBLE("combustible"),
    ELECTRICIDAD("electricidad");

    companion object {
        fun fromString(tipo: String): TipoEnergia? =
            entries.find { it.valor.equals(tipo.trim(), ignoreCase = true) }
    }
}

data class Vehicle(
    val nombre: String,
    val tipo: String,
    val tipoEnergia: String? = null,
    val consumoMedio: Double? = null,
    val favorito: Boolean = false,
    val ordenAlta: Int = 1
)
