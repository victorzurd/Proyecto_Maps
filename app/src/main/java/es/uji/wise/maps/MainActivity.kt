package es.uji.wise.maps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import es.uji.wise.maps.repository.AndroidAppStateRepository
import es.uji.wise.maps.repository.AndroidCrashSafeStore
import es.uji.wise.maps.repository.AndroidRoutePreferencesRepository
import es.uji.wise.maps.service.AndroidGeocoderMapProvider
import es.uji.wise.maps.service.AndroidSessionStore
import es.uji.wise.maps.service.OpenRouteServiceMapProvider
import es.uji.wise.maps.service.OpenRouteServiceRouteProvider
import es.uji.wise.maps.service.SessionManager
import es.uji.wise.maps.ui.WiseAppContainer
import es.uji.wise.maps.ui.WiseAppGraph
import es.uji.wise.maps.ui.WiseMapsApp
import es.uji.wise.maps.ui.theme.WiseMapsTheme

class MainActivity : ComponentActivity() {
    private val appContainer by lazy {
        WiseAppGraph.getOrCreate {
            val store = AndroidSessionStore(applicationContext)
            WiseAppContainer(
                includeDemoAccount = !store.demoAccountDeleted,
                appStateRepository = AndroidAppStateRepository(
                    getSharedPreferences("wise_maps_state", MODE_PRIVATE)
                ),
                sessionManager = SessionManager(sessionStore = store),
                mapProvider = if (BuildConfig.ORS_API_KEY.isBlank()) {
                    AndroidGeocoderMapProvider(applicationContext)
                } else {
                    OpenRouteServiceMapProvider(BuildConfig.ORS_API_KEY)
                },
                routeProvider = OpenRouteServiceRouteProvider(BuildConfig.ORS_API_KEY),
                routePreferencesRepository = AndroidRoutePreferencesRepository(applicationContext),
                crashSafeStore = AndroidCrashSafeStore(applicationContext)
            )
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) appContainer.saveAppState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WiseMapsTheme {
                WiseMapsApp(appContainer)
            }
        }
    }
}

