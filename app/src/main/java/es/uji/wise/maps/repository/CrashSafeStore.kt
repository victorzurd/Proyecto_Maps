package es.uji.wise.maps.repository

import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.UserStateSnapshot

/**
 * Puerto de persistencia síncrona a prueba de cierres abruptos (HU-24).
 */
interface CrashSafeStore {
    fun loadConfirmedState(userEmail: String): UserStateSnapshot?
    fun commitConfirmedState(userEmail: String, snapshot: UserStateSnapshot)
    fun beginOperation(userEmail: String, operationName: String)
    fun clearIncompleteOperation(userEmail: String)
    fun hasIncompleteOperation(userEmail: String): Boolean
    fun deleteUserState(userEmail: String): Deletion
    fun loadUsers(): List<User>?
    fun commitUsers(users: List<User>)
}

/**
 * Implementación en memoria de [CrashSafeStore] para pruebas de aceptación y entorno JVM.
 */
class InMemoryCrashSafeStore : CrashSafeStore {
    override fun loadConfirmedState(userEmail: String): UserStateSnapshot? {
        TODO("HU-24 RED phase")
    }

    override fun commitConfirmedState(userEmail: String, snapshot: UserStateSnapshot) {
        TODO("HU-24 RED phase")
    }

    override fun beginOperation(userEmail: String, operationName: String) {
        TODO("HU-24 RED phase")
    }

    override fun clearIncompleteOperation(userEmail: String) {
        TODO("HU-24 RED phase")
    }

    override fun hasIncompleteOperation(userEmail: String): Boolean {
        TODO("HU-24 RED phase")
    }

    override fun deleteUserState(userEmail: String): Deletion {
        TODO("HU-24 RED phase")
    }

    override fun loadUsers(): List<User>? {
        TODO("HU-24 RED phase")
    }

    override fun commitUsers(users: List<User>) {
        TODO("HU-24 RED phase")
    }
}
