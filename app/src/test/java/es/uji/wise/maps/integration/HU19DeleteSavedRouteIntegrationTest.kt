package es.uji.wise.maps.integration

import es.uji.wise.maps.model.PersistenceCommitException
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.SavedRouteNotFoundException
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.UserStateSnapshot
import es.uji.wise.maps.repository.CrashSafeRouteRepository
import es.uji.wise.maps.repository.CrashSafeStore
import es.uji.wise.maps.repository.InMemoryCrashSafeStore
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.InMemoryRoutePreferencesRepository
import es.uji.wise.maps.repository.InMemoryRouteRepository
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.repository.RoutePreferencesRepository
import es.uji.wise.maps.repository.RouteRepository
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.CrashRecoveryService
import es.uji.wise.maps.service.RouteCostService
import es.uji.wise.maps.service.RouteCostStrategyRegistry
import es.uji.wise.maps.service.RouteProvider
import es.uji.wise.maps.service.RouteService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.routes.RouteViewModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`

class HU19DeleteSavedRouteIntegrationTest {
    private val email = "juan@example.com"
    private val otherEmail = "maria@example.com"
    private val sessions = SessionManager(Session(email, autenticado = true))
    private val routes = mock(RouteRepository::class.java)
    private val provider = mock(RouteProvider::class.java)
    private val places = mock(PlaceRepository::class.java)
    private val vehicles = mock(VehicleRepository::class.java)
    private val preferences = mock(RoutePreferencesRepository::class.java)
    private val first = Route(
        origen = "UJI", destino = "Centro", movilidad = "a pie", vehiculo = null,
        criterio = "más corta", distanciaKm = 3.2, duracionMin = 38.0,
        trayecto = listOf(RouteCoordinate(39.994, -0.068), RouteCoordinate(39.986, -0.051)),
        favorito = true, ordenAlta = 1
    )
    private val second = first.copy(destino = "Parque", favorito = false, ordenAlta = 2)

    private fun service(repository: RouteRepository = routes) = RouteService(
        placeRepository = places,
        vehicleRepository = vehicles,
        routePreferencesRepository = preferences,
        sessionManager = sessions,
        routeProvider = provider,
        routeCostStrategies = RouteCostStrategyRegistry(emptyList()),
        routeRepository = repository
    )

    private fun viewModel(repository: RouteRepository) = RouteViewModel(
        routeService = service(repository),
        routeCostService = mock(RouteCostService::class.java),
        vehicleRepository = InMemoryVehicleRepository(),
        routePreferencesRepository = InMemoryRoutePreferencesRepository(),
        sessionManager = sessions
    ).also { it.refreshSavedRoutes() }

    @Test
    fun `el servicio delega una sola eliminacion por usuario y clave sin recalcular`() {
        val key = first.savedKey()
        `when`(routes.deleteByKey(email, key)).thenReturn(true)

        service().deleteSavedRoute(key.copy(origen = "  UJI  "))

        verify(routes).deleteByKey(email, key)
        verifyNoMoreInteractions(routes)
        verifyNoInteractions(provider, places, vehicles, preferences)
    }

    @Test
    fun `si el repositorio no encuentra la clave informa el error sin operaciones adicionales`() {
        val key = first.savedKey()
        `when`(routes.deleteByKey(email, key)).thenReturn(false)

        val exception = assertThrows(SavedRouteNotFoundException::class.java) {
            service().deleteSavedRoute(key)
        }
        assertEquals("Ruta guardada no encontrada", exception.message)
        verify(routes).deleteByKey(email, key)
        verifyNoMoreInteractions(routes)
        verifyNoInteractions(provider, places, vehicles, preferences)
    }

    @Test
    fun `sin autenticacion no accede al repositorio ni a proveedores`() {
        sessions.sesionActiva = null
        assertThrows(UnauthorizedActionException::class.java) { service().deleteSavedRoute(first.savedKey()) }
        sessions.sesionActiva = Session(email, autenticado = false)
        assertThrows(UnauthorizedActionException::class.java) { service().deleteSavedRoute(first.savedKey()) }

        verifyNoInteractions(routes, provider, places, vehicles, preferences)
    }

    @Test
    fun `confirmar desde el detalle actualiza el listado y cierra la ruta eliminada`() {
        val repository = InMemoryRouteRepository(mapOf(email to listOf(first, second)))
        val viewModel = viewModel(repository)
        viewModel.selectSavedRoute(first.savedKey())
        viewModel.requestSavedRouteDeletion(first.savedKey())
        assertEquals(first, viewModel.uiState.value.savedRoutePendingDeletion)
        assertEquals(listOf(first, second), repository.findAllByUser(email))

        viewModel.confirmSavedRouteDeletion()

        val state = viewModel.uiState.value
        assertEquals(listOf(second), state.savedRoutes)
        assertEquals(listOf(second), repository.findAllByUser(email))
        assertNull(state.selectedSavedRoute)
        assertNull(state.savedRoutePendingDeletion)
        assertEquals(BannerKind.SUCCESS, state.savedRoutesBanner?.kind)
        verifyNoInteractions(provider, places, vehicles, preferences)
    }

    @Test
    fun `cancelar el dialogo no elimina la ruta ni cambia el detalle`() {
        val repository = InMemoryRouteRepository(mapOf(email to listOf(first, second)))
        val viewModel = viewModel(repository)
        viewModel.selectSavedRoute(first.savedKey())
        viewModel.requestSavedRouteDeletion(first.savedKey())

        viewModel.cancelSavedRouteDeletion()
        viewModel.confirmSavedRouteDeletion()

        val state = viewModel.uiState.value
        assertEquals(listOf(first, second), state.savedRoutes)
        assertEquals(listOf(first, second), repository.findAllByUser(email))
        assertEquals(first, state.selectedSavedRoute)
        assertNull(state.savedRoutePendingDeletion)
        assertNull(state.savedRoutesBanner)
    }

    @Test
    fun `si la ruta desaparece antes de confirmar se informa del error y se refresca la lista`() {
        val repository = InMemoryRouteRepository(mapOf(email to listOf(first, second)))
        val viewModel = viewModel(repository)
        viewModel.selectSavedRoute(first.savedKey())
        viewModel.requestSavedRouteDeletion(first.savedKey())
        repository.deleteByKey(email, first.savedKey())

        viewModel.confirmSavedRouteDeletion()

        val state = viewModel.uiState.value
        assertEquals(listOf(second), state.savedRoutes)
        assertEquals(listOf(second), repository.findAllByUser(email))
        assertNull(state.selectedSavedRoute)
        assertNull(state.savedRoutePendingDeletion)
        assertEquals(BannerKind.ERROR, state.savedRoutesBanner?.kind)
        assertEquals("Ruta guardada no encontrada", state.savedRoutesBanner?.message)
    }

    @Test
    fun `una confirmacion de otra sesion no puede eliminar la ruta del nuevo usuario`() {
        val repository = InMemoryRouteRepository(mapOf(email to listOf(first), otherEmail to listOf(first, second)))
        val viewModel = viewModel(repository)
        viewModel.selectSavedRoute(first.savedKey())
        viewModel.requestSavedRouteDeletion(first.savedKey())
        sessions.sesionActiva = Session(otherEmail, autenticado = true)

        viewModel.confirmSavedRouteDeletion()

        assertEquals(listOf(first), repository.findAllByUser(email))
        assertEquals(listOf(first, second), repository.findAllByUser(otherEmail))
        assertEquals(listOf(first, second), viewModel.uiState.value.savedRoutes)
        assertNull(viewModel.uiState.value.selectedSavedRoute)
        assertNull(viewModel.uiState.value.savedRoutePendingDeletion)
        assertEquals(BannerKind.ERROR, viewModel.uiState.value.savedRoutesBanner?.kind)
        assertEquals("Acción no autorizada", viewModel.uiState.value.savedRoutesBanner?.message)
    }

    @Test
    fun `eliminar la ultima ruta devuelve el estado de lista vacia`() {
        val repository = InMemoryRouteRepository(mapOf(email to listOf(first)))
        val viewModel = viewModel(repository)
        viewModel.requestSavedRouteDeletion(first.savedKey())
        viewModel.confirmSavedRouteDeletion()

        assertEquals(emptyList<Route>(), viewModel.uiState.value.savedRoutes)
        assertEquals(emptyList<Route>(), repository.findAllByUser(email))
        assertEquals(BannerKind.SUCCESS, viewModel.uiState.value.savedRoutesBanner?.kind)
    }

    @Test
    fun `la eliminacion se confirma en el almacen y no reaparece al reiniciar`() {
        val store = InMemoryCrashSafeStore()
        val before = UserStateSnapshot(rutasGuardadas = listOf(first, second))
        store.commitConfirmedState(email, before)
        store.commitConfirmedState(otherEmail, before)
        val rawRoutes = InMemoryRouteRepository(mapOf(email to listOf(first, second)))
        val recovery = recovery(store, rawRoutes)
        val repository = CrashSafeRouteRepository(rawRoutes, recovery)

        service(repository).deleteSavedRoute(first.savedKey())

        assertEquals(listOf(second), rawRoutes.findAllByUser(email))
        assertEquals(before.copy(rutasGuardadas = listOf(second)), store.loadConfirmedState(email))
        assertEquals(before, store.loadConfirmedState(otherEmail))
        assertFalse(store.hasIncompleteOperation(email))
        val reopenedRoutes = InMemoryRouteRepository()
        recovery(store, reopenedRoutes).recoverAfterRestart()
        assertEquals(listOf(second), reopenedRoutes.findAllByUser(email))
    }

    @Test
    fun `si falla la escritura persistente se conserva la ruta guardada`() {
        val store = mock(CrashSafeStore::class.java)
        val before = UserStateSnapshot(rutasGuardadas = listOf(first, second))
        val after = before.copy(rutasGuardadas = listOf(second))
        `when`(store.loadConfirmedState(email)).thenReturn(before)
        doThrow(PersistenceCommitException()).`when`(store).commitConfirmedState(email, after)
        val rawRoutes = InMemoryRouteRepository(mapOf(email to listOf(first, second)))
        val repository = CrashSafeRouteRepository(rawRoutes, recovery(store, rawRoutes))

        assertThrows(PersistenceCommitException::class.java) {
            service(repository).deleteSavedRoute(first.savedKey())
        }

        assertEquals(listOf(first, second), rawRoutes.findAllByUser(email))
        verify(store).beginOperation(email, "route:deleteByKey")
        verify(store).commitConfirmedState(email, after)
    }

    private fun recovery(store: CrashSafeStore, rawRoutes: InMemoryRouteRepository) =
        CrashRecoveryService(
            store = store,
            placeRepository = InMemoryPlaceRepository(),
            vehicleRepository = InMemoryVehicleRepository(),
            routeRepository = rawRoutes,
            routePreferencesRepository = InMemoryRoutePreferencesRepository(),
            sessionManager = sessions
        )
}
