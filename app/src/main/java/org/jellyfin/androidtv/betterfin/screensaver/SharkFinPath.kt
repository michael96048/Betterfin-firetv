package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class RouteQuery(
	val start: FinPoint,
	val startHeading: Float,
	val end: FinPoint,
	val endHeading: Float,
	val titles: List<TitleSlot>,
	val ignoreId: Int,
	val finWidth: Float,
	val finHeight: Float,
	val margin: Float,
	val screenWidth: Float,
	val screenHeight: Float,
)

data class KeepOut(
	val left: Float,
	val top: Float,
	val right: Float,
	val bottom: Float,
)

object SharkFinPath {
	const val SPEED = 150f
	const val MIN_TURN_RADIUS = 96f
	const val LOOKAHEAD = 168f

	fun headingTo(from: FinPoint, to: FinPoint): Float {
		return atan2(to.y - from.y, to.x - from.x)
	}

	fun wrapAngle(angle: Float): Float {
		var wrapped = angle
		while (wrapped > Math.PI) wrapped -= (Math.PI * 2.0).toFloat()
		while (wrapped < -Math.PI) wrapped += (Math.PI * 2.0).toFloat()
		return wrapped
	}

	fun signedDelta(from: Float, to: Float): Float = wrapAngle(to - from)

	fun turnToward(current: Float, desired: Float, maxStep: Float): Float {
		return current + signedDelta(current, desired).coerceIn(-maxStep, maxStep)
	}

	fun facingForHeading(heading: Float): Float {
		// Unmirrored art swims left. Mirror when the heading points right.
		return -cos(heading)
	}

	fun hitsTitle(
		point: FinPoint,
		finWidth: Float,
		finHeight: Float,
		title: TitleSlot,
		margin: Float,
		ignoreAlpha: Boolean = false,
	): Boolean {
		if (!ignoreAlpha && title.alpha < 0.35f) return false
		val fin = SharkFinMotion.finBounds(point, finWidth, finHeight)
		return SharkFinMotion.rectsOverlap(
			fin.left,
			fin.top,
			fin.right,
			fin.bottom,
			title.x - margin,
			title.y - margin,
			title.x + title.width + margin,
			title.y + title.height + margin,
		)
	}

	fun poseClear(
		point: FinPoint,
		titles: List<TitleSlot>,
		ignoreId: Int,
		finWidth: Float,
		finHeight: Float,
		margin: Float,
	): Boolean {
		return titles.none { title ->
			title.id != ignoreId && hitsTitle(point, finWidth, finHeight, title, margin)
		}
	}

	fun keepOut(title: TitleSlot, finWidth: Float, finHeight: Float, margin: Float): KeepOut {
		return KeepOut(
			left = title.x - finWidth / 2f - margin,
			top = title.y - finHeight * 0.42f - margin,
			right = title.x + title.width + finWidth / 2f + margin,
			bottom = title.y + title.height + finHeight * SharkFinLook.FIN_ANCHOR + margin,
		)
	}

	fun planRoute(query: RouteQuery): List<FinPoint>? {
		val obstacles = obstaclesFor(query)
		val start = clampToWater(query.start, query)
		val end = clampToWater(query.end, query)
		val direct = sampleApproach(start, query.startHeading, end, query.endHeading, 28)
		if (pathClear(direct, obstacles, query)) return direct

		val nodes = graphNodes(start, end, obstacles, query)
		val waypoints = shortestPath(nodes, obstacles, query) ?: return null
		val smoothed = densify(waypoints, query)
		return smoothed.takeIf { pathClear(it, obstacles, query) }
	}

	fun routeClear(points: List<FinPoint>, query: RouteQuery): Boolean {
		return pathClear(points, obstaclesFor(query), query)
	}

	fun lookahead(path: List<FinPoint>, index: Int, from: FinPoint, distance: Float): Pair<FinPoint, Int> {
		if (path.isEmpty()) return from to 0
		var cursor = index.coerceIn(0, path.lastIndex)
		while (cursor < path.lastIndex && distance(from, path[cursor]) < 18f) cursor += 1
		var traveled = 0f
		var probe = cursor
		var previous = path[probe]
		while (probe < path.lastIndex && traveled < distance) {
			val next = path[probe + 1]
			traveled += distance(previous, next)
			previous = next
			probe += 1
		}
		return path[probe] to cursor
	}

