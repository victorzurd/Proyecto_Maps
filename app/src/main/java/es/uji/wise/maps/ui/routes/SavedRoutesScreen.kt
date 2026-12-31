package es.uji.wise.maps.ui.routes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.ui.components.StatusBannerCard
import es.uji.wise.maps.ui.map.WiseMapView
import es.uji.wise.maps.ui.theme.WiseIcons
import es.uji.wise.maps.ui.theme.WiseOrange
import java.util.Locale

/** HU-18: listado y detalle de las instantáneas de rutas, sin recalcularlas. */
@Composable
internal fun SavedRoutesScreen(
    uiState: RouteUiState,
    onRefresh: () -> Unit,
    onSelect: (SavedRouteKey) -> Unit,
    onToggleFavorite: (SavedRouteKey) -> Unit = {},
    onCloseDetail: () -> Unit,
    onRequestDelete: (SavedRouteKey) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onDismissBanner: () -> Unit,
    onBackToPlanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    uiState.savedRoutePendingDeletion?.let { route ->
        AlertDialog(
            onDismissRequest = onCancelDelete,
            title = { Text("¿Eliminar ruta guardada?") },
            text = {
                Text(
                    "Se eliminará la ruta de ${route.origen} a ${route.destino} " +
                        "(${listOfNotNull(route.movilidad, route.vehiculo, route.criterio).joinToString(" · ")})."
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDelete) { Text("Cancelar") }
            }
        )
    }

    val selected = uiState.selectedSavedRoute
    if (selected != null) {
        Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(onClick = onCloseDetail) { Text("Volver a mis rutas") }
            Text("Ruta guardada", style = MaterialTheme.typography.titleLarge)
            uiState.savedRoutesBanner?.let { StatusBannerCard(it, onDismissBanner) }
            TextButton(onClick = { onRequestDelete(selected.savedKey()) }) {
                Text("Eliminar ruta", color = MaterialTheme.colorScheme.error)
            }
            if (selected.favorito) {
                Text("★ Favorita", color = MaterialTheme.colorScheme.primary)
            }
            RouteResultCard(
                route = selected,
                isRouteSaved = true,
                onSaveRoute = null,
                onToggleFavorite = { onToggleFavorite(selected.savedKey()) }
            )
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Trayecto guardado", style = MaterialTheme.typography.titleMedium)
                    WiseMapView(
                        places = emptyList(),
                        selectedLat = null,
                        selectedLon = null,
                        focusedPlace = null,
                        onMapClick = { _, _ -> },
                        route = selected,
                        modifier = Modifier.fillMaxWidth().height(300.dp).clip(MaterialTheme.shapes.medium)
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBackToPlanner) { Text("Volver a planificar") }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Mis rutas guardadas", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onRefresh) { Text("Actualizar") }
            }
        }
        uiState.savedRoutesBanner?.let { banner ->
            item { StatusBannerCard(banner, onDismissBanner) }
        }
        val error = uiState.savedRoutesError
        if (error != null) {
            item {
                Text(error, color = MaterialTheme.colorScheme.error)
            }
        } else if (uiState.savedRoutes.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Todavía no tienes rutas guardadas.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(
                items = uiState.savedRoutes,
                key = { "${it.ordenAlta}-${it.savedKey()}" }
            ) { route ->
                SavedRouteListItem(
                    route = route,
                    onClick = { onSelect(route.savedKey()) },
                    onToggleFavorite = { onToggleFavorite(route.savedKey()) },
                    onDelete = { onRequestDelete(route.savedKey()) }
                )
            }
        }
    }
}

@Composable
private fun SavedRouteListItem(
    route: Route,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (route.favorito) {
                    Text("★ Favorita", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    "${route.origen} → ${route.destino}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    listOfNotNull(route.movilidad, route.vehiculo, route.criterio).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    listOfNotNull(
                        String.format(Locale.forLanguageTag("es-ES"), "%.1f km", route.distanciaKm),
                        formatDuration(route.duracionMin),
                        route.coste?.let(::formatCost)
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onClick) { Text("Ver trayecto") }
                    TextButton(onClick = onDelete) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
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
