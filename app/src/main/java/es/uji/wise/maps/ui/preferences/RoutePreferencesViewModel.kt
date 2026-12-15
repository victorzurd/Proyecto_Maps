package es.uji.wise.maps.ui.preferences

import androidx.lifecycle.ViewModel
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.service.RoutePreferencesService
import es.uji.wise.maps.service.VehicleService
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.components.StatusBanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RoutePreferencesUiState(
    val selected: RouteType? = null,
    val defaultMobility: String? = null,
    val vehicles: List<Vehicle> = emptyList(),
    val banner: StatusBanner? = null
)

class RoutePreferencesViewModel(
    private val service: RoutePreferencesService,
    private val vehicleService: VehicleService? = null
) : ViewModel() {
    private val _uiState = MutableStateFlow(RoutePreferencesUiState())
    val uiState = _uiState.asStateFlow()

    fun refresh() {
        try {
            val selectedRouteType = service.getDefaultRouteType()
            val defaultMobility = vehicleService?.getDefaultMobility()
            val vehicles = vehicleService?.getVehicles().orEmpty()
            _uiState.value = RoutePreferencesUiState(
                selected = selectedRouteType,
                defaultMobility = defaultMobility,
                vehicles = vehicles
            )
        } catch (error: RuntimeException) {
            _uiState.value = RoutePreferencesUiState(banner = errorBanner(error))
        }
    }

    fun select(routeType: RouteType) {
        if (routeType == _uiState.value.selected) return
        try {
            service.setDefaultRouteType(routeType.value)
            _uiState.update {
                it.copy(
                    selected = routeType,
                    banner = StatusBanner("Preferencia guardada.", BannerKind.SUCCESS)
                )
            }
        } catch (error: RuntimeException) {
            _uiState.update { it.copy(banner = errorBanner(error)) }
        }
    }

    fun selectDefaultMobility(mobility: String) {
        val currentVehicleService = vehicleService ?: return
        if (_uiState.value.defaultMobility.equals(mobility, ignoreCase = true)) return
        try {
            val saved = currentVehicleService.setDefaultMobility(mobility)
            _uiState.update {
                it.copy(
                    defaultMobility = saved,
                    banner = StatusBanner("Transporte por defecto guardado: $saved.", BannerKind.SUCCESS)
                )
            }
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
