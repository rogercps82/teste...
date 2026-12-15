package com.example.features.trips

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.datastore.CompletedTripGpsRoute
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.Style
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlinx.coroutines.android.awaitFrame

private const val OPEN_FREE_MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val ROUTE_SOURCE_ID = "autovex-trip-route-source"
private const val START_SOURCE_ID = "autovex-trip-start-source"
private const val FINISH_SOURCE_ID = "autovex-trip-finish-source"
private const val VEHICLE_SOURCE_ID = "autovex-trip-vehicle-source"

/**
 * Mapa geográfico real para rotas arquivadas.
 * A linha usa exclusivamente coordenadas GPS persistidas; lacunas reais permanecem separadas.
 */
@Composable
internal fun TripStreetRouteMap(
    route: CompletedTripGpsRoute,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var routeSource by remember { mutableStateOf<GeoJsonSource?>(null) }
    var startSource by remember { mutableStateOf<GeoJsonSource?>(null) }
    var finishSource by remember { mutableStateOf<GeoJsonSource?>(null) }
    var vehicleSource by remember { mutableStateOf<GeoJsonSource?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var mapFailed by remember { mutableStateOf(false) }

    val mapView = remember(context) {
        initializeMapLibre(context.applicationContext)
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(mapView, lifecycle) {
        var started = false
        var resumed = false
        var destroyed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!started) {
                    mapView.onStart()
                    started = true
                }
                Lifecycle.Event.ON_RESUME -> if (!resumed) {
                    mapView.onResume()
                    resumed = true
                }
                Lifecycle.Event.ON_PAUSE -> if (resumed) {
                    mapView.onPause()
                    resumed = false
                }
                Lifecycle.Event.ON_STOP -> if (started) {
                    mapView.onStop()
                    started = false
                }
                Lifecycle.Event.ON_DESTROY -> if (!destroyed) {
                    mapView.onDestroy()
                    destroyed = true
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            if (!destroyed) mapView.onDestroy()
            map = null
            routeSource = null
            startSource = null
            finishSource = null
            vehicleSource = null
            styleReady = false
        }
    }

    LaunchedEffect(mapView) {
        mapView.addOnDidFailLoadingMapListener {
            mapFailed = true
        }
        mapView.getMapAsync { readyMap ->
            map = readyMap
            readyMap.setStyle(OPEN_FREE_MAP_STYLE) { loadedStyle ->
                val routeData = GeoJsonSource(ROUTE_SOURCE_ID, routeFeatureCollection(route.routePoints))
                val startData = GeoJsonSource(START_SOURCE_ID, pointFeature(route.routePoints.firstOrNull()))
                val finishData = GeoJsonSource(FINISH_SOURCE_ID, pointFeature(route.routePoints.lastOrNull()))
                val vehicleData = GeoJsonSource(VEHICLE_SOURCE_ID, pointFeature(route.routePoints.firstOrNull()))
                loadedStyle.addSource(routeData)
                loadedStyle.addSource(startData)
                loadedStyle.addSource(finishData)
                loadedStyle.addSource(vehicleData)
                loadedStyle.addLayer(
                    LineLayer("autovex-trip-route-line", ROUTE_SOURCE_ID).withProperties(
                        PropertyFactory.lineColor("#FF781F"),
                        PropertyFactory.lineWidth(4.5f),
                        PropertyFactory.lineCap("round"),
                        PropertyFactory.lineJoin("round")
                    )
                )
                loadedStyle.addLayer(
                    CircleLayer("autovex-trip-start-marker", START_SOURCE_ID).withProperties(
                        PropertyFactory.circleRadius(5f),
                        PropertyFactory.circleColor("#55D68B"),
                        PropertyFactory.circleStrokeColor("#FFFFFF"),
                        PropertyFactory.circleStrokeWidth(1.5f)
                    )
                )
                loadedStyle.addLayer(
                    CircleLayer("autovex-trip-finish-marker", FINISH_SOURCE_ID).withProperties(
                        PropertyFactory.circleRadius(5f),
                        PropertyFactory.circleColor("#FF781F"),
                        PropertyFactory.circleStrokeColor("#FFFFFF"),
                        PropertyFactory.circleStrokeWidth(1.5f)
                    )
                )
                loadedStyle.addLayer(
                    CircleLayer("autovex-trip-vehicle-marker", VEHICLE_SOURCE_ID).withProperties(
                        PropertyFactory.circleRadius(6f),
                        PropertyFactory.circleColor("#FFFFFF"),
                        PropertyFactory.circleStrokeColor("#FF781F"),
                        PropertyFactory.circleStrokeWidth(2.5f)
                    )
                )
                routeSource = routeData
                startSource = startData
                finishSource = finishData
                vehicleSource = vehicleData
                styleReady = true
                mapFailed = false
                centerMap(readyMap, route)
            }
        }
    }

    LaunchedEffect(styleReady, route.tripId, route.routePoints) {
        if (!styleReady) return@LaunchedEffect
        routeSource?.setGeoJson(routeFeatureCollection(route.routePoints))
        startSource?.setGeoJson(pointFeature(route.routePoints.firstOrNull()))
        finishSource?.setGeoJson(pointFeature(route.routePoints.lastOrNull()))
        centerMap(map, route)
    }

    LaunchedEffect(styleReady, progress, route.routePoints) {
        if (!styleReady) return@LaunchedEffect
        val points = route.routePoints
        val visibleIndex = ((progress.coerceIn(0f, 1f) * (points.size - 1)).toInt())
            .coerceIn(0, (points.size - 1).coerceAtLeast(0))
        vehicleSource?.setGeoJson(pointFeature(points.getOrNull(visibleIndex)))
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )
        if (mapFailed && !styleReady) {
            Text(
                text = "MAPA DE RUAS INDISPONÍVEL • VERIFIQUE A INTERNET",
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        } else if (!styleReady) {
            Text(
                text = "CARREGANDO MAPA GEOGRÁFICO…",
                modifier = Modifier.align(Alignment.BottomCenter),
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private object MapLibreInitializer {
    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                MapLibre.getInstance(context)
                initialized = true
            }
        }
    }
}

private fun initializeMapLibre(context: Context) = MapLibreInitializer.initialize(context)

private fun centerMap(map: MapLibreMap?, route: CompletedTripGpsRoute) {
    val points = route.routePoints
    if (points.isEmpty()) return
    val minLat = points.minOf { it.latitude }
    val maxLat = points.maxOf { it.latitude }
    val minLon = points.minOf { it.longitude }
    val maxLon = points.maxOf { it.longitude }
    val target = LatLng((minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0)
    map?.cameraPosition = CameraPosition.Builder()
        .target(target)
        .zoom(14.5)
        .build()
}

private fun routeFeatureCollection(
    points: List<com.example.core.datastore.CompletedTripGpsRoutePoint>
): FeatureCollection {
    val segments = mutableListOf<MutableList<Point>>()
    var current = mutableListOf<Point>()
    points.forEachIndexed { index, point ->
        if (index > 0 && point.hasGapBefore) {
            if (current.size >= 2) segments += current
            current = mutableListOf()
        }
        current += Point.fromLngLat(point.longitude, point.latitude)
    }
    if (current.size >= 2) segments += current
    val features = segments.map { segment ->
        Feature.fromGeometry(LineString.fromLngLats(segment))
    }
    return FeatureCollection.fromFeatures(features.toTypedArray())
}

private fun pointFeature(
    point: com.example.core.datastore.CompletedTripGpsRoutePoint?
): FeatureCollection {
    val features = point?.let {
        arrayOf(Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)))
    } ?: emptyArray()
    return FeatureCollection.fromFeatures(features)
}
