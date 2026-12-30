package org.jellyfin.androidtv.betterfin.screensaver

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Compact timed-route file shared by the TV clients.
 *
 * Coordinates are authored at [SharkFinRouteBook.refWidth] x [SharkFinRouteBook.refHeight].
 * Each layout is a closed loop of timed waypoints. A visit lights one slot from start until end.
 */
@Serializable
data class SharkFinRouteBook(
	val refWidth: Float = 1920f,
	val refHeight: Float = 1080f,
	val layouts: List<SharkFinRouteLayout>,
)

@Serializable
data class SharkFinRouteLayout(
	val slots: List<SharkFinRouteSlot>,
	val waypoints: List<SharkFinWaypoint>,
	val visits: List<SharkFinVisit>,
	val duration: Float = 0f,
)

@Serializable
data class SharkFinRouteSlot(
	val id: Int,
	val x: Float,
	val y: Float,
	val maxWidth: Float,
)

@Serializable
data class SharkFinWaypoint(
	val t: Float,
	val x: Float,
	val y: Float,
)

@Serializable
data class SharkFinVisit(
	val slot: Int,
	val start: Float,
	val end: Float,
)

data class RoutePose(
	val x: Float,
	val y: Float,
	val heading: Float,
	val speed: Float,
)

object SharkFinRoutes {
	const val ASSET_PATH = "betterfin/screensaver_routes.json"
	const val WIDTH_FLOOR = 0.55f

	private val json = Json {
		ignoreUnknownKeys = true
		isLenient = false
	}

	fun parse(raw: String): SharkFinRouteBook {
		val book = json.decodeFromString(SharkFinRouteBook.serializer(), raw)
		require(book.layouts.isNotEmpty()) { "routes file has no layouts" }
		book.layouts.forEach { layout ->
			require(layout.slots.isNotEmpty()) { "layout has no slots" }
			require(layout.waypoints.size >= 4) { "layout needs at least 4 waypoints" }
			require(layout.visits.isNotEmpty()) { "layout has no visits" }
		}
		return book
	}

	fun duration(layout: SharkFinRouteLayout): Float {
		if (layout.duration > 0f) return layout.duration
		return layout.waypoints.maxOf { it.t }.coerceAtLeast(0.001f)
	}

	fun poseAt(layout: SharkFinRouteLayout, time: Float, scaleX: Float, scaleY: Float): RoutePose {
		val duration = duration(layout)
		val t = ((time % duration) + duration) % duration
		val points = layout.waypoints
		val count = points.size
		var index = 0
		while (index < count - 1 && points[index + 1].t <= t) index += 1
		val start = points[index]
		val end = if (index == count - 1) points[0].copy(t = duration) else points[index + 1]
		val span = (end.t - start.t).coerceAtLeast(0.0001f)
		val u = ((t - start.t) / span).coerceIn(0f, 1f)
		val p0 = points[(index - 1 + count) % count]
		val p1 = start
		val p2 = points[(index + 1) % count]
		val p3 = points[(index + 2) % count]
		val x = catmull(p0.x, p1.x, p2.x, p3.x, u) * scaleX
		val y = catmull(p0.y, p1.y, p2.y, p3.y, u) * scaleY
		val dx = catmullDerivative(p0.x, p1.x, p2.x, p3.x, u) * scaleX / span
		val dy = catmullDerivative(p0.y, p1.y, p2.y, p3.y, u) * scaleY / span
		val speed = hypot(dx, dy)
		val heading = if (speed < 0.001f) 0f else atan2(dy, dx)
		return RoutePose(x, y, heading, speed)
	}

	fun visitAt(layout: SharkFinRouteLayout, time: Float): SharkFinVisit? {
		val duration = duration(layout)
		val t = ((time % duration) + duration) % duration
		return layout.visits.firstOrNull { t >= it.start && t < it.end }
	}

	fun highlightAmount(visit: SharkFinVisit, time: Float, duration: Float): Float {
		val t = ((time % duration) + duration) % duration
		if (t < visit.start || t >= visit.end) return 0f
		val fade = 0.45f
		val rise = ((t - visit.start) / fade).coerceIn(0f, 1f)
		val fall = ((visit.end - t) / fade).coerceIn(0f, 1f)
		return minOf(rise, fall)
	}

	fun widthScale(facing: Float): Float {
		return maxOf(WIDTH_FLOOR, kotlin.math.abs(facing))
	}

	fun mirrorTarget(heading: Float): Float {
		// Unmirrored art swims left. Mirror when the tangent points right.
		return if (kotlin.math.cos(heading) > 0f) 1f else 0f
	}

	private fun catmull(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
		val t2 = t * t
		val t3 = t2 * t
		return 0.5f * (
			(2f * p1) +
				(-p0 + p2) * t +
				(2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
				(-p0 + 3f * p1 - 3f * p2 + p3) * t3
			)
	}

	private fun catmullDerivative(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
		val t2 = t * t
		return 0.5f * (
			(-p0 + p2) +
				2f * (2f * p0 - 5f * p1 + 4f * p2 - p3) * t +
				3f * (-p0 + 3f * p1 - 3f * p2 + p3) * t2
			)
	}
}
