package es.uji.wise.maps.service

import android.content.Context
import es.uji.wise.maps.model.Session

/** Persiste únicamente el estado de sesión del prototipo en preferencias privadas. */
class AndroidSessionStore(context: Context) : AccountSessionStore {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    override fun load(): Session? {
        val email = preferences.getString(KEY_EMAIL, null) ?: return null
        return Session(email = email, autenticado = true)
    }

    override fun save(session: Session?) {
        preferences.edit().apply {
            if (session?.autenticado == true) {
                putString(KEY_EMAIL, session.email)
            } else {
                remove(KEY_EMAIL)
            }
        }.commit()
    }

    val demoAccountDeleted: Boolean
        get() = preferences.getBoolean(KEY_DEMO_DELETED, false)

    override fun clearDeletedAccount(email: String) {
        val previous = demoAccountDeleted
        val editor = preferences.edit().remove(KEY_EMAIL)
        if (email.equals("juan@example.com", ignoreCase = true)) {
            editor.putBoolean(KEY_DEMO_DELETED, true)
        }
        // commit puede cambiar la copia en memoria incluso si falla la escritura a disco.
        if (!editor.commit()) {
            preferences.edit().putString(KEY_EMAIL, email).putBoolean(KEY_DEMO_DELETED, previous).commit()
            error("No se pudo borrar la sesión")
        }
    }

    private companion object {
        const val KEY_DEMO_DELETED = "demo_account_deleted"
        const val PREFERENCES_NAME = "wise_maps_session"
        const val KEY_EMAIL = "authenticated_email"
    }
}
