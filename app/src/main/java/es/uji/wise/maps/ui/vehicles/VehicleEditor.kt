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

import androidx.compose.ui.platform.LocalFocusManager

@Composable
internal fun VehicleEditor(
    state: VehiclesUiState, modifier: Modifier, isDefault: Boolean,
    onType: (String) -> Unit, onName: (String) -> Unit, onEnergy: (String) -> Unit,
    onConsumption: (String) -> Unit, onSubmit: (Boolean) -> Unit, onCancel: () -> Unit, onDismiss: () -> Unit
) {
    val draft = state.editDraft
    val editing = draft != null
    val type = draft?.vehicle?.tipo ?: state.tipoInput
    val car = type == MobilityMode.COCHE.valor
    val name = draft?.name ?: state.nameInput
    val energy = if (editing) draft.energy else state.tipoEnergiaInput
    val electric = energy == TipoEnergia.ELECTRICIDAD.valor
    val consumption = draft?.consumption ?: state.consumoInput
    val parsed = consumption.trim().replace(',', '.').toDoubleOrNull()
    val invalid = car && consumption.isNotBlank() && (parsed == null || !parsed.isFinite() || parsed <= 0.0)
    val unit = if (electric) "kWh/100 km" else "L/100 km"
    var makeDefault by rememberSaveable { mutableStateOf(isDefault) }
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    LaunchedEffect(state.banner) { if (state.banner != null) scroll.animateScrollTo(0) }

    Column(modifier.verticalScroll(scroll).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            TextButton(onCancel, contentPadding = PaddingValues(horizontal = 0.dp)) {
                Symbol(R.drawable.ic_arrow_back)
                Text(" Vehículos")
            }
            VehicleHero(if (editing) "Edición de vehículo" else "Añadir vehículo",
                if (editing) R.drawable.ic_edit_road else R.drawable.ic_directions_car,
                id = draft?.vehicle?.ordenAlta)
        }
        state.banner?.let { StatusBannerCard(it, onDismiss) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Tipo de transporte") {
                Text(if (editing) "Tipo registrado" else "Selección obligatoria",
                    style = MaterialTheme.typography.labelSmall, color = colors.primary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeTile("Coche", "Combustible o eléctrico", R.drawable.ic_directions_car,
                    type == "coche", !editing) { onType("coche") }
                ModeTile("Moto", "No disponible", R.drawable.ic_two_wheeler, false, false) {}
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeTile("Furgoneta / Camper", "No disponible", R.drawable.ic_airport_shuttle, false, false) {}
                ModeTile("Bicicleta", "Gasto en kcal", R.drawable.ic_pedal_bike, type == "bicicleta", !editing) {
                    onType("bicicleta")
                }
            }
            Row {
                ModeTile("Senderismo", "A pie · Gasto en kcal", R.drawable.ic_hiking, type == "a pie", !editing,
                    horizontal = true) { onType("a pie") }
            }
        }
        WiseCard(spacing = 8.dp) {
            SectionTitle("Nombre o modelo") {
                if (name.isNotBlank()) Symbol(R.drawable.ic_verified, 18.dp, colors.primary)
            }
            WiseInput(name, onName, "Nombre del vehículo o modo", icon = R.drawable.ic_badge) {
                if (name.isNotEmpty()) ActionIcon(R.drawable.ic_close, "Borrar nombre") { onName("") }
            }
            Text("El nombre debe ser único para identificarlo en tus rutas.", style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
        }
        if (car) {
            WiseCard {
                SectionTitle("Tipo de energía") {
                    if (electric) Text("Eléctrico", color = colors.primary, style = MaterialTheme.typography.labelSmall)
                }
                Segments(listOf("Gasolina" to R.drawable.ic_local_gas_station, "Electricidad" to R.drawable.ic_bolt),
                    when { electric -> 1; energy == null -> -1; else -> 0 }, solid = true) {
                    onEnergy(if (it == 0) TipoEnergia.COMBUSTIBLE.valor else TipoEnergia.ELECTRICIDAD.valor)
                }
            }
            WiseCard(spacing = 8.dp) {
                SectionTitle("Consumo medio estimado") { Tag(unit) }
                WiseInput(consumption, onConsumption, if (electric) "Ej. 16,8" else "Ej. 6,5",
                    icon = R.drawable.ic_speed, keyboard = KeyboardType.Decimal, error = invalid) {
                    Text(unit, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Symbol(R.drawable.ic_eco, 16.dp, colors.primary)
                    Text(if (invalid) "Introduce un número mayor que 0." else "Necesario para calcular el coste de la ruta.",
                        style = MaterialTheme.typography.bodySmall, color = if (invalid) colors.error else colors.onSurfaceVariant)
                }
            }
            WiseCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconTile(R.drawable.ic_airline_seat_recline_normal, 40.dp, false)
                    Text("Plazas disponibles", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Tag("No disponible", color = colors.surfaceContainer, ink = colors.secondary)
                }
            }
        } else {
            InfoPanel("El gasto calórico se calcula al obtener el trayecto según el modo de transporte.", "Energía en kcal")
        }
        WiseCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconTile(R.drawable.ic_star_fill, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text("Vehículo predeterminado", style = MaterialTheme.typography.titleSmall)
                    Text(if (isDefault) "Para sustituirlo, elige otro transporte en Perfil."
                        else "Seleccionar automáticamente al abrir el planificador.",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Switch(makeDefault, { makeDefault = it }, enabled = !isDefault)
            }
            if (makeDefault) {
                Tag("Prioritario en el planificador", icon = R.drawable.ic_route)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WiseButton(if (editing) "Guardar cambios" else "Añadir vehículo", R.drawable.ic_check_circle, enabled = !invalid) {
                focus.clearFocus()
                onSubmit(makeDefault && !isDefault)
            }
            WiseButton("Cancelar y volver a vehículos", R.drawable.ic_close, secondary = true, onClick = onCancel)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RowScope.ModeTile(
    title: String, description: String, icon: Int, selected: Boolean, enabled: Boolean,
    horizontal: Boolean = false, onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f),
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
        shape = MaterialTheme.shapes.medium, shadowElevation = 1.dp) {
        val labels: @Composable () -> Unit = {
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall,
                    color = if (selected || enabled) colors.onSurface else colors.secondary)
                Text(description, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
            }
        }
        if (horizontal) {
            Row(Modifier.padding(9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, 36.dp, selected)
                Box(Modifier.weight(1f)) { labels() }
                if (selected) Symbol(R.drawable.ic_check_circle_fill, color = colors.primary)
            }
        } else {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconTile(icon, 36.dp, selected)
                    if (selected) Symbol(R.drawable.ic_check_circle_fill, color = colors.primary)
                }
                labels()
            }
        }
    }
}
