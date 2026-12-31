package org.jellyfin.androidtv.betterfin.screensaver

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.atan2
import kotlin.math.hypot

data class SharkFinRouteBook(
	val canvasWidth: Float,
	val canvasHeight: Float,
	val playbackRate: Float,
	val narrowFloor: Float,
	val layouts: List<SharkFinRouteLayout>,
)

data class SharkFinRouteLayout(
	val id: Int,
	val name: String,
	val durationMs: Int,
	val sampleHz: Int,
	val slots: List<SharkFinRouteSlot>,
	val visits: List<SharkFinVisit>,
	val waypoints: List<SharkFinWaypoint>,
)

data class SharkFinRouteSlot(
	val index: Int,
	val x: Float,
	val y: Float,
	val fontSize: Float,
	val maxWidth: Float,
	val lines: Int,
	val target: Boolean,
	val highlightBox: List<Float>,
)

data class SharkFinWaypoint(
	val x: Float,
	val y: Float,
)

data class SharkFinVisit(
	val slot: Int,
	val orbitStartMs: Int,
	val orbitEndMs: Int,
	val brightenMs: Int,
	val dimMs: Int,
	val replaceMs: Int,
)

data class RoutePose(
	val x: Float,
	val y: Float,
	val heading: Float,
	val speed: Float,
	val vx: Float,
)

object SharkFinRoutes {
	const val ASSET_PATH = "betterfin/screensaver_routes.json"
	const val WIDTH_FLOOR = 0.55f

	private val json = Json { ignoreUnknownKeys = true }

	fun parse(raw: String): SharkFinRouteBook {
		val root = json.parseToJsonElement(raw).jsonObject
		val canvas = root.getValue("canvas").jsonObject
		val fin = root.getValue("fin").jsonObject
		val layouts = root.getValue("layouts").jsonArray.map { parseLayout(it.jsonObject) }
		require(layouts.isNotEmpty()) { "routes file has no layouts" }
		return SharkFinRouteBook(
			canvasWidth = canvas.getValue("width").jsonPrimitive.float,
			canvasHeight = canvas.getValue("height").jsonPrimitive.float,
			playbackRate = root["playbackRate"]?.jsonPrimitive?.float ?: 0.75f,
			narrowFloor = fin["narrowFloor"]?.jsonPrimitive?.float ?: WIDTH_FLOOR,
			layouts = layouts,
		)
	}

	fun durationMs(layout: SharkFinRouteLayout): Int {
		if (layout.durationMs > 0) return layout.durationMs
		return ((layout.waypoints.size * 1000f) / layout.sampleHz.coerceAtLeast(1)).toInt().coerceAtLeast(1)
	}

	fun poseAt(layout: SharkFinRouteLayout, timeMs: Float, scaleX: Float, scaleY: Float): RoutePose {
		val points = layout.waypoints
		val count = points.size
		val duration = durationMs(layout).toFloat()
		val wrapped = ((timeMs % duration) + duration) % duration
		val u = wrapped * layout.sampleHz / 1000f
		val index = kotlin.math.floor(u.toDouble()).toInt().mod(count)
		val f = u - kotlin.math.floor(u.toDouble()).toFloat()
		val p0 = points[(index - 1 + count) % count]
		val p1 = points[index]
		val p2 = points[(index + 1) % count]
		val p3 = points[(index + 2) % count]
		val x = catmull(p0.x, p1.x, p2.x, p3.x, f) * scaleX
		val y = catmull(p0.y, p1.y, p2.y, p3.y, f) * scaleY
		// Derivative is per waypoint step. sampleHz steps happen each second.
		val dx = catmullDerivative(p0.x, p1.x, p2.x, p3.x, f) * scaleX * layout.sampleHz
		val dy = catmullDerivative(p0.y, p1.y, p2.y, p3.y, f) * scaleY * layout.sampleHz
		val speed = hypot(dx, dy)
		val heading = if (speed < 0.001f) 0f else atan2(dy, dx)
		return RoutePose(x, y, heading, speed, dx)
	}

	fun visitAt(layout: SharkFinRouteLayout, timeMs: Float): SharkFinVisit? {
		val duration = durationMs(layout).toFloat()
		val t = ((timeMs % duration) + duration) % duration
		return layout.visits.firstOrNull { t >= it.brightenMs && t < it.dimMs }
	}

	fun highlightAmount(visit: SharkFinVisit, timeMs: Float, durationMs: Int): Float {
		val t = ((timeMs % durationMs) + durationMs) % durationMs
		if (t < visit.brightenMs || t >= visit.dimMs) return 0f
		val fade = 420f
		val rise = ((t - visit.brightenMs) / fade).coerceIn(0f, 1f)
		val fall = ((visit.dimMs - t) / fade).coerceIn(0f, 1f)
		return minOf(rise, fall)
	}

	fun widthScale(vx: Float, speed: Float, floor: Float = WIDTH_FLOOR): Float {
		if (speed < 0.001f) return floor
		return (floor + (1f - floor) * (kotlin.math.abs(vx) / speed)).coerceIn(floor, 1f)
	}

	fun mirrorTarget(vx: Float): Float {
		// Unmirrored art swims left. Mirror when horizontal travel is to the right.
		return if (vx > 0f) 1f else 0f
	}

	private fun parseLayout(obj: JsonObject): SharkFinRouteLayout {
		val slots = obj.getValue("slots").jsonArray.mapIndexed { index, element ->
			val slot = element.jsonObject
			SharkFinRouteSlot(
				index = index,
				x = slot.getValue("x").jsonPrimitive.float,
				y = slot.getValue("y").jsonPrimitive.float,
				fontSize = slot.getValue("fontSize").jsonPrimitive.float,
				maxWidth = slot.getValue("maxWidth").jsonPrimitive.float,
				lines = slot.getValue("lines").jsonPrimitive.int,
				target = slot.getValue("target").jsonPrimitive.int == 1,
				highlightBox = slot.getValue("highlight").jsonArray.map { it.jsonPrimitive.float },
			)
		}
		val visits = obj.getValue("visits").jsonArray.map { element ->
			val visit = element.jsonObject
			SharkFinVisit(
				slot = visit.getValue("slot").jsonPrimitive.int,
				orbitStartMs = visit.getValue("orbitStartMs").jsonPrimitive.int,
				orbitEndMs = visit.getValue("orbitEndMs").jsonPrimitive.int,
				brightenMs = visit.getValue("brightenMs").jsonPrimitive.int,
				dimMs = visit.getValue("dimMs").jsonPrimitive.int,
				replaceMs = visit.getValue("replaceMs").jsonPrimitive.int,
			)
		}
		val waypoints = obj.getValue("waypoints").jsonArray.map { element ->
			val pair = element.jsonArray
			SharkFinWaypoint(
				x = pair[0].jsonPrimitive.float,
				y = pair[1].jsonPrimitive.float,
			)
		}
		require(waypoints.size >= 4) { "layout needs at least 4 waypoints" }
		return SharkFinRouteLayout(
			id = obj.getValue("id").jsonPrimitive.int,
			name = obj.getValue("name").jsonPrimitive.content,
			durationMs = obj.getValue("durationMs").jsonPrimitive.int,
			sampleHz = obj.getValue("sampleHz").jsonPrimitive.int,
			slots = slots,
			visits = visits,
			waypoints = waypoints,
		)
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
