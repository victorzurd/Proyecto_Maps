package es.uji.wise.maps.repository

import es.uji.wise.maps.model.PlaceOfInterest

interface PlaceRepository {
    fun deleteAllByUser(userEmail: String): Deletion
    fun findAllByUser(userEmail: String): List<PlaceOfInterest>
    fun save(userEmail: String, place: PlaceOfInterest)
    fun deleteByName(userEmail: String, nombre: String): Boolean
    fun updateFavorite(userEmail: String, nombre: String, favorito: Boolean): Boolean
}

