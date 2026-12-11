package es.uji.wise.maps.repository

import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.normalizedPlaceName

class InMemoryUserRepository(initialUsers: List<User> = emptyList()) : UserRepository {
    private val users = initialUsers.toMutableList()
    override fun findAll(): List<User> = users.toList()
    override fun findByEmail(email: String): User? =
        users.find { it.email.equals(email, ignoreCase = true) }
    override fun save(user: User) {
        users.add(user)
    }
}

class InMemoryPlaceRepository(
    initialPlaces: Map<String, List<PlaceOfInterest>> = emptyMap()
) : PlaceRepository {
    private val placesByUser = initialPlaces.mapValues { it.value.toMutableList() }.toMutableMap()

    @Synchronized
    override fun findAllByUser(userEmail: String): List<PlaceOfInterest> =
        placesByUser[userEmail]?.toList() ?: emptyList()

    @Synchronized
    override fun save(userEmail: String, place: PlaceOfInterest) {
        val list = placesByUser.getOrPut(userEmail) { mutableListOf() }
        list.add(place)
    }

    @Synchronized
    override fun deleteByName(userEmail: String, nombre: String): Boolean {
        val places = placesByUser[userEmail] ?: return false
        val normalizedName = nombre.normalizedPlaceName()
        val index = places.indexOfFirst { it.nombre.normalizedPlaceName() == normalizedName }
        if (index == -1) return false

        places.removeAt(index)
        return true
    }
}

class InMemoryVehicleRepository(
    initialVehicles: Map<String, List<Vehicle>> = emptyMap(),
    initialDefaultMobility: Map<String, String> = emptyMap()
) : VehicleRepository {
    private val vehiclesByUser = initialVehicles.mapValues { it.value.toMutableList() }.toMutableMap()
    private val defaultMobilityByUser = initialDefaultMobility.toMutableMap()

    override fun findAllByUser(userEmail: String): List<Vehicle> =
        vehiclesByUser[userEmail]?.toList() ?: emptyList()
    override fun save(userEmail: String, vehicle: Vehicle) {
        val list = vehiclesByUser.getOrPut(userEmail) { mutableListOf() }
        list.add(vehicle)
    }

    override fun update(userEmail: String, current: Vehicle, updated: Vehicle): Boolean =
        TODO("HU-11")

    override fun findDefaultMobility(userEmail: String): String? = defaultMobilityByUser[userEmail]
}

