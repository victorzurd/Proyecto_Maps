package es.uji.wise.maps.repository

import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.UserStateSnapshot
import java.util.Locale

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
    private val confirmedByUser = mutableMapOf<String, UserStateSnapshot>()
    private val pendingOperationByUser = mutableMapOf<String, String>()
    private var usersSnapshot: List<User>? = null

    @Synchronized
    override fun loadConfirmedState(userEmail: String): UserStateSnapshot? =
        confirmedByUser[normalize(userEmail)]?.let(::copySnapshot)

    @Synchronized
    override fun commitConfirmedState(userEmail: String, snapshot: UserStateSnapshot) {
        val key = normalize(userEmail)
        confirmedByUser[key] = copySnapshot(snapshot)
        pendingOperationByUser.remove(key)
    }

    @Synchronized
    override fun beginOperation(userEmail: String, operationName: String) {
        pendingOperationByUser[normalize(userEmail)] = operationName
    }

    @Synchronized
    override fun clearIncompleteOperation(userEmail: String) {
        pendingOperationByUser.remove(normalize(userEmail))
    }

    @Synchronized
    override fun hasIncompleteOperation(userEmail: String): Boolean =
        pendingOperationByUser.containsKey(normalize(userEmail))

    @Synchronized
    override fun deleteUserState(userEmail: String): Deletion {
        val key = normalize(userEmail)
        val previousState = confirmedByUser.remove(key)
        val previousOp = pendingOperationByUser.remove(key)
        return Deletion {
            synchronized(this) {
                if (previousState != null) confirmedByUser[key] = previousState
                if (previousOp != null) pendingOperationByUser[key] = previousOp
            }
        }
    }

    @Synchronized
    override fun loadUsers(): List<User>? = usersSnapshot?.toList()

    @Synchronized
    override fun commitUsers(users: List<User>) {
        usersSnapshot = users.toList()
    }

    private fun normalize(email: String): String = email.trim().lowercase(Locale.ROOT)

    private fun copySnapshot(snapshot: UserStateSnapshot): UserStateSnapshot = snapshot.copy(
        lugares = snapshot.lugares.toList(),
        vehiculos = snapshot.vehiculos.toList(),
        rutasGuardadas = snapshot.rutasGuardadas.map { it.copy(trayecto = it.trayecto.toList()) }
    )
}
