package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.hypot
import kotlin.random.Random

class SharkFinSimulation(
	private val random: Random = Random.Default,
) {
	var width = 0f
		private set
	var height = 0f
		private set
	var time = 0f
		private set
	var finX = 0f
		private set
	var finY = 0f
		private set
	var finWidth = 176f
		private set
	var finHeight = 93f
		private set
	var facing = 1f
		private set
	var targetId = -1
		private set
	var highlight = 0f
		private set
	var labelVisible = false
		private set
	var orbitRadiusX = 315f
		private set
	var orbitBack = 55f
		private set
	var orbitFront = 158f
		private set
	val titles = mutableListOf<TitleSlot>()
	val wake = ArrayDeque<FinPoint>()
	val visitedRegions = mutableSetOf<Int>()
	val visitedTargets = mutableListOf<Int>()

	private var pool = SharkFinTitlePool(SharkFinTitles.fallback, random)
	private var nextId = 1
	private var regions = emptyList<FinPoint>()
	private var regionOrder = emptyList<Int>()
	private var regionCursor = 0
	private var phase = Phase.APPROACH
	private var phaseTime = 0f
	private var approachStart = FinPoint(0f, 0f)
	private var approachControlA = FinPoint(0f, 0f)
	private var approachControlB = FinPoint(0f, 0f)
	private var approachEnd = FinPoint(0f, 0f)
	private var orbitCenter = FinPoint(0f, 0f)
	private var orbitStart = 45f
	private var orbitSweep = -320f
	private var heading = FinPoint(1f, 0f)
	private var fadeId = -1
	private var fadeAge = 0f
	private var leftTargetAt = 0f
	private var hasLeftTarget = false
	private var measure: (String, Float) -> Float = { text, size -> text.length * size * 0.52f }

	fun resize(
		width: Float,
		height: Float,
		measure: (String, Float) -> Float,
	) {
		this.measure = measure
		if (width <= 0f || height <= 0f) return
		val changed = this.width != width || this.height != height
		this.width = width
		this.height = height
		regions = SharkFinMotion.regionCenters(width, height)
		if (changed || titles.isEmpty()) resetScene()
	}

	fun setTitles(titles: List<String>) {
		pool = SharkFinTitlePool(titles.ifEmpty { SharkFinTitles.fallback }, random)
		if (width > 0f) resetScene()
	}

	fun step(dt: Float) {
		if (width <= 0f) return
		time += dt
		phaseTime += dt
		when (phase) {
			Phase.APPROACH -> stepApproach()
			Phase.CIRCLE -> stepCircle()
		}
		updateTitleMotion()
		updateFade(dt)
		finWidth = SharkFinLook.finWidth(finY, height)
		finHeight = SharkFinLook.finHeight(finWidth)
		val settled = SharkFinMotion.clampFin(finX, finY, finWidth, finHeight, width, height)
		finX = settled.x
		finY = settled.y
		val clearTarget = titles.firstOrNull { it.id == targetId }
		if (clearTarget != null && !finClearOfHighlight(this)) {
			val cx = clearTarget.x + clearTarget.width / 2f
			val cy = clearTarget.y + clearTarget.height / 2f
			val candidates = listOf(
				FinPoint(finX, cy + orbitFront),
				FinPoint(finX, cy - orbitBack - finHeight),
				FinPoint(cx + orbitRadiusX, finY),
				FinPoint(cx - orbitRadiusX, finY),
				FinPoint(cx + orbitRadiusX, cy + orbitFront),
				FinPoint(cx - orbitRadiusX, cy + orbitFront),
			)
			for (candidate in candidates) {
				val placed = SharkFinMotion.clampFin(candidate.x, candidate.y, finWidth, finHeight, width, height)
				finX = placed.x
				finY = placed.y
				if (finClearOfHighlight(this)) break
			}
		}
		labelVisible = highlight > 0.2f && finClearOfHighlight(this)
		visitedRegions += SharkFinMotion.regionIndex(FinPoint(finX, finY), width, height)
	}

	private fun resetScene() {
		titles.clear()
		wake.clear()
		visitedRegions.clear()
		visitedTargets.clear()
		regionOrder = SharkFinMotion.shuffledRegions(random)
		regionCursor = 0
		time = 0f
		fadeId = -1
		hasLeftTarget = false
		leftTargetAt = 0f
		repeat(SharkFinTitles.DISPLAY_COUNT) { placeNextTitle(preferred = null, alpha = 1f) }
		val start = SharkFinMotion.clampFin(
			width * 0.62f,
			height * 0.58f,
			SharkFinLook.finWidth(height * 0.58f, height),
			SharkFinLook.finHeight(SharkFinLook.finWidth(height * 0.58f, height)),
			width,
			height,
		)
		finX = start.x
		finY = start.y
		finWidth = SharkFinLook.finWidth(finY, height)
		finHeight = SharkFinLook.finHeight(finWidth)
		beginVisit()
	}

	private fun beginVisit() {
		if (regionCursor >= regionOrder.size) {
			regionOrder = SharkFinMotion.shuffledRegions(random)
			regionCursor = 0
		}
		val region = regions[regionOrder[regionCursor++]]
		val recent = visitedTargets.takeLast(4).toSet()
		val candidates = titles.filter { it.alpha > 0.85f && it.id != fadeId }
		val fresh = candidates.filter { it.id !in recent }.ifEmpty { candidates }
		val target = fresh.minByOrNull { slot ->
			val dx = slot.x + slot.width / 2f - region.x
			val dy = slot.y + slot.height / 2f - region.y
			dx * dx + dy * dy
		} ?: return
		targetId = target.id
		visitedTargets += target.id
		orbitCenter = FinPoint(target.x + target.width / 2f, target.y + target.height / 2f)
		val highlightWidth = target.width * (SharkFinLook.highlightSize(target.fontSize, height) / target.fontSize.coerceAtLeast(1f))
		val highlightHeight = target.height * (SharkFinLook.highlightSize(target.fontSize, height) / target.fontSize.coerceAtLeast(1f))
		val radii = SharkFinMotion.orbitRadii(highlightWidth, highlightHeight, finWidth, finHeight, width, height)
		orbitRadiusX = radii.first
		orbitBack = radii.second
		orbitFront = radii.third
		orbitStart = if (regionCursor % 2 == 0) 45f else 225f
		orbitSweep = if (orbitStart < 100f) -320f else 320f
		val entry = clampedOrbit(orbitStart)
		approachStart = FinPoint(finX, finY)
		approachEnd = entry
		val endDir = orbitTangent(orbitStart, if (orbitSweep < 0f) -1f else 1f)
		val controls = SharkFinMotion.approachControls(approachStart, approachEnd, heading, endDir)
		approachControlA = controls.first
		approachControlB = controls.second
		phase = Phase.APPROACH
		phaseTime = 0f
		highlight = 0f
		labelVisible = false
	}

	private fun stepApproach() {
		val duration = 2.8f
		val t = SharkFinLook.smoothstep(0f, 1f, (phaseTime / duration).coerceIn(0f, 1f))
		val point = SharkFinMotion.cubic(approachStart, approachControlA, approachControlB, approachEnd, t)
		val ahead = SharkFinMotion.cubic(
			approachStart,
			approachControlA,
			approachControlB,
			approachEnd,
			(t + 0.03f).coerceAtMost(1f),
		)
		moveFin(point, ahead)
		highlight = SharkFinLook.smoothstep(0.55f, 1f, phaseTime / duration)
		labelVisible = highlight > 0.2f && finClearOfHighlight(this)
		if (phaseTime >= duration) {
			phase = Phase.CIRCLE
			phaseTime = 0f
		}
	}

	private fun stepCircle() {
		val duration = 6.4f
		val t = (phaseTime / duration).coerceIn(0f, 1f)
		val degrees = orbitStart + orbitSweep * t
		val point = clampedOrbit(degrees)
		val ahead = clampedOrbit(degrees + orbitSweep * 0.02f)
		moveFin(point, ahead)
		val fadeOut = 1f - SharkFinLook.smoothstep(0.78f, 1f, t)
		highlight = fadeOut
		labelVisible = highlight > 0.2f && finClearOfHighlight(this)
		if (phaseTime >= duration) {
			leftTargetAt = time
			hasLeftTarget = true
			highlight = 0f
			labelVisible = false
			beginVisit()
		}
	}

	private fun updateTitleMotion() {
		for (index in titles.indices) {
			val moved = SharkFinMotion.moved(titles[index], time, width, height)
			val glow = if (moved.id == targetId && labelVisible) highlight else if (moved.id == targetId) highlight * 0.35f else 0f
			titles[index] = moved.copy(highlight = glow)
		}
	}

	private fun updateFade(dt: Float) {
		if (fadeId >= 0) {
			fadeAge += dt
			val slot = titles.firstOrNull { it.id == fadeId }
			if (slot == null) {
				fadeId = -1
			} else if (fadeAge < 1.6f) {
				setAlpha(fadeId, (1f - fadeAge / 1.6f).coerceIn(0f, 1f))
			} else {
				titles.removeAll { it.id == fadeId }
				fadeId = -1
				placeNextTitle(preferred = openRegion(), alpha = 0f)
			}
			return
		}
		titles.filter { it.alpha < 1f && it.id != fadeId }.forEach { slot ->
			setAlpha(slot.id, (slot.alpha + dt / 1.4f).coerceAtMost(1f))
		}
		if (!hasLeftTarget || time - leftTargetAt < 9f || titles.size < SharkFinTitles.DISPLAY_COUNT) return
		val candidate = titles
			.filter { it.id != targetId && it.alpha >= 1f }
			.minByOrNull { it.id }
			?: return
		fadeId = candidate.id
		fadeAge = 0f
	}

	private fun placeNextTitle(preferred: FinPoint?, alpha: Float) {
		repeat(SharkFinTitles.DISPLAY_COUNT + 6) {
			val visible = titles.map { it.source }.toSet()
			val raw = pool.next(visible) ?: return
			val anchorY = preferred?.y ?: (height * 0.55f)
			val fontSize = SharkFinLook.titleSize(anchorY, height)
			val layout = SharkFinMotion.wrapTitle(
				text = raw,
				maxWidth = SharkFinMotion.maxTitleWidth(width),
				lineHeight = fontSize * 1.15f,
				measureWidth = { measure(it, fontSize) },
			) ?: return@repeat
			val placed = SharkFinMotion.placeTitle(
				id = nextId,
				layout = layout,
				source = raw,
				fontSize = fontSize,
				screenWidth = width,
				screenHeight = height,
				occupied = titles,
				preferred = preferred,
				usedAnchors = titles.map { it.anchorIndex }.toSet(),
				random = random,
				alpha = alpha,
			) ?: return@repeat
			nextId += 1
			titles += placed
			return
		}
	}

	private fun moveFin(point: FinPoint, ahead: FinPoint) {
		val (dxDrift, dyDrift) = SharkFinLook.drift(time, width, height)
		val dx = ahead.x - point.x
		val dy = ahead.y - point.y
		if (dx * dx + dy * dy > 0.2f) {
			val length = hypot(dx, dy).coerceAtLeast(0.001f)
			heading = FinPoint(dx / length, dy / length)
			val desired = if (dx >= 0f) -1f else 1f
			facing += (desired - facing) * 0.18f
		}
		var clamped = SharkFinMotion.clampFin(
			point.x + dxDrift,
			point.y + dyDrift,
			SharkFinLook.finWidth(point.y + dyDrift, height),
			SharkFinLook.finHeight(SharkFinLook.finWidth(point.y + dyDrift, height)),
			width,
			height,
		)
		finWidth = SharkFinLook.finWidth(clamped.y, height)
		finHeight = SharkFinLook.finHeight(finWidth)
		clamped = SharkFinMotion.clampFin(clamped.x, clamped.y, finWidth, finHeight, width, height)
		finX = clamped.x
		finY = clamped.y
		finWidth = SharkFinLook.finWidth(finY, height)
		finHeight = SharkFinLook.finHeight(finWidth)
		wake.addLast(FinPoint(finX, finY))
		if (wake.size > 160) wake.removeFirst()
	}

	private fun clampedOrbit(degrees: Float): FinPoint {
		val raw = SharkFinMotion.orbitPoint(orbitCenter, degrees, width, height, orbitRadiusX, orbitBack, orbitFront)
		return SharkFinMotion.clampFin(raw.x, raw.y, finWidth, finHeight, width, height)
	}

	private fun orbitTangent(degrees: Float, direction: Float): FinPoint {
		val a = clampedOrbit(degrees - direction * 2f)
		val b = clampedOrbit(degrees + direction * 2f)
		val dx = b.x - a.x
		val dy = b.y - a.y
		val length = hypot(dx, dy).coerceAtLeast(0.001f)
		return FinPoint(dx / length, dy / length)
	}

	private fun setAlpha(id: Int, alpha: Float) {
		val index = titles.indexOfFirst { it.id == id }
		if (index >= 0) titles[index] = titles[index].copy(alpha = alpha)
	}

	private fun openRegion(): FinPoint? {
		val occupied = titles.map { SharkFinMotion.regionIndex(FinPoint(it.x, it.y), width, height) }.toSet()
		val free = regions.indices.filter { it !in occupied }
		val index = free.randomOrNull(random) ?: return regions.randomOrNull(random)
		return regions[index]
	}

	private enum class Phase { APPROACH, CIRCLE }
}

