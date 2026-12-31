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
    val defaultMobility: String? = null,
    val nameInput: String = "",
    val tipoInput: String = "coche",
    val tipoEnergiaInput: String = "combustible",
    val consumoInput: String = "6.5",
    val banner: StatusBanner? = null,
    val editDraft: VehicleEditDraft? = null,
    val vehiclePendingDeletion: Vehicle? = null
)

class VehiclesViewModel(
    private val vehicleService: VehicleService,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(VehiclesUiState())
    val uiState: StateFlow<VehiclesUiState> = _uiState.asStateFlow()

    fun startEditing(vehicle: Vehicle) {
        _uiState.update {
            it.copy(
                editDraft = VehicleEditDraft(
                    vehicle = vehicle,
                    name = vehicle.nombre,
                    energy = vehicle.tipoEnergia,
                    consumption = vehicle.consumoMedio?.toString().orEmpty()
                ),
                banner = null
            )
        }
    }

    fun changeEditDraft(draft: VehicleEditDraft) {
        _uiState.update { state ->
            if (state.editDraft?.vehicle != draft.vehicle) state
            else state.copy(editDraft = draft, banner = null)
        }
    }

    fun cancelEditing() {
        _uiState.update { it.copy(editDraft = null, banner = null) }
    }

    fun saveEdit() {
        val draft = _uiState.value.editDraft ?: return
        val consumptionText = draft.consumption.trim().replace(',', '.')
        val consumption = consumptionText.toDoubleOrNull()
        if (consumptionText.isNotEmpty() && consumption == null) {
            _uiState.update { it.copy(banner = StatusBanner("Consumo no válido", BannerKind.ERROR)) }
            return
        }

        try {
            val updated = vehicleService.updateVehicle(
                nombreActual = draft.vehicle.nombre,
                nombre = draft.name,
                tipoEnergia = draft.energy,
                consumoMedio = consumption
            )
            val vehicles = vehicleService.getVehicles()
            val defaultMobility = runCatching { vehicleService.getDefaultMobility() }.getOrNull()
            _uiState.update {
                it.copy(
                    vehicles = vehicles,
                    defaultMobility = defaultMobility,
                    editDraft = null,
                    banner = StatusBanner("Vehículo \"${updated.nombre}\" actualizado correctamente.", BannerKind.SUCCESS)
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(banner = StatusBanner(ex.message ?: "Error al actualizar el vehículo", BannerKind.ERROR))
            }
        }
    }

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
            val defaultMobility = runCatching { vehicleService.getDefaultMobility() }.getOrNull()
            _uiState.update {
                it.copy(
                    vehicles = loaded,
                    defaultMobility = defaultMobility,
                    banner = null
                )
            }
        } catch (_: UnauthorizedActionException) {
            _uiState.update {
                it.copy(
                    vehicles = emptyList(),
                    defaultMobility = null,
                    banner = StatusBanner("Inicia sesión para gestionar tus vehículos.", BannerKind.INFO)
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(banner = StatusBanner(ex.message ?: "Error al cargar vehículos", BannerKind.ERROR))
            }
        }
    }

    fun selectDefaultMobility(mobility: String) {
        try {
            val saved = vehicleService.setDefaultMobility(mobility)
            _uiState.update {
                it.copy(
                    defaultMobility = saved,
                    banner = StatusBanner("Transporte por defecto: \"$saved\".", BannerKind.SUCCESS)
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(banner = StatusBanner(ex.message ?: "No se pudo establecer el transporte por defecto.", BannerKind.ERROR))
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
            _uiState.update {
                it.copy(
                    vehicles = emptyList(),
                    defaultMobility = null,
                    editDraft = null,
                    vehiclePendingDeletion = null,
                    banner = null
                )
            }
        }
    }

    fun requestVehicleDeletion(vehicle: Vehicle) {
        _uiState.update { it.copy(vehiclePendingDeletion = vehicle) }
    }

    fun cancelVehicleDeletion() {
        _uiState.update { it.copy(vehiclePendingDeletion = null) }
    }

    fun confirmVehicleDeletion() {
        val vehicle = _uiState.value.vehiclePendingDeletion ?: return
        _uiState.update { it.copy(vehiclePendingDeletion = null) }
        deleteVehicle(vehicle)
    }

    fun deleteVehicle(vehicle: Vehicle) {
        try {
            vehicleService.deleteVehicle(vehicle.nombre)
            val updatedList = vehicleService.getVehicles()
            val defaultMobility = runCatching { vehicleService.getDefaultMobility() }.getOrNull()
            _uiState.update {
                it.copy(
                    vehicles = updatedList,
                    defaultMobility = defaultMobility,
                    banner = StatusBanner("Vehículo \"${vehicle.nombre}\" eliminado correctamente.", BannerKind.SUCCESS)
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(banner = StatusBanner(ex.message ?: "Error al eliminar el vehículo", BannerKind.ERROR))
            }
        }
    }

    fun toggleFavorite(vehicle: Vehicle) {
        try {
            val updatedList = vehicleService.toggleFavorite(vehicle.nombre)
            val updatedVehicle = updatedList.firstOrNull {
                it.nombre.equals(vehicle.nombre, ignoreCase = true)
            }
            val message = if (updatedVehicle?.favorito == true) {
                "\"${vehicle.nombre}\" añadido a favoritos."
            } else {
                "\"${vehicle.nombre}\" quitado de favoritos."
            }
            _uiState.update {
                it.copy(
                    vehicles = updatedList,
                    banner = StatusBanner(message = message, kind = BannerKind.SUCCESS)
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(banner = StatusBanner(ex.message ?: "No se pudo actualizar el favorito.", BannerKind.ERROR))
            }
        }
    }
}
