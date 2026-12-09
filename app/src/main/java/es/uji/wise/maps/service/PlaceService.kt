package es.uji.wise.maps.service

import es.uji.wise.maps.model.DuplicatePlaceException
import es.uji.wise.maps.model.GeocodingUnavailableException
import es.uji.wise.maps.model.InvalidCoordinatesException
import es.uji.wise.maps.model.PlaceNotFoundException
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.ToponymNotFoundException
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.normalizedPlaceName
import es.uji.wise.maps.repository.PlaceRepository

class PlaceService(
    private val placeRepository: PlaceRepository,
    private val sessionManager: SessionManager,
    private val mapProvider: MapProvider = MapProvider { throw GeocodingUnavailableException() }
) {
    /**
     * HU-05: Alta de lugar de intes por coordenadas
     */
    fun addPlaceByCoordinates(nombre: String, latitud: Double, longitud: Double): PlaceOfInterest {
        val userEmail = authenticatedEmail()
        if (latitud !in -90.0..90.0 || longitud !in -180.0..180.0) {
            throw InvalidCoordinatesException()
        }

        val places = placeRepository.findAllByUser(userEmail)
        val normalizedName = nombre.normalizedPlaceName()
        if (places.any { it.nombre.normalizedPlaceName() == normalizedName }) {
            throw DuplicatePlaceException()
        }

        val place = PlaceOfInterest(
            nombre = nombre,
            latitud = latitud,
            longitud = longitud,
            favorito = false,
            ordenAlta = (places.maxOfOrNull { it.ordenAlta } ?: 0) + 1
        )
        placeRepository.save(userEmail, place)
        return place
    }

    /** HU-06: resuelve un topónimo y guarda el primer resultado. */
    suspend fun addPlaceByToponym(toponimo: String): PlaceOfInterest {
        val resolved = resolveToponym(toponimo)
        return addPlaceByCoordinates(resolved.nombre, resolved.latitud, resolved.longitud)
    }

    suspend fun resolveToponym(toponimo: String): PlaceOfInterest {
        val session = sessionManager.sesionActiva
        if (session?.autenticado != true) throw UnauthorizedActionException()
        if (toponimo.isBlank()) throw ToponymNotFoundException()

        val coordinates = mapProvider.geocode(toponimo.trim()).firstOrNull()
        if (sessionManager.sesionActiva !== session) throw UnauthorizedActionException()
        if (coordinates == null) throw ToponymNotFoundException()

        return PlaceOfInterest(
            nombre = toponimo,
            latitud = coordinates.latitude,
            longitud = coordinates.longitude
        )
    }

    /**
     * HU-07: Consulta de la lista de lugares de inter├®s
     */
    fun getPlaces(): List<PlaceOfInterest> {
        return placeRepository.findAllByUser(authenticatedEmail())
            .sortedWith(
                compareByDescending<PlaceOfInterest> { it.favorito }
                    .thenBy { it.ordenAlta }
            )
    }

    fun deletePlace(nombre: String) {
        val userEmail = authenticatedEmail()
        if (!placeRepository.deleteByName(userEmail, nombre)) {
            throw PlaceNotFoundException()
        }
    }

    private fun authenticatedEmail(): String {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) throw UnauthorizedActionException()
        return session.email
    }
}
