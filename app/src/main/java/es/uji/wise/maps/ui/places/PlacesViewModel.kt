package es.uji.wise.maps.ui.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.service.PlaceService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.components.StatusBanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class PlaceEntryMode { TOPONYM, COORDINATES }

data class PlacesUiState(
    val places: List<PlaceOfInterest> = emptyList(),
    val entryMode: PlaceEntryMode = PlaceEntryMode.TOPONYM,
    val placeName: String = "",
    val toponymInput: String = "",
    val toponymPlaceName: String = "",
    val resolvedToponym: PlaceOfInterest? = null,
    val isSearchingToponym: Boolean = false,
    val latitudeInput: String = "39.99450",
    val longitudeInput: String = "-0.06880",
    val selectedLat: Double? = 39.99450,
    val selectedLon: Double? = -0.06880,
    val focusedPlace: PlaceOfInterest? = null,
    val banner: StatusBanner? = null,
    val placePendingDeletion: PlaceOfInterest? = null
)

/**
 * Estado y acciones de alta y consulta de lugares de interés.
 */
class PlacesViewModel(
    private val placeService: PlaceService,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlacesUiState())
    val uiState: StateFlow<PlacesUiState> = _uiState.asStateFlow()
    private var toponymSearch: Job? = null

    fun onEntryModeChange(mode: PlaceEntryMode) {
        if (_uiState.value.entryMode == mode) return
        toponymSearch?.cancel()
        _uiState.update { it.copy(entryMode = mode, isSearchingToponym = false, banner = null) }
    }

    fun onToponymChange(value: String) {
        toponymSearch?.cancel()
        _uiState.update {
            it.copy(toponymInput = value, resolvedToponym = null, isSearchingToponym = false, banner = null)
        }
    }

    fun searchToponym() {
        val query = _uiState.value.toponymInput.trim()
        if (query.isEmpty() || _uiState.value.isSearchingToponym) return

        _uiState.update { it.copy(resolvedToponym = null, isSearchingToponym = true, banner = null) }
        toponymSearch = viewModelScope.launch {
            try {
                val resolved = placeService.resolveToponym(query)
                _uiState.update { it.copy(resolvedToponym = resolved, isSearchingToponym = false) }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: RuntimeException) {
                _uiState.update {
                    it.copy(
                        isSearchingToponym = false,
                        banner = StatusBanner(
                            message = ex.message ?: "No se pudo buscar el topónimo.",
                            kind = BannerKind.ERROR
                        )
                    )
                }
            }
        }
    }

    fun onPlaceNameChange(value: String) {
        _uiState.update {
            when (it.entryMode) {
                PlaceEntryMode.TOPONYM -> it.copy(toponymPlaceName = value)
                PlaceEntryMode.COORDINATES -> it.copy(placeName = value)
            }
        }
    }

    fun onLatitudeChange(value: String) {
        val parsed = parseCoordinate(value)
        _uiState.update {
            it.copy(
                latitudeInput = value,
                selectedLat = parsed?.takeIf { lat -> lat in -90.0..90.0 }
            )
        }
    }

    fun onLongitudeChange(value: String) {
        val parsed = parseCoordinate(value)
        _uiState.update {
            it.copy(
                longitudeInput = value,
                selectedLon = parsed?.takeIf { lon -> lon in -180.0..180.0 }
            )
        }
    }

    fun onMapCoordinateSelected(lat: Double, lon: Double) {
        _uiState.update {
            it.copy(
                latitudeInput = formatCoordinate(lat),
                longitudeInput = formatCoordinate(lon),
                selectedLat = lat,
                selectedLon = lon,
                focusedPlace = null
            )
        }
    }

    fun addPlace() {
        val state = _uiState.value
        if (state.entryMode == PlaceEntryMode.TOPONYM) {
            val resolved = state.resolvedToponym ?: return
            val nombre = state.toponymPlaceName.trim().ifEmpty { resolved.nombre }
            savePlace(nombre, resolved.latitud, resolved.longitud)
            return
        }

        val nombre = state.placeName.trim()
        val lat = parseCoordinate(state.latitudeInput)
        val lon = parseCoordinate(state.longitudeInput)

        if (nombre.isEmpty()) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = "Introduce un nombre para el lugar de interés.",
                        kind = BannerKind.ERROR
                    )
                )
            }
            return
        }

        if (lat == null || lon == null) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = "Las coordenadas deben ser valores numéricos válidos.",
                        kind = BannerKind.ERROR
                    )
                )
            }
            return
        }

        savePlace(nombre, lat, lon)
    }

    private fun savePlace(nombre: String, lat: Double, lon: Double) {
        try {
            val saved = placeService.addPlaceByCoordinates(
                nombre = nombre,
                latitud = lat,
                longitud = lon
            )
            val updatedList = runCatching { placeService.getPlaces() }
                .getOrElse { _uiState.value.places + saved }

            _uiState.update {
                val cleared = when (it.entryMode) {
                    PlaceEntryMode.TOPONYM -> it.copy(
                        toponymInput = "",
                        toponymPlaceName = "",
                        resolvedToponym = null
                    )
                    PlaceEntryMode.COORDINATES -> it.copy(placeName = "")
                }
                cleared.copy(
                    places = updatedList,
                    selectedLat = saved.latitud,
                    selectedLon = saved.longitud,
                    latitudeInput = formatCoordinate(saved.latitud),
                    longitudeInput = formatCoordinate(saved.longitud),
                    focusedPlace = saved,
                    banner = StatusBanner(
                        message = "Lugar \"${saved.nombre}\" guardado correctamente.",
                        kind = BannerKind.SUCCESS
                    )
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo guardar el lugar de interés.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    fun refreshPlaces(silentIfNotLoggedIn: Boolean = false) {
        if (silentIfNotLoggedIn && sessionManager.sesionActiva?.autenticado != true) {
            _uiState.update { it.copy(places = emptyList()) }
            return
        }

        try {
            val loaded = placeService.getPlaces()
            _uiState.update {
                it.copy(
                    places = loaded,
                    banner = null
                )
            }
        } catch (_: NotImplementedError) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = "HU-07 (Consulta de lugares) pendiente de fusionar la rama h-07 en it-01.",
                        kind = BannerKind.INFO
                    )
                )
            }
        } catch (_: UnauthorizedActionException) {
            _uiState.update {
                it.copy(
                    places = emptyList(),
                    banner = StatusBanner(
                        message = "Inicia sesión en la pestaña Cuenta para consultar tus lugares guardados.",
                        kind = BannerKind.INFO
                    )
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo obtener la lista de lugares.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    fun focusPlace(place: PlaceOfInterest) {
        toponymSearch?.cancel()
        _uiState.update {
            it.copy(
                entryMode = PlaceEntryMode.COORDINATES,
                isSearchingToponym = false,
                focusedPlace = place,
                selectedLat = place.latitud,
                selectedLon = place.longitud,
                latitudeInput = formatCoordinate(place.latitud),
                longitudeInput = formatCoordinate(place.longitud)
            )
        }
    }

    fun onSessionChanged(isAuthenticated: Boolean) {
        toponymSearch?.cancel()
        _uiState.value = PlacesUiState()
        if (isAuthenticated) {
            refreshPlaces(silentIfNotLoggedIn = false)
        }
    }

    fun requestPlaceDeletion(place: PlaceOfInterest) {
        _uiState.update { it.copy(placePendingDeletion = place) }
    }

    fun toggleFavorite(place: PlaceOfInterest) {
        try {
            val updatedList = placeService.toggleFavorite(place.nombre)
            val updatedPlace = updatedList.firstOrNull {
                it.nombre.equals(place.nombre, ignoreCase = true)
            }
            _uiState.update { state ->
                val message = if (updatedPlace?.favorito == true) {
                    "\"${place.nombre}\" añadido a favoritos."
                } else {
                    "\"${place.nombre}\" quitado de favoritos."
                }
                state.copy(
                    places = updatedList,
                    focusedPlace = if (state.focusedPlace?.nombre.equals(place.nombre, ignoreCase = true)) {
                        updatedPlace
                    } else {
                        state.focusedPlace
                    },
                    banner = StatusBanner(message = message, kind = BannerKind.SUCCESS)
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo actualizar el favorito.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    fun cancelPlaceDeletion() {
        _uiState.update { it.copy(placePendingDeletion = null) }
    }

    fun confirmPlaceDeletion() {
        val place = _uiState.value.placePendingDeletion ?: return
        try {
            placeService.deletePlace(place.nombre)
            _uiState.update { state ->
                val wasFocused = state.focusedPlace == place
                val wasSelected = wasFocused &&
                    state.selectedLat == place.latitud && state.selectedLon == place.longitud
                state.copy(
                    places = state.places - place,
                    focusedPlace = state.focusedPlace.takeUnless { wasFocused },
                    selectedLat = state.selectedLat.takeUnless { wasSelected },
                    selectedLon = state.selectedLon.takeUnless { wasSelected },
                    placePendingDeletion = null,
                    banner = StatusBanner(
                        message = "Lugar \"${place.nombre}\" eliminado correctamente.",
                        kind = BannerKind.SUCCESS
                    )
                )
            }
        } catch (ex: RuntimeException) {
            _uiState.update {
                it.copy(
                    placePendingDeletion = null,
                    banner = StatusBanner(
                        message = ex.message ?: "No se pudo eliminar el lugar de interés.",
                        kind = BannerKind.ERROR
                    )
                )
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    private fun parseCoordinate(raw: String): Double? =
        raw.trim().replace(',', '.').toDoubleOrNull()

    private fun formatCoordinate(value: Double): String =
        String.format(Locale.US, "%.5f", value)
}
