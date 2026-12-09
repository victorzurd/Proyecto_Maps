package es.uji.wise.maps.integration

import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Session
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.repository.InMemoryPlaceRepository
import es.uji.wise.maps.repository.PlaceRepository
import es.uji.wise.maps.service.PlaceService
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.ui.components.BannerKind
import es.uji.wise.maps.ui.places.PlacesViewModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions

class HU08DeletePlaceIntegrationTest {
    private val email = "juan@example.com"
    private val valencia = PlaceOfInterest("Valencia", 39.469, -0.376)

    @Test
    fun `el servicio borra exclusivamente en el catalogo de la sesion activa`() {
        val sessions = SessionManager(Session(email, autenticado = true))
        val repository = mock(PlaceRepository::class.java)
        `when`(repository.deleteByName(email, valencia.nombre)).thenReturn(true)

        PlaceService(repository, sessions).deletePlace(valencia.nombre)

        verify(repository).deleteByName(email, valencia.nombre)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `una sesion no autenticada no accede al repositorio`() {
        val sessions = SessionManager(Session(email, autenticado = false))
        val repository = mock(PlaceRepository::class.java)

        assertThrows(UnauthorizedActionException::class.java) {
            PlaceService(repository, sessions).deletePlace(valencia.nombre)
        }
        verifyNoInteractions(repository)
    }

    @Test
    fun `cancelar conserva el lugar y confirmar quita el lugar enfocado de la lista y del mapa`() {
        val sessions = SessionManager(Session(email, autenticado = true))
        val repository = InMemoryPlaceRepository(mapOf(email to listOf(valencia)))
        val viewModel = PlacesViewModel(PlaceService(repository, sessions), sessions)
        viewModel.refreshPlaces()
        viewModel.focusPlace(valencia)

        viewModel.requestPlaceDeletion(valencia)
        assertEquals(valencia, viewModel.uiState.value.placePendingDeletion)
        assertEquals(listOf(valencia), repository.findAllByUser(email))

        viewModel.cancelPlaceDeletion()
        viewModel.confirmPlaceDeletion()
        assertEquals(listOf(valencia), viewModel.uiState.value.places)
        assertEquals(listOf(valencia), repository.findAllByUser(email))

        viewModel.requestPlaceDeletion(valencia)
        viewModel.confirmPlaceDeletion()

        val state = viewModel.uiState.value
        assertEquals(emptyList<PlaceOfInterest>(), repository.findAllByUser(email))
        assertEquals(emptyList<PlaceOfInterest>(), state.places)
        assertNull(state.placePendingDeletion)
        assertNull(state.focusedPlace)
        assertNull(state.selectedLat)
        assertNull(state.selectedLon)
        assertEquals(BannerKind.SUCCESS, state.banner?.kind)
    }

    @Test
    fun `una solicitud obsoleta muestra el error de lugar inexistente`() {
        val sessions = SessionManager(Session(email, autenticado = true))
        val repository = InMemoryPlaceRepository(mapOf(email to listOf(valencia)))
        val viewModel = PlacesViewModel(PlaceService(repository, sessions), sessions)
        viewModel.refreshPlaces()
        viewModel.requestPlaceDeletion(valencia)
        repository.deleteByName(email, valencia.nombre)

        viewModel.confirmPlaceDeletion()

        val state = viewModel.uiState.value
        assertNull(state.placePendingDeletion)
        assertEquals(BannerKind.ERROR, state.banner?.kind)
        assertEquals("Lugar de interés no encontrado", state.banner?.message)
    }
}
