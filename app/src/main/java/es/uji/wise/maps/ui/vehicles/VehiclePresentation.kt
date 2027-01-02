package es.uji.wise.maps.ui.vehicles

import es.uji.wise.maps.R
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.TipoEnergia
import es.uji.wise.maps.model.Vehicle

internal val MobilityMode.icon: Int
    get() = when (this) {
        MobilityMode.COCHE -> R.drawable.ic_directions_car
        MobilityMode.BICICLETA -> R.drawable.ic_pedal_bike
        MobilityMode.A_PIE -> R.drawable.ic_hiking
    }

internal val Vehicle.mode get() = MobilityMode.fromString(tipo)
internal val Vehicle.electric get() = tipoEnergia == TipoEnergia.ELECTRICIDAD.valor
internal val Vehicle.icon get() = if (electric) R.drawable.ic_electric_car else mode?.icon ?: R.drawable.ic_directions_car
internal val Vehicle.energyIcon get() = when {
    mode != MobilityMode.COCHE -> R.drawable.ic_ecg_heart
    electric -> R.drawable.ic_bolt
    else -> R.drawable.ic_local_gas_station
}
internal val Vehicle.category get() = when {
    mode != MobilityMode.COCHE -> tipo.replaceFirstChar { it.uppercase() }
    electric -> "Coche eléctrico"
    tipoEnergia == null -> "Coche"
    else -> "Coche de combustible"
}
internal val Vehicle.consumptionLabel get() = when {
    mode != MobilityMode.COCHE -> "kcal por ruta"
    consumoMedio == null -> "Sin consumo"
    else -> "${consumoMedio.toString().replace('.', ',')} ${if (electric) "kWh" else "L"}/100 km"
}
