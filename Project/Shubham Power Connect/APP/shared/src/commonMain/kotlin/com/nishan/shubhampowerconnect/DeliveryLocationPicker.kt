package com.nishan.shubhampowerconnect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.valley_map
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToLong
import kotlin.math.tan
import kotlinx.serialization.Serializable

/** Where the customer wants the order delivered. */
enum class DeliveryZone(val label: String) {
    InsideValley("Inside Kathmandu Valley"),
    OutsideValley("Outside the Valley"),
}

/** A delivery coordinate picked on the bundled valley map. */
data class GeoPoint(val latitude: Double, val longitude: Double)

private const val CHECKOUT_DRAFT_KEY = "checkout_delivery"

@Serializable
private data class CheckoutDraft(
    val zone: String = "",
    val pinLatitude: Double? = null,
    val pinLongitude: Double? = null,
    val address: String = "",
)

/**
 * Cart-side delivery choice. Exactly one [DeliveryZone] is selected at a time;
 * [isComplete] is what blocks checkout until the location is usable.
 */
class DeliveryLocationState {
    var zone by mutableStateOf<DeliveryZone?>(null)
    var pin by mutableStateOf<GeoPoint?>(null)
    var address by mutableStateOf("")
    var quote by mutableStateOf<DeliveryQuote?>(null)
    var quoting by mutableStateOf(false)
    var quoteError by mutableStateOf("")

    /** Fee charged by the shop; outside the valley it is settled with the carrier. */
    val deliveryFee: Double
        get() = if (zone == DeliveryZone.InsideValley) quote?.deliveryFee ?: 0.0 else 0.0

    val isComplete: Boolean
        get() = when (zone) {
            DeliveryZone.InsideValley -> pin != null && quote != null && quoteError.isBlank()
            DeliveryZone.OutsideValley -> address.isNotBlank()
            null -> false
        }

    /** One-line description for the order summary and checkout dialog. */
    val summary: String
        get() = when (zone) {
            DeliveryZone.InsideValley -> {
                val p = pin
                val distance = quote?.distanceKm
                when {
                    p == null -> "Pick your pin on the map"
                    distance != null -> "Inside valley · ${formatDistance(distance)} km"
                    else -> "Inside valley · ${formatCoordinate(p.latitude)}, ${formatCoordinate(p.longitude)}"
                }
            }

            DeliveryZone.OutsideValley ->
                address.trim().ifBlank { "Enter the delivery location" }

            null -> "Not selected"
        }

    fun reset() {
        zone = null
        pin = null
        address = ""
        quote = null
        quoteError = ""
    }
}

/**
 * Delivery-location card shown during checkout: a radio box with the two
 * exclusive choices, the valley map pin for inside-valley orders, and an
 * address field for out-of-valley orders.
 */
