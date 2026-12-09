package es.uji.wise.maps.service

import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.RouteSummary
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider

/**
 * Fachada (Patrón Facade) encargada de calcular el coste de una ruta en coche (HU-14)
 * coordinando sesión activa, validaciones de dominio, caché Singleton y estrategias Strategy.
 */
class RouteCostService(
    private val sessionManager: SessionManager,
    private val fuelPriceProvider: FuelPriceProvider,
    private val electricityPriceProvider: ElectricityPriceProvider,
    private val priceCache: EnergyPriceCache = EnergyPriceCache.instance
) {
    /**
     * HU-14: Calcular el coste de una ruta en coche (combustión o eléctrico).
     */
    fun calculateCarRouteCost(route: RouteSummary?): RouteCost {
        TODO("Not implemented yet - ATDD Red Phase")
    }
}
