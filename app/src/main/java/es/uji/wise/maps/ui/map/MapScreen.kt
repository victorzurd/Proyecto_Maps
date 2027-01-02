package es.uji.wise.maps.ui.map

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.*

import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.ui.places.PlaceEntryMode
import es.uji.wise.maps.ui.places.PlacesUiState
import es.uji.wise.maps.ui.places.coordinates

@Composable
fun MapScreen(
    uiState: PlacesUiState,
    onEntryModeChange: (PlaceEntryMode) -> Unit,
    onToponymChange: (String) -> Unit,
    onSearchToponym: () -> Unit,
    onMapClick: (lat: Double, lon: Double) -> Unit,
    onPlaceNameChange: (String) -> Unit,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    onAddPlace: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    val byName = uiState.entryMode == PlaceEntryMode.TOPONYM
    val resolved = uiState.resolvedToponym
    val copy = !byName && uiState.focusedPlace != null
    val point = if (byName) resolved else uiState.selectedLat?.let { lat ->
        uiState.selectedLon?.let { lon -> PlaceOfInterest("", lat, lon) }
    }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var recenter by remember { mutableIntStateOf(0) }
    BackHandler(expanded) { expanded = false }
    LaunchedEffect(uiState.banner) { if (uiState.banner != null) scroll.animateScrollTo(0) }
    val search = {
        focus.clearFocus()
        if (!uiState.isSearchingToponym) onSearchToponym()
    }

    Column(modifier.verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Segments(listOf("Por topónimo" to R.drawable.ic_travel_explore,
            "Por coordenadas" to R.drawable.ic_my_location), uiState.entryMode.ordinal) {
            focus.clearFocus()
            onEntryModeChange(PlaceEntryMode.entries[it])
        }
        uiState.banner?.let { StatusBannerCard(it, onDismissBanner) }
        if (byName) {
            Surface(shape = MaterialTheme.shapes.medium, shadowElevation = 2.dp) {
                WiseInput(uiState.toponymInput, onToponymChange, "Ciudad, dirección o lugar",
                    icon = R.drawable.ic_search, rounded = true, onSearch = search) {
                    if (uiState.isSearchingToponym) {
                        CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), strokeWidth = 2.dp)
                    } else if (uiState.toponymInput.isNotBlank()) {
                        ActionIcon(R.drawable.ic_close, "Borrar topónimo") { onToponymChange("") }
                        if (resolved == null) TextButton(search) { Text("Buscar") }
                    }
                }
            }
        } else {
            WiseCard {
                SectionTitle("Entrada numérica directa") {
                    if (point != null) Tag("Válidas", icon = R.drawable.ic_check_circle)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CoordinateInput("Latitud", "−90 … 90", uiState.latitudeInput, uiState.selectedLat, onLatitudeChange)
                    CoordinateInput("Longitud", "−180 … 180", uiState.longitudeInput, uiState.selectedLon, onLongitudeChange)
                }
            }
        }
        WiseCard(padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Symbol(R.drawable.ic_pin_drop, color = colors.primary)
                Text("Ubicación georreferenciada", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (point != null) Tag(point.coordinates(), color = colors.surfaceContainer, ink = colors.secondary)
            }
            Box(Modifier.fillMaxWidth().height(if (expanded) 420.dp else 184.dp).clip(MaterialTheme.shapes.small)) {
                WiseMapView(uiState.places, point?.latitud, point?.longitud, point, { lat, lon ->
                    focus.clearFocus()
                    if (byName) onEntryModeChange(PlaceEntryMode.COORDINATES)
                    onMapClick(lat, lon)
                }, showZoom = expanded, recenter = recenter, modifier = Modifier.fillMaxSize())
                Surface(Modifier.align(Alignment.BottomEnd).padding(10.dp), shape = CircleShape,
                    color = colors.surface.copy(alpha = .94f), shadowElevation = 3.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActionIcon(R.drawable.ic_filter_center_focus, "Centrar mapa") { recenter++ }
                        VerticalDivider(Modifier.height(16.dp))
                        ActionIcon(if (expanded) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen,
                            if (expanded) "Reducir mapa" else "Ampliar mapa") { expanded = !expanded }
                    }
                }
            }
        }
        WiseCard(spacing = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nombre del POI", style = MaterialTheme.typography.labelMedium)
                WiseInput(if (byName) uiState.toponymPlaceName else uiState.placeName, onPlaceNameChange,
                    if (byName) resolved?.nombre ?: "Nombre opcional" else "Ej. Biblioteca UJI",
                    icon = R.drawable.ic_edit_location_alt)
            }
            InfoPanel(if (copy) "Se creará un nuevo lugar con otro nombre. El original se conservará."
                else "Latitud entre −90° y 90°, longitud entre −180° y 180°. El nombre del lugar debe ser único por usuario.",
                if (copy) "Editar una copia" else "Validación de registro")
        }
        WiseButton(if (copy) "Guardar copia" else "Guardar lugar de interés", R.drawable.ic_save,
            enabled = !byName || resolved != null) {
            focus.clearFocus()
            onAddPlace()
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun RowScope.CoordinateInput(
    label: String, hint: String, value: String, parsed: Double?, onChange: (String) -> Unit
) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        WiseInput(value, onChange, hint, keyboard = KeyboardType.Ascii, error = parsed == null)
        if (parsed == null) Text(hint, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}
