package es.uji.wise.maps.repository

import es.uji.wise.maps.model.AppState

interface AppStateRepository {
    fun load(userEmail: String): AppState?
    fun save(userEmail: String, state: AppState)
    fun delete(userEmail: String): Deletion = Deletion {}
}
