package es.uji.wise.maps.service

import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider

interface MobilityStrategy {
    val mode: MobilityMode
    val orsProfile: String
}

class MobilityStrategyRegistry {
    fun profileFor(mode: MobilityMode): String? = null
}

data class SelectedRoute(
    val providerResult: RouteProviderResult,
    val cost: RouteCost? = null
)

interface RouteSelectionStrategy {
    val criterion: RouteType
    val orsPreference: String

    suspend fun select(
        routes: List<RouteProviderResult>,
        estimateCost: suspend (RouteProviderResult) -> RouteCost
    ): SelectedRoute
}

class RouteSelectionStrategyRegistry {
    fun strategyFor(criterion: RouteType): RouteSelectionStrategy? = null
}

interface RouteCostStrategy {
    val mode: MobilityMode
    suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost
}

class CarRouteCostStrategy(
    private val fuelPriceProvider: FuelPriceProvider,
    private val electricityPriceProvider: ElectricityPriceProvider,
    private val priceCache: EnergyPriceCache = EnergyPriceCache.instance
) : RouteCostStrategy {
    override val mode = MobilityMode.COCHE

    override suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost {
        throw UnsupportedOperationException("Not implemented yet")
    }
}

class WalkingCaloriesRouteCostStrategy(
    private val weightKg: Double = 70.0
) : RouteCostStrategy {
    override val mode = MobilityMode.A_PIE

    override suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost {
        throw UnsupportedOperationException("Not implemented yet")
    }
}

class CyclingCaloriesRouteCostStrategy(
    private val weightKg: Double = 70.0
) : RouteCostStrategy {
    override val mode = MobilityMode.BICICLETA

    override suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost {
        throw UnsupportedOperationException("Not implemented yet")
    }
}

class RouteCostStrategyRegistry(
    strategies: List<RouteCostStrategy>
) {
    private val byMode = strategies.associateBy(RouteCostStrategy::mode)

    fun strategyFor(mode: MobilityMode): RouteCostStrategy? = byMode[mode]
}
