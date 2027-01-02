package es.uji.wise.maps.ui.routes

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.model.*
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.*
import es.uji.wise.maps.ui.map.WiseMapView
import es.uji.wise.maps.ui.vehicles.*
import java.time.format.DateTimeFormatter
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun RouteDetail(
    route: Route, vehicles: List<Vehicle>, fromLibrary: Boolean, saved: Boolean, banner: StatusBanner?,
    onDismiss: () -> Unit, onBack: () -> Unit, onSave: () -> Unit, onFavorite: () -> Unit,
    onDelete: () -> Unit, onAdjust: () -> Unit, onTransport: (MobilityMode, String?) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val criterion = RouteType.fromValue(route.criterio)
    val vehicle = vehicles.find { it.nombre == route.vehiculo }.takeUnless { fromLibrary }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    BackHandler(expanded) { expanded = false }
    LaunchedEffect(banner) { if (banner != null) scroll.animateScrollTo(0) }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false }, icon = { Symbol(R.drawable.ic_bookmark_add, 26.dp) },
            title = { Text("¿Guardar en Mis rutas?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("${route.title}\n${route.transport} · ${route.criterio}\n${route.distance} · ${formatDuration(route.duracionMin)}") },
            confirmButton = { Button({ confirm = false; onSave() }) { Text("Guardar ruta") } },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancelar") } })
    }
    if (expanded) {
        ResultMap(route, true, { expanded = false }, Modifier.fillMaxSize().padding(12.dp))
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onBack) {
                Symbol(R.drawable.ic_arrow_back)
                Text(if (fromLibrary) "  Volver a mis rutas" else "  Volver al planificador",
                    style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.weight(1f))
            if (saved) FavoriteAction(route.favorito, route.title, onFavorite)
            ActionIcon(R.drawable.ic_share, "Compartir ruta") { share(context, route) }
        }
        banner?.let { StatusBannerCard(it, onDismiss) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(if (saved) "Ruta guardada · ${route.title}" else "●  Ruta calculada · ${route.title}",
                Modifier.weight(1f, fill = false), icon = if (saved) R.drawable.ic_bookmark_fill else null)
            if (route.ordenAlta > 0) Text("#RT-${route.ordenAlta}", style = MaterialTheme.typography.labelSmall,
                color = colors.secondary)
        }
        ResultMap(route, false, { expanded = true }, Modifier.fillMaxWidth().height(280.dp))
        WiseCard(spacing = 16.dp) {
            JourneyEndpoints(route)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox(R.drawable.ic_speed, "Distancia total", route.distance)
                MetricBox(R.drawable.ic_timer, "Tiempo est.", formatDuration(route.duracionMin))
            }
            TransportAndCostPanel(route, vehicle, vehicles, fromLibrary, onTransport)
            if (fromLibrary) InfoPanel("Los valores corresponden al momento en que guardaste esta ruta.")
        }
        Text("CONFIGURACIÓN DEL TRAYECTO", Modifier.padding(top = 8.dp), color = colors.secondary,
            style = MaterialTheme.typography.labelMedium)
        WiseCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(vehicle?.icon ?: route.modeIcon)
                Column(Modifier.weight(1f)) {
                    Text(route.transport, style = MaterialTheme.typography.titleMedium)
                    Text(route.movilidad.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall,
                        color = colors.secondary)
                }
                if (!fromLibrary) ActionIcon(R.drawable.ic_swap_horiz, "Cambiar transporte", onClick = onAdjust)
            }
        }
        WiseCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(criterion?.label() ?: route.criterio, color = colors.tertiaryContainer,
                    ink = colors.onTertiaryContainer, icon = criterion?.icon)
                Spacer(Modifier.weight(1f))
                if (!fromLibrary) TextButton(onAdjust) { Text("Cambiar") }
            }
            Text(when (criterion) {
                RouteType.FASTEST -> "Prioriza el menor tiempo de viaje."
                RouteType.SHORTEST -> "Prioriza la menor distancia recorrida."
                RouteType.CHEAPEST -> "Prioriza el menor coste energético."
                null -> route.criterio
            } + " " + if (route.rutasEvaluadas == 1) "Una ruta disponible." else "Se evaluaron ${route.rutasEvaluadas} rutas.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        if (route.trayecto.isNotEmpty()) {
            SectionTitle("Puntos del trayecto") {
                TextButton({ expanded = true }) { Text("Ampliar mapa", style = MaterialTheme.typography.labelMedium) }
            }
            TrackPoints(route)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                WiseButton("Iniciar navegación", R.drawable.ic_navigation, Modifier.weight(1f).heightIn(min = 56.dp)) {
                    navigate(context, route)
                }
                if (!saved) OutlinedIconButton({ confirm = true }, Modifier.size(56.dp), shape = MaterialTheme.shapes.medium) {
                    Symbol(R.drawable.ic_bookmark_add, 24.dp, colors.primary, "Guardar ruta")
                }
            }
        }
        if (fromLibrary) {
            TextButton(onDelete, Modifier.fillMaxWidth()) {
                Symbol(R.drawable.ic_delete, color = colors.error)
                Text(" Eliminar ruta", color = colors.error)
            }
        } else {
            if (!saved) {
                OutlinedButton({ confirm = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium) {
                    Symbol(R.drawable.ic_bookmark_add)
                    Text("  Guardar en Mis rutas")
                }
            }
            WiseButton("Ajustar puntos o planificador", R.drawable.ic_tune, secondary = true, onClick = onAdjust)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ResultMap(route: Route, expanded: Boolean, toggle: () -> Unit, modifier: Modifier) {
    var recenter by remember { mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh)) {
        WiseMapView(emptyList(), null, null, null, { _, _ -> }, route = route, showZoom = expanded,
            recenter = recenter, modifier = Modifier.fillMaxSize())
        Tag("${formatDuration(route.duracionMin)}   ·   ${route.distance}", Modifier.padding(12.dp),
            colors.surface, colors.onSurface, R.drawable.ic_schedule)
        Column(Modifier.align(Alignment.TopEnd).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = MaterialTheme.shapes.small, shadowElevation = 2.dp) {
                ActionIcon(if (expanded) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen,
                    if (expanded) "Cerrar mapa" else "Ver mapa ampliado", onClick = toggle)
            }
            Surface(shape = MaterialTheme.shapes.small, shadowElevation = 2.dp) {
                ActionIcon(R.drawable.ic_my_location, "Centrar trayecto") { recenter++ }
            }
        }
        Tag(route.criterio.replaceFirstChar { it.uppercase() }, Modifier.align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = 10.dp), colors.surface, colors.primary, R.drawable.ic_check_circle)
    }
}

