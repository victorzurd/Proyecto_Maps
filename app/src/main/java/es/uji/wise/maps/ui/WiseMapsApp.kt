package es.uji.wise.maps.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.ViewModel
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.auth.AuthScreen
import es.uji.wise.maps.ui.auth.AuthViewModel
import es.uji.wise.maps.ui.components.*
import es.uji.wise.maps.ui.map.MapScreen
import es.uji.wise.maps.ui.places.PlacesScreen
import es.uji.wise.maps.ui.places.PlacesViewModel
import es.uji.wise.maps.ui.preferences.RoutePreferencesCard
import es.uji.wise.maps.ui.preferences.RoutePreferencesViewModel
import es.uji.wise.maps.ui.routes.RouteScreen
import es.uji.wise.maps.ui.routes.RouteViewModel
import es.uji.wise.maps.ui.vehicles.mode
import es.uji.wise.maps.ui.vehicles.VehiclesScreen
import es.uji.wise.maps.ui.vehicles.VehiclesViewModel

enum class WiseDestination(val label: String, val icon: Int, val selectedIcon: Int = icon) {
    PLACES("Lugares", R.drawable.ic_location_on, R.drawable.ic_location_on_fill),
    ROUTES("Rutas", R.drawable.ic_route, R.drawable.ic_route_fill),
    VEHICLES("Vehículos", R.drawable.ic_directions_car, R.drawable.ic_directions_car_fill),
    ACCOUNT("Perfil", R.drawable.ic_person, R.drawable.ic_person_fill),
    MAP("Añadir POI", R.drawable.ic_location_on)
}

private val sections = WiseDestination.entries.filterNot { it == WiseDestination.MAP }

@Composable
private fun WiseHeader(destination: WiseDestination, email: String, onProfile: () -> Unit, onLogout: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Surface(color = colors.background, shadowElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.wise_logo), null, Modifier.size(36.dp))
            Column(Modifier.weight(1f)) {
                Text("WISE", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Text(destination.label, style = MaterialTheme.typography.titleMedium)
            }
            Box {
                Row(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable { open = true },
                    verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.wise_avatar), "Menú de perfil",
                        Modifier.size(40.dp).clip(CircleShape).border(2.dp, colors.primary.copy(alpha = .18f), CircleShape))
                    Symbol(R.drawable.ic_keyboard_arrow_down, color = colors.secondary)
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuItem(text = {
                        Column {
                            Text("Mi perfil", style = MaterialTheme.typography.titleSmall)
                            Text(email, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
                        }
                    }, leadingIcon = { Symbol(R.drawable.ic_person) }, onClick = { open = false; onProfile() })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Cerrar sesión") }, leadingIcon = { Symbol(R.drawable.ic_logout) },
                        onClick = { open = false; onLogout() })
                }
            }
        }
    }
}