@Composable
fun DeliveryLocationCard(
    state: DeliveryLocationState,
    showValidation: Boolean,
    modifier: Modifier = Modifier,
) {
    val locationFetcher = rememberLocationFetcher()
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    val draftStorage = rememberDraftStorage()

    // Bring back a half-filled delivery choice after a reload.
    LaunchedEffect(Unit) {
        if (state.zone != null || state.pin != null || state.address.isNotBlank()) {
            return@LaunchedEffect
        }
        val draft = DraftStore.load<CheckoutDraft>(draftStorage, CHECKOUT_DRAFT_KEY)
            ?: return@LaunchedEffect
        state.zone = runCatching { DeliveryZone.valueOf(draft.zone) }.getOrNull()
        if (draft.pinLatitude != null && draft.pinLongitude != null) {
            state.pin = GeoPoint(draft.pinLatitude, draft.pinLongitude)
        }
        state.address = draft.address
    }

    // Keep the draft in step while the customer types or moves the pin.
    LaunchedEffect(state.zone, state.pin, state.address) {
        val zone = state.zone
        val pin = state.pin
        val address = state.address
        if (zone == null && pin == null && address.isBlank()) {
            DraftStore.clear(draftStorage, CHECKOUT_DRAFT_KEY)
        } else {
            DraftStore.save(
                draftStorage,
                CHECKOUT_DRAFT_KEY,
                CheckoutDraft(
                    zone = zone?.name.orEmpty(),
                    pinLatitude = pin?.latitude,
                    pinLongitude = pin?.longitude,
                    address = address,
                ),
            )
        }
    }

    // Re-quote whenever the pinned spot or the selected zone changes.
    LaunchedEffect(state.zone, state.pin) {
        state.quoteError = ""
        if (state.zone != DeliveryZone.InsideValley || state.pin == null) {
            state.quote = null
            state.quoting = false
            return@LaunchedEffect
        }
        val point = state.pin ?: return@LaunchedEffect
        state.quoting = true
        state.quote = null
        when (val result = DeliveryRepository.quote(point.latitude, point.longitude, outsideValley = false)) {
            is AppResult.Success -> state.quote = result.value
            is AppResult.Failure -> state.quoteError = result.error.message
        }
        state.quoting = false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(10.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Delivery Location", color = Color(0xFF212121), fontSize = 15.sp, lineHeight = 22.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text("*", color = Color(0xFFD71935), fontSize = 15.sp, lineHeight = 22.5.sp, fontWeight = FontWeight.Bold)
        }
        Text("Choose one option to continue.", color = Color(0xFF6B7280), fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(8.dp))

        ZoneOption(
            selected = state.zone == DeliveryZone.InsideValley,
            title = DeliveryZone.InsideValley.label,
            subtitle = "Pin your spot on the map · fee charged by distance",
            onSelect = {
                state.zone = DeliveryZone.InsideValley
                state.quoteError = ""
            }
        )

        if (state.zone == DeliveryZone.InsideValley) {
            Spacer(Modifier.height(4.dp))
            ValleyMapPicker(
                pin = state.pin,
                onPinChange = { state.pin = it },
                modifier = Modifier.padding(start = 8.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    state.pin?.let { "${formatCoordinate(it.latitude)}, ${formatCoordinate(it.longitude)}" }
                        ?: "No pin placed yet",
                    color = Color(0xFF6B7280),
                    fontSize = 12.sp, lineHeight = 18.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        scope.launch {
                            locating = true
                            val coords = withTimeoutOrNull(6000) { locationFetcher.currentLocation() }
                            if (coords != null && coords.isUsable) {
                                state.pin = GeoPoint(coords.latitude, coords.longitude)
                            } else {
                                state.quoteError = "Could not get your device location. Tap the map instead."
                            }
                            locating = false
                        }
                    },
                    enabled = !locating
                ) {
                    if (locating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFFD71935)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Use my location", color = Color(0xFFD71935), fontSize = 12.sp, lineHeight = 18.sp)
                }
            }

            Spacer(Modifier.height(4.dp))
            when {
                state.quoting -> Row(
                    modifier = Modifier.padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFFD71935)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Calculating delivery fee…", color = Color(0xFF6B7280), fontSize = 12.sp, lineHeight = 18.sp)
                }

                state.quoteError.isNotBlank() -> Text(
                    state.quoteError,
                    color = Color(0xFFB91C1C),
                    fontSize = 12.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(start = 8.dp)
                )

                state.quote != null -> Text(
                    "Delivery fee: Rs ${formatPrice(state.quote!!.deliveryFee)}" +
                        " · ${state.quote!!.distanceKm} km from the shop",
                    color = Color(0xFF212121),
                    fontSize = 12.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        ZoneOption(
            selected = state.zone == DeliveryZone.OutsideValley,
            title = DeliveryZone.OutsideValley.label,
            subtitle = "Transportation fee is paid to the transport company",
            onSelect = {
                state.zone = DeliveryZone.OutsideValley
                state.quoteError = ""
            }
        )

        if (state.zone == DeliveryZone.OutsideValley) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.address,
                onValueChange = { state.address = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp)
                    .padding(start = 8.dp),
                placeholder = { Text("e.g. Pokhara, Lakeside Road, near Fewa Lake", fontSize = 13.sp, lineHeight = 19.5.sp) },
                label = { Text("Delivery location", fontSize = 13.sp, lineHeight = 19.5.sp) },
                textStyle = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = Color(0xFF212121)),
                shape = RoundedCornerShape(8.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFD71935),
                    unfocusedBorderColor = Color(0xFFE0E0E0),
                    focusedLabelColor = Color(0xFFD71935),
                    cursorColor = Color(0xFFD71935),
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Mention the town. You will have to contact the Courier and fetch it.",
                color = Color(0xFF6B7280),
                fontSize = 11.sp, lineHeight = 16.5.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        if (showValidation && !state.isComplete) {
            Spacer(Modifier.height(8.dp))
            Text(
                when (state.zone) {
                    DeliveryZone.InsideValley -> when {
                        state.pin == null -> "Tap the map to pin your delivery location."
                        state.quoting -> "Calculating the delivery fee. Please wait…"
                        state.quoteError.isNotBlank() -> "Set a valid delivery pin to continue."
                        else -> "Set a delivery location to continue."
                    }

                    DeliveryZone.OutsideValley -> "Enter your delivery location."
                    null -> "Select inside or outside the valley to continue."
                },
                color = Color(0xFFB91C1C),
                fontSize = 12.sp, lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ZoneOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(selectedColor = Color(0xFFD71935))
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Color(0xFF212121),
                fontSize = 14.sp, lineHeight = 21.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
            Text(subtitle, color = Color(0xFF6B7280), fontSize = 11.sp, lineHeight = 16.5.sp)
        }
    }
}

/** Bundled OpenStreetMap raster of Kathmandu Valley; taps become coordinates. */
@Composable
private fun ValleyMapPicker(
    pin: GeoPoint?,
    onPinChange: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var mapSize by remember { mutableStateOf(IntSize.Zero) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }

    // Keep the map covering the whole box at the current zoom.
    fun clampOffset(candidate: Offset, atScale: Float): Offset {
        val maxX = mapSize.width * (atScale - 1f)
        val maxY = mapSize.height * (atScale - 1f)
        return Offset(
            candidate.x.coerceIn(-maxX, 0f),
            candidate.y.coerceIn(-maxY, 0f),
        )
    }

    // Zoom around the middle of the box, for the plus and minus buttons.
    fun zoomBy(factor: Float) {
        if (mapSize.width == 0 || mapSize.height == 0) return
        val newScale = (scale * factor).coerceIn(1f, 5f)
        val ratio = newScale / scale
        val center = Offset(mapSize.width / 2f, mapSize.height / 2f)
        offset = clampOffset(center + (offset - center) * ratio, newScale)
        scale = newScale
    }

    // Move the map so the found place sits in the middle.
    fun showOnMap(point: GeoPoint) {
        if (mapSize.width == 0 || mapSize.height == 0) return
        val newScale = scale.coerceAtLeast(2.5f)
        val fraction = ValleyMap.fractionOf(point)
        val center = Offset(mapSize.width / 2f, mapSize.height / 2f)
        val target = Offset(
            center.x - fraction.x * mapSize.width * newScale,
            center.y - fraction.y * mapSize.height * newScale,
        )
        scale = newScale
        offset = clampOffset(target, newScale)
    }

    fun startSearch() {
        val text = query.trim()
        if (text.isBlank() || searching) return
        scope.launch {
            searching = true
            searchError = ""
            val point = withTimeoutOrNull(10000) {
                geocodePlaceName(
                    query = text,
                    west = ValleyMap.westLongitude,
                    south = ValleyMap.southLatitude,
                    east = ValleyMap.eastLongitude,
                    north = ValleyMap.northLatitude,
                )
            }
            if (point == null) {
                searchError = "Place not found on this map. Move the map and tap your spot."
            } else {
                onPinChange(point)
                showOnMap(point)
            }
            searching = false
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    searchError = ""
                },
                placeholder = { Text("Search a place, e.g. Thamel", fontSize = 12.sp, lineHeight = 18.sp) },
                singleLine = true,
                textStyle = TextStyle(fontSize = 13.sp, lineHeight = 19.5.sp, color = Color(0xFF212121)),
                shape = RoundedCornerShape(8.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { startSearch() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFD71935),
                    unfocusedBorderColor = Color(0xFFE0E0E0),
                    cursorColor = Color(0xFFD71935),
                ),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { startSearch() }, enabled = !searching) {
                if (searching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFFD71935)
                    )
                } else {
                    Text("Search", color = Color(0xFFD71935), fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }
        if (searchError.isNotBlank()) {
            Text(
                searchError,
                color = Color(0xFFB91C1C),
                fontSize = 11.sp, lineHeight = 16.5.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ValleyMap.ASPECT_RATIO)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFE0E0E0))
                .onSizeChanged { mapSize = it }
                .pointerInput(Unit) {
                    // One handler for drag, pinch and tap, so a drag never
                    // drops a pin and a tap never fights the pan.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragged = false
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (pan != Offset.Zero || zoom != 1f) {
                                if (pan.getDistance() > viewConfiguration.touchSlop) {
                                    dragged = true
                                }
                                val oldScale = scale
                                val newScale = (oldScale * zoom).coerceIn(1f, 5f)
                                val ratio = newScale / oldScale
                                offset = clampOffset(
                                    centroid + (offset - centroid) * ratio + pan,
                                    newScale,
                                )
                                scale = newScale
                                event.changes.forEach { it.consume() }
                            }
                        }
                        if (!dragged) {
                            val widthPx = size.width.toFloat()
                            val heightPx = size.height.toFloat()
                            val fx = ((down.position.x - offset.x) / (widthPx * scale)).toDouble()
                            val fy = ((down.position.y - offset.y) / (heightPx * scale)).toDouble()
                            if (fx in 0.0..1.0 && fy in 0.0..1.0) {
                                onPinChange(ValleyMap.pointAt(fx, fy))
                            }
                        }
                    }
                }
        ) {
            Image(
                painter = painterResource(Res.drawable.valley_map),
                contentDescription = "Map of Kathmandu Valley. Tap to place your delivery pin.",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
                contentScale = ContentScale.FillBounds
            )
            Canvas(Modifier.fillMaxSize()) {
                val point = pin ?: return@Canvas
                val fraction = ValleyMap.fractionOf(point)
                val center = Offset(
                    fraction.x * size.width * scale + offset.x,
                    fraction.y * size.height * scale + offset.y,
                )
                drawCircle(Color.White, radius = 10.dp.toPx(), center = center)
                drawCircle(Color(0xFFD71935), radius = 7.dp.toPx(), center = center)
                drawCircle(Color.White, radius = 2.5.dp.toPx(), center = center)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ZoomButton(label = "+", enabled = scale < 5f) { zoomBy(1.5f) }
                ZoomButton(label = "−", enabled = scale > 1f) { zoomBy(1f / 1.5f) }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Drag to move · +/− to zoom · Tap to drop your pin", color = Color(0xFF6B7280), fontSize = 10.sp, lineHeight = 15.sp)
            Text("© OpenStreetMap contributors", color = Color(0xFF6B7280), fontSize = 9.sp, lineHeight = 13.5.sp)
        }
    }
}

