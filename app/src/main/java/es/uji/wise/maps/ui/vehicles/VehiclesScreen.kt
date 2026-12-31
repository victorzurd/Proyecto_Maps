package es.uji.wise.maps.ui.vehicles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.ui.components.StatusBannerCard
import es.uji.wise.maps.ui.theme.WiseIcons
import es.uji.wise.maps.ui.theme.WiseOnOrangeContainer
import es.uji.wise.maps.ui.theme.WiseOrange
import es.uji.wise.maps.ui.theme.WiseOrangeContainer
import es.uji.wise.maps.ui.theme.WisePlum
import es.uji.wise.maps.ui.theme.WiseTeal
import es.uji.wise.maps.ui.theme.WiseTealContainer

@Composable
fun VehiclesScreen(
    uiState: VehiclesUiState,
    isAuthenticated: Boolean,
    onNameChange: (String) -> Unit,
    onTipoChange: (String) -> Unit,
    onTipoEnergiaChange: (String) -> Unit,
    onConsumoChange: (String) -> Unit,
    onAddVehicle: () -> Unit,
    onStartEditing: (Vehicle) -> Unit,
    onEditDraftChange: (VehicleEditDraft) -> Unit,
    onCancelEditing: () -> Unit,
    onSaveEdit: () -> Unit,
    onSelectDefaultMobility: (String) -> Unit,
    onRefresh: () -> Unit,
    onGoToAccount: () -> Unit,
    onDismissBanner: () -> Unit,
    onDeleteVehicle: ((Vehicle) -> Unit)? = null,
    onRequestDelete: ((Vehicle) -> Unit)? = null,
    onConfirmDelete: () -> Unit = {},
    onCancelDelete: () -> Unit = {},
    onToggleFavorite: (Vehicle) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Vehículos",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${uiState.vehicles.size} registrados · favoritos primero",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(onClick = onRefresh) {
                Icon(imageVector = WiseIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Actualizar")
            }
        }

        if (uiState.editDraft == null) {
            uiState.banner?.let { banner ->
                StatusBannerCard(banner = banner, onDismiss = onDismissBanner)
            }
        }

        if (!isAuthenticated) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Inicia sesión para gestionar tus vehículos", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onGoToAccount) {
                        Text("Ir a Cuenta")
                    }
                }
            }
        } else {
            // Formulario alta
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Alta de vehículo", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = uiState.nameInput,
                        onValueChange = onNameChange,
                        label = { Text("Nombre del vehículo") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.tipoInput == "coche",
                            onClick = { onTipoChange("coche") },
                            label = { Text("Coche") }
                        )
                        FilterChip(
                            selected = uiState.tipoInput == "bicicleta",
                            onClick = { onTipoChange("bicicleta") },
                            label = { Text("Bicicleta") }
                        )
                    }

                    if (uiState.tipoInput == "coche") {
                        VehicleEnergyFields(
                            energy = uiState.tipoEnergiaInput,
                            consumption = uiState.consumoInput,
                            onEnergyChange = onTipoEnergiaChange,
                            onConsumptionChange = onConsumoChange
                        )
                    }

                    Button(
                        onClick = onAddVehicle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = WiseIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar vehículo")
                    }
                }
            }

            // Modo general por defecto (HU-21)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Por defecto:", style = MaterialTheme.typography.labelLarge)
                FilterChip(
                    selected = uiState.defaultMobility.equals("a pie", ignoreCase = true),
                    onClick = { onSelectDefaultMobility("a pie") },
                    label = { Text("A pie") }
                )
                FilterChip(
                    selected = uiState.defaultMobility.equals("bicicleta", ignoreCase = true),
                    onClick = { onSelectDefaultMobility("bicicleta") },
                    label = { Text("Bicicleta") }
                )
            }

            // Lista vehiculos
            Text("Tus vehículos", style = MaterialTheme.typography.titleMedium)

            if (uiState.vehicles.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "No tienes vehículos dados de alta.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = uiState.vehicles, key = { "${it.ordenAlta}-${it.nombre}" }) { v ->
                        val isDefault = uiState.defaultMobility.equals(v.nombre, ignoreCase = true)
                        VehicleCard(
                            vehicle = v,
                            isDefault = isDefault,
                            onSetDefault = { onSelectDefaultMobility(v.nombre) },
                            onToggleFavorite = { onToggleFavorite(v) },
                            onEdit = { onStartEditing(v) },
                            onDelete = (onRequestDelete ?: onDeleteVehicle)?.let { callback -> { callback(v) } }
                        )
                    }
                }
            }
        }
    }

    val editDraft = uiState.editDraft
    if (isAuthenticated && editDraft != null) {
        AlertDialog(
            onDismissRequest = onCancelEditing,
            title = { Text("Editar vehículo") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.banner?.let { banner ->
                        StatusBannerCard(banner = banner, onDismiss = onDismissBanner)
                    }
                    OutlinedTextField(
                        value = editDraft.name,
                        onValueChange = { onEditDraftChange(editDraft.copy(name = it)) },
                        label = { Text("Nombre del vehículo") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    if (editDraft.vehicle.tipo == "coche") {
                        VehicleEnergyFields(
                            energy = editDraft.energy,
                            consumption = editDraft.consumption,
                            onEnergyChange = { onEditDraftChange(editDraft.copy(energy = it)) },
                            onConsumptionChange = { onEditDraftChange(editDraft.copy(consumption = it)) }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = onSaveEdit) { Text("Guardar cambios") } },
            dismissButton = { TextButton(onClick = onCancelEditing) { Text("Cancelar") } }
        )
    }

    val pendingDeletion = uiState.vehiclePendingDeletion
    if (isAuthenticated && pendingDeletion != null) {
        AlertDialog(
            onDismissRequest = onCancelDelete,
            title = { Text("¿Eliminar vehículo?") },
            text = { Text("Se eliminará \"${pendingDeletion.nombre}\" de tus vehículos.") },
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
}

@Composable
private fun VehicleEnergyFields(
    energy: String?,
    consumption: String,
    onEnergyChange: (String) -> Unit,
    onConsumptionChange: (String) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = energy == "combustible",
            onClick = { onEnergyChange("combustible") },
            label = { Text("Combustible (L/100km)") },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = energy == "electricidad",
            onClick = { onEnergyChange("electricidad") },
            label = { Text("Eléctrico (kWh/100km)") },
            modifier = Modifier.weight(1f)
        )
    }
    OutlinedTextField(
        value = consumption,
        onValueChange = onConsumptionChange,
        label = { Text("Consumo medio") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
}

@Composable
private fun VehicleCard(
    vehicle: Vehicle,
    isDefault: Boolean,
    onSetDefault: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (vehicle.favorito) WiseTealContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (vehicle.favorito) WiseTeal else WisePlum),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = WiseIcons.DirectionsCar,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = vehicle.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (vehicle.favorito) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = WiseOrangeContainer
                        ) {
                            Text(
                                text = "Favorito",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = WiseOnOrangeContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isDefault) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = WiseTealContainer
                        ) {
                            Text(
                                text = "Por defecto",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = WiseTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val extraInfo = buildString {
                    append("Tipo: ${vehicle.tipo.replaceFirstChar { it.uppercase() }}")
                    vehicle.tipoEnergia?.let { append(" · $it") }
                    vehicle.consumoMedio?.let { append(" · $it") }
                }
                Text(
                    text = extraInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (vehicle.favorito) WiseIcons.StarFilled else WiseIcons.StarOutline,
                        contentDescription = if (vehicle.favorito) "Quitar de favoritos" else "Marcar como favorito",
                        tint = if (vehicle.favorito) WiseOrange else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isDefault) {
                    TextButton(onClick = onSetDefault) { Text("Por defecto") }
                }
                TextButton(onClick = onEdit) { Text("Editar") }
                onDelete?.let { action ->
                    TextButton(onClick = action) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