	fun orbitClear(
		center: FinPoint,
		radiusX: Float,
		back: Float,
		front: Float,
		titles: List<TitleSlot>,
		ignoreId: Int,
		finWidth: Float,
		finHeight: Float,
		margin: Float,
		screenWidth: Float,
		screenHeight: Float,
	): Boolean {
		for (step in 0 until 24) {
			val raw = SharkFinMotion.orbitPoint(center, step * 15f, screenWidth, screenHeight, radiusX, back, front)
			val point = SharkFinMotion.clampFin(raw.x, raw.y, finWidth, finHeight, screenWidth, screenHeight)
			if (!poseClear(point, titles, ignoreId, finWidth, finHeight, margin)) return false
		}
		return true
	}

	fun angleDelta(from: Float, to: Float): Float = abs(signedDelta(from, to))

	fun distance(a: FinPoint, b: FinPoint): Float = hypot(b.x - a.x, b.y - a.y)

	fun sampleApproach(
		start: FinPoint,
		startHeading: Float,
		end: FinPoint,
		endHeading: Float,
		count: Int,
	): List<FinPoint> {
		val startDir = FinPoint(cos(startHeading), sin(startHeading))
		val endDir = FinPoint(cos(endHeading), sin(endHeading))
		val controls = SharkFinMotion.approachControls(start, end, startDir, endDir)
		return List(count) { index ->
			val t = index / (count - 1).coerceAtLeast(1).toFloat()
			SharkFinMotion.cubic(start, controls.first, controls.second, end, t)
		}
	}

	private fun obstaclesFor(query: RouteQuery): List<KeepOut> {
		return query.titles.mapNotNull { title ->
			if (title.id == query.ignoreId || title.alpha < 0.2f) null
			else keepOut(title, query.finWidth, query.finHeight, query.margin)
		}
	}

	private fun pathClear(points: List<FinPoint>, obstacles: List<KeepOut>, query: RouteQuery): Boolean {
		if (points.any { point -> obstacles.any { contains(it, point) } }) return false
		for (index in 0 until points.lastIndex) {
			if (obstacles.any { segmentHits(points[index], points[index + 1], it) }) return false
		}
		return points.all { inWater(it, query) }
	}

	private fun graphNodes(
		start: FinPoint,
		end: FinPoint,
		obstacles: List<KeepOut>,
		query: RouteQuery,
	): List<FinPoint> {
		val nodes = ArrayList<FinPoint>(2 + obstacles.size * 4)
		nodes += start
		nodes += end
		val pad = 10f
		for (box in obstacles) {
			val corners = listOf(
				FinPoint(box.left - pad, box.top - pad),
				FinPoint(box.right + pad, box.top - pad),
				FinPoint(box.left - pad, box.bottom + pad),
				FinPoint(box.right + pad, box.bottom + pad),
			)
			for (corner in corners) {
				val placed = clampToWater(corner, query)
				if (obstacles.none { contains(it, placed) } && nodes.none { distance(it, placed) < 8f }) {
					nodes += placed
				}
			}
		}
		return nodes
	}

	private fun shortestPath(
		nodes: List<FinPoint>,
		obstacles: List<KeepOut>,
		query: RouteQuery,
	): List<FinPoint>? {
		val count = nodes.size
		val dist = FloatArray(count) { Float.POSITIVE_INFINITY }
		val prev = IntArray(count) { -1 }
		val used = BooleanArray(count)
		dist[0] = 0f
		repeat(count) {
			var best = -1
			var bestDist = Float.POSITIVE_INFINITY
			for (i in 0 until count) {
				if (!used[i] && dist[i] < bestDist) {
					best = i
					bestDist = dist[i]
				}
			}
			if (best < 0 || best == 1) return@repeat
			used[best] = true
			for (next in 0 until count) {
				if (used[next] || next == best) continue
				if (!edgeClear(nodes[best], nodes[next], obstacles, query)) continue
				val candidate = dist[best] + distance(nodes[best], nodes[next])
				if (candidate < dist[next]) {
					dist[next] = candidate
					prev[next] = best
				}
			}
		}
		if (!dist[1].isFinite()) return null
		val path = ArrayList<FinPoint>()
		var cursor = 1
		while (cursor >= 0) {
			path += nodes[cursor]
			cursor = prev[cursor]
		}
		path.reverse()
		return path
	}

