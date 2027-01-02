package es.uji.wise.maps.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.ui.auth.AuthScreen
import es.uji.wise.maps.ui.auth.AuthUiState
import es.uji.wise.maps.ui.map.MapScreen
import es.uji.wise.maps.ui.places.PlaceEntryMode
import es.uji.wise.maps.ui.places.PlacesUiState
import es.uji.wise.maps.ui.theme.WiseMapsTheme
import es.uji.wise.maps.ui.vehicles.VehicleEditDraft
import es.uji.wise.maps.ui.vehicles.VehicleEditor
import es.uji.wise.maps.ui.vehicles.VehiclesUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FormsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun registrationValidatesEmailAndRevealsPasswordStrength() {
        compose.setContent {
            var state by remember { mutableStateOf(AuthUiState()) }
            WiseMapsTheme {
                Surface {
                    AuthScreen(state, onSelectMode = { state = state.copy(mode = it) },
                        onNombreChange = {}, onEmailChange = { state = state.copy(email = it) },
                        onPasswordChange = {}, onTogglePasswordVisibility = {}, lastSave = null,
                        onTermsAcceptanceChange = {}, onRequestPasswordRecovery = {}, onSubmit = {},
                        onLogout = {}, onDeleteAccount = {}, onGoToMap = {}, onDismissBanner = {})
                }
            }
        }
        compose.onNodeWithText("Recordar sesión").assertDoesNotExist()
        compose.onNodeWithText("Crear cuenta").performClick()
        compose.onNodeWithText("Nombre completo").assertExists()
        compose.onNodeWithContentDescription("ejemplo@wise.com").performTextInput("prueba@wise.com")
        compose.onNodeWithText("Formato válido").assertExists()
        compose.onNodeWithText("Robustez de clave").assertExists()
    }

    @Test
    fun aToponymMustBeResolvedBeforeSaving() {
        compose.setContent {
            var mode by remember { mutableStateOf(PlaceEntryMode.TOPONYM) }
            WiseMapsTheme {
                Surface {
                    MapScreen(PlacesUiState(entryMode = mode, toponymInput = "Valencia"),
                        onEntryModeChange = { mode = it }, onToponymChange = {}, onSearchToponym = {},
                        onMapClick = { _, _ -> }, onPlaceNameChange = {}, onLatitudeChange = {},
                        onLongitudeChange = {}, onAddPlace = {}, onDismissBanner = {})
                }
            }
        }
        compose.onNodeWithText("Guardar lugar de interés").assertIsNotEnabled()
        compose.onNodeWithText("Por coordenadas").performClick()
        compose.onNodeWithText("Latitud").assertExists()
        compose.onNodeWithText("Longitud").assertExists()
        compose.onNodeWithText("Válidas").assertExists()
    }

    @Test
    fun vehicleFormUpdatesUnitsAndBlocksNegativeConsumption() {
        var saved = false
        compose.setContent {
            var state by remember { mutableStateOf(VehiclesUiState(nameInput = "Prueba", consumoInput = "-1")) }
            WiseMapsTheme {
                Surface {
                    VehicleEditor(state, Modifier, isDefault = false, onType = {},
                        onName = {}, onEnergy = { state = state.copy(tipoEnergiaInput = it) },
                        onConsumption = { state = state.copy(consumoInput = it) },
                        onSubmit = { saved = true }, onCancel = {}, onDismiss = {})
                }
            }
        }
        for (type in listOf("Coche", "Bicicleta", "Senderismo")) {
            compose.onNodeWithText(type).assertIsEnabled().assertHasClickAction()
        }
        compose.onNodeWithText("Electricidad").performScrollTo().performClick()
        val submit = compose.onNode(hasText("Añadir vehículo") and hasClickAction())
        submit.assertIsNotEnabled()
        compose.onNodeWithContentDescription("Ej. 16,8").performScrollTo().performTextReplacement("16,8")
        submit.performScrollTo().performClick()
        compose.runOnIdle { assertTrue(saved) }
    }

    @Test
    fun editingTheDefaultVehicleShowsItsTypeWithoutLockedChoices() {
        val bike = Vehicle("Urbana", "bicicleta")
        val state = VehiclesUiState(editDraft = VehicleEditDraft(bike, bike.nombre, null, ""))
        compose.setContent {
            WiseMapsTheme {
                Surface {
                    VehicleEditor(state, Modifier, isDefault = true, onType = {}, onName = {},
                        onEnergy = {}, onConsumption = {}, onSubmit = {}, onCancel = {}, onDismiss = {})
                }
            }
        }
        compose.onNodeWithText("Bicicleta").assertHasNoClickAction()
        compose.onNodeWithText("Coche").assertDoesNotExist()
        compose.onNodeWithText("Senderismo").assertDoesNotExist()
        compose.onNode(isToggleable()).assertDoesNotExist()
        compose.onNodeWithText("Guardar cambios").assertIsEnabled()
    }
}
