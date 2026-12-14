package com.bandingjalan.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bandingjalan.app.data.repository.PlaceSearchItem
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Ink
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaText
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val OPENFREEMAP_LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val SOURCE_ROUTE = "bj-route-src"
private const val LAYER_ROUTE_CASING = "bj-route-casing"
private const val LAYER_ROUTE_LINE = "bj-route-line"
private const val SOURCE_PINS = "bj-pins-src"
private const val LAYER_PINS_CIRCLE = "bj-pins-circle"
private const val LAYER_PINS_LABEL = "bj-pins-label"

/** A single marker rendered on [BandingJalanMap]. */
data class MapPin(
    val id: String,
    val title: String,
    val lat: Double,
    val lng: Double,
    /** Hex fill color (e.g. "#B85630" terracotta, "#5D663E" olive, "#231F1A" home). */
    val colorHex: String = "#B85630",
    /** Optional short badge label drawn on/above the pin (e.g. "1", "Rumah", or city name). */
    val label: String = title,
    val radius: Float = 9f,
)

/**
 * Interactive MapLibre vector map powered by OpenFreeMap (zero API key).
 * Supports GeoJSON OSRM driving route polylines, color-coded pins, pin taps,
 * and tap-anywhere coordinate picking, while cleanly forwarding lifecycle events.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun BandingJalanMap(
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    routePoints: List<Pair<Double, Double>> = emptyList(),
    initialCenter: Pair<Double, Double> = -6.9175 to 107.6191,
    initialZoom: Double = 11.0,
    interactive: Boolean = true,
    onPinClick: ((MapPin) -> Unit)? = null,
    onMapClick: ((Double, Double) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestPins by rememberUpdatedState(pins)
    val latestRoute by rememberUpdatedState(routePoints)
    val latestOnPinClick by rememberUpdatedState(onPinClick)
    val latestOnMapClick by rememberUpdatedState(onMapClick)

    val mapView = remember {
        // Initialize MapLibre lazily on first map composition so app cold start stays instant.
        MapLibre.getInstance(context.applicationContext)
        // textureMode(true) uses TextureView so MapLibre composites cleanly
        // inside Compose LazyColumns and respects RoundedCornerShape clipping.
        val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
        MapView(context, options).apply {
            onCreate(null)
            if (interactive) {
                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }
            }
        }
    }

    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Initialize MapLibre once and load OpenFreeMap Liberty vector style.
    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapInstance = map
            map.uiSettings.apply {
                isCompassEnabled = true
                isAttributionEnabled = false
                isLogoEnabled = false
                isRotateGesturesEnabled = interactive
                isScrollGesturesEnabled = interactive
                isZoomGesturesEnabled = interactive
                isTiltGesturesEnabled = false
            }
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(initialCenter.first, initialCenter.second))
                .zoom(initialZoom)
                .build()

            map.setStyle(Style.Builder().fromUri(OPENFREEMAP_LIBERTY_STYLE)) { style ->
                ensureMapLayers(style)
                styleReady = true
                updateMapData(map, style, latestPins, latestRoute, animateCamera = false)
            }

            map.addOnMapClickListener { latLng ->
                val pinCb = latestOnPinClick
                if (pinCb != null) {
                    val screenPt = map.projection.toScreenLocation(latLng)
                    val hits = map.queryRenderedFeatures(screenPt, LAYER_PINS_CIRCLE, LAYER_PINS_LABEL)
                    val hitId = hits.firstOrNull()?.getStringProperty("id")
                    val matched = latestPins.firstOrNull { it.id == hitId }
                    if (matched != null) {
                        pinCb(matched)
                        return@addOnMapClickListener true
                    }
                }
                val mapCb = latestOnMapClick
                if (mapCb != null) {
                    mapCb(latLng.latitude, latLng.longitude)
                    return@addOnMapClickListener true
                }
                false
            }
        }
    }

    // Re-sync pins & route whenever data changes.
    LaunchedEffect(styleReady, pins, routePoints) {
        val map = mapInstance ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (styleReady && style.isFullyLoaded) {
            updateMapData(map, style, pins, routePoints, animateCamera = true)
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
    )
}

private fun ensureMapLayers(style: Style) {
    if (style.getSource(SOURCE_ROUTE) == null) {
        style.addSource(GeoJsonSource(SOURCE_ROUTE))
    }
    if (style.getLayer(LAYER_ROUTE_CASING) == null) {
        style.addLayer(
            LineLayer(LAYER_ROUTE_CASING, SOURCE_ROUTE).withProperties(
                PropertyFactory.lineColor("#FFFDF9"),
                PropertyFactory.lineWidth(7.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(LAYER_ROUTE_LINE) == null) {
        style.addLayer(
            LineLayer(LAYER_ROUTE_LINE, SOURCE_ROUTE).withProperties(
                PropertyFactory.lineColor("#B85630"),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    if (style.getSource(SOURCE_PINS) == null) {
        style.addSource(GeoJsonSource(SOURCE_PINS))
    }
    if (style.getLayer(LAYER_PINS_CIRCLE) == null) {
        style.addLayer(
            CircleLayer(LAYER_PINS_CIRCLE, SOURCE_PINS).withProperties(
                PropertyFactory.circleColor(Expression.get("color")),
                PropertyFactory.circleRadius(Expression.get("radius")),
                PropertyFactory.circleStrokeColor("#FFFDF9"),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
        )
    }
    if (style.getLayer(LAYER_PINS_LABEL) == null) {
        style.addLayer(
            SymbolLayer(LAYER_PINS_LABEL, SOURCE_PINS).withProperties(
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textSize(11.5f),
                PropertyFactory.textColor("#231F1A"),
                PropertyFactory.textHaloColor("#FFFDF9"),
                PropertyFactory.textHaloWidth(1.8f),
                PropertyFactory.textOffset(arrayOf(0f, 1.55f)),
                PropertyFactory.textAllowOverlap(true),
            ),
        )
    }
}

private fun updateMapData(
    map: MapLibreMap,
    style: Style,
    pins: List<MapPin>,
    routePoints: List<Pair<Double, Double>>,
    animateCamera: Boolean,
) {
    // Route GeoJSON
    val routeSource = style.getSourceAs<GeoJsonSource>(SOURCE_ROUTE)
    if (routePoints.size >= 2) {
        val linePoints = routePoints.map { (lat, lng) -> Point.fromLngLat(lng, lat) }
        routeSource?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(linePoints)))
    } else {
        routeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    // Pins GeoJSON
    val pinSource = style.getSourceAs<GeoJsonSource>(SOURCE_PINS)
    val features = pins.map { pin ->
        Feature.fromGeometry(Point.fromLngLat(pin.lng, pin.lat)).apply {
            addStringProperty("id", pin.id)
            addStringProperty("label", pin.label)
            addStringProperty("color", pin.colorHex)
            addNumberProperty("radius", pin.radius)
        }
    }
    pinSource?.setGeoJson(FeatureCollection.fromFeatures(features))

    // Fit camera to pins + route points
    val allCoords = buildList {
        pins.forEach { add(LatLng(it.lat, it.lng)) }
        if (routePoints.size >= 2) {
            // Sample route points for fast bounds calculation
            val step = (routePoints.size / 20).coerceAtLeast(1)
            for (i in routePoints.indices step step) {
                add(LatLng(routePoints[i].first, routePoints[i].second))
            }
            add(LatLng(routePoints.last().first, routePoints.last().second))
        }
    }
    if (allCoords.size == 1) {
        val update = CameraUpdateFactory.newLatLngZoom(allCoords.first(), 12.5)
        if (animateCamera) map.animateCamera(update, 450) else map.moveCamera(update)
    } else if (allCoords.size > 1) {
        val distinct = allCoords.distinctBy { "%.4f,%.4f".format(it.latitude, it.longitude) }
        if (distinct.size == 1) {
            val update = CameraUpdateFactory.newLatLngZoom(distinct.first(), 12.5)
            if (animateCamera) map.animateCamera(update, 450) else map.moveCamera(update)
        } else {
            val bounds = LatLngBounds.Builder().includes(distinct).build()
            val update = CameraUpdateFactory.newLatLngBounds(bounds, 96)
            if (animateCamera) map.animateCamera(update, 500) else map.moveCamera(update)
        }
    }
}

/** Embedded journal-framed map card with optional Expand & Google Maps Navigation controls. */
@Composable
fun EmbeddedMapCard(
    pins: List<MapPin>,
    routePoints: List<Pair<Double, Double>> = emptyList(),
    height: Dp = 200.dp,
    navTarget: Pair<Double, Double>? = null,
    navLabel: String? = null,
    onPinClick: ((MapPin) -> Unit)? = null,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, E3Line, RoundedCornerShape(14.dp)),
    ) {
        BandingJalanMap(
            pins = pins,
            routePoints = routePoints,
            onPinClick = onPinClick,
            modifier = Modifier.fillMaxSize(),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (navTarget != null) {
                Surface(
                    onClick = { openGoogleMapsNavigation(context, navTarget.first, navTarget.second, navLabel) },
                    color = E3Terracotta,
                    contentColor = E3CardSurface,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Navigasi", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Surface(
                onClick = { expanded = true },
                color = E3CardSurface.copy(alpha = 0.94f),
                contentColor = E3Ink,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, E3Line),
            ) {
                Box(modifier = Modifier.padding(7.dp)) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = "Perbesar peta", modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    if (expanded) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = E3Paper) {
                Box(modifier = Modifier.fillMaxSize()) {
                    BandingJalanMap(
                        pins = pins,
                        routePoints = routePoints,
                        onPinClick = onPinClick,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = { expanded = false },
                            color = E3CardSurface,
                            shape = CircleShape,
                            border = androidx.compose.foundation.BorderStroke(1.dp, E3Line),
                        ) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Tutup peta")
                            }
                        }
                        if (navTarget != null) {
                            Surface(
                                onClick = { openGoogleMapsNavigation(context, navTarget.first, navTarget.second, navLabel) },
                                color = E3Terracotta,
                                contentColor = E3CardSurface,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buka Google Maps", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen interactive "Pilih titik di peta" modal picker.
 * User taps anywhere on the map → Photon reverse-geocodes → confirms selection.
 */
@Composable
fun MapPickerDialog(
    title: String = "Pilih lokasi di peta",
    initialCenter: Pair<Double, Double> = -6.9175 to 107.6191,
    reverseGeocode: suspend (Double, Double) -> PlaceSearchItem,
    onDismiss: () -> Unit,
    onConfirm: (PlaceSearchItem) -> Unit,
) {
    var pickedCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var resolvedItem by remember { mutableStateOf<PlaceSearchItem?>(null) }
    var resolving by remember { mutableStateOf(false) }

    LaunchedEffect(pickedCoords) {
        val coords = pickedCoords ?: return@LaunchedEffect
        resolving = true
        resolvedItem = reverseGeocode(coords.first, coords.second)
        resolving = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = E3Paper) {
            Box(modifier = Modifier.fillMaxSize()) {
                val pins = pickedCoords?.let { (lat, lng) ->
                    listOf(
                        MapPin(
                            id = "picked",
                            title = resolvedItem?.name ?: "Titik terpilih",
                            lat = lat,
                            lng = lng,
                            colorHex = "#B85630",
                            label = resolvedItem?.name ?: "Terpilih",
                            radius = 11f,
                        ),
                    )
                }.orEmpty()

                BandingJalanMap(
                    pins = pins,
                    initialCenter = initialCenter,
                    initialZoom = 11.0,
                    onMapClick = { lat, lng -> pickedCoords = lat to lng },
                    modifier = Modifier.fillMaxSize(),
                )

                // Top header bar
                Surface(
                    color = E3CardSurface.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, E3Line),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Ketuk titik mana saja di peta untuk memilih lokasi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Bottom confirmation card
                Surface(
                    color = E3CardSurface,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, E3Line),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        if (pickedCoords == null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(E3PrimaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = E3Terracotta)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    "Belum ada titik dipilih. Ketuk di peta untuk menandai lokasi.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else if (resolving) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Mencari nama lokasi…", style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            val item = resolvedItem
                            if (item != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(E3PrimaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Place, contentDescription = null, tint = E3Terracotta)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                item.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            MetricPill(
                                                text = item.typeLabel,
                                                containerColor = E3PrimaryContainer,
                                                contentColor = E3TerracottaText,
                                            )
                                        }
                                        val sub = item.subtitle().ifBlank {
                                            "%.4f, %.4f".format(item.lat, item.lng)
                                        }
                                        Text(
                                            sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                PrimaryButton(
                                    text = "Pilih lokasi ini",
                                    modifier = Modifier.padding(vertical = 0.dp),
                                ) { onConfirm(item) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Real Wikimedia/Wikipedia destination hero photo banner with subtle editorial scrim. */
@Composable
fun DestinationHeroPhoto(
    photoUrl: String?,
    title: String,
    subtitle: String? = null,
    height: Dp = 172.dp,
    modifier: Modifier = Modifier,
) {
    if (photoUrl.isNullOrBlank()) return
    val context = LocalContext.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, E3Line, RoundedCornerShape(16.dp)),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(photoUrl)
                .crossfade(true)
                .build(),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xCC1E1A16)),
                        startY = 80f,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFFFFDF9),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFEAE2D3),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Launch 1-tap turn-by-turn navigation in Google Maps (falls back to web Maps URL). */
fun openGoogleMapsNavigation(context: Context, lat: Double, lng: Double, label: String? = null) {
    val navUri = Uri.parse("google.navigation:q=$lat,$lng")
    val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    if (navIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(navIntent)
        return
    }
    val encoded = Uri.encode(label ?: "$lat,$lng")
    val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng&destination_place_id=$encoded")
    val webIntent = Intent(Intent.ACTION_VIEW, webUri)
    runCatching { context.startActivity(webIntent) }
}

/** Launch Google Maps pin view for a place (falls back to geo: / web Maps URL). */
fun openGoogleMapsPlace(context: Context, lat: Double, lng: Double, label: String) {
    val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
    val intent = Intent(Intent.ACTION_VIEW, geoUri)
    runCatching { context.startActivity(intent) }
}