@Composable
private fun JourneyEndpoints(route: Route) {
    val colors = MaterialTheme.colorScheme
    val now = remember(route.savedKey()) { LocalTime.now() }
    val formatter = DateTimeFormatter.ofPattern("HH:mm")
    listOf(route.origen, route.destino).forEachIndexed { index, name ->
        val start = index == 0
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EndpointBadge(if (start) "A" else "B")
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row {
                    Text(if (start) "ORIGEN" else "DESTINO", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                        color = colors.secondary)
                    Text(if (start) "Salida ${now.format(formatter)}" else
                        "Llegada ~${now.plusMinutes(route.duracionMin.roundToInt().toLong()).format(formatter)}",
                        style = MaterialTheme.typography.labelSmall, color = if (start) colors.primary else colors.secondary)
                }
                Text(name, style = MaterialTheme.typography.titleMedium)
                val point = if (start) route.trayecto.firstOrNull() else route.trayecto.lastOrNull()
                if (point != null) Text(point.label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RowScope.MetricBox(icon: Int, label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.weight(1f).background(colors.surfaceContainerLow, MaterialTheme.shapes.small).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Symbol(icon, color = colors.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
        }
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun TransportAndCostPanel(
    route: Route, vehicle: Vehicle?, vehicles: List<Vehicle>, fromLibrary: Boolean,
    onTransport: (MobilityMode, String?) -> Unit
) {
    val cost = route.coste
    if (fromLibrary && cost == null) return
    val colors = MaterialTheme.colorScheme
    val kcal = cost?.unidad == CostUnit.KCAL
    val (icon, title) = when {
        cost == null -> R.drawable.ic_swap_horiz to "Cambiar transporte"
        kcal -> R.drawable.ic_ecg_heart to "Gasto calórico"
        else -> R.drawable.ic_euro to "Coste estimado del trayecto"
    }
    Column(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, MaterialTheme.shapes.medium).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Symbol(icon, color = colors.primary)
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        if (!fromLibrary) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Tag(route.transport, Modifier.align(Alignment.CenterVertically), colors.primary, colors.onPrimary, route.modeIcon)
                vehicles.filter { it.nombre != route.vehiculo }.forEach { v ->
                    val mode = v.mode ?: return@forEach
                    FilterPill(v.nombre, false, v.icon) { onTransport(mode, v.nombre) }
                }
                listOf(MobilityMode.BICICLETA, MobilityMode.A_PIE).filter { it.valor != route.movilidad }.forEach { mode ->
                    FilterPill(mode.valor.replaceFirstChar { it.uppercase() }, false, mode.icon) { onTransport(mode, null) }
                }
            }
            Text("Al elegir otro transporte se recalculará la ruta.", style = MaterialTheme.typography.labelSmall,
                color = colors.secondary)
        }
        if (cost == null) return@Column
        WiseCard(padding = 12.dp, spacing = 6.dp) {
            Text(if (kcal) "Esfuerzo estimado" else "Coste estimado total",
                style = MaterialTheme.typography.bodyMedium, color = colors.secondary)
            Text(formatCost(cost), style = MaterialTheme.typography.headlineSmall, color = colors.primary)
            HorizontalDivider()
            DetailRow("Transporte", route.transport)
            if (vehicle != null && !kcal) {
                DetailRow("Consumo medio", vehicle.consumptionLabel)
                DetailRow("Tipo de energía", if (vehicle.electric) "Electricidad" else "Combustible")
            }
            if (cost.precioUnitarioAplicado > 0) {
                DetailRow(if (kcal) "Peso de referencia" else "Precio aplicado",
                    String.format(spanish, if (kcal) "%.0f %s" else "%.3f %s", cost.precioUnitarioAplicado, cost.etiquetaUnidadPrecio))
            }
            if (!kcal && vehicle?.consumoMedio != null) {
                DetailRow("Consumo total", String.format(spanish, "%.2f %s", route.distanciaKm * vehicle.consumoMedio / 100,
                    if (vehicle.electric) "kWh" else "L"))
            }
        }
        Text(when {
            kcal -> "Estimación según la distancia, el peso de referencia y el modo de transporte."
            cost.etiquetaUnidadPrecio.contains("MWh") -> "Estimación basada en el precio de referencia de la electricidad. El importe real depende de tu tarifa."
            else -> "Estimación según el precio medio del combustible. El precio puede variar en cada estación."
        }, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        Text(value, Modifier.weight(1.2f), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
    }
}

private val RouteCoordinate.label get() = String.format(Locale.ROOT, "%.5f, %.5f", latitude, longitude)

@Composable
private fun TrackPoints(route: Route) {
    val colors = MaterialTheme.colorScheme
    WiseCard {
        val points = route.trayecto
        val stops = listOf(0, points.lastIndex / 2, points.lastIndex).distinct()
        stops.forEach { index ->
            val start = index == 0
            val end = index == points.lastIndex
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(when { start -> R.drawable.ic_near_me; end -> R.drawable.ic_sports_score; else -> R.drawable.ic_straight },
                    36.dp, !start && !end)
                Column(Modifier.weight(1f)) {
                    Text(when { start -> route.origen; end -> route.destino; else -> "Punto intermedio" },
                        style = MaterialTheme.typography.titleSmall)
                    Text(points[index].label, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
                }
                if (start || end) Text(if (start) "Salida" else "Llegada", style = MaterialTheme.typography.labelSmall, color = colors.primary)
            }
        }
    }
}

private fun share(context: Context, route: Route) {
    val summary = listOfNotNull(route.title, route.transport, route.distance,
        formatDuration(route.duracionMin), route.coste?.let(::formatCost)).joinToString(" · ")
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, summary)
    context.startActivity(Intent.createChooser(intent, "Compartir ruta"))
}

private fun navigate(context: Context, route: Route) {
    val mode = when (MobilityMode.fromString(route.movilidad)) {
        MobilityMode.A_PIE -> "walking"
        MobilityMode.BICICLETA -> "bicycling"
        else -> "driving"
    }
    val uri = "https://www.google.com/maps/dir/".toUri().buildUpon()
        .appendQueryParameter("api", "1")
        .appendQueryParameter("origin", route.trayecto.first().label)
        .appendQueryParameter("destination", route.trayecto.last().label)
        .appendQueryParameter("travelmode", mode)
        .appendQueryParameter("dir_action", "navigate").build()
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No hay una aplicación para abrir la navegación.", Toast.LENGTH_LONG).show()
    }
}
