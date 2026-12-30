package de.weyer_eifel.app.data

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Lage in Metern um die Ortsmitte (x nach Osten, y nach Norden), wie in der mitgelieferten Karte. */
data class Spot(val x: Float, val y: Float) {
    fun distance(other: Spot): Float = hypot(x - other.x, y - other.y)
}

/** Rechnet GPS-Lagen in Kartenmeter um; für das Dorf genügt die ebene Näherung. */
class Projection(val lat0: Double, val lon0: Double) {
    private val kx = 111_320.0 * cos(Math.toRadians(lat0))
    private val ky = 110_574.0

    fun spot(lat: Double, lon: Double) = Spot(((lon - lon0) * kx).toFloat(), ((lat - lat0) * ky).toFloat())
    fun lat(spot: Spot): Double = lat0 + spot.y / ky
    fun lon(spot: Spot): Double = lon0 + spot.x / kx
}

object Distance {
    /** „120 m“, „1,4 km“ */
    fun text(meters: Float): String = if (meters < 950) "${(meters / 10).roundToInt() * 10} m" else "%.1f km".format(java.util.Locale.GERMANY, meters / 1000)
}
