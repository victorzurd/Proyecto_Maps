package es.uji.wise.maps.ui.vehicles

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.KeyboardType
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.TipoEnergia


@Composable
fun VehiclesScreen(
    uiState: VehiclesUiState,
    activeName: String?,
    onNameChange: (String) -> Unit,
    onTipoChange: (String) -> Unit,
    onTipoEnergiaChange: (String) -> Unit,
    onConsumoChange: (String) -> Unit,
    onStartEditing: (Vehicle) -> Unit,
    onEditDraftChange: (VehicleEditDraft) -> Unit,
    onCancelEditing: () -> Unit,
    onSubmit: (makeDefault: Boolean) -> Boolean,
    onUseForRoute: (Vehicle) -> Unit,
    onRefresh: () -> Unit,
    onGoToAccount: () -> Unit,
    onDismissBanner: () -> Unit,
    onRequestDelete: (Vehicle) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onToggleFavorite: (Vehicle) -> Unit,
    modifier: Modifier = Modifier
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    val draft = uiState.editDraft
    val colors = MaterialTheme.colorScheme
    val vehicles = uiState.vehicles
    val default = vehicles.find { it.nombre.equals(uiState.defaultMobility, true) }
    val active = vehicles.find { it.nombre.equals(activeName, true) }

    if (adding || draft != null) {
        val cancel = {
            adding = false
            onCancelEditing()
        }
        BackHandler(onBack = cancel)
        VehicleEditor(
            uiState, modifier, isDefault = draft != null && default == draft.vehicle,
            onType = onTipoChange,
            onName = { if (draft != null) onEditDraftChange(draft.copy(name = it)) else onNameChange(it) },
            onEnergy = { if (draft != null) onEditDraftChange(draft.copy(energy = it)) else onTipoEnergiaChange(it) },
            onConsumption = { if (draft != null) onEditDraftChange(draft.copy(consumption = it)) else onConsumoChange(it) },
            onSubmit = { if (onSubmit(it)) adding = false },
            onCancel = cancel, onDismiss = onDismissBanner
        )
        return
    }

    uiState.vehiclePendingDeletion?.let { vehicle ->
        DeleteDialog("¿Eliminar vehículo?", "Se eliminará «${vehicle.nombre}» de tus vehículos.",
            onConfirmDelete, onCancelDelete)
    }
    LazyColumn(modifier, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp, top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            VehicleHero(active?.nombre ?: activeName?.replaceFirstChar { it.uppercase() } ?: "Sin transporte seleccionado",
                active?.icon ?: MobilityMode.fromString(activeName.orEmpty())?.icon ?: R.drawable.ic_directions_car,
                "Vehículo activo", "Sincronizado con el planificador de rutas")
        }
        uiState.banner?.let { banner -> item { StatusBannerCard(banner, onDismissBanner) } }
        item {
            SectionTitle("Predeterminado para rutas") {
                TextButton(onGoToAccount, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Symbol(R.drawable.ic_verified, 16.dp)
                    Text(" Principal", style = MaterialTheme.typography.labelSmall)
                }
            }
            if (default != null) {
                VehicleCard(default, featured = true, active = active == default, isDefault = true,
                    onEdit = { onStartEditing(default) }, onFavorite = { onToggleFavorite(default) },
                    onDelete = { onRequestDelete(default) }, onUse = { onUseForRoute(default) })
            } else {
                WiseCard(Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onGoToAccount)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconTile(MobilityMode.fromString(uiState.defaultMobility.orEmpty())?.icon ?: R.drawable.ic_star_fill)
                        Column(Modifier.weight(1f)) {
                            Text(uiState.defaultMobility?.replaceFirstChar { it.uppercase() } ?: "Elegir transporte",
                                style = MaterialTheme.typography.titleSmall)
                            Text("Configurar preferencias en Perfil", style = MaterialTheme.typography.bodySmall, color = colors.secondary)
                        }
                        Symbol(R.drawable.ic_chevron_right)
                    }
                }
            }
        }
        item {
            SectionTitle("Mis vehículos") {
                Text("${vehicles.size} registrados", style = MaterialTheme.typography.labelMedium, color = colors.secondary)
                ActionIcon(R.drawable.ic_refresh, "Actualizar vehículos", onClick = onRefresh)
            }
        }
        if (vehicles.isEmpty()) item {
            InfoPanel("Añade tu coche, bicicleta o modo a pie para elegirlo al planificar una ruta.",
                "Tu garaje está vacío")
        }
        items(vehicles, key = { it.nombre }) { vehicle ->
            VehicleCard(vehicle, featured = false, active = active == vehicle, isDefault = default == vehicle,
                onEdit = { onStartEditing(vehicle) }, onFavorite = { onToggleFavorite(vehicle) },
                onDelete = { onRequestDelete(vehicle) }, onUse = { onUseForRoute(vehicle) })
        }
        item {
            Surface(onClick = {
                onDismissBanner()
                onNameChange("")
                onTipoChange("coche")
                onTipoEnergiaChange("combustible")
                onConsumoChange("")
                adding = true
            }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, colors.surfaceContainer), shadowElevation = 1.dp) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(R.drawable.ic_add)
                    Column(Modifier.weight(1f)) {
                        Text("Añadir nuevo vehículo", style = MaterialTheme.typography.titleSmall)
                        Text("Coche, bicicleta o senderismo", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Symbol(R.drawable.ic_chevron_right, color = colors.secondary)
                }
            }
        }
    }
}

