package es.uji.wise.maps.service.pricing

import okhttp3.Call
import java.time.LocalDate

/**
 * Adapter (Patrón Adapter) para la API pública de precios PVPC de Red Eléctrica (REE).
 */
class ReeElectricityPriceAdapter internal constructor(
    private val callFactory: Call.Factory?,
    private val todayProvider: () -> LocalDate = { LocalDate.now() }
) : ElectricityPriceProvider {
    constructor() : this(null)

    override fun getAverageElectricityPriceEurPerMWh(): Double {
        TODO("Not implemented yet - ATDD Red Phase")
    }
}
