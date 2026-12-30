package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class FinPoint(val x: Float, val y: Float)

data class TitleSlot(
	val id: Int,
	val text: String,
	val x: Float,
	val y: Float,
	val width: Float,
	val height: Float,
	val source: String = text,
)

data class FinBounds(
	val left: Float,
	val top: Float,
	val right: Float,
	val bottom: Float,
)

object SharkFinMotion {
	const val SAFE_FRACTION = 0.05f
	const val REGION_COLUMNS = 4
	const val REGION_ROWS = 3
	const val TITLE_GAP = 16f
	const val GRID_COLUMNS = 4
	const val GRID_ROWS = 4

	fun safeInset(size: Float): Float = size * SAFE_FRACTION

	fun maxTitleWidth(screenWidth: Float): Float {
		val usable = screenWidth - safeInset(screenWidth) * 2f
		return (usable / GRID_COLUMNS) - TITLE_GAP
	}

	fun centripetalCatmullRom(p0: FinPoint, p1: FinPoint, p2: FinPoint, p3: FinPoint, t: Float): FinPoint {
		val t0 = 0f
		val t1 = t0 + knot(p0, p1)
		val t2 = t1 + knot(p1, p2)
		val t3 = t2 + knot(p2, p3)
		val span = (t2 - t1).coerceAtLeast(0.0001f)
		val u = t1 + span * t.coerceIn(0f, 1f)
		val a1 = blend(p0, p1, t0, t1, u)
		val a2 = blend(p1, p2, t1, t2, u)
		val a3 = blend(p2, p3, t2, t3, u)
		val b1 = blend(a1, a2, t0, t2, u)
		val b2 = blend(a2, a3, t1, t3, u)
		return blend(b1, b2, t1, t2, u)
	}

	fun regionCenters(width: Float, height: Float): List<FinPoint> {
		val left = safeInset(width)
		val top = safeInset(height)
		val usableW = width - left * 2f
		val usableH = height - top * 2f
		val centers = ArrayList<FinPoint>(REGION_COLUMNS * REGION_ROWS)
		for (row in 0 until REGION_ROWS) {
			for (column in 0 until REGION_COLUMNS) {
				val x = left + usableW * (column + 0.5f) / REGION_COLUMNS
				val y = top + usableH * (row + 0.5f) / REGION_ROWS
				centers += FinPoint(x, y)
			}
		}
		return centers
	}

	fun regionIndex(point: FinPoint, width: Float, height: Float): Int {
		val left = safeInset(width)
		val top = safeInset(height)
		val usableW = (width - left * 2f).coerceAtLeast(1f)
		val usableH = (height - top * 2f).coerceAtLeast(1f)
		val column = (((point.x - left) / usableW) * REGION_COLUMNS).toInt().coerceIn(0, REGION_COLUMNS - 1)
		val row = (((point.y - top) / usableH) * REGION_ROWS).toInt().coerceIn(0, REGION_ROWS - 1)
		return row * REGION_COLUMNS + column
	}

	fun shuffledRegions(random: Random = Random.Default): List<Int> =
		(0 until REGION_COLUMNS * REGION_ROWS).shuffled(random)

	fun overlaps(a: TitleSlot, b: TitleSlot, gap: Float = TITLE_GAP): Boolean {
		val separated = a.x + a.width + gap <= b.x ||
			b.x + b.width + gap <= a.x ||
			a.y + a.height + gap <= b.y ||
			b.y + b.height + gap <= a.y
		return !separated
	}

	fun insideSafeArea(slot: TitleSlot, screenWidth: Float, screenHeight: Float): Boolean {
		val left = safeInset(screenWidth)
		val top = safeInset(screenHeight)
		return slot.x >= left &&
			slot.y >= top &&
			slot.x + slot.width <= screenWidth - left &&
			slot.y + slot.height <= screenHeight - top
	}

	fun tiltDegrees(dx: Float, dy: Float): Float {
		if (dx == 0f && dy == 0f) return 0f
		val slope = Math.toDegrees(atan2(dy.toDouble(), abs(dx).toDouble())).toFloat().coerceIn(-16f, 16f)
		return if (dx < 0f) -slope else slope
	}

	fun rotatedHalfExtents(finWidth: Float, finHeight: Float, tiltDegrees: Float): Pair<Float, Float> {
		val radians = Math.toRadians(tiltDegrees.toDouble())
		val cosine = abs(cos(radians)).toFloat()
		val sine = abs(sin(radians)).toFloat()
		val halfWidth = (finWidth * cosine + finHeight * sine) / 2f
		val halfHeight = (finWidth * sine + finHeight * cosine) / 2f
		return halfWidth to halfHeight
	}