	private fun densify(waypoints: List<FinPoint>, query: RouteQuery): List<FinPoint> {
		if (waypoints.size < 2) return waypoints
		val points = ArrayList<FinPoint>()
		points += waypoints.first()
		for (index in 0 until waypoints.lastIndex) {
			val from = waypoints[index]
			val to = waypoints[index + 1]
			val heading = if (index == 0) query.startHeading else headingTo(from, to)
			val endHeading = if (index == waypoints.lastIndex - 1) query.endHeading else headingTo(from, to)
			val samples = sampleApproach(from, heading, to, endHeading, 12)
			for (sampleIndex in 1 until samples.size) {
				points += clampToWater(samples[sampleIndex], query)
			}
		}
		return points
	}

	private fun edgeClear(
		from: FinPoint,
		to: FinPoint,
		obstacles: List<KeepOut>,
		query: RouteQuery,
	): Boolean {
		if (!inWater(from, query) || !inWater(to, query)) return false
		return obstacles.none { segmentHits(from, to, it) }
	}

	private fun segmentHits(from: FinPoint, to: FinPoint, box: KeepOut): Boolean {
		if (contains(box, from) || contains(box, to)) return true
		val dx = to.x - from.x
		val dy = to.y - from.y
		var t0 = 0f
		var t1 = 1f
		val checks = arrayOf(
			-dx to from.x - box.left,
			dx to box.right - from.x,
			-dy to from.y - box.top,
			dy to box.bottom - from.y,
		)
		for ((p, q) in checks) {
			if (abs(p) < 0.0001f) {
				if (q < 0f) return false
			} else {
				val t = q / p
				if (p < 0f) {
					if (t > t1) return false
					if (t > t0) t0 = t
				} else {
					if (t < t0) return false
					if (t < t1) t1 = t
				}
			}
		}
		return t0 <= t1
	}

	private fun contains(box: KeepOut, point: FinPoint): Boolean {
		return point.x > box.left && point.x < box.right && point.y > box.top && point.y < box.bottom
	}

	private fun clampToWater(point: FinPoint, query: RouteQuery): FinPoint {
		return SharkFinMotion.clampFin(
			point.x,
			point.y,
			query.finWidth,
			query.finHeight,
			query.screenWidth,
			query.screenHeight,
		)
	}

	private fun inWater(point: FinPoint, query: RouteQuery): Boolean {
		val clamped = clampToWater(point, query)
		return abs(clamped.x - point.x) < 1.5f && abs(clamped.y - point.y) < 1.5f
	}

	fun nearerSide(heading: Float, leftClear: Boolean, rightClear: Boolean): Float {
		val turn = 0.7f
		return when {
			leftClear && !rightClear -> wrapAngle(heading - turn)
			rightClear && !leftClear -> wrapAngle(heading + turn)
			leftClear -> wrapAngle(heading - turn)
			else -> wrapAngle(heading + turn)
		}
	}

	fun offset(point: FinPoint, heading: Float, distance: Float): FinPoint {
		return FinPoint(point.x + cos(heading) * distance, point.y + sin(heading) * distance)
	}

	fun sideClear(
		from: FinPoint,
		heading: Float,
		titles: List<TitleSlot>,
		ignoreId: Int,
		finWidth: Float,
		finHeight: Float,
		margin: Float,
	): Boolean {
		val probe = offset(from, heading, max(finWidth, finHeight) * 0.7f)
		return poseClear(probe, titles, ignoreId, finWidth, finHeight, margin)
	}

	fun maxTurnStep(speed: Float, radius: Float, dt: Float): Float {
		return (speed / radius.coerceAtLeast(1f)) * dt
	}

	fun insideKeepOut(point: FinPoint, box: KeepOut): Boolean = contains(box, point)

	fun union(a: KeepOut, b: KeepOut): KeepOut {
		return KeepOut(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom))
	}
}
