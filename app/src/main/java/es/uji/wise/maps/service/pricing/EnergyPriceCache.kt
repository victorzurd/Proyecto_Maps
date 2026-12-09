package es.uji.wise.maps.service.pricing

import es.uji.wise.maps.model.FuelType

/**
 * Caché en memoria (Patrón Singleton) para evitar llamadas repetidas a las APIs
 * de carburantes (datos.gob.es) y electricidad (REE) dentro del TTL configurado.
 */
class EnergyPriceCache internal constructor(
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun getOrFetchFuelPrice(fuelType: FuelType, fetcher: () -> Double): Double {
        TODO("Not implemented yet - ATDD Red Phase")
    }

    fun getOrFetchElectricityPrice(fetcher: () -> Double): Double {
        TODO("Not implemented yet - ATDD Red Phase")
    }

    fun clear() {
        TODO("Not implemented yet - ATDD Red Phase")
    }

    companion object {
        const val DEFAULT_TTL_MILLIS: Long = 30L * 60L * 1000L // 30 minutos (> 15 min)
        val instance: EnergyPriceCache = EnergyPriceCache()
    }
}