@Composable
private fun WiseNavigation(current: WiseDestination, wide: Boolean, navigate: (WiseDestination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val selected = if (current == WiseDestination.MAP) WiseDestination.PLACES else current
    if (wide) {
        NavigationRail(containerColor = colors.background, windowInsets = WindowInsets(0)) {
            sections.forEach { item ->
                NavigationRailItem(selected == item, { navigate(item) }, icon = {
                    Symbol(if (selected == item) item.selectedIcon else item.icon, 24.dp)
                }, label = { Text(item.label) })
            }
        }
    } else {
        Surface(color = colors.background, shadowElevation = 6.dp) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup().heightIn(min = 80.dp)) {
                sections.forEach { item ->
                    val active = item == selected
                    Column(Modifier.weight(1f).selectable(active, role = Role.Tab) { navigate(item) }
                        .padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(64.dp, 32.dp).background(
                            if (active) colors.secondaryContainer else Color.Transparent, CircleShape
                        ), contentAlignment = Alignment.Center) {
                            Symbol(if (active) item.selectedIcon else item.icon, 22.dp,
                                if (active) colors.secondary else colors.onSurfaceVariant)
                        }
                        Text(item.label, style = MaterialTheme.typography.labelSmall,
                            color = if (active) colors.primary else colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// The screen ViewModels survive configuration changes. Reset drafts only when the account changes.
private class BoundAccount : ViewModel() {
    var email: String? = null
}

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

    val boundAccount = viewModel { BoundAccount() }
    val sessionEmail = authState.activeSession?.email.takeIf { isAuthenticated }
    LaunchedEffect(sessionEmail) {
        if (boundAccount.email == sessionEmail) return@LaunchedEffect
        boundAccount.email = sessionEmail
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

    fun navigate(destination: WiseDestination) {
        appContainer.selectDestination(destination)
        if (destination == WiseDestination.PLACES || destination == WiseDestination.ROUTES) {
            placesViewModel.refreshPlaces()
        }
        if (destination == WiseDestination.VEHICLES || destination == WiseDestination.ROUTES) {
            vehiclesViewModel.refreshVehicles()
        }
        if (destination == WiseDestination.ROUTES) routeViewModel.refreshPreferences()
    }

    fun logout() {
        if (authState.deletingAccount) return
        appContainer.selectDestination(WiseDestination.PLACES)
        appContainer.saveAppState()
        authViewModel.logout()
    }

    BackHandler(isAuthenticated && currentDestination != WiseDestination.PLACES) {
        navigate(WiseDestination.PLACES)
    }
    val width = LocalWindowInfo.current.containerSize.width
    val wide = with(LocalDensity.current) { width.toDp() >= 600.dp }
    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        topBar = {
            if (isAuthenticated) WiseHeader(currentDestination, authState.activeSession?.email.orEmpty(),
                { navigate(WiseDestination.ACCOUNT) }, ::logout)
        },
        bottomBar = {
            if (isAuthenticated && !wide) WiseNavigation(currentDestination, false, ::navigate)
        }
    ) { innerPadding ->
        Row(Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
            if (isAuthenticated && wide) WiseNavigation(currentDestination, true, ::navigate)
            val visibleDestination = if (isAuthenticated) currentDestination else WiseDestination.ACCOUNT
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                recoveryMessage?.let { message ->
                    StatusBannerCard(
                        banner = StatusBanner(message = message, kind = BannerKind.INFO),
                        onDismiss = appContainer::dismissRecoveryMessage,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                val contentModifier = Modifier.weight(1f).widthIn(max = if (visibleDestination == WiseDestination.ACCOUNT) 520.dp else 900.dp).fillMaxWidth()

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
                        onLogout = ::logout,
                        onDeleteAccount = authViewModel::deleteAccount,
                        onGoToMap = {
                            placesViewModel.prepareForm()
                            navigate(WiseDestination.MAP)
                        },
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
                        onAddPlace = {
                            placesViewModel.addPlace()
                            if (placesViewModel.uiState.value.banner?.kind == BannerKind.SUCCESS) {
                                appContainer.selectDestination(WiseDestination.PLACES)
                            }
                        },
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
                        onGoToPlaces = { navigate(WiseDestination.PLACES) },
                        onGoToVehicles = { navigate(WiseDestination.VEHICLES) },
                        onDismissBanner = routeViewModel::dismissBanner,
                        modifier = contentModifier
                    )

                    WiseDestination.PLACES -> PlacesScreen(
                        uiState = placesState,
                        onRefresh = { placesViewModel.refreshPlaces(silentIfNotLoggedIn = false) },
                        onSelectPlaceOnMap = { place ->
                            placesViewModel.focusPlace(place)
                            appContainer.selectDestination(WiseDestination.MAP)
                        },
                        onToggleFavorite = placesViewModel::toggleFavorite,
                        onRequestDelete = placesViewModel::requestPlaceDeletion,
                        onConfirmDelete = placesViewModel::confirmPlaceDeletion,
                        onCancelDelete = placesViewModel::cancelPlaceDeletion,
                        onGoToMap = {
                            placesViewModel.prepareForm()
                            navigate(WiseDestination.MAP)
                        },
                        onDismissBanner = placesViewModel::dismissBanner,
                        modifier = contentModifier
                    )

                    WiseDestination.VEHICLES -> VehiclesScreen(
                        uiState = vehiclesState,
                        activeName = if (routeState.useDefaultPreferences) routeState.defaultMobility
                            else routeState.vehicleName ?: routeState.activeMode?.valor,
                        onNameChange = vehiclesViewModel::onNameChange,
                        onTipoChange = vehiclesViewModel::onTipoChange,
                        onTipoEnergiaChange = vehiclesViewModel::onTipoEnergiaChange,
                        onConsumoChange = vehiclesViewModel::onConsumoChange,
                        onStartEditing = vehiclesViewModel::startEditing,
                        onEditDraftChange = vehiclesViewModel::changeEditDraft,
                        onCancelEditing = vehiclesViewModel::cancelEditing,
                        onSubmit = { makeDefault ->
                            val draft = vehiclesState.editDraft
                            val name = draft?.name ?: vehiclesState.nameInput
                            if (draft != null) vehiclesViewModel.saveEdit() else vehiclesViewModel.addVehicle()
                            val saved = vehiclesViewModel.uiState.value.banner?.kind == BannerKind.SUCCESS
                            if (saved && makeDefault) vehiclesViewModel.selectDefaultMobility(name)
                            if (saved) routeViewModel.refreshPreferences()
                            saved
                        },
                        onUseForRoute = { vehicle ->
                            navigate(WiseDestination.ROUTES)
                            routeViewModel.onUseDefaultPreferencesChanged(false)
                            vehicle.mode?.let(routeViewModel::onMobilitySelected)
                            routeViewModel.onVehicleSelected(vehicle.nombre)
                        },
                        onRefresh = { vehiclesViewModel.refreshVehicles(silentIfNotLoggedIn = false) },
                        onGoToAccount = { appContainer.selectDestination(WiseDestination.ACCOUNT) },
                        onDismissBanner = vehiclesViewModel::dismissBanner,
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
}
