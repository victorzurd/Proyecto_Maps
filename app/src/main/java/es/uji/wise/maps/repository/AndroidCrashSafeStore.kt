package es.uji.wise.maps.repository

import android.content.Context
import android.content.SharedPreferences
import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.UserStateSnapshot

/**
 * Adaptador Android de [CrashSafeStore] respaldado por SharedPreferences con escritura
 * síncrona mediante `commit()` para sobrevivir a cierres forzados o cortes de energía (HU-24).
 */
class AndroidCrashSafeStore(
    private val preferences: SharedPreferences
) : CrashSafeStore {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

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

    private companion object {
        const val PREFS_NAME = "wise_maps_crash_safe_store"
    }
}
