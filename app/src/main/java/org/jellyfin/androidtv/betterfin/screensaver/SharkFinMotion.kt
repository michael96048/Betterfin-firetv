package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class FinPoint(val x: Float, val y: Float)

data class TitleSlot(
	val id: Int,
	val text: String,
	val source: String,
	val baseX: Float,
	val baseY: Float,
	val x: Float,
	val y: Float,
	val width: Float,
	val height: Float,
	val fontSize: Float,
	val opacity: Float,
	val alpha: Float,
	val highlight: Float,
	val anchorIndex: Int,
	val maxHighlightScale: Float = 99f,
)

data class FinBounds(
	val left: Float,
	val top: Float,
	val right: Float,
	val bottom: Float,
)

data class TitleLayout(
	val text: String,
	val width: Float,
	val height: Float,
)

object SharkFinMotion {
	const val SAFE_FRACTION = 0.05f
	const val REGION_COLUMNS = 4
	const val REGION_ROWS = 3
	const val TITLE_GAP = 44f
	const val DRIFT_PAD_X = 34f
	const val DRIFT_PAD_Y = 22f

	fun safeInset(size: Float): Float = size * SAFE_FRACTION

	fun maxTitleWidth(screenWidth: Float): Float = screenWidth * 0.42f

	fun wrapTitle(
		text: String,
		maxWidth: Float,
		lineHeight: Float,
		measureWidth: (String) -> Float,
	): TitleLayout? {
		val trimmed = text.trim()
		if (trimmed.isEmpty()) return null
		if (measureWidth(trimmed) <= maxWidth) {
			return TitleLayout(trimmed, measureWidth(trimmed), lineHeight)
		}
		val words = trimmed.split(Regex("\\s+"))
		if (words.size < 2) return null
		var best: TitleLayout? = null
		for (split in 1 until words.size) {
			val first = words.take(split).joinToString(" ")
			val second = words.drop(split).joinToString(" ")
			val width = maxOf(measureWidth(first), measureWidth(second))
			if (width <= maxWidth) {
				val layout = TitleLayout("$first\n$second", width, lineHeight * 2f)
				if (best == null || width < best.width) best = layout
			}
		}
		return best
	}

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

	fun waterTop(screenHeight: Float, finHeight: Float): Float {
		val horizon = SharkFinLook.horizonY(screenHeight)
		return maxOf(safeInset(screenHeight), horizon) + finHeight * SharkFinLook.FIN_ANCHOR
	}

	fun clampFin(
		x: Float,
		y: Float,
		finWidth: Float,
		finHeight: Float,
		screenWidth: Float,
		screenHeight: Float,
	): FinPoint {
		val halfWidth = finWidth / 2f
		val left = safeInset(screenWidth) + halfWidth
		val right = screenWidth - safeInset(screenWidth) - halfWidth
		val top = waterTop(screenHeight, finHeight)
		val bottom = screenHeight - safeInset(screenHeight) - finHeight * 0.42f
		return FinPoint(
			x = x.coerceIn(left.coerceAtMost(right), right.coerceAtLeast(left)),
			y = y.coerceIn(top.coerceAtMost(bottom), bottom.coerceAtLeast(top)),
		)
	}

	fun finBounds(center: FinPoint, finWidth: Float, finHeight: Float): FinBounds {
		val top = center.y - finHeight * SharkFinLook.FIN_ANCHOR
		return FinBounds(
			left = center.x - finWidth / 2f,
			top = top,
			right = center.x + finWidth / 2f,
			bottom = center.y + finHeight * (1f - SharkFinLook.FIN_ANCHOR),
		)
	}

	fun finInsideWater(
		center: FinPoint,
		finWidth: Float,
		finHeight: Float,
		screenWidth: Float,
		screenHeight: Float,
	): Boolean {
		val bounds = finBounds(center, finWidth, finHeight)
		val left = safeInset(screenWidth)
		val top = safeInset(screenHeight)
		val horizon = SharkFinLook.horizonY(screenHeight)
		return bounds.left >= left - 0.5f &&
			bounds.top >= maxOf(top, horizon) - 0.5f &&
			bounds.right <= screenWidth - left + 0.5f &&
			bounds.bottom <= screenHeight - top + 0.5f
	}

