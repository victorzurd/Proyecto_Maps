package es.uji.wise.maps.ui.vehicles

import androidx.lifecycle.ViewModel
import es.uji.wise.maps.model.DuplicateVehicleException
import es.uji.wise.maps.model.InvalidConsumptionException
import es.uji.wise.maps.model.InvalidVehicleTypeException
import es.uji.wise.maps.model.ReservedVehicleNameException
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.components.StatusBanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VehicleEditDraft(
    val vehicle: Vehicle,
    val name: String,
    val energy: String?,
    val consumption: String
)

data class VehiclesUiState(
    val vehicles: List<Vehicle> = emptyList(),
    val nameInput: String = "",
    val tipoInput: String = "coche",
    val tipoEnergiaInput: String = "combustible",
    val consumoInput: String = "6.5",
    val banner: StatusBanner? = null,
    val editDraft: VehicleEditDraft? = null
)

class VehiclesViewModel(
    private val vehicleService: VehicleService,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(VehiclesUiState())
    val uiState: StateFlow<VehiclesUiState> = _uiState.asStateFlow()

    fun startEditing(vehicle: Vehicle): Unit = TODO("HU-11")

    fun changeEditDraft(draft: VehicleEditDraft): Unit = TODO("HU-11")

    fun cancelEditing(): Unit = TODO("HU-11")

    fun saveEdit(): Unit = TODO("HU-11")

    fun onNameChange(value: String) {
        _uiState.update { it.copy(nameInput = value) }
    }

    fun onTipoChange(value: String) {
        _uiState.update { it.copy(tipoInput = value) }
    }

    fun onTipoEnergiaChange(value: String) {
        _uiState.update { it.copy(tipoEnergiaInput = value) }
    }

    fun onConsumoChange(value: String) {
        _uiState.update { it.copy(consumoInput = value) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun refreshVehicles(silentIfNotLoggedIn: Boolean = false) {
        if (silentIfNotLoggedIn && sessionManager.sesionActiva?.autenticado != true) {
            _uiState.update { it.copy(vehicles = emptyList()) }
            return
        }

        try {
            val loaded = vehicleService.getVehicles()
            _uiState.update { it.copy(vehicles = loaded, banner = null) }
        } catch (_: UnauthorizedActionException) {
            _uiState.update {
                it.copy(
                    vehicles = emptyList(),
                    banner = StatusBanner("Inicia sesión para gestionar tus vehículos.", BannerKind.INFO)
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(banner = StatusBanner(ex.message ?: "Error al cargar vehículos", BannerKind.ERROR))
            }
        }
    }

    fun addVehicle() {
        val state = _uiState.value
        val nombre = state.nameInput.trim()
        val tipo = state.tipoInput.trim()
        val tipoEnergia = if (tipo == "coche") state.tipoEnergiaInput.trim() else null
        val consumo = if (tipo == "coche") state.consumoInput.trim().replace(',', '.').toDoubleOrNull() else null

        if (nombre.isBlank()) {
            _uiState.update {
                it.copy(banner = StatusBanner("Introduce un nombre para el vehículo.", BannerKind.ERROR))
            }
            return
        }

        try {
            val nuevo = vehicleService.addVehicle(
                nombre = nombre,
                tipo = tipo,
                tipoEnergia = tipoEnergia,
                consumoMedio = consumo
            )
            val updatedList = runCatching { vehicleService.getVehicles() }
                .getOrElse { _uiState.value.vehicles + nuevo }

            _uiState.update {
                it.copy(
                    vehicles = updatedList,
                    nameInput = "",
                    banner = StatusBanner("Vehículo \"${nuevo.nombre}\" guardado correctamente.", BannerKind.SUCCESS)
                )
            }
        } catch (ex: DuplicateVehicleException) {
            _uiState.update { it.copy(banner = StatusBanner(ex.message ?: "Nombre duplicado", BannerKind.ERROR)) }
        } catch (ex: ReservedVehicleNameException) {
            _uiState.update { it.copy(banner = StatusBanner(ex.message ?: "Nombre reservado", BannerKind.ERROR)) }
        } catch (ex: InvalidVehicleTypeException) {
            _uiState.update { it.copy(banner = StatusBanner(ex.message ?: "Tipo no válido", BannerKind.ERROR)) }
        } catch (ex: InvalidConsumptionException) {
            _uiState.update { it.copy(banner = StatusBanner(ex.message ?: "Consumo no válido", BannerKind.ERROR)) }
        } catch (ex: RuntimeException) {
            _uiState.update { it.copy(banner = StatusBanner(ex.message ?: "Error al guardar vehículo", BannerKind.ERROR)) }
        }
    }

    fun onSessionChanged(isAuthenticated: Boolean) {
        if (isAuthenticated) {
            refreshVehicles(silentIfNotLoggedIn = false)
        } else {
            _uiState.update { it.copy(vehicles = emptyList(), banner = null) }
        }
    }
}
