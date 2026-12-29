package es.uji.wise.maps.repository

import es.uji.wise.maps.model.Vehicle

interface VehicleRepository {
    fun deleteAllByUser(userEmail: String): Deletion
    fun findAllByUser(userEmail: String): List<Vehicle>
    fun save(userEmail: String, vehicle: Vehicle)

    /** Replaces the expected vehicle and updates its default-mobility reference in one operation. */
    fun update(userEmail: String, current: Vehicle, updated: Vehicle): Boolean

    fun findDefaultMobility(userEmail: String): String?
    fun saveDefaultMobility(userEmail: String, mobility: String)

    /** HU-12: Deletes a vehicle by user and vehicle name. */
    fun deleteByName(userEmail: String, nombre: String): Boolean
}
