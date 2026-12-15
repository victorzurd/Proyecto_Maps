package es.uji.wise.maps.service.pricing

import es.uji.wise.maps.model.FuelType

/**
 * Interfaz de dominio (Patrón Adapter) para obtener el precio medio del carburante en €/l.
 */
fun interface FuelPriceProvider {
    fun getAverageFuelPriceEurPerLiter(fuelType: FuelType): Double
}

/**
 * Interfaz de dominio (Patrón Adapter) para obtener el precio medio de la electricidad (PVPC) en €/MWh.
 */
fun interface ElectricityPriceProvider {
    fun getAverageElectricityPriceEurPerMWh(): Double
}