	fun regionCenters(width: Float, height: Float): List<FinPoint> {
		val left = safeInset(width)
		val top = maxOf(safeInset(height), SharkFinLook.horizonY(height) + height * 0.08f)
		val usableW = width - left * 2f
		val usableH = height - safeInset(height) - top
		val centers = ArrayList<FinPoint>(REGION_COLUMNS * REGION_ROWS)
		for (row in 0 until REGION_ROWS) {
			for (column in 0 until REGION_COLUMNS) {
				centers += FinPoint(
					x = left + usableW * (column + 0.5f) / REGION_COLUMNS,
					y = top + usableH * (row + 0.5f) / REGION_ROWS,
				)
			}
		}
		return centers
	}

	fun regionIndex(point: FinPoint, width: Float, height: Float): Int {
		val left = safeInset(width)
		val top = maxOf(safeInset(height), SharkFinLook.horizonY(height) + height * 0.08f)
		val usableW = (width - left * 2f).coerceAtLeast(1f)
		val usableH = (height - safeInset(height) - top).coerceAtLeast(1f)
		val column = (((point.x - left) / usableW) * REGION_COLUMNS).toInt().coerceIn(0, REGION_COLUMNS - 1)
		val row = (((point.y - top) / usableH) * REGION_ROWS).toInt().coerceIn(0, REGION_ROWS - 1)
		return row * REGION_COLUMNS + column
	}

	fun shuffledRegions(random: Random = Random.Default): List<Int> =
		(0 until REGION_COLUMNS * REGION_ROWS).shuffled(random)

	fun orbitPoint(
		center: FinPoint,
		degrees: Float,
		screenWidth: Float,
		screenHeight: Float,
		radiusX: Float = 315f * SharkFinLook.scaleX(screenWidth),
		back: Float = 55f * SharkFinLook.scaleY(screenHeight),
		front: Float = 158f * SharkFinLook.scaleY(screenHeight),
	): FinPoint {
		val angle = Math.toRadians(degrees.toDouble())
		val sx = signedPower(cos(angle).toFloat())
		val sy = signedPower(sin(angle).toFloat())
		return FinPoint(
			x = center.x + radiusX * sx,
			y = center.y + (front - back) / 2f + (front + back) / 2f * sy,
		)
	}

	fun orbitRadii(
		titleWidth: Float,
		titleHeight: Float,
		finWidth: Float,
		finHeight: Float,
		screenWidth: Float,
		screenHeight: Float,
	): Triple<Float, Float, Float> {
		val scaleX = SharkFinLook.scaleX(screenWidth)
		val scaleY = SharkFinLook.scaleY(screenHeight)
		val caption = 48f * scaleY
		val gap = SharkFinLook.FIN_TITLE_GAP * scaleY
		val radiusX = maxOf(315f * scaleX, titleWidth / 2f + finWidth / 2f + 52f * scaleX)
		val back = maxOf(55f * scaleY, titleHeight / 2f + caption + gap + finHeight * 0.42f + gap)
		val front = maxOf(
			158f * scaleY,
			titleHeight / 2f + finHeight * SharkFinLook.FIN_ANCHOR + SharkFinLook.FIN_TITLE_GAP * scaleY + 16f * scaleY,
		)
		return Triple(radiusX, back, front)
	}

	fun rectsOverlap(
		aLeft: Float,
		aTop: Float,
		aRight: Float,
		aBottom: Float,
		bLeft: Float,
		bTop: Float,
		bRight: Float,
		bBottom: Float,
	): Boolean {
		return aLeft < bRight && aRight > bLeft && aTop < bBottom && aBottom > bTop
	}

	fun cubic(p0: FinPoint, p1: FinPoint, p2: FinPoint, p3: FinPoint, t: Float): FinPoint {
		val u = t.coerceIn(0f, 1f)
		val o = 1f - u
		return FinPoint(
			x = o * o * o * p0.x + 3f * o * o * u * p1.x + 3f * o * u * u * p2.x + u * u * u * p3.x,
			y = o * o * o * p0.y + 3f * o * o * u * p1.y + 3f * o * u * u * p2.y + u * u * u * p3.y,
		)
	}

	fun approachControls(start: FinPoint, end: FinPoint, startDir: FinPoint, endDir: FinPoint): Pair<FinPoint, FinPoint> {
		val distance = hypot(end.x - start.x, end.y - start.y).coerceAtLeast(80f)
		val handle = distance * 0.45f
		return FinPoint(start.x + startDir.x * handle, start.y + startDir.y * handle) to
			FinPoint(end.x - endDir.x * handle, end.y - endDir.y * handle)
	}