	fun clampFinCenter(
		x: Float,
		y: Float,
		finWidth: Float,
		finHeight: Float,
		screenWidth: Float,
		screenHeight: Float,
		tiltDegrees: Float = 0f,
	): FinPoint {
		val (halfWidth, halfHeight) = rotatedHalfExtents(finWidth, finHeight, tiltDegrees)
		val left = safeInset(screenWidth) + halfWidth
		val top = safeInset(screenHeight) + halfHeight
		val right = screenWidth - safeInset(screenWidth) - halfWidth
		val bottom = screenHeight - safeInset(screenHeight) - halfHeight
		return FinPoint(
			x = x.coerceIn(left.coerceAtMost(right), right.coerceAtLeast(left)),
			y = y.coerceIn(top.coerceAtMost(bottom), bottom.coerceAtLeast(top)),
		)
	}

	fun finBounds(center: FinPoint, finWidth: Float, finHeight: Float, tiltDegrees: Float = 0f): FinBounds {
		val (halfWidth, halfHeight) = rotatedHalfExtents(finWidth, finHeight, tiltDegrees)
		return FinBounds(
			left = center.x - halfWidth,
			top = center.y - halfHeight,
			right = center.x + halfWidth,
			bottom = center.y + halfHeight,
		)
	}

	fun finFullyVisible(
		center: FinPoint,
		finWidth: Float,
		finHeight: Float,
		screenWidth: Float,
		screenHeight: Float,
		tiltDegrees: Float = 0f,
	): Boolean {
		val bounds = finBounds(center, finWidth, finHeight, tiltDegrees)
		val left = safeInset(screenWidth)
		val top = safeInset(screenHeight)
		return bounds.left >= left - 0.5f &&
			bounds.top >= top - 0.5f &&
			bounds.right <= screenWidth - left + 0.5f &&
			bounds.bottom <= screenHeight - top + 0.5f
	}

	fun ellipsize(text: String, maxWidth: Float, measureWidth: (String) -> Float): String {
		if (measureWidth(text) <= maxWidth) return text
		var candidate = text
		while (candidate.length > 1) {
			candidate = candidate.dropLast(1).trimEnd()
			val fitted = "$candidate…"
			if (measureWidth(fitted) <= maxWidth) return fitted
		}
		return "…"
	}

	fun placeTitle(
		id: Int,
		text: String,
		width: Float,
		height: Float,
		screenWidth: Float,
		screenHeight: Float,
		occupied: List<TitleSlot>,
		preferred: FinPoint?,
		random: Random,
	): TitleSlot? {
		val cells = gridCells(screenWidth, screenHeight).shuffled(random).toMutableList()
		if (preferred != null) {
			cells.sortBy { cell ->
				val dx = cell.x - preferred.x
				val dy = cell.y - preferred.y
				dx * dx + dy * dy
			}
		}
		for (cell in cells) {
			val slot = slotInCell(id, text, width, height, cell, screenWidth, screenHeight) ?: continue
			if (occupied.none { overlaps(slot, it) }) return slot
		}
		return null
	}

	private fun gridCells(screenWidth: Float, screenHeight: Float): List<FinPoint> {
		val left = safeInset(screenWidth)
		val top = safeInset(screenHeight)
		val usableW = screenWidth - left * 2f
		val usableH = screenHeight - top * 2f
		val cells = ArrayList<FinPoint>(GRID_COLUMNS * GRID_ROWS)
		for (row in 0 until GRID_ROWS) {
			for (column in 0 until GRID_COLUMNS) {
				cells += FinPoint(
					x = left + usableW * (column + 0.5f) / GRID_COLUMNS,
					y = top + usableH * (row + 0.5f) / GRID_ROWS,
				)
			}
		}
		return cells
	}

	private fun slotInCell(
		id: Int,
		text: String,
		width: Float,
		height: Float,
		cell: FinPoint,
		screenWidth: Float,
		screenHeight: Float,
	): TitleSlot? {
		val left = safeInset(screenWidth)
		val top = safeInset(screenHeight)
		val maxX = screenWidth - left - width
		val maxY = screenHeight - top - height
		if (maxX < left || maxY < top) return null
		val slot = TitleSlot(
			id = id,
			text = text,
			x = (cell.x - width / 2f).coerceIn(left, maxX),
			y = (cell.y - height / 2f).coerceIn(top, maxY),
			width = width,
			height = height,
		)
		return slot.takeIf { insideSafeArea(it, screenWidth, screenHeight) }
	}

	private fun knot(a: FinPoint, b: FinPoint): Float {
		val distance = hypot(b.x - a.x, b.y - a.y)
		return kotlin.math.sqrt(distance).coerceAtLeast(0.0001f)
	}

	private fun blend(a: FinPoint, b: FinPoint, ta: Float, tb: Float, t: Float): FinPoint {
		val span = (tb - ta).coerceAtLeast(0.0001f)
		val mix = ((t - ta) / span).coerceIn(0f, 1f)
		return FinPoint(a.x + (b.x - a.x) * mix, a.y + (b.y - a.y) * mix)
	}
}
