package es.uji.wise.maps.ui.routes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.model.*
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.*
import es.uji.wise.maps.ui.vehicles.*
import java.util.Locale
import kotlin.math.roundToInt

internal val spanish = Locale.forLanguageTag("es-ES")
internal val Route.title get() = "$origen → $destino"
internal val Route.distance get() = String.format(spanish, "%.1f km", distanciaKm)
internal val Route.transport get() = vehiculo ?: movilidad.replaceFirstChar { it.uppercase() }
internal val Route.modeIcon get() = MobilityMode.fromString(movilidad)?.icon ?: R.drawable.ic_route
internal val RouteType.icon get() = when (this) {
    RouteType.FASTEST -> R.drawable.ic_bolt
    RouteType.SHORTEST -> R.drawable.ic_straighten
    RouteType.CHEAPEST -> R.drawable.ic_savings
}

internal fun formatDuration(minutes: Double): String {
    val total = minutes.roundToInt().coerceAtLeast(1)
    return if (total >= 60) "${total / 60} h ${total % 60} min" else "$total min"
}

internal fun formatCost(cost: RouteCost): String = when (cost.unidad) {
    CostUnit.EUROS -> String.format(spanish, "%.2f €", cost.valor)
    CostUnit.KCAL -> String.format(spanish, "%.0f kcal", cost.valor)
}

@Composable
fun RouteScreen(
    uiState: RouteUiState,
    places: List<PlaceOfInterest>,
    onOriginSelected: (String) -> Unit,
    onDestinationSelected: (String) -> Unit,
    onSwapPlaces: () -> Unit,
    onMobilitySelected: (MobilityMode) -> Unit,
    onVehicleSelected: (String?) -> Unit,
    onCriterionSelected: (RouteType) -> Unit,
    onUseDefaultPreferencesChanged: (Boolean) -> Unit,
    onCalculateRoute: () -> Unit,
    onSaveRoute: () -> Unit,
    onToggleSavedRouteFavorite: (SavedRouteKey) -> Unit,
    onRefreshSavedRoutes: () -> Unit,
    onSelectSavedRoute: (SavedRouteKey) -> Unit,
    onCloseSavedRoute: () -> Unit,
    onRequestSavedRouteDeletion: (SavedRouteKey) -> Unit,
    onConfirmSavedRouteDeletion: () -> Unit,
    onCancelSavedRouteDeletion: () -> Unit,
    onDismissSavedRoutesBanner: () -> Unit,
    onGoToPlaces: () -> Unit,
    onGoToVehicles: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var savedTab by rememberSaveable { mutableStateOf(false) }
    var showResult by rememberSaveable { mutableStateOf(uiState.route != null || uiState.isCalculating) }
    val detail = if (savedTab) uiState.selectedSavedRoute else uiState.route.takeIf { showResult }
    fun planner() {
        onCloseSavedRoute()
        onDismissBanner()
        savedTab = false
        showResult = false
    }
    fun saved() {
        onCloseSavedRoute()
        onRefreshSavedRoutes()
        savedTab = true
    }
    fun choose(mode: MobilityMode, name: String?) {
        onUseDefaultPreferencesChanged(false)
        onMobilitySelected(mode)
        onVehicleSelected(name)
    }
    BackHandler(savedTab || detail != null) {
        if (savedTab && detail != null) onCloseSavedRoute() else planner()
    }
    uiState.savedRoutePendingDeletion?.let { route ->
        DeleteDialog("¿Eliminar ruta guardada?", "Se eliminará «${route.title}» (${route.transport} · ${route.criterio}).",
            onConfirmSavedRouteDeletion, onCancelSavedRouteDeletion)
    }
    Column(modifier.padding(top = 6.dp)) {
        Segments(listOf("Planificar ruta" to R.drawable.ic_add_road, "Mis rutas" to R.drawable.ic_route),
            if (savedTab) 1 else 0, Modifier.padding(horizontal = 16.dp)) {
            if (it == 0) planner() else saved()
        }
        when {
            detail != null -> RouteDetail(
                route = detail, vehicles = uiState.vehicles, fromLibrary = savedTab, saved = savedTab || uiState.isRouteSaved,
                banner = if (savedTab) uiState.savedRoutesBanner else uiState.banner,
                onDismiss = if (savedTab) onDismissSavedRoutesBanner else onDismissBanner,
                onBack = { if (savedTab) onCloseSavedRoute() else planner() },
                onSave = onSaveRoute, onFavorite = { onToggleSavedRouteFavorite(detail.savedKey()) },
                onDelete = { onRequestSavedRouteDeletion(detail.savedKey()) },
                onAdjust = { planner() },
                onTransport = { mode, name ->
                    choose(mode, name)
                    showResult = true
                    onCalculateRoute()
                }
            )
            savedTab -> SavedRoutesScreen(uiState, onRefreshSavedRoutes, onSelectSavedRoute,
                onToggleSavedRouteFavorite, onRequestSavedRouteDeletion, onDismissSavedRoutesBanner, ::planner)
            else -> RoutePlanner(uiState, places, onOriginSelected, onDestinationSelected, onSwapPlaces,
                ::choose, { onUseDefaultPreferencesChanged(false); onCriterionSelected(it) },
                onUseDefaultPreferencesChanged, {
                    showResult = true
                    onCalculateRoute()
                }, onGoToPlaces, onGoToVehicles, onDismissBanner)
        }
    }
}
