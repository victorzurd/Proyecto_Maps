package es.uji.wise.maps.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.uji.wise.maps.ui.auth.AuthScreen
import es.uji.wise.maps.ui.auth.AuthViewModel
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.components.StatusBanner
import es.uji.wise.maps.ui.components.StatusBannerCard
import es.uji.wise.maps.ui.map.MapScreen
import es.uji.wise.maps.ui.places.PlacesScreen
import es.uji.wise.maps.ui.places.PlacesViewModel
import es.uji.wise.maps.ui.preferences.RoutePreferencesCard
import es.uji.wise.maps.ui.preferences.RoutePreferencesViewModel
import es.uji.wise.maps.ui.routes.RouteScreen
import es.uji.wise.maps.ui.routes.RouteViewModel
import es.uji.wise.maps.ui.theme.WiseIcons
import es.uji.wise.maps.ui.theme.WiseOrange
import es.uji.wise.maps.ui.theme.WisePlum
import es.uji.wise.maps.ui.vehicles.VehiclesScreen
import es.uji.wise.maps.ui.vehicles.VehiclesViewModel

enum class WiseDestination(
    val label: String,
    val icon: ImageVector
) {
    ACCOUNT("Cuenta", WiseIcons.Account),
    MAP("Mapa", WiseIcons.MapPin),
    ROUTES("Ruta", WiseIcons.Route),
    PLACES("Lugares", WiseIcons.PlacesList),
    VEHICLES("Vehículos", WiseIcons.DirectionsCar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WiseMapsApp(
    appContainer: WiseAppContainer = WiseAppGraph.container
) {
    val authViewModel: AuthViewModel = viewModel(factory = appContainer.authViewModelFactory)
    val placesViewModel: PlacesViewModel = viewModel(factory = appContainer.placesViewModelFactory)
    val vehiclesViewModel: VehiclesViewModel = viewModel(factory = appContainer.vehiclesViewModelFactory)
    val routeViewModel: RouteViewModel = viewModel(factory = appContainer.routeViewModelFactory)

    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val placesState by placesViewModel.uiState.collectAsStateWithLifecycle()
    val vehiclesState by vehiclesViewModel.uiState.collectAsStateWithLifecycle()
    val routeState by routeViewModel.uiState.collectAsStateWithLifecycle()
    val recoveryMessage by appContainer.recoveryMessage.collectAsStateWithLifecycle()

    val isAuthenticated = authState.activeSession?.autenticado == true
    val presentation by appContainer.presentation.collectAsStateWithLifecycle()
    val currentDestination = presentation.destination

    LaunchedEffect(authState.activeSession?.email, isAuthenticated) {
        appContainer.onSessionActiveChanged()
        appContainer.restoreAppState()
        placesViewModel.onSessionChanged(isAuthenticated)
        vehiclesViewModel.onSessionChanged(isAuthenticated)
        routeViewModel.onSessionChanged(isAuthenticated)
    }

    LaunchedEffect(placesState.places) {
        routeViewModel.onPlacesChanged(placesState.places)
    }

    LaunchedEffect(vehiclesState.vehicles) {
        routeViewModel.onVehiclesChanged(vehiclesState.vehicles)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isAuthenticated) TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(WisePlum),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "W",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = when (currentDestination) {
                                    WiseDestination.MAP -> "Añadir POI"
                                    WiseDestination.ROUTES -> "Planificar ruta"
                                    WiseDestination.ACCOUNT -> "Mi cuenta"
                                    WiseDestination.PLACES -> "Mis lugares"
                                    WiseDestination.VEHICLES -> "Mis vehículos"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = authState.activeSession?.email ?: "Invitado · Wise Maps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        modifier = Modifier.padding(end = 12.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = if (isAuthenticated) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = if (isAuthenticated) "Activa" else "Sin sesión",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAuthenticated) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                WiseOrange
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (isAuthenticated) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                WiseDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentDestination == destination,
                        onClick = {
                            appContainer.selectDestination(destination)
                            if (destination == WiseDestination.PLACES) {
                                placesViewModel.refreshPlaces(silentIfNotLoggedIn = false)
                            }
                            if (destination == WiseDestination.VEHICLES) {
                                vehiclesViewModel.refreshVehicles(silentIfNotLoggedIn = false)
                            }
                            if (destination == WiseDestination.ROUTES) {
                                placesViewModel.refreshPlaces(silentIfNotLoggedIn = false)
                                vehiclesViewModel.refreshVehicles(silentIfNotLoggedIn = false)
                                routeViewModel.refreshPreferences()
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label
                            )
                        },
                        label = { Text(destination.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        val screenModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        val visibleDestination = if (isAuthenticated) currentDestination else WiseDestination.ACCOUNT

        Column(modifier = screenModifier) {
            recoveryMessage?.let { message ->
                StatusBannerCard(
                    banner = StatusBanner(message = message, kind = BannerKind.INFO),
                    onDismiss = appContainer::dismissRecoveryMessage,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            val contentModifier = Modifier.weight(1f)

            when (visibleDestination) {
            WiseDestination.ACCOUNT -> AuthScreen(
                uiState = authState,
                onSelectMode = authViewModel::selectMode,
                onNombreChange = authViewModel::onNombreChange,
                onEmailChange = authViewModel::onEmailChange,
                onPasswordChange = authViewModel::onPasswordChange,
                onTogglePasswordVisibility = authViewModel::togglePasswordVisibility,
                lastSave = presentation.lastSave,
                onTermsAcceptanceChange = authViewModel::onTermsAcceptanceChange,
                onRequestPasswordRecovery = authViewModel::requestPasswordRecovery,
                onSubmit = authViewModel::submit,
                onLogout = {
                    appContainer.selectDestination(WiseDestination.MAP)
                    appContainer.saveAppState()
                    authViewModel.logout()
                },
                onDeleteAccount = authViewModel::deleteAccount,
                onGoToMap = { appContainer.selectDestination(WiseDestination.MAP) },
                onDismissBanner = authViewModel::dismissBanner,
                onShowTermsInfo = authViewModel::showTermsInfo,
                modifier = contentModifier,
                preferencesContent = { email ->
                    val preferencesViewModel: RoutePreferencesViewModel = viewModel(
                        key = "route-preferences-$email",
                        factory = appContainer.routePreferencesViewModelFactory
                    )
                    RoutePreferencesCard(preferencesViewModel)
                }
            )

            WiseDestination.MAP -> MapScreen(
                uiState = placesState,
                onEntryModeChange = placesViewModel::onEntryModeChange,
                onToponymChange = placesViewModel::onToponymChange,
                onSearchToponym = placesViewModel::searchToponym,
                onMapClick = placesViewModel::onMapCoordinateSelected,
                onPlaceNameChange = placesViewModel::onPlaceNameChange,
                onLatitudeChange = placesViewModel::onLatitudeChange,
                onLongitudeChange = placesViewModel::onLongitudeChange,
                onAddPlace = placesViewModel::addPlace,
                onDismissBanner = placesViewModel::dismissBanner,
                modifier = contentModifier
            )

            WiseDestination.ROUTES -> RouteScreen(
                uiState = routeState,
                places = placesState.places,
                onOriginSelected = routeViewModel::onOriginSelected,
                onDestinationSelected = routeViewModel::onDestinationSelected,
                onSwapPlaces = routeViewModel::swapPlaces,
                onMobilitySelected = routeViewModel::onMobilitySelected,
                onVehicleSelected = routeViewModel::onVehicleSelected,
                onCriterionSelected = routeViewModel::onCriterionSelected,
                onUseDefaultPreferencesChanged = routeViewModel::onUseDefaultPreferencesChanged,
                onCalculateRoute = routeViewModel::calculateRoute,
                onSaveRoute = routeViewModel::saveCurrentRoute,
                onToggleSavedRouteFavorite = routeViewModel::toggleSavedRouteFavorite,
                onRefreshSavedRoutes = routeViewModel::refreshSavedRoutes,
                onSelectSavedRoute = routeViewModel::selectSavedRoute,
                onCloseSavedRoute = routeViewModel::closeSavedRoute,
                onRequestSavedRouteDeletion = routeViewModel::requestSavedRouteDeletion,
                onConfirmSavedRouteDeletion = routeViewModel::confirmSavedRouteDeletion,
                onCancelSavedRouteDeletion = routeViewModel::cancelSavedRouteDeletion,
                onDismissSavedRoutesBanner = routeViewModel::dismissSavedRoutesBanner,
                onGoToPlaces = { appContainer.selectDestination(WiseDestination.PLACES) },
                onGoToVehicles = { appContainer.selectDestination(WiseDestination.VEHICLES) },
                onDismissBanner = routeViewModel::dismissBanner,
                modifier = contentModifier
            )

            WiseDestination.PLACES -> PlacesScreen(
                uiState = placesState,
                isAuthenticated = isAuthenticated,
                onRefresh = { placesViewModel.refreshPlaces(silentIfNotLoggedIn = false) },
                onSelectPlaceOnMap = { place ->
                    placesViewModel.focusPlace(place)
                    appContainer.selectDestination(WiseDestination.MAP)
                },
                onToggleFavorite = placesViewModel::toggleFavorite,
                onRequestDelete = placesViewModel::requestPlaceDeletion,
                onConfirmDelete = placesViewModel::confirmPlaceDeletion,
                onCancelDelete = placesViewModel::cancelPlaceDeletion,
                onGoToMap = { appContainer.selectDestination(WiseDestination.MAP) },
                onGoToAccount = { appContainer.selectDestination(WiseDestination.ACCOUNT) },
                onDismissBanner = placesViewModel::dismissBanner,
                modifier = contentModifier
            )

            WiseDestination.VEHICLES -> VehiclesScreen(
                uiState = vehiclesState,
                isAuthenticated = isAuthenticated,
                onNameChange = vehiclesViewModel::onNameChange,
                onTipoChange = vehiclesViewModel::onTipoChange,
                onTipoEnergiaChange = vehiclesViewModel::onTipoEnergiaChange,
                onConsumoChange = vehiclesViewModel::onConsumoChange,
                onAddVehicle = vehiclesViewModel::addVehicle,
                onStartEditing = vehiclesViewModel::startEditing,
                onEditDraftChange = vehiclesViewModel::changeEditDraft,
                onCancelEditing = vehiclesViewModel::cancelEditing,
                onSaveEdit = vehiclesViewModel::saveEdit,
                onSelectDefaultMobility = vehiclesViewModel::selectDefaultMobility,
                onRefresh = { vehiclesViewModel.refreshVehicles(silentIfNotLoggedIn = false) },
                onGoToAccount = { appContainer.selectDestination(WiseDestination.ACCOUNT) },
                onDismissBanner = vehiclesViewModel::dismissBanner,
                onDeleteVehicle = vehiclesViewModel::deleteVehicle,
                onRequestDelete = vehiclesViewModel::requestVehicleDeletion,
                onConfirmDelete = vehiclesViewModel::confirmVehicleDeletion,
                onCancelDelete = vehiclesViewModel::cancelVehicleDeletion,
                onToggleFavorite = vehiclesViewModel::toggleFavorite,
                modifier = contentModifier
            )
            }
        }
    }
}
