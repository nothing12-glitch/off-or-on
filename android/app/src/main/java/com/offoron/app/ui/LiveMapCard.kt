package com.offoron.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import com.offoron.app.data.model.PowerState
import com.offoron.app.data.model.UserLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun LocationMapCard(
    locations: List<UserLocation>,
    groupMap: Map<String, PowerState>,
    modifier: Modifier = Modifier,
    region: String? = null,
    selectedId: String? = null,
) {
    val context = LocalContext.current
    val stroke = if (isSystemInDarkTheme()) 0xFF101214.toInt() else 0xFFFFFFFF.toInt()
    val offArgb = offRed().toArgb()
    val onArgb = onGreen().toArgb()
    val unknownArgb = unknownGray().toArgb()
    val coords = remember { mutableStateMapOf<String, GeoPoint>() }
    var centered by remember { mutableStateOf(false) }
    val map = remember {
        Configuration.getInstance().load(
            context, context.getSharedPreferences("osmdroid", android.content.Context.MODE_PRIVATE),
        )
        Configuration.getInstance().userAgentValue = "OffOrOnApp/0.6.5"
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setUseDataConnection(true)
            controller.setZoom(10.0)
            controller.setCenter(GeoPoint(48.83, 31.3))
        }
    }

    LaunchedEffect(locations.map { it.id }) {
        centered = false
        val geocoder = android.location.Geocoder(context)
        locations.forEach { loc ->
            if (coords[loc.id] == null) {
                val query = loc.addressQuery
                    ?: "${loc.name}, ${com.offoron.app.data.Regions.name(loc.region)}, Україна"
                val found = withContext(Dispatchers.IO) {
                    runCatching { geocoder.getFromLocationName(query, 1) }.getOrNull()
                }
                found?.firstOrNull()?.let { coords[loc.id] = GeoPoint(it.latitude, it.longitude) }
                    ?: com.offoron.app.data.Regions.center(loc.region)
                        ?.let { (lat, lng) -> coords[loc.id] = GeoPoint(lat, lng) }
                delay(800)
            }
        }
    }

    DisposableEffect(Unit) {
        map.onResume()
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }

    AndroidView(
        modifier = modifier.then(Modifier.fillMaxWidth().height(280.dp).clipToBounds()),
        factory = { map },
        update = { mv ->
            mv.overlays.clear()
            coords.forEach { (id, point) ->
                val loc = locations.firstOrNull { it.id == id } ?: return@forEach
                // groupMap describes one region only: don't colour locations from elsewhere
                val known = if (region == null || loc.region == region) loc.group?.let { groupMap[it] } else null
                val color = when (known ?: PowerState.UNKNOWN) {
                    PowerState.OFF -> offArgb
                    PowerState.ON -> onArgb
                    PowerState.UNKNOWN -> unknownArgb
                }
                val marker = Marker(mv).apply {
                    position = point
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = markerDrawable(mv.context, color, loc.group ?: "?",
                        if (id == selectedId) 0xFFF0B24C.toInt() else stroke, id == selectedId)
                    title = loc.name
                }
                mv.overlays.add(marker)
            }
            if (!centered) {
                (locations.firstOrNull { it.id == selectedId } ?: locations.firstOrNull())?.let { coords[it.id] }?.let {
                    mv.controller.setCenter(it)
                    centered = true
                }
            }
            mv.invalidate()
        },
    )
}

/** Round marker with the queue number; the selected location is bigger with an amber ring. */
private fun markerDrawable(
    context: android.content.Context,
    color: Int,
    label: String,
    ring: Int,
    selected: Boolean,
): android.graphics.drawable.Drawable {
    val density = context.resources.displayMetrics.density
    val size = ((if (selected) 46 else 36) * density).toInt()
    val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val c = size / 2f
    paint.color = ring
    canvas.drawCircle(c, c, c, paint)
    paint.color = color
    canvas.drawCircle(c, c, c - (if (selected) 4 else 2) * density, paint)
    paint.color = 0xFF101214.toInt()
    paint.textAlign = android.graphics.Paint.Align.CENTER
    paint.textSize = size * 0.34f
    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
    canvas.drawText(label, c, c - (paint.ascent() + paint.descent()) / 2, paint)
    return android.graphics.drawable.BitmapDrawable(context.resources, bitmap)
}
