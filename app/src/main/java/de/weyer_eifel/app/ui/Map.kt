package de.weyer_eifel.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.weyer_eifel.app.data.Distance
import de.weyer_eifel.app.data.Guide
import de.weyer_eifel.app.data.MapData
import de.weyer_eifel.app.data.Spot
import de.weyer_eifel.app.data.Station
import de.weyer_eifel.app.data.Store
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Was die Karte zeigt. */
enum class Layer(val title: String) {
    Trail("Geschichtspfad"), Rest("Bänke und Rastplätze"), Market("Standkarte Dorftrödel"), Sights("Sehenswertes"), Hiking("Wanderwege"), Bus("Haltestellen");

    companion object {
        /** Ebene zu ihrem Namen in orte.json; null, wenn es keine gibt. */
        fun of(key: String): Layer? = when (key) {
            Guide.SIGHTS -> Sights
            "wandern" -> Hiking
            "bus" -> Bus
            "rast" -> Rest
            else -> null
        }
    }
}

enum class Kind(val label: String, val radius: Float) {
    Station("Tafel", 13f), Bench("Bank", 6f), Rest("Rastplatz, Hütte", 8f), View("Aussicht", 8f), Parking("Parkplatz", 9f), Stand("Stand", 7f),
    Sight("Sehenswertes", 11f), Stop("Haltestelle", 10f);

    fun color(primary: Color, accent: Color): Color = when (this) {
        Station -> primary
        Stand -> accent
        Bench -> Color(0xFF8D5A2B)
        Rest -> Color(0xFF2E7D32)
        View -> Color(0xFF6A4FB3)
        Parking -> Color(0xFF546E7A)
        Sight -> accent
        Stop -> Color(0xFF00796B)
    }
}

/** Ein antippbarer Punkt der Karte. */
class Marker(val ids: List<String>, val kind: Kind, val spot: Spot, val label: String, val title: String, val text: String)

object Markers {
    /** Tafeln am selben Pfosten zu einem Punkt: 4a und 4b werden „4“, 5 und 6 werden „5+6“. */
    fun stations(stations: List<Station>, spot: (Station) -> Spot): List<Marker> = stations.groupBy { it.lat to it.lon }.values.map { group ->
        val numbers = group.map { it.nr.trimEnd { c -> c.isLetter() } }.distinct()
        Marker(group.map { it.nr }, Kind.Station, spot(group.first()), numbers.joinToString("+"), group.joinToString("\n") { "${it.nr}  ${it.name}" }, "Tafel des Geschichtspfads")
    }

    fun of(store: Store, layer: Layer): List<Marker> {
        val map = store.map
        val parking = map.pois.filter { it.type == "parken" }.map { Marker(emptyList(), Kind.Parking, it.spot, "P", it.name ?: "Parkplatz", "") }
        return when (layer) {
            Layer.Trail -> stations(store.places.stations) { map.projection.spot(it.lat, it.lon) } + parking
            Layer.Rest -> map.pois.mapNotNull {
                when (it.type) {
                    "bank" -> Marker(emptyList(), Kind.Bench, it.spot, "", it.name ?: "Bank", "")
                    "huette" -> Marker(emptyList(), Kind.Rest, it.spot, "", it.name ?: "Überdachter Platz", "")
                    "rast" -> Marker(emptyList(), Kind.Rest, it.spot, "", it.name ?: "Rastplatz", "")
                    "aussicht" -> Marker(emptyList(), Kind.View, it.spot, "", it.name ?: "Aussichtspunkt", "")
                    else -> null
                }
            } + parking
            Layer.Sights -> store.places.guides[Guide.SIGHTS]?.entries.orEmpty().filter { it.lat != null && it.lon != null }.map {
                Marker(listOf(it.title), Kind.Sight, map.projection.spot(it.lat!!, it.lon!!), "", it.title, it.text.substringBefore(". ").trimEnd('.') + ".")
            }.filter { it.spot.x in map.box[0]..map.box[2] && it.spot.y in map.box[1]..map.box[3] } + parking
            Layer.Hiking -> parking
            Layer.Bus -> map.pois.filter { it.type == "bus" }.map { Marker(emptyList(), Kind.Stop, it.spot, "H", it.name ?: "Haltestelle", "Bushaltestelle") }
            Layer.Market -> store.places.market.stands.map { (lat, lon) -> Marker(emptyList(), Kind.Stand, map.projection.spot(lat, lon), "", "Stand", store.places.market.title) } + parking
        }
    }
}

/** Ausschnitt der Karte: Kartenpunkt in der Bildmitte und Maßstab in Pixeln je Meter. */
@Stable
class Camera {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var scale by mutableFloatStateOf(1f)
    var size by mutableStateOf(IntSize.Zero)

