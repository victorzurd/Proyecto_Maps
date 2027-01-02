package es.uji.wise.maps.ui.routes

import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import es.uji.wise.maps.model.CostUnit
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteCost
import es.uji.wise.maps.model.SavedRouteKey
import es.uji.wise.maps.ui.theme.WiseMapsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RouteScreensTest {
    @get:Rule val compose = createComposeRule()

    private val route = Route(
        origen = "Castellón", destino = "Valencia", movilidad = "coche",
        vehiculo = "Eléctrico", criterio = "más rápida", distanciaKm = 74.8, duracionMin = 52.0,
        trayecto = listOf(RouteCoordinate(39.9864, -0.0513), RouteCoordinate(39.4699, -0.3763)),
        coste = RouteCost(1.98, CostUnit.EUROS, 158.0, "€/MWh"), favorito = true, ordenAlta = 1
    )

    @Test
    fun favoritesFilterKeepsTheOriginalRouteKey() {
        var selected: SavedRouteKey? = null
        val second = route.copy(destino = "Peñíscola", favorito = false, ordenAlta = 2)
        compose.setContent {
            WiseMapsTheme {
                Surface {
                    SavedRoutesScreen(RouteUiState(savedRoutes = listOf(route, second)),
                        {}, { selected = it }, {}, {}, {}, {})
                }
            }
        }
        compose.onNodeWithText("Favoritas (1)").performClick()
        compose.onNodeWithText("Castellón → Peñíscola").assertDoesNotExist()
        compose.onNodeWithText("Castellón → Valencia").assertIsDisplayed()
        compose.onNodeWithText("1,98 €").assertIsDisplayed()
        compose.onNodeWithText("Ver ruta", substring = true).performClick()
        compose.runOnIdle { assertEquals(route.savedKey(), selected) }
    }

    @Test
    fun savedRouteWithoutCostShowsOnlyDistanceAndTime() {
        compose.setContent {
            WiseMapsTheme {
                Surface {
                    SavedRoutesScreen(RouteUiState(savedRoutes = listOf(route.copy(coste = null))),
                        {}, {}, {}, {}, {}, {})
                }
            }
        }
        compose.onNodeWithText("74,8 km").assertExists()
        compose.onNodeWithText("52 min").assertExists()
        compose.onNodeWithText("Coste est.").assertDoesNotExist()
        compose.onNodeWithText("—").assertDoesNotExist()
    }

    @Test
    fun calculatedRouteWithoutCostStillOffersOtherTransport() {
        var selected: MobilityMode? = null
        compose.setContent {
            WiseMapsTheme {
                Surface {
                    RouteDetail(route.copy(coste = null), emptyList(), fromLibrary = false, saved = true,
                        banner = null, onDismiss = {}, onBack = {}, onSave = {}, onFavorite = {},
                        onDelete = {}, onAdjust = {}, onTransport = { mode, _ -> selected = mode })
                }
            }
        }
        compose.onNodeWithText("Coste", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Ruta guardada", substring = true).assertHasNoClickAction()
        compose.onNodeWithText("Guardar en Mis rutas", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Bicicleta").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(MobilityMode.BICICLETA, selected) }
    }

    @Test
    fun savingRequiresConfirmationAndSupportsCancel() {
        var saves = 0
        compose.setContent {
            WiseMapsTheme(darkTheme = true) {
                Surface {
                    RouteDetail(route, emptyList(), fromLibrary = false, saved = false, banner = null,
                        onDismiss = {}, onBack = {}, onSave = { saves++ }, onFavorite = {},
                        onDelete = {}, onAdjust = {}, onTransport = { _, _ -> })
                }
            }
        }
        val save = compose.onNodeWithText("Guardar en Mis rutas", substring = true)
        save.performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle { assertEquals(0, saves) }
        save.performClick()
        compose.onNodeWithText("Guardar ruta").performClick()
        compose.runOnIdle { assertEquals(1, saves) }
    }
}
