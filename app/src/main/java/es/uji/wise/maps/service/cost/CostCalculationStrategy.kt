package es.uji.wise.maps.service.cost

import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.model.InvalidVehicleForCostException
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.service.pricing.ElectricityPriceProvider
import es.uji.wise.maps.service.pricing.EnergyPriceCache
import es.uji.wise.maps.service.pricing.FuelPriceProvider
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Patrón Strategy para calcular el coste de una ruta según el modo/energía del vehículo.
 * Preparado también para extenderse con estrategias de calorías en HU-15.
 */
interface CostCalculationStrategy {
    fun calculate(distanciaKm: Double, vehicle: Vehicle): RouteCost
}

/**
 * Estrategia de coste para vehículos de combustión:
 * Coste (€) = (distancia_km / 100) * consumo_medio (l/100 km) * precio_carburante (€/l)
 */
class FuelCostStrategy(
    private val fuelType: FuelType,
    private val fuelPriceProvider: FuelPriceProvider,
    private val priceCache: EnergyPriceCache = EnergyPriceCache.instance
) : CostCalculationStrategy {

    override fun calculate(distanciaKm: Double, vehicle: Vehicle): RouteCost {
        val consumo = vehicle.consumoMedio
            ?.takeIf { it > 0.0 }
            ?: throw InvalidVehicleForCostException()

        val priceEurPerLiter = priceCache.getOrFetchFuelPrice(fuelType) {
            fuelPriceProvider.getAverageFuelPriceEurPerLiter(fuelType)
        }

        val rawCost = (distanciaKm / 100.0) * consumo * priceEurPerLiter
        return RouteCost(
            valor = roundToTwoDecimals(rawCost),
            unidad = CostUnit.EUROS,
            precioUnitarioAplicado = priceEurPerLiter,
            etiquetaUnidadPrecio = "€/l (${fuelType.label})"
        )
    }
}

/**
 * Estrategia de coste para vehículos eléctricos:
 * Coste (€) = (distancia_km / 100) * consumo_medio (kWh/100 km) * precio_elec (€/MWh) / 1000
 */
class ElectricCostStrategy(
    private val electricityPriceProvider: ElectricityPriceProvider,
    private val priceCache: EnergyPriceCache = EnergyPriceCache.instance
) : CostCalculationStrategy {

    override fun calculate(distanciaKm: Double, vehicle: Vehicle): RouteCost {
        val consumo = vehicle.consumoMedio
            ?.takeIf { it > 0.0 }
            ?: throw InvalidVehicleForCostException()

        val priceEurPerMWh = priceCache.getOrFetchElectricityPrice {
            electricityPriceProvider.getAverageElectricityPriceEurPerMWh()
        }

        val rawCost = (distanciaKm / 100.0) * consumo * (priceEurPerMWh / 1000.0)
        return RouteCost(
            valor = roundToTwoDecimals(rawCost),
            unidad = CostUnit.EUROS,
            precioUnitarioAplicado = priceEurPerMWh,
            etiquetaUnidadPrecio = "€/MWh (PVPC)"
        )
    }
}

private fun roundToTwoDecimals(value: Double): Double =
    BigDecimal.valueOf(value)
        .setScale(2, RoundingMode.HALF_UP)
        .toDouble()
