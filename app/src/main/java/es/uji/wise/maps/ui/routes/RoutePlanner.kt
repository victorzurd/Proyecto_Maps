package es.uji.wise.maps.ui.routes

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.BuildConfig
import es.uji.wise.maps.model.*
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.*
import es.uji.wise.maps.ui.map.WiseMapView
import es.uji.wise.maps.ui.vehicles.*
import java.util.Locale

@Composable
internal fun RoutePlanner(
    state: RouteUiState,
    places: List<PlaceOfInterest>,
    onOrigin: (String) -> Unit, onDestination: (String) -> Unit, onSwap: () -> Unit,
    onTransport: (MobilityMode, String?) -> Unit,
    onCriterion: (RouteType) -> Unit, onDefaults: (Boolean) -> Unit,
    calculate: () -> Unit, onPlaces: () -> Unit, onGarage: () -> Unit, onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val start = places.find { it.nombre == state.originName }
    val end = places.find { it.nombre == state.destinationName }
    val issue = when {
        places.size < 2 -> "Añade al menos dos lugares de interés para calcular una ruta."
        start == null || end == null -> "Selecciona un punto de partida y un destino."
        start == end -> "El origen y el destino no pueden ser el mismo lugar."
        state.activeMode == null -> "Selecciona un medio de transporte."
        else -> state.carProblem
    }
    val scroll = rememberScrollState()
    LaunchedEffect(state.banner) { if (state.banner != null) scroll.animateScrollTo(0) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Tag("●  HU-13 · NUEVA RUTA", color = colors.secondaryContainer, ink = colors.secondary)
                GpsStatus()
            }
            Text("Planificar ruta", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Calcula el trayecto óptimo entre tus lugares de interés registrados.",
                style = MaterialTheme.typography.bodyMedium, color = colors.secondary)
        }
        state.banner?.let { StatusBannerCard(it, onDismiss) }
        WiseCard(spacing = 0.dp) {
            EndpointPicker("A", "Punto de partida (origen)", places, start, onOrigin)
            Row(Modifier.fillMaxWidth().height(40.dp).padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                VerticalDivider(thickness = 2.dp, color = colors.surfaceContainerHigh)
                Spacer(Modifier.weight(1f))
                Surface(onClick = onSwap, enabled = places.size > 1, shape = CircleShape,
                    modifier = Modifier.size(40.dp), shadowElevation = 4.dp) {
                    Box(contentAlignment = Alignment.Center) {
                        Symbol(R.drawable.ic_swap_vert, 22.dp, colors.primary, "Intercambiar origen y destino")
                    }
                }
            }
            EndpointPicker("B", "Punto de llegada (destino)", places, end, onDestination)
            if (places.size < 2) TextButton(onPlaces) { Text("Añadir lugares") }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Medio de transporte") {
                TextButton(onGarage, contentPadding = PaddingValues(0.dp)) {
                    Text("Garaje Wise (${state.vehicles.size})", style = MaterialTheme.typography.labelMedium)
                }
            }
            TransportPicker(state, onTransport)
            if (state.defaultMode != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Usar preferencias de Perfil", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(state.useDefaultPreferences, onDefaults)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Criterio de optimización")
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh)
                .padding(4.dp)) {
                RouteType.entries.forEach { criterion ->
                    val active = state.activeCriterion == criterion
                    val ink = if (active) colors.primary else colors.secondary
                    Surface(onClick = { onCriterion(criterion) }, modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small, shadowElevation = if (active) 1.dp else 0.dp,
                        color = if (active) colors.surface else Color.Transparent) {
                        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Symbol(criterion.icon, 18.dp, ink)
                            Text(if (criterion == RouteType.CHEAPEST) "Económica" else criterion.label(),
                                style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center)
                            Text(when (criterion) {
                                RouteType.FASTEST -> "Menos tiempo"
                                RouteType.SHORTEST -> "Menos km"
                                RouteType.CHEAPEST -> if (state.activeMode == MobilityMode.COCHE) "Menor coste" else "Menos kcal"
                            }, style = MaterialTheme.typography.labelSmall, color = colors.secondary, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Text("Se comparan las alternativas disponibles para el transporte elegido.",
                style = MaterialTheme.typography.bodySmall, color = colors.secondary)
        }
        if (start != null && end != null && start != end) RoutePreview(start, end)
        if (issue != null) InfoPanel(issue)
        WiseButton(if (state.isCalculating) "Calculando…" else "Calcular ruta", R.drawable.ic_navigation,
            Modifier.heightIn(min = 56.dp), enabled = !state.isCalculating && issue == null, onClick = calculate)
        if (state.isCalculating) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (BuildConfig.DEBUG) ScenarioPanel("Simulador de estados HU-13", listOf(
            "Origen = destino" to "El origen y el destino no pueden ser el mismo lugar.",
            "Sin lugares" to "Añade dos lugares para planificar tu ruta.",
            "Sin transporte" to "Elige un medio de transporte para continuar.",
            "Servidor caído" to "El servicio de rutas no está disponible. Inténtalo más tarde.",
            "Sin trayecto posible" to "No hay conexión para el modo de transporte seleccionado."
        ))
    }
}

@Composable
private fun EndpointPicker(
    letter: String, label: String, places: List<PlaceOfInterest>, selected: PlaceOfInterest?, onSelect: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EndpointBadge(letter)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
            Box {
                Surface(onClick = { open = true }, enabled = places.isNotEmpty(), color = colors.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(selected?.nombre ?: "Selecciona un lugar", style = MaterialTheme.typography.titleSmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (selected != null) Text(String.format(Locale.ROOT, "%.4f, %.4f", selected.latitud, selected.longitud),
                                style = MaterialTheme.typography.bodySmall, color = colors.secondary)
                        }
                        Symbol(R.drawable.ic_unfold_more, color = colors.secondary)
                    }
                }
                DropdownMenu(open, { open = false }) {
                    places.forEach { place ->
                        DropdownMenuItem(text = { Text(place.nombre) }, onClick = { open = false; onSelect(place.nombre) },
                            leadingIcon = { Symbol(if (place.favorito) R.drawable.ic_star_fill else R.drawable.ic_location_on,
                                color = if (place.favorito) colors.tertiary else colors.primary) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun EndpointBadge(letter: String) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(32.dp).background(if (letter == "A") colors.primary else colors.tertiary, CircleShape),
        contentAlignment = Alignment.Center) {
        Text(letter, color = if (letter == "A") colors.onPrimary else colors.onTertiary,
            style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun TransportPicker(state: RouteUiState, onPick: (MobilityMode, String?) -> Unit) {
    val selectedName = if (state.useDefaultPreferences) state.defaultVehicle?.nombre else state.vehicleName
    val colors = MaterialTheme.colorScheme
    val choices = state.vehicles.mapNotNull { vehicle -> vehicle.mode?.let { it to vehicle } } +
        MobilityMode.entries.map { it to null }
    val carousel = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(state.activeMode, selectedName, choices) {
        val index = choices.indexOfFirst { (mode, v) -> mode == state.activeMode && selectedName == v?.nombre }
        if (index >= 0 && carousel.layoutInfo.visibleItemsInfo.none { it.index == index }) carousel.scrollToItem(index)
    }
    androidx.compose.foundation.lazy.LazyRow(state = carousel, horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 3.dp)) {
        items(choices) { (mode, vehicle) ->
            val selected = state.activeMode == mode && selectedName == vehicle?.nombre
            val default = state.defaultMode == mode && state.defaultVehicle == vehicle
            Surface(onClick = { onPick(mode, vehicle?.nombre) }, modifier = Modifier.width(176.dp),
                border = if (selected) BorderStroke(2.dp, colors.primary) else null,
                shape = MaterialTheme.shapes.medium, shadowElevation = 1.dp) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Tag(when { default -> "Predeterminado"; vehicle != null -> "Registrado"; else -> "General" },
                            color = colors.surfaceContainer, ink = colors.secondary)
                        if (selected) Symbol(R.drawable.ic_check_circle_fill, color = colors.primary)
                    }
                    IconTile(vehicle?.icon ?: mode.icon, 40.dp, selected)
                    Text(vehicle?.nombre ?: mode.valor.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(vehicle?.consumptionLabel ?: if (mode == MobilityMode.COCHE) "Sin vehículo asociado" else "Gasto en kcal",
                        style = MaterialTheme.typography.bodySmall, color = colors.secondary)
                }
            }
        }
    }
}

@Composable
private fun RoutePreview(start: PlaceOfInterest, end: PlaceOfInterest) {
    val colors = MaterialTheme.colorScheme
    val distance = remember(start, end) {
        val result = FloatArray(1)
        android.location.Location.distanceBetween(start.latitud, start.longitud, end.latitud, end.longitud, result)
        String.format(spanish, "%.1f km", result[0] / 1000)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Vista preliminar del trayecto") {
            Tag(distance, color = colors.surfaceContainer, ink = colors.secondary)
        }
        Box(Modifier.fillMaxWidth().height(228.dp).clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh)) {
            WiseMapView(listOf(start, end), null, null, null, { _, _ -> }, overview = true, preview = true,
                modifier = Modifier.fillMaxSize())
            Tag("En línea recta · $distance", Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp),
                colors.surface, colors.onSurface, R.drawable.ic_pin_drop)
        }
    }
}

@Composable
internal fun ScenarioPanel(title: String, scenarios: List<Pair<String, String>>) {
    var open by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val colors = MaterialTheme.colorScheme
    WiseCard(color = colors.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().heightIn(min = 42.dp).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Symbol(R.drawable.ic_troubleshoot, color = colors.secondary)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Symbol(R.drawable.ic_keyboard_arrow_down)
        }
        if (open) {
            Text("Prueba los avisos sin modificar los datos.", style = MaterialTheme.typography.bodySmall)
            scenarios.chunked(2).forEachIndexed { row, entries ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    entries.forEachIndexed { column, (name, _) ->
                        Surface(onClick = { selected = row * 2 + column }, modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.small) {
                            Text(name, Modifier.padding(14.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            selected?.let { StatusBannerCard(StatusBanner(scenarios[it].second, BannerKind.INFO), { selected = null }) }
        }
    }
}