/** Round plus or minus button that floats over the map. */
@Composable
private fun ZoomButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, Color(0xFFE0E0E0), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 18.sp, lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color(0xFF212121) else Color(0xFFBDBDBD),
        )
    }
}

/**
 * Geographic mapping for the bundled `valley_map.png`: six OSM tiles
 * (z=11, x 1508–1510, y 859–860) stitched into a 3 x 2 grid.
 */
private object ValleyMap {
    private const val ZOOM_TILES = 2048.0 // 2^11
    private const val TILE_X = 1508
    private const val TILE_Y = 859
    private const val TILES_WIDE = 3
    private const val TILES_TALL = 2

    const val ASPECT_RATIO = TILES_WIDE.toFloat() / TILES_TALL

    private val west: Double = lngForTileX(TILE_X.toDouble())
    private val east: Double = lngForTileX((TILE_X + TILES_WIDE).toDouble())
    private fun lngForTileX(x: Double): Double = x / ZOOM_TILES * 360.0 - 180.0

    private fun latForTileY(y: Double): Double {
        val n = PI - 2.0 * PI * y / ZOOM_TILES
        return atan(sinhApprox(n)) * 180.0 / PI
    }

    private fun tileYForLat(lat: Double): Double {
        val radians = lat * PI / 180.0
        return (1.0 - ln(tan(radians) + 1.0 / cos(radians)) / PI) / 2.0 * ZOOM_TILES
    }

