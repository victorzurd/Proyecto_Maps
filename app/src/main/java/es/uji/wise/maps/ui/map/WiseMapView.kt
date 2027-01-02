package es.uji.wise.maps.ui.map

import android.annotation.SuppressLint
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import es.uji.wise.maps.model.PlaceOfInterest
import es.uji.wise.maps.model.Route
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.Symbol
import kotlin.math.roundToInt
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val MAP_STYLE_LIGHT_URL = "https://tiles.openfreemap.org/styles/liberty"
private const val MAP_STYLE_DARK_URL = "https://tiles.openfreemap.org/styles/dark"
private const val SAVED_PLACES_SOURCE_ID = "wise-saved-places-source"
private const val SAVED_PLACES_LAYER_ID = "wise-saved-places-layer"
private const val SELECTED_POINT_SOURCE_ID = "wise-selected-point-source"
private const val SELECTED_POINT_LAYER_ID = "wise-selected-point-layer"
private const val ROUTE_SOURCE_ID = "wise-route-source"
private const val ROUTE_LAYER_ID = "wise-route-layer"

private val DEFAULT_CENTER_UJI = LatLng(39.9945, -0.0688)
private const val DEFAULT_ZOOM = 14.0

/**
 * Componente interactivo de mapa basado en MapLibre GL Native (SDK 13.5.3)
 * usando tiles vectoriales OpenFreeMap (OpenStreetMap completo con calles y edificios).
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun WiseMapView(
    places: List<PlaceOfInterest>,
    selectedLat: Double?,
    selectedLon: Double?,
    focusedPlace: PlaceOfInterest?,
    onMapClick: (lat: Double, lon: Double) -> Unit,
    route: Route? = null,
    overview: Boolean = false,
    preview: Boolean = false,
    showZoom: Boolean = true,
    recenter: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestOnMapClick by rememberUpdatedState(onMapClick)
    val styleUrl = if (isSystemInDarkTheme()) MAP_STYLE_DARK_URL else MAP_STYLE_LIGHT_URL

    val mapView = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).apply {
            setOnTouchListener { view, _ ->
                view.parent?.requestDisallowInterceptTouchEvent(true)
                false
            }
        }
    }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleLoaded by remember { mutableStateOf(false) }

    DisposableEffect(lifecycle, mapView) {
        var created = false
        var destroyed = false

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> {
                    if (!created) {
                        mapView.onCreate(null)
                        created = true
                    }
                }
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> {
                    if (!destroyed) {
                        mapView.onDestroy()
                        destroyed = true
                    }
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)

        val callbacks = object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onLowMemory() {
                if (!destroyed) mapView.onLowMemory()
            }
            override fun onTrimMemory(level: Int) = Unit
        }
        context.registerComponentCallbacks(callbacks)

        onDispose {
            context.unregisterComponentCallbacks(callbacks)
            lifecycle.removeObserver(observer)
            if (!destroyed) {
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
                destroyed = true
            }
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { readyMap ->
            map = readyMap
            readyMap.moveCamera(CameraUpdateFactory.newLatLngZoom(DEFAULT_CENTER_UJI, DEFAULT_ZOOM))
            readyMap.addOnMapClickListener { latLng ->
                latestOnMapClick(latLng.latitude, latLng.longitude)
                true
            }
        }
    }

    LaunchedEffect(map, styleUrl) {
        val readyMap = map ?: return@LaunchedEffect
        styleLoaded = false
        readyMap.setStyle(styleUrl) {
            styleLoaded = true
        }
    }

    LaunchedEffect(map, styleLoaded, places, selectedLat, selectedLon, route, preview) {
        val readyMap = map ?: return@LaunchedEffect
        if (!styleLoaded) return@LaunchedEffect
        val style = readyMap.style ?: return@LaunchedEffect

        val routeFeatures = route?.trayecto
            ?.takeIf { it.size >= 2 }
            ?.let { coordinates ->
                listOf(
                    Feature.fromGeometry(
                        LineString.fromLngLats(
                            coordinates.map { coordinate ->
                                Point.fromLngLat(coordinate.longitude, coordinate.latitude)
                            }
                        )
                    )
                )
            }
            .orEmpty()
        val routeCollection = FeatureCollection.fromFeatures(routeFeatures)
        val routeSource = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)
        if (routeSource == null) {
            style.addSource(GeoJsonSource(ROUTE_SOURCE_ID, routeCollection))
            style.addLayer(
                LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                    lineColor(AndroidColor.parseColor("#008378")),
                    lineWidth(5f),
                    lineOpacity(0.9f)
                )
            )
        } else {
            routeSource.setGeoJson(routeCollection)
        }

        val savedFeatures = (if (preview) emptyList() else places).map { place ->
            Feature.fromGeometry(Point.fromLngLat(place.longitud, place.latitud))
        }
        val savedCollection = FeatureCollection.fromFeatures(savedFeatures)
        val savedSource = style.getSourceAs<GeoJsonSource>(SAVED_PLACES_SOURCE_ID)
        if (savedSource == null) {
            style.addSource(GeoJsonSource(SAVED_PLACES_SOURCE_ID, savedCollection))
            style.addLayer(
                CircleLayer(SAVED_PLACES_LAYER_ID, SAVED_PLACES_SOURCE_ID).withProperties(
                    circleColor(AndroidColor.parseColor("#00685F")),
                    circleRadius(8f),
                    circleStrokeColor(AndroidColor.WHITE),
                    circleStrokeWidth(2.5f)
                )
            )
        } else {
            savedSource.setGeoJson(savedCollection)
        }

        val selectedFeatures = if (selectedLat != null && selectedLon != null) {
            listOf(Feature.fromGeometry(Point.fromLngLat(selectedLon, selectedLat)))
        } else {
            emptyList()
        }
        val selectedCollection = FeatureCollection.fromFeatures(selectedFeatures)
        val selectedSource = style.getSourceAs<GeoJsonSource>(SELECTED_POINT_SOURCE_ID)
        if (selectedSource == null) {
            style.addSource(GeoJsonSource(SELECTED_POINT_SOURCE_ID, selectedCollection))
            style.addLayer(
                CircleLayer(SELECTED_POINT_LAYER_ID, SELECTED_POINT_SOURCE_ID).withProperties(
                    circleColor(AndroidColor.parseColor("#008378")),
                    circleRadius(9.5f),
                    circleStrokeColor(AndroidColor.parseColor("#FFFFFF")),
                    circleStrokeWidth(3f)
                )
            )
        } else {
            selectedSource.setGeoJson(selectedCollection)
        }
    }

    LaunchedEffect(map, styleLoaded, focusedPlace, route, preview, overview, if (overview) places else null, recenter) {
        val readyMap = map ?: return@LaunchedEffect
        if (!styleLoaded) return@LaunchedEffect
        val points = when {
            route != null -> route.trayecto.map { LatLng(it.latitude, it.longitude) }
            focusedPlace != null -> listOf(LatLng(focusedPlace.latitud, focusedPlace.longitud))
            overview -> places.map { LatLng(it.latitud, it.longitud) }
            else -> emptyList()
        }
        val camera = when {
            points.isEmpty() -> CameraUpdateFactory.newLatLngZoom(DEFAULT_CENTER_UJI, DEFAULT_ZOOM)
            points.all { it == points.first() } -> CameraUpdateFactory.newLatLngZoom(points.first(), 14.5)
            else -> {
                val bounds = LatLngBounds.Builder().includes(points).build()
                val inset = (mapView.resources.displayMetrics.density * if (overview && !preview) 40 else 58).toInt()
                CameraUpdateFactory.newLatLngBounds(bounds, inset)
            }
        }
        readyMap.animateCamera(camera)
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        val readyMap = map
        if (readyMap != null && styleLoaded) {
            when {
                preview && places.size == 2 -> MapEndpoints(
                    readyMap, LatLng(places.first().latitud, places.first().longitud),
                    LatLng(places.last().latitud, places.last().longitud), true
                )
                route != null && route.trayecto.size >= 2 -> MapEndpoints(
                    readyMap, route.trayecto.first().let { LatLng(it.latitude, it.longitude) },
                    route.trayecto.last().let { LatLng(it.latitude, it.longitude) }, false
                )
            }
        }
        if (showZoom) Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapControlButton(
                icon = R.drawable.ic_add,
                description = "Acercar mapa",
                onClick = { map?.animateCamera(CameraUpdateFactory.zoomIn()) }
            )
            MapControlButton(
                icon = R.drawable.ic_remove,
                description = "Alejar mapa",
                onClick = { map?.animateCamera(CameraUpdateFactory.zoomOut()) }
            )
        }
    }
}

@Composable
private fun MapControlButton(
    icon: Int,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 4.dp,
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Symbol(icon, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

// Keep labels and the straight-line preview aligned with the actual MapLibre camera.
@Composable
private fun MapEndpoints(map: MapLibreMap, origin: LatLng, destination: LatLng, preview: Boolean) {
    var a by remember { mutableStateOf(Offset.Zero) }
    var b by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(map, origin, destination) {
        fun project(point: LatLng) = map.projection.toScreenLocation(point).let { Offset(it.x, it.y) }
        fun update() {
            a = project(origin)
            b = project(destination)
        }
        val moving = MapLibreMap.OnCameraMoveListener { update() }
        val idle = MapLibreMap.OnCameraIdleListener { update() }
        map.addOnCameraMoveListener(moving)
        map.addOnCameraIdleListener(idle)
        update()
        onDispose {
            map.removeOnCameraMoveListener(moving)
            map.removeOnCameraIdleListener(idle)
        }
    }
    if (preview) Canvas(Modifier.fillMaxSize()) {
        drawLine(Color(0xFF008378), a, b, strokeWidth = 3.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())))
    }
    for ((letter, position) in listOf("A" to a, "B" to b)) {
        Box(Modifier.offset {
            IntOffset(position.x.roundToInt() - 17.dp.roundToPx(), position.y.roundToInt() - 17.dp.roundToPx())
        }.size(34.dp).background(if (letter == "A") Color(0xFF00685F) else Color(0xFF925B00), CircleShape)
            .border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Text(letter, style = MaterialTheme.typography.titleSmall, color = Color.White)
        }
    }
}
