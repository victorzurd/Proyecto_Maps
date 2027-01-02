package es.uji.wise.maps.ui.places

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.*
import es.uji.wise.maps.ui.map.WiseMapView
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

private enum class SortOrder(val label: String) {
    FAVORITES("Favoritos"), DISTANCE("Distancia"), NAME("Nombre"), RECENT("Recientes")
}

internal fun PlaceOfInterest.coordinates(): String =
    String.format(Locale.ROOT, "%.4f° %s, %.4f° %s",
        abs(latitud), if (latitud < 0) "S" else "N", abs(longitud), if (longitud < 0) "O" else "E")

private fun String.searchKey() = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "")

private fun PlaceOfInterest.distanceTo(other: PlaceOfInterest): Float {
    val result = FloatArray(1)
    android.location.Location.distanceBetween(latitud, longitud, other.latitud, other.longitud, result)
    return result[0] / 1000f
}

@Composable
fun PlacesScreen(
    uiState: PlacesUiState,
    onRefresh: () -> Unit,
    onSelectPlaceOnMap: (PlaceOfInterest) -> Unit,
    onToggleFavorite: (PlaceOfInterest) -> Unit,
    onRequestDelete: (PlaceOfInterest) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onGoToMap: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val places = uiState.places
    var query by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var order by rememberSaveable { mutableStateOf(SortOrder.FAVORITES) }
    var options by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var center by rememberSaveable { mutableStateOf<String?>(null) }
    val reference = places.find { it.nombre == center } ?: places.firstOrNull()
    val shown = remember(places, query, favorites, order, reference) {
        val key = query.trim().searchKey()
        val matches = places.filter {
            (!favorites || it.favorito) && (key.isEmpty() || it.nombre.searchKey().contains(key) ||
                "${it.latitud}, ${it.longitud}".contains(key) || it.coordinates().lowercase().contains(key))
        }
        when (order) {
            SortOrder.FAVORITES -> matches
            SortOrder.NAME -> matches.sortedBy { it.nombre.searchKey() }
            SortOrder.DISTANCE -> matches.sortedBy { reference?.distanceTo(it) }
            SortOrder.RECENT -> matches.sortedByDescending { it.ordenAlta }
        }
    }
    BackHandler(expanded) { expanded = false }
    uiState.placePendingDeletion?.let { place ->
        DeleteDialog("¿Eliminar lugar?", "Se eliminará «${place.nombre}» de tus lugares.", onConfirmDelete, onCancelDelete)
    }
    BoxWithConstraints(modifier) {
        val dual = maxWidth >= 600.dp
        val listWidth = if (dual) 360.dp else maxWidth
        if (dual || expanded) {
            PlacesMap(shown, expanded, { expanded = !expanded },
                Modifier.fillMaxSize().padding(start = if (dual && !expanded) listWidth else 0.dp).padding(12.dp))
        }
        if (expanded) return@BoxWithConstraints
        Box(Modifier.width(listWidth).fillMaxHeight()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp,
                top = 6.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Surface(shape = CircleShape, shadowElevation = 3.dp) {
                        WiseInput(query, { query = it }, "Buscar por nombre o coordenadas", icon = R.drawable.ic_search,
                            rounded = true) {
                            if (query.isNotEmpty()) ActionIcon(R.drawable.ic_close, "Borrar búsqueda") { query = "" }
                            VerticalDivider(Modifier.height(20.dp))
                            ActionIcon(R.drawable.ic_tune, "Opciones de lugares", colors.primary) { options = true }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterPill("Todos  ${places.size}", !favorites) { favorites = false }
                        FilterPill("Favoritos  ${places.count { it.favorito }}", favorites, R.drawable.ic_star_fill) { favorites = true }
                        FilterPill("Recientes", order == SortOrder.RECENT, R.drawable.ic_explore) {
                            order = if (order == SortOrder.RECENT) SortOrder.FAVORITES else SortOrder.RECENT
                        }
                    }
                }
                uiState.banner?.let { banner -> item { StatusBannerCard(banner, onDismissBanner) } }
                if (!dual) item {
                    PlacesMap(shown, false, { expanded = true }, Modifier.fillMaxWidth().height(176.dp))
                }
                item {
                    SectionTitle("Puntos guardados") {
                        Text(if (shown.size == 1) "1 resultado" else "${shown.size} resultados", style = MaterialTheme.typography.labelSmall, color = colors.secondary)
                        Box {
                            TextButton({ options = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Symbol(R.drawable.ic_sort, 16.dp)
                                Spacer(Modifier.width(4.dp))
                                Text(order.label, style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(options, { options = false }) {
                                SortOrder.entries.forEach { sort ->
                                    DropdownMenuItem(text = { Text(sort.label) }, onClick = {
                                        order = sort
                                        if (sort == SortOrder.DISTANCE) center = reference?.nombre
                                        options = false
                                    })
                                }
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text("Actualizar") }, leadingIcon = { Symbol(R.drawable.ic_refresh) },
                                    onClick = { options = false; onRefresh() })
                            }
                        }
                    }
                    if (order == SortOrder.DISTANCE && reference != null) {
                        Text("En línea recta desde ${reference.nombre}", color = colors.secondary,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (shown.isEmpty()) item {
                    WiseCard {
                        Text(if (places.isEmpty()) "Todavía no tienes lugares" else "Sin resultados",
                            style = MaterialTheme.typography.titleMedium)
                        if (places.isEmpty()) {
                            Text("Añade tu primer punto por topónimo o coordenadas.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            TextButton({ query = ""; favorites = false }) { Text("Quitar filtros") }
                        }
                    }
                }
                items(shown, key = { it.nombre }) { place ->
                    PlaceCard(place, if (order == SortOrder.DISTANCE) reference?.distanceTo(place) else null,
                        { onSelectPlaceOnMap(place) }, { onToggleFavorite(place) }, { onRequestDelete(place) },
                        { center = place.nombre; order = SortOrder.DISTANCE })
                }
            }
            ExtendedFloatingActionButton(
                text = { Text("Añadir POI") }, icon = { Symbol(R.drawable.ic_add_location_alt, 24.dp) },
                onClick = onGoToMap, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                containerColor = colors.primary, contentColor = colors.onPrimary, shape = MaterialTheme.shapes.medium
            )
        }
    }
}

@Composable
private fun PlacesMap(places: List<PlaceOfInterest>, expanded: Boolean, toggle: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh)) {
        WiseMapView(places, null, null, null, { _, _ -> }, overview = true, showZoom = expanded,
            modifier = Modifier.fillMaxSize())
        Tag(if (places.size == 1) "●  1 POI visible" else "●  ${places.size} POI visibles", Modifier.padding(12.dp), colors.surface, colors.onSurface)
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x990B1C30))))
            .padding(start = 12.dp, end = 12.dp, top = 32.dp, bottom = 30.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.background(colors.primary, CircleShape).size(32.dp), contentAlignment = Alignment.Center) {
                Symbol(R.drawable.ic_near_me, 18.dp, colors.onPrimary)
            }
            Column(Modifier.weight(1f)) {
                Text("Mis lugares", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text("${places.size} puntos en el mapa", style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
            TextButton(toggle, shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.textButtonColors(containerColor = Color.White.copy(alpha = .24f), contentColor = Color.White)) {
                Symbol(if (expanded) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen, 18.dp)
                Text(if (expanded) " Volver" else " Ver mapa", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PlaceCard(
    place: PlaceOfInterest, distance: Float?, open: () -> Unit, favorite: () -> Unit, delete: () -> Unit,
    fromHere: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val photo = remember(place) {
        when {
            place.distanceTo(PlaceOfInterest("", 39.9864, -0.0513)) < 1.0 -> R.drawable.poi_castellon
            place.distanceTo(PlaceOfInterest("", 39.462, -0.362)) < 4 -> R.drawable.poi_valencia
            place.distanceTo(PlaceOfInterest("", 40.3585, 0.4022)) < 2 -> R.drawable.poi_peniscola
            else -> null
        }
    }
    WiseCard(padding = 12.dp, spacing = 4.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.padding(start = 4.dp, top = 4.dp).size(80.dp).clip(MaterialTheme.shapes.small)
                .background(colors.primaryContainer).clickable(onClickLabel = "Ver en mapa", onClick = open),
                contentAlignment = Alignment.Center) {
                if (photo != null) Image(painterResource(photo), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Symbol(R.drawable.ic_location_on_fill, 36.dp, colors.primary)
                if (distance != null) Text(String.format(Locale.forLanguageTag("es"), "%.1f km", distance),
                    Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color.Black.copy(.64f), RoundedCornerShape(4.dp))
                        .padding(3.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(place.nombre, Modifier.weight(1f).clickable(onClick = open), style = MaterialTheme.typography.titleMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    FavoriteAction(place.favorito, place.nombre, favorite)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Symbol(R.drawable.ic_pin_drop, 16.dp, colors.primary)
                    Text(place.coordinates(), style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace, color = colors.secondary)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(fromHere) { Text("Distancia desde aquí", style = MaterialTheme.typography.labelSmall) }
            Spacer(Modifier.weight(1f))
            ActionIcon(R.drawable.ic_edit, "Editar una copia de ${place.nombre}", colors.primary, open)
            ActionIcon(R.drawable.ic_delete, "Eliminar ${place.nombre}", colors.error, delete)
        }
    }
}
