package com.offoron.app.ui

import android.graphics.drawable.GradientDrawable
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
) {
    val context = LocalContext.current
    val coords = remember { mutableStateMapOf<String, GeoPoint>() }
    var centered by remember { mutableStateOf(false) }
    val map = remember {
        Configuration.getInstance().load(
            context, context.getSharedPreferences("osmdroid", android.content.Context.MODE_PRIVATE),
        )
        Configuration.getInstance().userAgentValue = "OffOrOnApp/0.6.4"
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
                val color = when (loc.group?.let { groupMap[it] } ?: PowerState.UNKNOWN) {
                    PowerState.OFF -> 0xFFE53935.toInt()
                    PowerState.ON -> 0xFF43A047.toInt()
                    PowerState.UNKNOWN -> 0xFF9E9E9E.toInt()
                }
                val marker = Marker(mv).apply {
                    position = point
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = circleDrawable(color)
                    title = loc.name
                }
                mv.overlays.add(marker)
            }
            if (!centered) {
                locations.firstOrNull()?.let { coords[it.id] }?.let {
                    mv.controller.setCenter(it)
                    centered = true
                }
            }
            mv.invalidate()
        },
    )
}

private fun circleDrawable(color: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
    setStroke(3, 0xFFFFFFFF.toInt())
    setSize(48, 48)
}
