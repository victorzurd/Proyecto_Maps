package es.uji.wise.maps.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import es.uji.wise.maps.model.PersistenceCommitException
import es.uji.wise.maps.model.User
import es.uji.wise.maps.model.UserStateSnapshot
import java.util.Locale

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

    private val gson = Gson()
    private val userListType = object : TypeToken<List<User>>() {}.type

    @Synchronized
    override fun loadConfirmedState(userEmail: String): UserStateSnapshot? {
        val json = preferences.getString(stateKey(userEmail), null) ?: return null
        return try {
            gson.fromJson(json, UserStateSnapshot::class.java)
        } catch (_: JsonParseException) {
            null
        }
    }

    @Synchronized
    override fun commitConfirmedState(userEmail: String, snapshot: UserStateSnapshot) {
        val committed = preferences.edit()
            .putString(stateKey(userEmail), gson.toJson(snapshot))
            .remove(pendingOpKey(userEmail))
            .commit()
        if (!committed) {
            throw PersistenceCommitException("No se pudo confirmar el estado del usuario")
        }
    }

    @Synchronized
    override fun beginOperation(userEmail: String, operationName: String) {
        val committed = preferences.edit()
            .putString(pendingOpKey(userEmail), operationName)
            .commit()
        if (!committed) {
            throw PersistenceCommitException("No se pudo registrar el inicio de la operación")
        }
    }

    @Synchronized
    override fun clearIncompleteOperation(userEmail: String) {
        val committed = preferences.edit()
            .remove(pendingOpKey(userEmail))
            .commit()
        if (!committed) {
            throw PersistenceCommitException("No se pudo limpiar el marcador de operación")
        }
    }

    @Synchronized
    override fun hasIncompleteOperation(userEmail: String): Boolean =
        preferences.getString(pendingOpKey(userEmail), null) != null

    @Synchronized
    override fun deleteUserState(userEmail: String): Deletion {
        val stateK = stateKey(userEmail)
        val opK = pendingOpKey(userEmail)
        val previousState = preferences.getString(stateK, null)
        val previousOp = preferences.getString(opK, null)

        val committed = preferences.edit()
            .remove(stateK)
            .remove(opK)
            .commit()
        if (!committed) {
            throw PersistenceCommitException("No se pudo eliminar el estado persistido del usuario")
        }
        return Deletion {
            synchronized(this) {
                val editor = preferences.edit()
                if (previousState != null) editor.putString(stateK, previousState) else editor.remove(stateK)
                if (previousOp != null) editor.putString(opK, previousOp) else editor.remove(opK)
                if (!editor.commit()) {
                    throw PersistenceCommitException("No se pudo restaurar el estado persistido del usuario")
                }
            }
        }
    }

    @Synchronized
    override fun loadUsers(): List<User>? {
        val json = preferences.getString(KEY_USERS, null) ?: return null
        return try {
            gson.fromJson(json, userListType)
        } catch (_: JsonParseException) {
            null
        }
    }

    @Synchronized
    override fun commitUsers(users: List<User>) {
        val committed = preferences.edit()
            .putString(KEY_USERS, gson.toJson(users))
            .commit()
        if (!committed) {
            throw PersistenceCommitException("No se pudo confirmar el listado de usuarios")
        }
    }

    private fun stateKey(email: String): String = "state_${normalize(email)}"
    private fun pendingOpKey(email: String): String = "pending_op_${normalize(email)}"
    private fun normalize(email: String): String = email.trim().lowercase(Locale.ROOT)

    private companion object {
        const val PREFS_NAME = "wise_maps_crash_safe_store"
        const val KEY_USERS = "registered_users"
    }
}
