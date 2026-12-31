package es.uji.wise.maps.integration

import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.InMemoryVehicleRepository
import es.uji.wise.maps.repository.VehicleRepository
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.service.VehicleService
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.vehicles.VehiclesViewModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

class HU12DeleteVehicleIntegrationTest {
    private val email = "juan@example.com"
    private val car = Vehicle("Mi Coche", "coche", ordenAlta = 1)
    private val bike = Vehicle("Mi Bicicleta", "bicicleta", ordenAlta = 2)
    private val sessions = SessionManager(Session(email, autenticado = true))

    @Test
    fun `el servicio delega la eliminacion por nombre al repositorio`() {
        val repository = mock(VehicleRepository::class.java)
        `when`(repository.deleteByName(email, car.nombre)).thenReturn(true)

        val service = VehicleService(repository, sessions)
        service.deleteVehicle(car.nombre)

        verify(repository).deleteByName(email, car.nombre)
    }

    @Test
    fun `el viewmodel actualiza la lista y resetea la movilidad por defecto al eliminar`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(car, bike)),
            initialDefaultMobility = mapOf(email to car.nombre)
        )
        val viewModel = VehiclesViewModel(VehicleService(repository, sessions), sessions)
        viewModel.refreshVehicles()

        assertEquals(listOf(car, bike), viewModel.uiState.value.vehicles)
        assertEquals(car.nombre, viewModel.uiState.value.defaultMobility)

        viewModel.deleteVehicle(car)

        val state = viewModel.uiState.value
        assertEquals(listOf(bike), state.vehicles)
        assertNull(state.defaultMobility)
        assertEquals(BannerKind.SUCCESS, state.banner?.kind)
    }

    @Test
    fun `el flujo de confirmacion conserva el vehiculo al cancelar y lo elimina al confirmar`() {
        val repository = InMemoryVehicleRepository(
            initialVehicles = mapOf(email to listOf(car, bike)),
            initialDefaultMobility = mapOf(email to car.nombre)
        )
        val viewModel = VehiclesViewModel(VehicleService(repository, sessions), sessions)
        viewModel.refreshVehicles()

        viewModel.requestVehicleDeletion(car)
        viewModel.cancelVehicleDeletion()

        assertEquals(listOf(car, bike), viewModel.uiState.value.vehicles)
        assertEquals(car.nombre, viewModel.uiState.value.defaultMobility)

        viewModel.requestVehicleDeletion(car)
        viewModel.confirmVehicleDeletion()

        val state = viewModel.uiState.value
        assertEquals(listOf(bike), state.vehicles)
        assertNull(state.defaultMobility)
        assertEquals(BannerKind.SUCCESS, state.banner?.kind)
    }
}
