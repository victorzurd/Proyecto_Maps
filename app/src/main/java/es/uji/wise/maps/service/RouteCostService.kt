package es.uji.wise.maps.service

import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.model.InvalidBodyWeightException
import es.uji.wise.maps.model.InvalidMobilityForCaloriesException
import es.uji.wise.maps.model.InvalidRouteDistanceException
import es.uji.wise.maps.model.InvalidVehicleForCostException
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.RouteNotCalculatedException
import es.uji.wise.maps.model.RouteSummary
import es.uji.wise.maps.model.TipoVehiculo
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.service.cost.CostCalculationStrategy
import es.uji.wise.maps.service.cost.CyclingCaloriesStrategy
import es.uji.wise.maps.service.cost.ElectricCostStrategy
import es.uji.wise.maps.service.cost.FuelCostStrategy
import es.uji.wise.maps.service.cost.WalkingCaloriesStrategy
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider

/**
 * Fachada (Patrón Facade) encargada de calcular el coste de una ruta en coche (HU-14)
 * o en calorías a pie / bicicleta (HU-15) coordinando sesión activa, validaciones de dominio,
 * caché Singleton y estrategias Strategy.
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
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException()
        }

        if (route == null) {
            throw RouteNotCalculatedException()
        }

        if (route.distanciaKm <= 0.0 || !route.distanciaKm.isFinite()) {
            throw InvalidRouteDistanceException()
        }

        val vehicle = route.vehiculo ?: throw InvalidVehicleForCostException()
        if (TipoVehiculo.fromString(vehicle.tipo) != TipoVehiculo.COCHE) {
            throw InvalidVehicleForCostException()
        }

        val consumo = vehicle.consumoMedio
        if (consumo == null || consumo <= 0.0 || !consumo.isFinite()) {
            throw InvalidVehicleForCostException()
        }

        val strategy = resolveStrategy(vehicle)
        return strategy.calculate(route.distanciaKm, vehicle)
    }

    private fun resolveStrategy(vehicle: Vehicle): CostCalculationStrategy {
        val energia = vehicle.tipoEnergia?.trim()?.lowercase()
            ?: throw InvalidVehicleForCostException()

        if (energia == "electricidad" || energia == "electrico" || energia == "eléctrico") {
            return ElectricCostStrategy(electricityPriceProvider, priceCache)
        }

        val fuelType = FuelType.fromEnergyString(energia)
            ?: throw InvalidVehicleForCostException()

        return FuelCostStrategy(fuelType, fuelPriceProvider, priceCache)
    }

    /**
     * HU-15: Calcular el coste en calorías (kcal) de una ruta a pie o en bicicleta.
     */
    fun calculateCaloriesRouteCost(
        route: RouteSummary?,
        mobility: String? = null,
        weightKg: Double = DEFAULT_WEIGHT_KG
    ): RouteCost {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException()
        }

        if (route == null) {
            throw RouteNotCalculatedException()
        }

        if (!route.distanciaKm.isFinite() || route.distanciaKm <= 0.0) {
            throw InvalidRouteDistanceException()
        }

        if (!weightKg.isFinite() || weightKg <= 0.0) {
            throw InvalidBodyWeightException()
        }

        val rawMobility = mobility ?: route.vehiculo?.tipo
            ?: throw InvalidMobilityForCaloriesException()
        val mode = MobilityMode.fromString(rawMobility)
            ?: throw InvalidMobilityForCaloriesException()

        val strategy = when (mode) {
            MobilityMode.A_PIE -> WalkingCaloriesStrategy(weightKg)
            MobilityMode.BICICLETA -> CyclingCaloriesStrategy(weightKg)
            MobilityMode.COCHE -> throw InvalidMobilityForCaloriesException()
        }
        return strategy.calculate(route.distanciaKm)
    }

    companion object {
        const val DEFAULT_WEIGHT_KG = 70.0
    }
}


