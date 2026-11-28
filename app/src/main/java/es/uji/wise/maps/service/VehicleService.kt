package es.uji.wise.maps.service

import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.VehicleRepository

class VehicleService(
    private val vehicleRepository: VehicleRepository,
    private val sessionManager: SessionManager
) {
    /**
     * HU-09: Dar de alta un vehículo
     */
    fun addVehicle(
        nombre: String,
        tipo: String,
        tipoEnergia: String? = null,
        consumoMedio: Double? = null
    ): Vehicle {
        throw NotImplementedError("Not implemented")
    }
}