@Composable
internal fun VehicleHero(title: String, icon: Int, eyebrow: String? = null, subtitle: String? = null, id: Int? = null) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(
        Brush.horizontalGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainerHigh,
            colors.primaryContainer)), MaterialTheme.shapes.medium).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(44.dp).background(colors.primary, if (eyebrow == null) MaterialTheme.shapes.small else CircleShape),
            contentAlignment = Alignment.Center) {
            Symbol(icon, 22.dp, colors.onPrimary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (eyebrow != null) Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (id != null) Tag("#V-$id")
        if (eyebrow != null) Tag("● En uso", color = colors.primary, ink = colors.onPrimary)
    }
}

@Composable
private fun VehicleCard(
    vehicle: Vehicle, featured: Boolean, active: Boolean, isDefault: Boolean,
    onEdit: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit, onUse: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    WiseCard(padding = 14.dp, spacing = 8.dp,
        border = if (active && !featured) BorderStroke(1.dp, colors.primary.copy(.25f)) else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(vehicle.icon, if (featured) 56.dp else 48.dp, active || featured)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(vehicle.category.uppercase(), Modifier.background(
                    if (vehicle.electric) colors.primaryContainer else colors.surfaceContainerHigh,
                    RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall)
                Text(vehicle.nombre, style = if (featured) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (isDefault) Text("Predeterminado", style = MaterialTheme.typography.bodySmall, color = colors.primary)
            }
            ActionIcon(R.drawable.ic_edit, "Editar ${vehicle.nombre}", onClick = onEdit)
            if (!featured) ActionIcon(R.drawable.ic_delete, "Eliminar ${vehicle.nombre}", colors.error, onDelete)
        }
        Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, RoundedCornerShape(8.dp))
            .padding(9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Symbol(vehicle.energyIcon, 18.dp, colors.primary)
            Text(if (vehicle.mode == MobilityMode.COCHE) "Consumo medio" else "Gasto energético",
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(vehicle.consumptionLabel, style = MaterialTheme.typography.titleSmall,
                color = if (active) colors.primary else colors.onSurface)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (featured) {
                Symbol(R.drawable.ic_check_circle, 16.dp, colors.primary)
                Text("  Selección predeterminada", Modifier.weight(1f), color = colors.primary, style = MaterialTheme.typography.labelSmall)
                Tag("Configurado")
            } else {
                FavoriteAction(vehicle.favorito, vehicle.nombre, onFavorite)
                if (active) Text("Activo en ruta", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Spacer(Modifier.weight(1f))
                FilledTonalButton(onUse, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (active) colors.primary else colors.surfaceContainerHigh,
                        contentColor = if (active) colors.onPrimary else colors.onSurface)) {
                    Symbol(if (active) R.drawable.ic_check else R.drawable.ic_touch_app, 16.dp)
                    Text(if (active) " En uso" else " Seleccionar para ruta", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
