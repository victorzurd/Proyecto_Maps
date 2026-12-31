package es.uji.wise.maps.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.ui.components.StatusBannerCard
import es.uji.wise.maps.ui.places.PlaceEntryMode
import es.uji.wise.maps.ui.places.PlacesUiState
import es.uji.wise.maps.ui.theme.WiseIcons
import java.util.Locale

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
    val byToponym = uiState.entryMode == PlaceEntryMode.TOPONYM
    val resolved = uiState.resolvedToponym
    val mapPlace = if (byToponym && uiState.toponymInput.isNotEmpty()) resolved else uiState.focusedPlace
    val latitude = if (byToponym) mapPlace?.latitud else uiState.selectedLat
    val longitude = if (byToponym) mapPlace?.longitud else uiState.selectedLon
    val focusManager = LocalFocusManager.current
    val canSearch = uiState.toponymInput.isNotBlank() && !uiState.isSearchingToponym
    val search = {
        focusManager.clearFocus()
        onSearchToponym()
    }
    val colors = MaterialTheme.colorScheme
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.tertiary,
        unfocusedBorderColor = colors.outline.copy(alpha = 0.6f),
        focusedContainerColor = colors.surface,
        unfocusedContainerColor = colors.surface
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = colors.tertiaryContainer, shape = CircleShape) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlaceEntryMode.entries.forEach { mode ->
                    val active = mode == uiState.entryMode
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            onEntryModeChange(mode)
                        },
                        modifier = Modifier.weight(1f).semantics {
                            selected = active
                            role = Role.Tab
                        },
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = if (active) colors.surface else colors.tertiaryContainer,
                            contentColor = if (active) colors.tertiary else colors.onTertiaryContainer
                        )
                    ) {
                        Text(if (mode == PlaceEntryMode.TOPONYM) "Por topónimo" else "Por coordenadas")
                    }
                }
            }
        }

        if (byToponym) {
            OutlinedTextField(
                value = uiState.toponymInput,
                onValueChange = onToponymChange,
                label = { Text("Topónimo") },
                placeholder = { Text("Ej. Valencia, España") },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.toponymInput.isNotEmpty()) {
                            IconButton(onClick = { onToponymChange("") }) {
                                Icon(WiseIcons.Close, contentDescription = "Borrar topónimo")
                            }
                        }
                        TextButton(onClick = search, enabled = canSearch) {
                            if (uiState.isSearchingToponym) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Buscando…")
                            } else {
                                Text("Buscar")
                            }
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (canSearch) search() }),
                colors = fieldColors,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = colors.surface)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Entrada numérica directa", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.latitudeInput,
                            onValueChange = onLatitudeChange,
                            label = { Text("Latitud") },
                            placeholder = { Text("Ej. 39.9945") },
                            singleLine = true,
                            isError = uiState.latitudeInput.isNotBlank() && uiState.selectedLat == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.longitudeInput,
                            onValueChange = onLongitudeChange,
                            label = { Text("Longitud") },
                            placeholder = { Text("Ej. -0.0688") },
                            singleLine = true,
                            isError = uiState.longitudeInput.isNotBlank() && uiState.selectedLon == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        uiState.banner?.let { banner ->
            StatusBannerCard(banner = banner, onDismiss = onDismissBanner)
        }

        Card(colors = CardDefaults.cardColors(containerColor = colors.surface)) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Ubicación georreferenciada",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    if (latitude != null && longitude != null) {
                        Surface(color = colors.tertiaryContainer, shape = CircleShape) {
                            Text(
                                String.format(Locale.US, "%.4f°  %.4f°", latitude, longitude),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onTertiaryContainer
                            )
                        }
                    }
                }
                WiseMapView(
                    places = uiState.places,
                    selectedLat = latitude,
                    selectedLon = longitude,
                    focusedPlace = mapPlace,
                    onMapClick = { lat, lon -> if (!byToponym) onMapClick(lat, lon) },
                    modifier = Modifier.fillMaxWidth().height(204.dp).clip(MaterialTheme.shapes.medium)
                )
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = colors.surface)) {
            OutlinedTextField(
                value = if (byToponym) uiState.toponymPlaceName else uiState.placeName,
                onValueChange = onPlaceNameChange,
                label = { Text("Nombre del POI") },
                placeholder = { Text(if (byToponym) resolved?.nombre ?: "Opcional" else "Ej. Biblioteca UJI") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )
        }

        Button(
            onClick = {
                focusManager.clearFocus()
                onAddPlace()
            },
            enabled = !byToponym || resolved != null,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.tertiary,
                contentColor = colors.onTertiary
            ),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Guardar lugar de interés")
        }
    }
}
