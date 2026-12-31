package es.uji.wise.maps.ui.routes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.ui.components.StatusBannerCard
import es.uji.wise.maps.ui.map.WiseMapView
import es.uji.wise.maps.ui.theme.WiseIcons
import es.uji.wise.maps.ui.theme.WiseOrange
import java.util.Locale
import kotlin.math.roundToInt

private val SPANISH_LOCALE = Locale.forLanguageTag("es-ES")

@Composable
fun RouteScreen(
    uiState: RouteUiState,
    places: List<PlaceOfInterest>,
    onOriginSelected: (String) -> Unit,
    onDestinationSelected: (String) -> Unit,
    onSwapPlaces: () -> Unit,
    onMobilitySelected: (MobilityMode) -> Unit,
    onVehicleSelected: (String?) -> Unit,
    onCriterionSelected: (RouteType) -> Unit,
    onUseDefaultPreferencesChanged: (Boolean) -> Unit,
    onCalculateRoute: () -> Unit,
    onSaveRoute: () -> Unit,
    onToggleSavedRouteFavorite: (SavedRouteKey) -> Unit = {},
    onGoToPlaces: () -> Unit,
    onGoToVehicles: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val carVehicles = uiState.cars
    val canUseDefaultPreferences = uiState.defaultMode != null
    val samePlace = uiState.originName.isNotBlank() &&
        uiState.originName.equals(uiState.destinationName, ignoreCase = true)
    val carProblem = uiState.carProblem
    val hasPlaces = places.isNotEmpty()
    val canCalculate = hasPlaces &&
        uiState.originName.isNotBlank() &&
        uiState.destinationName.isNotBlank() &&
        !samePlace &&
        carProblem == null &&
        !uiState.isCalculating

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Planifica tu ruta", style = MaterialTheme.typography.titleLarge)
            Text(
                "Elige dos lugares guardados y cómo quieres desplazarte.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!hasPlaces) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Necesitas lugares guardados", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Guarda al menos dos lugares de interés para usarlos como origen y destino.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onGoToPlaces) { Text("Ir a mis lugares") }
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Trayecto", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                RouteSelectionField(
                    label = "Origen",
                    value = uiState.originName,
                    options = places.map { it.nombre },
                    enabled = hasPlaces,
                    onSelected = onOriginSelected
                )
                RouteSelectionField(
                    label = "Destino",
                    value = uiState.destinationName,
                    options = places.map { it.nombre },
                    enabled = hasPlaces,
                    onSelected = onDestinationSelected
                )
                if (places.size == 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Guarda un segundo lugar para elegir un destino distinto.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TextButton(onClick = onGoToPlaces) { Text("Añadir lugar") }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onSwapPlaces, enabled = hasPlaces && places.size > 1) {
                        Text("Intercambiar origen y destino")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (!uiState.useDefaultPreferences) {
                    Text("Movilidad", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MobilityMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.mobility == mode,
                                onClick = { onMobilitySelected(mode) },
                                label = { Text(mode.label()) },
                                modifier = Modifier.semantics {
                                    selected = uiState.mobility == mode
                                    role = Role.RadioButton
                                }
                            )
                        }
                    }

                    if (uiState.mobility == MobilityMode.COCHE) {
                        RouteSelectionField(
                            label = if (uiState.requiresCar) "Coche (obligatorio)" else "Coche (opcional)",
                            value = uiState.vehicleName.orEmpty(),
                            options = carVehicles.map { it.nombre },
                            enabled = carVehicles.isNotEmpty(),
                            onSelected = { selected -> onVehicleSelected(selected.takeIf(String::isNotEmpty)) },
                            noneOption = if (uiState.requiresCar) null else "Sin vehículo"
                        )
                        if (carVehicles.isEmpty() && !uiState.requiresCar) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "La ruta rápida o corta no necesita un coche registrado.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                TextButton(onClick = onGoToVehicles) { Text("Añadir coche") }
                            }
                        }
                    }

                    Text("Criterio de ruta", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RouteType.entries.forEach { criterion ->
                            FilterChip(
                                selected = uiState.criterion == criterion,
                                onClick = { onCriterionSelected(criterion) },
                                label = { Text(criterion.label()) },
                                modifier = Modifier.semantics {
                                    selected = uiState.criterion == criterion
                                    role = Role.RadioButton
                                }
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = "${uiState.defaultMobility} · ${uiState.activeCriterion.label()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Text(
                    text = when (uiState.activeCriterion) {
                        RouteType.FASTEST -> "Si dos rutas tardan lo mismo, se elige la más corta."
                        RouteType.SHORTEST -> "Si dos rutas tienen la misma distancia, se elige la más rápida."
                        RouteType.CHEAPEST -> if (uiState.requiresCar) {
                            "Se compara el coste en euros según el consumo del coche y el precio de la energía."
                        } else {
                            "Se elige la ruta con menor gasto de energía en kcal."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilterChip(
                    selected = uiState.useDefaultPreferences,
                    onClick = { onUseDefaultPreferencesChanged(!uiState.useDefaultPreferences) },
                    enabled = canUseDefaultPreferences && !uiState.isCalculating,
                    label = { Text("Usar preferencias por defecto") },
                    modifier = Modifier.semantics {
                        selected = uiState.useDefaultPreferences
                        role = Role.Checkbox
                    }
                )
                if (!canUseDefaultPreferences) {
                    Text(
                        "Puedes configurar el transporte por defecto en Cuenta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (samePlace) {
                    Text(
                        "El origen y el destino deben ser distintos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (carProblem != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            carProblem,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TextButton(onClick = onGoToVehicles) {
                            Text(if (carVehicles.isEmpty()) "Añadir coche" else "Ver vehículos")
                        }
                    }
                }

                uiState.banner?.let { StatusBannerCard(it, onDismissBanner) }
                Button(
                    onClick = onCalculateRoute,
                    enabled = canCalculate,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    if (uiState.isCalculating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Calculando ruta…")
                    } else {
                        Text("Calcular ruta")
                    }
                }
            }
        }

        uiState.route?.let { route ->
            val result = remember { BringIntoViewRequester() }
            LaunchedEffect(route) {
                withFrameNanos { }
                result.bringIntoView()
            }
            RouteResultCard(
                route = route,
                isRouteSaved = uiState.isRouteSaved,
                onSaveRoute = onSaveRoute,
                onToggleFavorite = { onToggleSavedRouteFavorite(route.savedKey()) },
                modifier = Modifier.bringIntoViewRequester(result)
            )
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Trayecto en el mapa", style = MaterialTheme.typography.titleMedium)
                    WiseMapView(
                        places = places,
                        selectedLat = null,
                        selectedLon = null,
                        focusedPlace = null,
                        onMapClick = { _, _ -> },
                        route = route,
                        modifier = Modifier.fillMaxWidth().height(260.dp)
                    )
                }
            }
        }

        if (uiState.savedRoutes.isNotEmpty()) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Mis rutas guardadas (${uiState.savedRoutes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    uiState.savedRoutes.forEach { savedRoute ->
                        SavedRouteRow(
                            route = savedRoute,
                            onToggleFavorite = { onToggleSavedRouteFavorite(savedRoute.savedKey()) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RouteSelectionField(
    label: String,
    value: String,
    options: List<String>,
    enabled: Boolean,
    onSelected: (String) -> Unit,
    noneOption: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it }
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { if (!enabled) Text("Sin opciones disponibles") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp)
        ) {
            if (noneOption != null) {
                DropdownMenuItem(
                    text = { Text(noneOption) },
                    onClick = {
                        onSelected("")
                        expanded = false
                    }
                )
            }
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun RouteResultCard(
    route: Route,
    isRouteSaved: Boolean,
    onSaveRoute: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val criterion = RouteType.fromValue(route.criterio)
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Ruta ${route.criterio}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${route.origen}  →  ${route.destino}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        buildString {
                            append(
                                if (route.rutasEvaluadas == 1) "Una ruta recibida"
                                else "Elegida entre ${route.rutasEvaluadas} rutas"
                            )
                            append(" · ")
                            append(route.movilidad)
                            route.vehiculo?.let { append(" · $it") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    )
                }
                if (isRouteSaved) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (route.favorito) WiseIcons.StarFilled else WiseIcons.StarOutline,
                            contentDescription = if (route.favorito) "Quitar ruta de favoritos" else "Marcar ruta como favorita",
                            tint = if (route.favorito) WiseOrange else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RouteMetric(
                    label = "Distancia",
                    value = String.format(SPANISH_LOCALE, "%.1f km", route.distanciaKm),
                    highlighted = criterion == RouteType.SHORTEST,
                    modifier = Modifier.weight(1f)
                )
                RouteMetric(
                    label = "Duración",
                    value = formatDuration(route.duracionMin),
                    highlighted = criterion == RouteType.FASTEST,
                    modifier = Modifier.weight(1f)
                )
                route.coste?.let { cost ->
                    RouteMetric(
                        label = if (cost.unidad == CostUnit.EUROS) "Coste estimado" else "Esfuerzo",
                        value = formatCost(cost),
                        highlighted = criterion == RouteType.CHEAPEST,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            route.coste?.takeIf {
                it.unidad == CostUnit.EUROS && it.precioUnitarioAplicado > 0.0
            }?.let { cost ->
                Text(
                    text = String.format(
                        SPANISH_LOCALE,
                        "Precio aplicado: %.3f %s",
                        cost.precioUnitarioAplicado,
                        cost.etiquetaUnidadPrecio
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
            }

            Button(
                onClick = onSaveRoute,
                enabled = !isRouteSaved,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isRouteSaved) "Ruta guardada" else "Guardar ruta")
            }
        }
    }
}

@Composable
private fun SavedRouteRow(
    route: Route,
    onToggleFavorite: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${route.origen} → ${route.destino}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = listOfNotNull(
                        route.movilidad,
                        route.vehiculo,
                        route.criterio,
                        String.format(SPANISH_LOCALE, "%.1f km", route.distanciaKm),
                        formatDuration(route.duracionMin),
                        route.coste?.let(::formatCost)
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (route.favorito) WiseIcons.StarFilled else WiseIcons.StarOutline,
                    contentDescription = if (route.favorito) "Quitar ruta de favoritos" else "Marcar ruta como favorita",
                    tint = if (route.favorito) WiseOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RouteMetric(label: String, value: String, highlighted: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

private fun MobilityMode.label(): String = when (this) {
    MobilityMode.COCHE -> "Coche"
    MobilityMode.BICICLETA -> "Bicicleta"
    MobilityMode.A_PIE -> "A pie"
}

private fun formatDuration(minutes: Double): String {
    val totalMinutes = minutes.roundToInt().coerceAtLeast(1)
    val hours = totalMinutes / 60
    val remainingMinutes = totalMinutes % 60
    return if (hours > 0) "${hours} h ${remainingMinutes} min" else "$totalMinutes min"
}

private fun formatCost(cost: RouteCost): String = when (cost.unidad) {
    CostUnit.EUROS -> String.format(SPANISH_LOCALE, "%.2f €", cost.valor)
    CostUnit.KCAL -> String.format(SPANISH_LOCALE, "%.0f kcal", cost.valor)
}