    private fun sinhApprox(x: Double): Double = (exp(x) - exp(-x)) / 2.0

    val westLongitude: Double get() = west
    val eastLongitude: Double get() = east
    val northLatitude: Double get() = latForTileY(TILE_Y.toDouble())
    val southLatitude: Double get() = latForTileY((TILE_Y + TILES_TALL).toDouble())

    fun pointAt(fx: Double, fy: Double): GeoPoint {
        val x = fx.coerceIn(0.0, 1.0) * TILES_WIDE + TILE_X
        val y = fy.coerceIn(0.0, 1.0) * TILES_TALL + TILE_Y
        val latitude = latForTileY(y)
        val longitude = lngForTileX(x)
        return GeoPoint(
            latitude = (latitude * 100_000).toLong() / 100_000.0,
            longitude = (longitude * 100_000).toLong() / 100_000.0,
        )
    }

    fun fractionOf(point: GeoPoint): Offset {
        val fx = ((point.longitude - west) / (east - west)).coerceIn(0.0, 1.0)
        val fy = ((tileYForLat(point.latitude) - TILE_Y) / TILES_TALL).coerceIn(0.0, 1.0)
        return Offset(fx.toFloat(), fy.toFloat())
    }

}

/** `27.69017` style coordinate without relying on JVM-only String.format. */
private fun formatCoordinate(value: Double): String {
    val scaled = (value * 100_000).roundToLong()
    val sign = if (scaled < 0) "-" else ""
    val magnitude = abs(scaled)
    val whole = magnitude / 100_000
    val fraction = (magnitude % 100_000).toString().padStart(5, '0')
    return "$sign$whole.$fraction"
}

/** Distance in kilometres with one decimal place, e.g. `6.2`. */
private fun formatDistance(km: Double): String {
    val tenths = (km * 10).roundToLong()
    val sign = if (tenths < 0) "-" else ""
    val magnitude = abs(tenths)
    return "$sign${magnitude / 10}.${magnitude % 10}"
}
