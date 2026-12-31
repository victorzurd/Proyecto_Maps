package es.uji.wise.maps.repository

import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.JsonParseException
import es.uji.wise.maps.model.AppState

class AndroidAppStateRepository(private val preferences: SharedPreferences) : AppStateRepository {
    private val gson = Gson()

    override fun load(userEmail: String): AppState? {
        val json = preferences.getString(userEmail, null) ?: return null
        return try {
            gson.fromJson(json, AppState::class.java)
        } catch (_: JsonParseException) {
            null
        }
    }

    override fun save(userEmail: String, state: AppState) {
        preferences.edit().putString(userEmail, gson.toJson(state)).apply()
    }
}