    fun screen(spot: Spot) = Offset(size.width / 2f + (spot.x - x) * scale, size.height / 2f - (spot.y - y) * scale)

    fun limit(box: FloatArray, density: Float) {
        if (size.width == 0) return
        val least = min(size.width / (box[2] - box[0]), size.height / (box[3] - box[1]))
        scale = scale.coerceIn(least, max(least, 5f * density))
        x = x.coerceIn(box[0], box[2])
        y = y.coerceIn(box[1], box[3])
    }

    /** Alle Punkte ins Bild holen, mit Rand. */
    fun fit(spots: List<Spot>, box: FloatArray, density: Float) {
        if (size.width == 0 || spots.isEmpty()) return
        val x0 = spots.minOf { it.x }; val x1 = spots.maxOf { it.x }; val y0 = spots.minOf { it.y }; val y1 = spots.maxOf { it.y }
        x = (x0 + x1) / 2; y = (y0 + y1) / 2
        scale = min(size.width / (x1 - x0 + 250f), size.height / (y1 - y0 + 250f))
        limit(box, density)
    }

    fun zoom(factor: Float, around: Offset, pan: Offset, box: FloatArray, density: Float) {
        val mx = x + (around.x - size.width / 2f) / scale
        val my = y - (around.y - size.height / 2f) / scale
        scale *= factor
        limit(box, density)
        x = mx - (around.x + pan.x - size.width / 2f) / scale
        y = my + (around.y + pan.y - size.height / 2f) / scale
        limit(box, density)
    }
}

/** Fertig aufbereitete Linienzüge der Karte, in Metern (y nach unten gedreht). */
private class Shapes(map: MapData) {
    val forest = map.forest.map { area(it) }
    val water = map.water.map { area(it) }
    val streams = lines(map.streams)
    val houses = Path().also { p -> for (h in map.houses) { trace(p, h); p.close() } }
    val ways = (0..4).map { k -> lines(map.ways.filter { it.kind == k }.map { it.points }) }
    val routes = map.routes.map { it.name to lines(it.parts) }
    val labels = map.ways.filter { it.name != null }.groupBy { it.name!! }.map { (name, list) -> label(name, list.maxBy { length(it.points) }.points) }

    class Label(val name: String, val spot: Spot, val angle: Float, val length: Float)

    private fun trace(path: Path, p: FloatArray) {
        path.moveTo(p[0], -p[1])
        var i = 2
        while (i + 1 < p.size) { path.lineTo(p[i], -p[i + 1]); i += 2 }
    }
    private fun lines(list: List<FloatArray>) = Path().also { p -> for (l in list) if (l.size >= 4) trace(p, l) }
    private fun area(rings: List<FloatArray>) = Path().also { p -> p.fillType = PathFillType.EvenOdd; for (r in rings) if (r.size >= 6) { trace(p, r); p.close() } }
    private fun length(p: FloatArray): Float { var sum = 0f; var i = 2; while (i + 1 < p.size) { sum += hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]); i += 2 }; return sum }

    /** Beschriftung in der Mitte des Wegs, entlang des Stücks, das dort liegt; nie auf dem Kopf. */
    private fun label(name: String, p: FloatArray): Label {
        val total = length(p)
        var walked = 0f
        var i = 2
        while (i + 1 < p.size) {
            val dx = p[i] - p[i - 2]; val dy = p[i + 1] - p[i - 1]
            val step = hypot(dx, dy)
            if (walked + step >= total / 2 && step > 0f) {
                val t = (total / 2 - walked) / step
                var angle = Math.toDegrees(atan2(-dy, dx).toDouble()).toFloat()
                if (angle > 90f) angle -= 180f
                if (angle < -90f) angle += 180f
                return Label(name, Spot(p[i - 2] + dx * t, p[i - 1] + dy * t), angle, total)
            }
            walked += step
            i += 2
        }
        return Label(name, Spot(p[0], p[1]), 0f, total)
    }
}

/** Eigener Standort, solange `active`; nur mit erteilter Erlaubnis, sonst null. Verlässt das Gerät nicht. */
@SuppressLint("MissingPermission")
@Composable
fun rememberLocation(active: Boolean): Location? {
    val context = LocalContext.current
    var location by remember { mutableStateOf<Location?>(null) }
    DisposableEffect(active) {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = LocationListener { location = it }
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (active && allowed && manager != null) {
            for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) runCatching {
                if (manager.isProviderEnabled(provider)) {
                    manager.getLastKnownLocation(provider)?.let { if (location == null) location = it }
                    manager.requestLocationUpdates(provider, 2000L, 2f, listener, Looper.getMainLooper())
                }
            }
        } else location = null
        onDispose { runCatching { manager?.removeUpdates(listener) } }
    }
    return location
}

