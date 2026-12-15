package es.uji.wise.maps.service.pricing

import es.uji.wise.maps.model.FuelType

/**
 * Caché en memoria (Patrón Singleton) para evitar llamadas repetidas a las APIs
 * de carburantes (datos.gob.es) y electricidad (REE) dentro del TTL configurado (> 15 min).
 */
class EnergyPriceCache internal constructor(
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private data class CachedEntry(val value: Double, val cachedAtMillis: Long)

    private val fuelEntries = mutableMapOf<FuelType, CachedEntry>()
    private var electricityEntry: CachedEntry? = null

    @Synchronized
    fun getOrFetchFuelPrice(fuelType: FuelType, fetcher: () -> Double): Double {
        val now = clock()
        val cached = fuelEntries[fuelType]
        if (cached != null && (now - cached.cachedAtMillis) < ttlMillis) {
            return cached.value
        }
        val fresh = fetcher()
        fuelEntries[fuelType] = CachedEntry(fresh, now)
        return fresh
    }

    @Synchronized
    fun getOrFetchElectricityPrice(fetcher: () -> Double): Double {
        val now = clock()
        val cached = electricityEntry
        if (cached != null && (now - cached.cachedAtMillis) < ttlMillis) {
            return cached.value
        }
        val fresh = fetcher()
        electricityEntry = CachedEntry(fresh, now)
        return fresh
    }

    @Synchronized
    fun clear() {
        fuelEntries.clear()
        electricityEntry = null
    }

    companion object {
        const val DEFAULT_TTL_MILLIS: Long = 30L * 60L * 1000L // 30 minutos (> 15 min)
        val instance: EnergyPriceCache = EnergyPriceCache()
    }
}
