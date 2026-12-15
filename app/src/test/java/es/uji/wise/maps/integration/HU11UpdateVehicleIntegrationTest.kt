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

class HU11UpdateVehicleIntegrationTest {
    private val email = "juan@example.com"
    private val car = Vehicle("Mi Coche", "coche", "combustible", 6.5, favorito = true)
    private val sessions = SessionManager(Session(email, autenticado = true))

    @Test
    fun `el servicio delega la actualizacion con el vehiculo original y el editado`() {
        val repository = mock(VehicleRepository::class.java)
        val edited = car.copy(nombre = "Coche Familiar", tipoEnergia = "electricidad", consumoMedio = 17.5)
        `when`(repository.findAllByUser(email)).thenReturn(listOf(car))
        `when`(repository.update(email, car, edited)).thenReturn(true)

        assertEquals(edited, VehicleService(repository, sessions)
            .updateVehicle(car.nombre, "Coche Familiar", "electricidad", 17.5))

        verify(repository).update(email, car, edited)
    }

    @Test
    fun `el formulario precarga los datos y cancelar conserva el vehiculo`() {
        val repository = InMemoryVehicleRepository(mapOf(email to listOf(car)))
        val viewModel = VehiclesViewModel(VehicleService(repository, sessions), sessions)
        viewModel.refreshVehicles()
        viewModel.onNameChange("Alta en curso")
        viewModel.startEditing(car)

        val draft = requireNotNull(viewModel.uiState.value.editDraft)
        assertEquals(car.nombre, draft.name)
        assertEquals(car.tipoEnergia, draft.energy)
        assertEquals("6.5", draft.consumption)
        viewModel.changeEditDraft(draft.copy(name = "Coche Familiar"))
        viewModel.cancelEditing()
        viewModel.saveEdit()

        assertNull(viewModel.uiState.value.editDraft)
        assertEquals("Alta en curso", viewModel.uiState.value.nameInput)
        assertEquals(listOf(car), repository.findAllByUser(email))
    }

    @Test
    fun `guardar rechaza consumo invalido y permite corregir y confirmar`() {
        val repository = InMemoryVehicleRepository(mapOf(email to listOf(car)))
        val viewModel = VehiclesViewModel(VehicleService(repository, sessions), sessions)
        viewModel.refreshVehicles()
        viewModel.startEditing(car)

        val draft = requireNotNull(viewModel.uiState.value.editDraft).copy(
            name = "Coche Familiar", energy = "electricidad", consumption = "texto"
        )
        viewModel.changeEditDraft(draft)
        viewModel.saveEdit()
        assertEquals(BannerKind.ERROR, viewModel.uiState.value.banner?.kind)
        assertEquals(draft, viewModel.uiState.value.editDraft)
        assertEquals(listOf(car), repository.findAllByUser(email))

        viewModel.changeEditDraft(draft.copy(consumption = "17,5"))
        viewModel.saveEdit()
        val state = viewModel.uiState.value
        assertEquals(BannerKind.SUCCESS, state.banner?.kind)
        assertNull(state.editDraft)
        assertEquals(listOf(car.copy(nombre = "Coche Familiar", tipoEnergia = "electricidad",
            consumoMedio = 17.5)), state.vehicles)
    }
}