	fun placeTitle(
		id: Int,
		layout: TitleLayout,
		source: String,
		fontSize: Float,
		screenWidth: Float,
		screenHeight: Float,
		occupied: List<TitleSlot>,
		preferred: FinPoint?,
		usedAnchors: Set<Int>,
		random: Random,
		alpha: Float = 1f,
	): TitleSlot? {
		val order = SharkFinLook.anchors.indices.shuffled(random).toMutableList()
		if (preferred != null) {
			order.sortBy { index ->
				val anchor = scaledAnchor(index, screenWidth, screenHeight)
				val dx = anchor.x - preferred.x
				val dy = anchor.y - preferred.y
				dx * dx + dy * dy
			}
		}
		val unused = order.filter { it !in usedAnchors } + order.filter { it in usedAnchors }
		for (index in unused) {
			val slot = slotAtAnchor(
				id = id,
				layout = layout,
				source = source,
				fontSize = fontSizeForAnchor(index, screenHeight),
				anchorIndex = index,
				screenWidth = screenWidth,
				screenHeight = screenHeight,
				random = random,
				alpha = alpha,
			) ?: continue
			if (occupied.none { overlaps(slot, it, TITLE_GAP + DRIFT_PAD_X) }) return slot
		}
		return null
	}

	fun moved(slot: TitleSlot, time: Float, screenWidth: Float, screenHeight: Float): TitleSlot {
		val (dx, dy) = SharkFinLook.titleOffset(slot.anchorIndex, time, screenWidth, screenHeight)
		return slot.copy(x = slot.baseX + dx, y = slot.baseY + dy)
	}

	private fun fontSizeForAnchor(index: Int, screenHeight: Float): Float {
		val y = SharkFinLook.anchors[index].second * SharkFinLook.scaleY(screenHeight)
		return SharkFinLook.titleSize(y, screenHeight)
	}

	private fun scaledAnchor(index: Int, screenWidth: Float, screenHeight: Float): FinPoint {
		val (x, y) = SharkFinLook.anchors[index]
		return FinPoint(x * SharkFinLook.scaleX(screenWidth), y * SharkFinLook.scaleY(screenHeight))
	}

	private fun slotAtAnchor(
		id: Int,
		layout: TitleLayout,
		source: String,
		fontSize: Float,
		anchorIndex: Int,
		screenWidth: Float,
		screenHeight: Float,
		random: Random,
		alpha: Float,
	): TitleSlot? {
		val anchor = scaledAnchor(anchorIndex, screenWidth, screenHeight)
		val jitterX = (random.nextFloat() - 0.5f) * 28f * SharkFinLook.scaleX(screenWidth)
		val jitterY = (random.nextFloat() - 0.5f) * 16f * SharkFinLook.scaleY(screenHeight)
		val left = safeInset(screenWidth) + DRIFT_PAD_X * SharkFinLook.scaleX(screenWidth)
		val top = maxOf(
			safeInset(screenHeight),
			SharkFinLook.horizonY(screenHeight) + 18f * SharkFinLook.scaleY(screenHeight),
		) + DRIFT_PAD_Y * SharkFinLook.scaleY(screenHeight)
		val maxX = screenWidth - safeInset(screenWidth) - layout.width - DRIFT_PAD_X * SharkFinLook.scaleX(screenWidth)
		val maxY = screenHeight - safeInset(screenHeight) - layout.height - DRIFT_PAD_Y * SharkFinLook.scaleY(screenHeight)
		if (maxX < left || maxY < top) return null
		val baseX = (anchor.x - layout.width / 2f + jitterX).coerceIn(left, maxX)
		val baseY = (anchor.y - layout.height / 2f + jitterY).coerceIn(top, maxY)
		val slot = TitleSlot(
			id = id,
			text = layout.text,
			source = source,
			baseX = baseX,
			baseY = baseY,
			x = baseX,
			y = baseY,
			width = layout.width,
			height = layout.height,
			fontSize = fontSize,
			opacity = SharkFinLook.titleOpacity(baseY + layout.height / 2f, screenHeight),
			alpha = alpha,
			highlight = 0f,
			anchorIndex = anchorIndex,
		)
		return slot.takeIf { insideSafeArea(it, screenWidth, screenHeight) }
	}

	private fun signedPower(value: Float): Float {
		val magnitude = abs(value).toDouble()
		val curved = Math.pow(magnitude, 2.0 / 2.4)
		return if (value < 0f) -curved.toFloat() else curved.toFloat()
	}
}
