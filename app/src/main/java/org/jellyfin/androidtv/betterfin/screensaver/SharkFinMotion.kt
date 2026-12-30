package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.hypot
import kotlin.random.Random

data class FinPoint(val x: Float, val y: Float)

data class TitleSlot(
	val id: Int,
	val text: String,
	val x: Float,
	val y: Float,
	val width: Float,
	val height: Float,
)

object SharkFinMotion {
	const val SAFE_FRACTION = 0.05f
	const val REGION_COLUMNS = 4
	const val REGION_ROWS = 3

	fun safeInset(size: Float): Float = size * SAFE_FRACTION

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

	fun shuffledRegions(random: Random = Random.Default): List<Int> =
		(0 until REGION_COLUMNS * REGION_ROWS).shuffled(random)

	fun overlaps(a: TitleSlot, b: TitleSlot, gap: Float): Boolean {
		val separated = a.x + a.width + gap <= b.x ||
			b.x + b.width + gap <= a.x ||
			a.y + a.height + gap <= b.y ||
			b.y + b.height + gap <= a.y
		return !separated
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
	): TitleSlot {
		val left = safeInset(screenWidth)
		val top = safeInset(screenHeight)
		val maxX = (screenWidth - left - width).coerceAtLeast(left)
		val maxY = (screenHeight - top - height).coerceAtLeast(top)
		if (preferred != null) {
			val candidate = TitleSlot(
				id = id,
				text = text,
				x = (preferred.x - width / 2f).coerceIn(left, maxX),
				y = (preferred.y - height / 2f).coerceIn(top, maxY),
				width = width,
				height = height,
			)
			if (occupied.none { overlaps(candidate, it, gap = 12f) }) return candidate
		}
		repeat(40) {
			val candidate = TitleSlot(
				id = id,
				text = text,
				x = left + random.nextFloat() * (maxX - left),
				y = top + random.nextFloat() * (maxY - top),
				width = width,
				height = height,
			)
			if (occupied.none { overlaps(candidate, it, gap = 12f) }) return candidate
		}
		return TitleSlot(id, text, left, top, width, height)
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
