package es.uji.wise.maps.service

import es.uji.wise.maps.model.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface SessionStore {
    fun load(): Session?
    fun save(session: Session?)
}

class SessionManager(
    initialSession: Session? = null,
    private val sessionStore: SessionStore? = null
) {
    private val _sessionState = MutableStateFlow(initialSession ?: sessionStore?.load())
    val sessionState: StateFlow<Session?> = _sessionState.asStateFlow()

    var sesionActiva: Session?
        get() = _sessionState.value
        set(value) {
            _sessionState.value = value
            sessionStore?.save(value)
        }
}