/** Karte mit den Punkten einer Ebene; funktioniert ohne Netz. */
@Composable
fun MapScreen(store: Store, layer: Layer, focus: String?) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val map = store.map
    val markers = remember(layer) { Markers.of(store, layer) }
    var selected by remember(layer, focus) { mutableStateOf(markers.firstOrNull { focus != null && focus in it.ids }) }
    // Wanderwege: alle zeigen, den gewählten hervorheben
    val routes = if (layer == Layer.Hiking) map.routes else emptyList()
    val route = routes.firstOrNull { it.name == focus }
    val camera = remember(layer) { Camera() }
    var placed by remember(layer, focus) { mutableStateOf(false) }

    var locate by remember { mutableStateOf(false) }
    var follow by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) { locate = true; follow = true } else Toast.makeText(context, "Ohne die Erlaubnis kann die Karte den Standort nicht zeigen.", Toast.LENGTH_LONG).show()
    }
    val me = rememberLocation(locate)?.let { map.projection.spot(it.latitude, it.longitude) }
    val inside = me != null && me.x in map.box[0]..map.box[2] && me.y in map.box[1]..map.box[3]
    LaunchedEffect(me, follow) {
        if (me != null && follow) {
            follow = false
            if (inside) { camera.x = me.x; camera.y = me.y; camera.scale = max(camera.scale, 1.6f * density); camera.limit(map.box, density) }
            else Toast.makeText(context, "Der Standort liegt außerhalb der Karte von Weyer.", Toast.LENGTH_LONG).show()
        }
    }

    Box(Modifier.fillMaxSize().onSizeChanged {
        camera.size = it
        if (!placed && it.width > 0) {
            placed = true
            val target = selected
            if (target != null) { camera.x = target.spot.x; camera.y = target.spot.y; camera.scale = 1.8f * density; camera.limit(map.box, density) }
            else {
                val spots = route?.parts?.flatMap { p -> (0 until p.size / 2).map { i -> Spot(p[2 * i], p[2 * i + 1]) } }?.filter { it.x in map.box[0]..map.box[2] && it.y in map.box[1]..map.box[3] }
                    ?: markers.filter { it.kind != Kind.Parking }.map { it.spot }
                camera.fit(spots.ifEmpty { listOf(Spot(map.box[0], map.box[1]), Spot(map.box[2], map.box[3])) }, map.box, density)
            }
        }
    }) {
        MapView(map, markers, selected, if (inside) me else null, camera, routes.isNotEmpty(), route?.name, Modifier.fillMaxSize()) { selected = it }

        Surface(Modifier.align(Alignment.TopStart).padding(6.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), shape = RoundedCornerShape(6.dp)) {
            Text("© OpenStreetMap-Mitwirkende", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.align(Alignment.TopEnd).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallFloatingActionButton(onClick = {
                if (locate) follow = true
                else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }) { Icon(Icons.Filled.MyLocation, "Meinen Standort zeigen") }
            SmallFloatingActionButton(onClick = { camera.zoom(1.6f, Offset(camera.size.width / 2f, camera.size.height / 2f), Offset.Zero, map.box, density) }) { Icon(Icons.Filled.Add, "Vergrößern") }
            SmallFloatingActionButton(onClick = { camera.zoom(1 / 1.6f, Offset(camera.size.width / 2f, camera.size.height / 2f), Offset.Zero, map.box, density) }) { Icon(Icons.Filled.Remove, "Verkleinern") }
        }
        if (selected == null && route != null) Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(6.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(route.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(route.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selected == null && route == null) Surface(Modifier.align(Alignment.BottomStart).padding(10.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (kind in Kind.entries.filter { k -> markers.any { it.kind == k } }) Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(kind.color(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)))
                    Text("  " + kind.label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        selected?.let { marker ->
            Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(6.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(marker.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val far = if (me != null && inside) "${Distance.text(me.distance(marker.spot))} Luftlinie" else ""
                        val line = listOf(marker.text, far).filter { it.isNotEmpty() }.joinToString(" · ")
                        if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = {
                        val lat = map.projection.lat(marker.spot); val lon = map.projection.lon(marker.spot)
                        context.view("geo:$lat,$lon?q=$lat,$lon(${android.net.Uri.encode(marker.title.lineSequence().first())})")
                    }) { Icon(Icons.Filled.Directions, null); Text(" Route") }
                }
            }
        }
    }
}

@Composable
private fun MapView(map: MapData, markers: List<Marker>, selected: Marker?, me: Spot?, camera: Camera, hiking: Boolean, route: String?, modifier: Modifier, onSelect: (Marker?) -> Unit) {
    val density = LocalDensity.current.density
    val colors = mapColors()
    val scheme = MaterialTheme.colorScheme
    val shapes = remember(map) { Shapes(map) }
    val text = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val bold = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD } }

    Canvas(modifier.clipToBounds()
        .pointerInput(markers) {
            detectTapGestures { at ->
                val hit = markers.minByOrNull { (camera.screen(it.spot) - at).getDistance() }
                onSelect(hit?.takeIf { (camera.screen(it.spot) - at).getDistance() < 28 * density })
            }
        }
        .pointerInput(Unit) { detectTransformGestures { centroid, pan, zoom, _ -> camera.zoom(zoom, centroid, pan, map.box, density) } }) {
        val s = camera.scale
        drawRect(colors.land)
        withTransform({ translate(size.width / 2 - camera.x * s, size.height / 2 + camera.y * s); scale(s, s, Offset.Zero) }) {
            for (p in shapes.forest) drawPath(p, colors.forest)
            for (p in shapes.water) drawPath(p, colors.water)
            drawPath(shapes.streams, colors.water, style = Stroke(1.5f * density / s))
            if (s > 0.25f * density) drawPath(shapes.houses, colors.house)
            drawPath(shapes.ways[4], colors.track, style = Stroke(1f * density / s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * density / s, 3f * density / s))))
            drawPath(shapes.ways[3], colors.track, style = Stroke(1.2f * density / s))
            val widths = floatArrayOf(max(7f, 3.2f * density / s), max(5f, 2.2f * density / s), max(3f, 1.2f * density / s))
            for (k in 2 downTo 0) drawPath(shapes.ways[k], colors.casing, style = Stroke(widths[k] + 1.6f * density / s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            for (k in 2 downTo 0) drawPath(shapes.ways[k], if (k == 0) colors.main else colors.road, style = Stroke(widths[k], cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (hiking) {
                // Ohne Auswahl alle Wege kräftig, sonst der gewählte kräftig und die übrigen blass
                for ((name, path) in shapes.routes) if (name != route) drawPath(path, scheme.tertiary.copy(alpha = if (route == null) 0.75f else 0.25f),
                    style = Stroke(3f * density / s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                for ((name, path) in shapes.routes) if (name == route) drawPath(path, scheme.tertiary, style = Stroke(5f * density / s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        // Straßennamen, sobald sie auf den Weg passen
        if (s > 0.7f * density) drawIntoCanvas { canvas ->
            text.textSize = 11f * density
            for (label in shapes.labels) {
                if (label.length * s < text.measureText(label.name) * 1.15f) continue
                val at = camera.screen(label.spot)
                if (at.x < -100 || at.y < -100 || at.x > size.width + 100 || at.y > size.height + 100) continue
                canvas.nativeCanvas.save()
                canvas.nativeCanvas.rotate(label.angle, at.x, at.y)
                text.style = Paint.Style.STROKE; text.strokeWidth = 3f * density; text.color = colors.land.toArgb()
                canvas.nativeCanvas.drawText(label.name, at.x, at.y + 4f * density, text)
                text.style = Paint.Style.FILL; text.color = colors.label.toArgb()
                canvas.nativeCanvas.drawText(label.name, at.x, at.y + 4f * density, text)
                canvas.nativeCanvas.restore()
            }
        }

        for (m in markers) if (m !== selected) drawMarker(m, camera, density, false, scheme.primary, scheme.tertiary, scheme.surface, bold)
        if (selected != null) drawMarker(selected, camera, density, true, scheme.primary, scheme.tertiary, scheme.surface, bold)
        if (me != null) {
            val at = camera.screen(me)
            drawCircle(Color(0x332979FF), 22f * density, at)
            drawCircle(Color.White, 9f * density, at)
            drawCircle(Color(0xFF2979FF), 6.5f * density, at)
        }
    }
}

private fun DrawScope.drawMarker(marker: Marker, camera: Camera, density: Float, selected: Boolean, primary: Color, accent: Color, surface: Color, paint: Paint) {
    val at = camera.screen(marker.spot)
    if (at.x < -40 || at.y < -40 || at.x > size.width + 40 || at.y > size.height + 40) return
    val color = marker.kind.color(primary, accent)
    val r = marker.kind.radius * density * if (selected) 1.25f else 1f
    drawCircle(surface, r + 2f * density, at)
    drawCircle(color, r, at)
    if (selected) drawCircle(color, r + 5f * density, at, style = Stroke(2f * density))
    if (marker.label.isNotEmpty()) drawIntoCanvas { canvas ->
        paint.color = android.graphics.Color.WHITE
        paint.textSize = (if (marker.label.length > 2) 8.5f else 12f) * density * if (selected) 1.25f else 1f
        canvas.nativeCanvas.drawText(marker.label, at.x, at.y - (paint.ascent() + paint.descent()) / 2, paint)
    }
}
