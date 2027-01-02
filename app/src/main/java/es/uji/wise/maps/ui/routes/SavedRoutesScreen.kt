package es.uji.wise.maps.ui.routes

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.BuildConfig
import es.uji.wise.maps.model.*
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.*
import es.uji.wise.maps.ui.vehicles.*

@Composable
internal fun SavedRoutesScreen(
    state: RouteUiState, onRefresh: () -> Unit, onSelect: (SavedRouteKey) -> Unit,
    onFavorite: (SavedRouteKey) -> Unit, onDelete: (SavedRouteKey) -> Unit, onDismiss: () -> Unit,
    onNew: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val routes = state.savedRoutes
    val count = routes.count { it.favorito }
    var filter by rememberSaveable { mutableStateOf("Todas") }
    val shown = when (filter) {
        "Todas" -> routes
        "Favoritas" -> routes.filter { it.favorito }
        else -> routes.filter { it.movilidad == filter }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Mis rutas", style = MaterialTheme.typography.headlineMedium)
                    val total = if (routes.size == 1) "1 guardada" else "${routes.size} guardadas"
                    val favorites = if (count == 1) "1 favorita" else "$count favoritas"
                    Text("$total  ·  $favorites", style = MaterialTheme.typography.bodySmall,
                        color = colors.primary)
                }
                Button(onNew, contentPadding = PaddingValues(horizontal = 14.dp), shape = MaterialTheme.shapes.small) {
                    Symbol(R.drawable.ic_add_location_alt, 18.dp)
                    Text(" Nueva ruta", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPill("Todas (${routes.size})", filter == "Todas", R.drawable.ic_check) { filter = "Todas" }
                FilterPill("Favoritas ($count)", filter == "Favoritas", R.drawable.ic_star_fill) { filter = "Favoritas" }
                MobilityMode.entries.forEach { mode ->
                    FilterPill(mode.valor.replaceFirstChar { it.uppercase() }, filter == mode.valor, mode.icon) {
                        filter = mode.valor
                    }
                }
            }
        }
        state.savedRoutesBanner?.let { banner -> item { StatusBannerCard(banner, onDismiss) } }
        if (state.savedRoutesError != null) item { InfoPanel(state.savedRoutesError) }
        else if (shown.isEmpty()) item {
            WiseCard {
                IconTile(R.drawable.ic_bookmark)
                Text(if (routes.isEmpty()) "Todavía no tienes rutas guardadas" else "No hay rutas con este filtro",
                    style = MaterialTheme.typography.titleMedium)
                Text(if (routes.isEmpty()) "Calcula un trayecto y guárdalo para volver a consultarlo."
                    else "Prueba a elegir otra categoría.", style = MaterialTheme.typography.bodyMedium, color = colors.secondary)
                if (routes.isEmpty()) WiseButton("Planificar ruta", R.drawable.ic_add_road, onClick = onNew)
                else TextButton({ filter = "Todas" }) { Text("Ver todas") }
            }
        }
        items(shown, key = { it.ordenAlta }) { route ->
            LibraryCard(route, { onSelect(route.savedKey()) }, { onFavorite(route.savedKey()) },
                { onDelete(route.savedKey()) })
        }
        item {
            TextButton(onRefresh, Modifier.fillMaxWidth()) {
                Symbol(R.drawable.ic_refresh)
                Text(" Actualizar rutas")
            }
        }
        if (BuildConfig.DEBUG) item {
            ScenarioPanel("Simulador de estados especiales", listOf(
                "Lista vacía" to "Todavía no tienes rutas guardadas.",
                "Sin favoritas" to "Marca una ruta con la estrella para verla en Favoritas.",
                "Ruta duplicada" to "Esta ruta ya está guardada.",
                "Sin conexión" to "No se pudieron consultar las rutas guardadas."
            ))
        }
    }
}

@Composable
private fun LibraryCard(route: Route, open: () -> Unit, favorite: () -> Unit, delete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val criterion = RouteType.fromValue(route.criterio)
    val cost = route.coste
    WiseCard(spacing = 10.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RouteThumbnail(route, open)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Tag(criterion?.label() ?: route.criterio, Modifier.weight(1f), icon = criterion?.icon)
                    FavoriteAction(route.favorito, route.title, favorite)
                    ActionIcon(R.drawable.ic_delete, "Eliminar ${route.title}", colors.error, delete)
                }
                Text(route.title, Modifier.clickable(onClick = open), style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Symbol(route.modeIcon, 16.dp, colors.secondary)
                    Text(route.transport, style = MaterialTheme.typography.bodySmall, color = colors.secondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, MaterialTheme.shapes.small).padding(vertical = 10.dp)) {
            Stat("Distancia", route.distance)
            Stat("Tiempo", formatDuration(route.duracionMin))
            Stat(if (cost?.unidad == CostUnit.KCAL) "Esfuerzo" else "Coste est.",
                cost?.let(::formatCost) ?: "—", if (cost?.unidad == CostUnit.KCAL) colors.tertiary else colors.primary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol(R.drawable.ic_history, 16.dp, colors.onSurfaceVariant)
            Text("  Guardada en el dispositivo", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant)
            FilledTonalButton(open, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Text("Ver ruta  ", style = MaterialTheme.typography.labelMedium)
                Symbol(R.drawable.ic_arrow_forward, 16.dp)
            }
        }
    }
}

@Composable
private fun RowScope.Stat(label: String, value: String, ink: Color = MaterialTheme.colorScheme.onSurface) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = ink, textAlign = TextAlign.Center)
    }
}

// Use the saved geometry for a lightweight preview, even when tiles are unavailable.
@Composable
private fun RouteThumbnail(route: Route, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val points = remember(route.trayecto) {
        val path = route.trayecto
        if (path.isEmpty()) return@remember emptyList<Offset>()
        val west = path.minOf { it.longitude }
        val east = path.maxOf { it.longitude }
        val north = path.maxOf { it.latitude }
        val south = path.minOf { it.latitude }
        val scale = kotlin.math.cos(Math.toRadians((north + south) / 2))
        val span = maxOf((east - west) * scale, north - south, 1e-8)
        path.map { p ->
            Offset((.5 + (p.longitude - (east + west) / 2) * scale * .74 / span).toFloat(),
                (.5 - (p.latitude - (north + south) / 2) * .74 / span).toFloat())
        }
    }
    Canvas(Modifier.size(68.dp).clip(MaterialTheme.shapes.small).background(colors.surfaceContainerHigh)
        .clickable(onClickLabel = "Ver ruta", onClick = open)) {
        fun project(p: Offset) = Offset(size.width * p.x, size.height * p.y)
        repeat(5) {
            val x = size.width * (it + .4f) / 5
            drawLine(colors.surface.copy(.65f), Offset(x, 0f), Offset(x - size.width * .3f, size.height), 1.dp.toPx())
            drawLine(colors.surface.copy(.65f), Offset(0f, x), Offset(size.width, x + size.height * .3f), 1.dp.toPx())
        }
        if (points.isEmpty()) return@Canvas
        val path = Path()
        points.forEachIndexed { index, p ->
            val px = project(p)
            if (index == 0) path.moveTo(px.x, px.y) else path.lineTo(px.x, px.y)
        }
        drawPath(path, colors.primary, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(colors.primary, 4.dp.toPx(), project(points.first()))
        drawCircle(colors.tertiary, 4.dp.toPx(), project(points.last()))
    }
}