fun finClearOfHighlight(simulation: SharkFinSimulation): Boolean {
	val target = simulation.titles.firstOrNull { it.id == simulation.targetId } ?: return true
	val scale = SharkFinLook.highlightSize(target.fontSize, simulation.height) / target.fontSize.coerceAtLeast(1f)
	val titleWidth = target.width * scale
	val titleHeight = target.height * scale
	val cx = target.x + target.width / 2f
	val cy = target.y + target.height / 2f
	val caption = 42f * SharkFinLook.scaleY(simulation.height)
	val fin = SharkFinMotion.finBounds(FinPoint(simulation.finX, simulation.finY), simulation.finWidth, simulation.finHeight)
	val titleClear = !SharkFinMotion.rectsOverlap(
		fin.left,
		fin.top,
		fin.right,
		fin.bottom,
		cx - titleWidth / 2f,
		cy - titleHeight / 2f,
		cx + titleWidth / 2f,
		cy + titleHeight / 2f,
	)
	val labelClear = !SharkFinMotion.rectsOverlap(
		fin.left,
		fin.top,
		fin.right,
		fin.bottom,
		cx - titleWidth / 2f,
		cy - titleHeight / 2f - caption,
		cx + titleWidth / 2f,
		cy - titleHeight / 2f,
	)
	return titleClear && labelClear
}
