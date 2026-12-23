package es.uji.wise.maps.service

import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.model.InvalidRouteVehicleConsumptionException
import es.uji.wise.maps.model.InvalidRouteVehicleEnergyException
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.RouteVehicleNotFoundException
import es.uji.wise.maps.model.TipoVehiculo
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.VehicleMobilityMismatchException
import es.uji.wise.maps.service.cost.CyclingCaloriesStrategy
import es.uji.wise.maps.service.cost.ElectricCostStrategy
import es.uji.wise.maps.service.cost.FuelCostStrategy
import es.uji.wise.maps.service.cost.WalkingCaloriesStrategy
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

interface MobilityStrategy {
    val mode: MobilityMode
    val orsProfile: String
}

class DrivingMobilityStrategy : MobilityStrategy {
    override val mode = MobilityMode.COCHE
    override val orsProfile = "driving-car"
}

class CyclingMobilityStrategy : MobilityStrategy {
    override val mode = MobilityMode.BICICLETA
    override val orsProfile = "cycling-regular"
}

class WalkingMobilityStrategy : MobilityStrategy {
    override val mode = MobilityMode.A_PIE
    override val orsProfile = "foot-walking"
}

class MobilityStrategyRegistry(
    strategies: List<MobilityStrategy> = listOf(
        DrivingMobilityStrategy(),
        CyclingMobilityStrategy(),
        WalkingMobilityStrategy()
    )
) {
    private val byMode = strategies.associateBy(MobilityStrategy::mode)

    fun profileFor(mode: MobilityMode): String? = byMode[mode]?.orsProfile
}

data class SelectedRoute(
    val providerResult: RouteProviderResult,
    val cost: RouteCost? = null
)

/** HU-16. Si los dos criterios empatan, minWithOrNull conserva el orden del proveedor. */
interface RouteSelectionStrategy {
    val criterion: RouteType
    val orsPreference: String

    suspend fun select(
        routes: List<RouteProviderResult>,
        estimateCost: suspend (RouteProviderResult) -> RouteCost
    ): SelectedRoute
}

class FastestRouteStrategy : RouteSelectionStrategy {
    override val criterion = RouteType.FASTEST
    override val orsPreference = "fastest"

    override suspend fun select(
        routes: List<RouteProviderResult>,
        estimateCost: suspend (RouteProviderResult) -> RouteCost
    ): SelectedRoute {
        val route = routes.minWithOrNull(
            compareBy(RouteProviderResult::durationSeconds, RouteProviderResult::distanceMeters)
        ) ?: throw RouteNotFoundException()
        return SelectedRoute(route)
    }
}

class ShortestRouteStrategy : RouteSelectionStrategy {
    override val criterion = RouteType.SHORTEST
    override val orsPreference = "shortest"

    override suspend fun select(
        routes: List<RouteProviderResult>,
        estimateCost: suspend (RouteProviderResult) -> RouteCost
    ): SelectedRoute {
        val route = routes.minWithOrNull(
            compareBy(RouteProviderResult::distanceMeters, RouteProviderResult::durationSeconds)
        ) ?: throw RouteNotFoundException()
        return SelectedRoute(route)
    }
}

class MostEconomicRouteStrategy : RouteSelectionStrategy {
    override val criterion = RouteType.CHEAPEST
    override val orsPreference = "recommended"

    override suspend fun select(
        routes: List<RouteProviderResult>,
        estimateCost: suspend (RouteProviderResult) -> RouteCost
    ): SelectedRoute {
        val evaluated = routes.map { route -> route to estimateCost(route) }
        val (route, cost) = evaluated.minWithOrNull(
            compareBy({ it.second.valor }, { it.first.durationSeconds })
        ) ?: throw RouteNotFoundException()
        return SelectedRoute(route, cost)
    }
}

