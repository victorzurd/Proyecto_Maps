package es.uji.wise.maps.ui.preferences

import androidx.lifecycle.ViewModel
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.service.RoutePreferencesService
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.components.StatusBanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RoutePreferencesUiState(
    val selected: RouteType? = null,
    val banner: StatusBanner? = null
)

class RoutePreferencesViewModel(
    private val service: RoutePreferencesService
) : ViewModel() {
    private val _uiState = MutableStateFlow(RoutePreferencesUiState())
    val uiState = _uiState.asStateFlow()

    fun refresh() {
        try {
            _uiState.value = RoutePreferencesUiState(selected = service.getDefaultRouteType())
        } catch (error: RuntimeException) {
            _uiState.value = RoutePreferencesUiState(banner = errorBanner(error))
        }
    }

    fun select(routeType: RouteType) {
        if (routeType == _uiState.value.selected) return
        try {
            service.setDefaultRouteType(routeType.value)
            _uiState.value = RoutePreferencesUiState(
                selected = routeType,
                banner = StatusBanner("Preferencia guardada.", BannerKind.SUCCESS)
            )
        } catch (error: RuntimeException) {
            _uiState.update { it.copy(banner = errorBanner(error)) }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    private fun errorBanner(error: RuntimeException) =
        StatusBanner(error.message ?: "No se pudo actualizar la preferencia.", BannerKind.ERROR)
}
