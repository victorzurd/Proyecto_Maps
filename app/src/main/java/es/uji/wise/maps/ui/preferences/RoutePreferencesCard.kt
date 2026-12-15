package es.uji.wise.maps.ui.preferences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.RouteType
import es.uji.wise.maps.ui.components.StatusBannerCard

@Composable
fun RoutePreferencesCard(viewModel: RoutePreferencesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }

    val mobilityOptions = buildList {
        add(MobilityMode.A_PIE.valor to "A pie")
        add(MobilityMode.BICICLETA.valor to "Bicicleta")
        state.vehicles.forEach { vehicle ->
            add(vehicle.nombre to "${vehicle.nombre} (${vehicle.tipo})")
        }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Tipo de ruta por defecto", style = MaterialTheme.typography.titleMedium)
            state.banner?.let { StatusBannerCard(it, viewModel::dismissBanner) }
            Column(Modifier.selectableGroup()) {
                for (routeType in RouteType.entries) {
                    val selected = state.selected == routeType
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected,
                                enabled = state.selected != null,
                                role = Role.RadioButton,
                                onClick = { viewModel.select(routeType) }
                            )
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null, enabled = state.selected != null)
                        Text(routeType.value.replaceFirstChar { it.uppercase() })
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text("Transporte por defecto", style = MaterialTheme.typography.titleMedium)
            Text(
                text = state.defaultMobility?.let { "Actual: $it" }
                    ?: "Sin transporte por defecto configurado",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(Modifier.selectableGroup()) {
                for ((value, label) in mobilityOptions) {
                    val selected = state.defaultMobility?.equals(value, ignoreCase = true) == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected,
                                enabled = state.selected != null,
                                role = Role.RadioButton,
                                onClick = { viewModel.selectDefaultMobility(value) }
                            )
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null, enabled = state.selected != null)
                        Text(label)
                    }
                }
            }
        }
    }
}
