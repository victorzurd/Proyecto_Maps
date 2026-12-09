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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
    onRefresh: () -> Unit,
    onGoToAccount: () -> Unit,
    onDismissBanner: () -> Unit,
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
                    text = "Vehículos (HU-09 / HU-10)",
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

        uiState.banner?.let { banner ->
            StatusBannerCard(banner = banner, onDismiss = onDismissBanner)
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
                    Text("Alta de vehículo (HU-09)", style = MaterialTheme.typography.titleMedium)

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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = uiState.tipoEnergiaInput == "combustible",
                                onClick = { onTipoEnergiaChange("combustible") },
                                label = { Text("Combustible (L/100km)") }
                            )
                            FilterChip(
                                selected = uiState.tipoEnergiaInput == "electricidad",
                                onClick = { onTipoEnergiaChange("electricidad") },
                                label = { Text("Eléctrico (kWh/100km)") }
                            )
                        }

                        OutlinedTextField(
                            value = uiState.consumoInput,
                            onValueChange = onConsumoChange,
                            label = { Text("Consumo medio") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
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

            // Lista vehiculos
            Text("Tus vehículos (HU-10)", style = MaterialTheme.typography.titleMedium)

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
                        VehicleCard(vehicle = v)
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleCard(vehicle: Vehicle) {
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
        }
    }
}
