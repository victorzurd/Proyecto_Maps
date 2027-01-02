package es.uji.wise.maps.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uji.wise.maps.model.AccountDeletionCancelledException
import es.uji.wise.maps.service.AccountDeletionService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.repository.UserRepository
import es.uji.wise.maps.service.AuthService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.components.StatusBanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AuthMode {
    LOGIN,
    REGISTER
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val nombre: String = "",
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val acceptsTerms: Boolean = false,
    val activeSession: Session? = null,
    val activeUserName: String? = null,
    val deletingAccount: Boolean = false,
    val banner: StatusBanner? = null
) {
    val isEmailValid: Boolean
        get() = EMAIL_REGEX.matches(email)

    val passwordStrengthScore: Int
        get() = listOf(
            password.length >= 6,
            password.length >= 8 && password.any(Char::isDigit),
            password.any(Char::isUpperCase) && password.any(Char::isLowerCase),
            password.any { !it.isLetterOrDigit() }
        ).count { it }

    private companion object {
        val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }
}

/**
 * ViewModel MVVM (Unidirectional Data Flow) para HU-01 (Registro) y
 * HU-02 (Inicio de sesión).
 */
class AuthViewModel(
    private val authService: AuthService,
    private val userRepository: UserRepository,
    private val sessionManager: SessionManager,
    private val accountDeletionService: AccountDeletionService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(
            activeSession = sessionManager.sesionActiva,
            activeUserName = sessionManager.sesionActiva?.let { session ->
                userRepository.findByEmail(session.email)?.nombre
            }
        )
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun selectMode(mode: AuthMode) {
        _uiState.update { it.copy(mode = mode, banner = null) }
    }

    fun onNombreChange(value: String) {
        _uiState.update { it.copy(nombre = value) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onTermsAcceptanceChange(accepted: Boolean) {
        _uiState.update { it.copy(acceptsTerms = accepted) }
    }

    fun showTermsInfo() {
        _uiState.update {
            it.copy(
                banner = StatusBanner(
                    message = "Wise Maps almacena tu cuenta, lugares, vehículos y rutas únicamente de forma local en este dispositivo. Puedes eliminar tu cuenta y tus datos en cualquier momento desde Perfil.",
                    kind = BannerKind.INFO
                )
            )
        }
    }

    fun requestPasswordRecovery() {
        _uiState.update {
            it.copy(
                banner = StatusBanner(
                    message = "Para recuperar tu contraseña, contacta con el administrador.",
                    kind = BannerKind.INFO
                )
            )
        }
    }

    fun fillDemoAccount() {
        _uiState.update { current ->
            current.copy(
                nombre = if (current.mode == AuthMode.REGISTER) "María García" else current.nombre,
                email = if (current.mode == AuthMode.REGISTER) "maria@example.com" else "juan@example.com",
                password = if (current.mode == AuthMode.REGISTER) "Segura123" else "Pass1234",
                banner = null
            )
        }
    }

    fun submit() {
        when (_uiState.value.mode) {
            AuthMode.REGISTER -> register()
            AuthMode.LOGIN -> login()
        }
    }

    private fun register() {
        val state = _uiState.value
        if (!state.acceptsTerms) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = "Debes aceptar las Condiciones de Servicio para crear la cuenta.",
                        kind = BannerKind.ERROR
                    )
                )
            }
            return
        }
        try {
            val user = authService.register(
                nombre = state.nombre,
                email = state.email,
                password = state.password
            )
            _uiState.update {
                it.copy(
                    mode = AuthMode.LOGIN,
                    email = user.email,
                    password = "",
                    banner = StatusBanner(
                        message = "Cuenta creada para ${user.nombre} (${user.email}). Ahora puedes iniciar sesión.",
                        kind = BannerKind.SUCCESS
                    )
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo completar el registro.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    private fun login() {
        val state = _uiState.value
        try {
            val session = authService.login(
                email = state.email,
                password = state.password
            )
            val resolvedName = userRepository.findByEmail(session.email)?.nombre
            _uiState.update {
                it.copy(
                    activeSession = session,
                    activeUserName = resolvedName,
                    password = "",
                    banner = StatusBanner(
                        message = "Sesión iniciada como ${resolvedName ?: session.email}.",
                        kind = BannerKind.SUCCESS
                    )
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo iniciar sesión.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    fun deleteAccount(confirmed: Boolean) {
        val state = _uiState.value
        if (state.deletingAccount || state.activeSession == null) return
        _uiState.value = state.copy(deletingAccount = true, banner = null)
        viewModelScope.launch(ioDispatcher) {
            try {
                accountDeletionService.deleteAccount(confirmed)
                _uiState.value = AuthUiState(
                    banner = StatusBanner("Cuenta eliminada correctamente.", BannerKind.SUCCESS)
                )
            } catch (cancelled: AccountDeletionCancelledException) {
                _uiState.value = state.copy(
                    banner = StatusBanner(requireNotNull(cancelled.message), BannerKind.INFO)
                )
            } catch (failure: RuntimeException) {
                _uiState.value = state.copy(
                    banner = StatusBanner(failure.message ?: "No se pudo eliminar la cuenta.", BannerKind.ERROR)
                )
            }
        }
    }

    fun logout() {
        if (_uiState.value.deletingAccount) return
        try {
            authService.logout()
            _uiState.update {
                it.copy(
                    activeSession = null,
                    activeUserName = null,
                    banner = StatusBanner(
                        message = "Sesión cerrada correctamente.",
                        kind = BannerKind.SUCCESS
                    )
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo cerrar la sesión.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }
}
