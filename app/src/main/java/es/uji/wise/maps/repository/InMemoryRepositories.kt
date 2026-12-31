package es.uji.wise.maps.repository

import es.uji.wise.maps.model.DuplicateRouteException
import es.uji.wise.maps.model.DuplicateVehicleException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.normalizedPlaceName
import es.uji.wise.maps.model.normalizedVehicleName

class InMemoryUserRepository(initialUsers: List<User> = emptyList()) : UserRepository {
    private val users = initialUsers.toMutableList()
    override fun deleteByEmail(userEmail: String): Deletion {
        val index = users.indexOfFirst { it.email.equals(userEmail, ignoreCase = true) }
        val user = if (index >= 0) users.removeAt(index) else null
        return Deletion { if (user != null) users.add(index, user) }
    }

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
    override fun deleteAllByUser(userEmail: String): Deletion {
        val places = placesByUser.remove(userEmail)
        return Deletion { synchronized(this) { if (places != null) placesByUser[userEmail] = places } }
    }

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

    @Synchronized
    override fun updateFavorite(userEmail: String, nombre: String, favorito: Boolean): Boolean {
        val places = placesByUser[userEmail] ?: return false
        val normalizedName = nombre.normalizedPlaceName()
        val index = places.indexOfFirst { it.nombre.normalizedPlaceName() == normalizedName }
        if (index == -1) return false

        places[index] = places[index].copy(favorito = favorito)
        return true
    }
}

class InMemoryVehicleRepository(
    initialVehicles: Map<String, List<Vehicle>> = emptyMap(),
    initialDefaultMobility: Map<String, String> = emptyMap()
) : VehicleRepository {
    private val vehiclesByUser = initialVehicles.mapValues { it.value.toMutableList() }.toMutableMap()
    private val defaultMobilityByUser = initialDefaultMobility.toMutableMap()

    @Synchronized
    override fun deleteAllByUser(userEmail: String): Deletion {
        val vehicles = vehiclesByUser.remove(userEmail)
        val mobility = defaultMobilityByUser.remove(userEmail)
        return Deletion {
            synchronized(this) {
                if (vehicles != null) vehiclesByUser[userEmail] = vehicles
                if (mobility != null) defaultMobilityByUser[userEmail] = mobility
            }
        }
    }

    @Synchronized
    override fun findAllByUser(userEmail: String): List<Vehicle> =
        vehiclesByUser[userEmail]?.toList() ?: emptyList()

    @Synchronized
    override fun save(userEmail: String, vehicle: Vehicle) {
        val list = vehiclesByUser.getOrPut(userEmail) { mutableListOf() }
        val name = vehicle.nombre.normalizedVehicleName()
        if (list.any { it.nombre.normalizedVehicleName() == name }) {
            throw DuplicateVehicleException()
        }
        list.add(vehicle)
    }

    @Synchronized
    override fun update(userEmail: String, current: Vehicle, updated: Vehicle): Boolean {
        val vehicles = vehiclesByUser[userEmail] ?: return false
        val index = vehicles.indexOf(current)
        if (index == -1) return false

        val newName = updated.nombre.normalizedVehicleName()
        val conflict = vehicles.withIndex().any { (position, vehicle) ->
            position != index && vehicle.nombre.normalizedVehicleName() == newName
        }
        if (conflict) throw DuplicateVehicleException()

        vehicles[index] = updated
        val defaultMobility = defaultMobilityByUser[userEmail]?.normalizedVehicleName()
        if (defaultMobility == current.nombre.normalizedVehicleName()) {
            defaultMobilityByUser[userEmail] = updated.nombre
        }
        return true
    }

    @Synchronized
    override fun findDefaultMobility(userEmail: String): String? = defaultMobilityByUser[userEmail]

    @Synchronized
    override fun saveDefaultMobility(userEmail: String, mobility: String) {
        defaultMobilityByUser[userEmail] = mobility
    }

    @Synchronized
    override fun deleteByName(userEmail: String, nombre: String): Boolean {
        val vehicles = vehiclesByUser[userEmail] ?: return false
        val normalizedTarget = nombre.normalizedVehicleName()
        val index = vehicles.indexOfFirst { it.nombre.normalizedVehicleName() == normalizedTarget }
        if (index == -1) return false

        val deletedVehicle = vehicles.removeAt(index)
        val defaultMobility = defaultMobilityByUser[userEmail]?.normalizedVehicleName()
        if (defaultMobility == deletedVehicle.nombre.normalizedVehicleName()) {
            defaultMobilityByUser.remove(userEmail)
        }
        return true
    }

    @Synchronized
    override fun updateFavorite(userEmail: String, nombre: String, favorito: Boolean): Boolean {
        val vehicles = vehiclesByUser[userEmail] ?: return false
        val normalizedTarget = nombre.normalizedVehicleName()
        val index = vehicles.indexOfFirst { it.nombre.normalizedVehicleName() == normalizedTarget }
        if (index == -1) return false

        vehicles[index] = vehicles[index].copy(favorito = favorito)
        return true
    }
}

class InMemoryRouteRepository(
    initialRoutes: Map<String, List<Route>> = emptyMap()
) : RouteRepository {
    private val routesByUser = initialRoutes.mapValues { it.value.toMutableList() }.toMutableMap()

    @Synchronized
    override fun deleteAllByUser(userEmail: String): Deletion {
        val routes = routesByUser.remove(userEmail)
        return Deletion { synchronized(this) { if (routes != null) routesByUser[userEmail] = routes } }
    }

    @Synchronized
    override fun findAllByUser(userEmail: String): List<Route> =
        routesByUser[userEmail]?.toList() ?: emptyList()

    @Synchronized
    override fun save(userEmail: String, route: Route) {
        val list = routesByUser.getOrPut(userEmail) { mutableListOf() }
        val key = route.savedKey()
        if (list.any { it.savedKey() == key }) {
            throw DuplicateRouteException()
        }
        list.add(route)
    }

    @Synchronized
    override fun deleteByKey(userEmail: String, key: SavedRouteKey): Boolean {
        val routes = routesByUser[userEmail] ?: return false
        val normalizedKey = key.normalized()
        val index = routes.indexOfFirst { it.savedKey() == normalizedKey }
        if (index == -1) return false

        routes.removeAt(index)
        return true
    }

    @Synchronized
    override fun updateFavorite(userEmail: String, key: SavedRouteKey, favorito: Boolean): Boolean {
        val routes = routesByUser[userEmail] ?: return false
        val normalized = key.normalized()
        val index = routes.indexOfFirst { it.savedKey() == normalized }
        if (index == -1) return false

        routes[index] = routes[index].copy(favorito = favorito)
        return true
    }
}