class RouteSelectionStrategyRegistry(
    strategies: List<RouteSelectionStrategy> = listOf(
        FastestRouteStrategy(),
        ShortestRouteStrategy(),
        MostEconomicRouteStrategy()
    )
) {
    private val byCriterion = strategies.associateBy(RouteSelectionStrategy::criterion)

    fun strategyFor(criterion: RouteType): RouteSelectionStrategy? = byCriterion[criterion]
}

interface RouteCostStrategy {
    val mode: MobilityMode
    fun validateVehicle(vehicle: Vehicle?): Vehicle? = vehicle
    suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost
}

/**
 * Estrategia de coste para coche que delega el cálculo energético y la caché Singleton
 * en las implementaciones de HU-14 (`FuelCostStrategy` y `ElectricCostStrategy`).
 */
class CarRouteCostStrategy(
    private val fuelPriceProvider: FuelPriceProvider,
    private val electricityPriceProvider: ElectricityPriceProvider,
    private val priceCache: EnergyPriceCache = EnergyPriceCache.instance
) : RouteCostStrategy {
    override val mode = MobilityMode.COCHE

    override fun validateVehicle(vehicle: Vehicle?): Vehicle {
        val selectedVehicle = vehicle ?: throw RouteVehicleNotFoundException(
            "Selecciona un vehículo para calcular la ruta más económica"
        )
        if (TipoVehiculo.fromString(selectedVehicle.tipo) != TipoVehiculo.COCHE) {
            throw VehicleMobilityMismatchException()
        }
        selectedVehicle.consumoMedio
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?: throw InvalidRouteVehicleConsumptionException()
        return selectedVehicle
    }

    override suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost {
        val selectedVehicle = validateVehicle(vehicle)
        val normalizedEnergy = selectedVehicle.tipoEnergia
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.let { Normalizer.normalize(it, Normalizer.Form.NFD) }
            ?.replace(Regex("\\p{Mn}+"), "")
            ?: throw InvalidRouteVehicleEnergyException()

        val cost = when {
            normalizedEnergy == "electricidad" || normalizedEnergy == "electrico" || normalizedEnergy == "electric" -> {
                withContext(Dispatchers.IO) {
                    ElectricCostStrategy(electricityPriceProvider, priceCache)
                        .calculate(distanceKm, selectedVehicle)
                }
            }
            else -> {
                val fuelType = FuelType.fromEnergyString(selectedVehicle.tipoEnergia)
                    ?: throw InvalidRouteVehicleEnergyException()
                withContext(Dispatchers.IO) {
                    FuelCostStrategy(fuelType, fuelPriceProvider, priceCache)
                        .calculate(distanceKm, selectedVehicle)
                }
            }
        }

        if (!cost.precioUnitarioAplicado.isFinite() || cost.precioUnitarioAplicado <= 0.0) {
            throw EnergyPriceUnavailableException()
        }
        return cost
    }
}

class WalkingCaloriesRouteCostStrategy(
    weightKg: Double = RouteCostService.DEFAULT_WEIGHT_KG
) : RouteCostStrategy {
    override val mode = MobilityMode.A_PIE
    private val calculator = WalkingCaloriesStrategy(weightKg)

    override suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost =
        calculator.calculate(distanceKm)
}

class CyclingCaloriesRouteCostStrategy(
    weightKg: Double = RouteCostService.DEFAULT_WEIGHT_KG
) : RouteCostStrategy {
    override val mode = MobilityMode.BICICLETA
    private val calculator = CyclingCaloriesStrategy(weightKg)

    override suspend fun estimateCost(distanceKm: Double, vehicle: Vehicle?): RouteCost =
        calculator.calculate(distanceKm)
}

class RouteCostStrategyRegistry(
    strategies: List<RouteCostStrategy>
) {
    private val byMode = strategies.associateBy(RouteCostStrategy::mode)

    fun strategyFor(mode: MobilityMode): RouteCostStrategy? = byMode[mode]
}
