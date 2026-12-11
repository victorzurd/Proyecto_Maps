package es.uji.wise.maps.repository

import es.uji.wise.maps.model.Vehicle

interface VehicleRepository {
    fun findAllByUser(userEmail: String): List<Vehicle>
    fun save(userEmail: String, vehicle: Vehicle)
    fun update(userEmail: String, current: Vehicle, updated: Vehicle): Boolean
    fun findDefaultMobility(userEmail: String): String?
}
