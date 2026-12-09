package es.uji.wise.maps.service.pricing

import es.uji.wise.maps.model.FuelType
import okhttp3.Call

/**
 * Adapter (Patrón Adapter) para la API pública de precios de carburantes de datos.gob.es.
 */
class DatosGobFuelPriceAdapter internal constructor(
    private val callFactory: Call.Factory?
) : FuelPriceProvider {
    constructor() : this(null)

    override fun getAverageFuelPriceEurPerLiter(fuelType: FuelType): Double {
        TODO("Not implemented yet - ATDD Red Phase")
    }
}
