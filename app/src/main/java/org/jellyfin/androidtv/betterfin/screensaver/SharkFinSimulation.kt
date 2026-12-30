package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.atan2
import kotlin.math.sin
import kotlin.random.Random

data class LetterParticle(
	val text: String,
	var x: Float,
	var y: Float,
	var vx: Float,
	var vy: Float,
	var alpha: Float,
)

data class SplashDrop(
	var x: Float,
	var y: Float,
	var vx: Float,
	var vy: Float,
	var alpha: Float,
)

class SharkFinSimulation(
	private val random: Random = Random.Default,
) {
	var width = 0f
		private set
	var height = 0f
		private set
	var finX = 0f
		private set
	var finY = 0f
		private set
	var finWidth = 280f
		private set
	var finHeight = 86f
		private set
	var finTilt = 0f
		private set
	var facingRight = true
		private set
	var dipFraction = 0f
		private set
	var targetPulse = 0f
		private set
	var showNextWatch = false
		private set
	var targetId = -1
		private set
	val titles = mutableListOf<TitleSlot>()
	val letters = mutableListOf<LetterParticle>()
	val drops = mutableListOf<SplashDrop>()
	val wake = ArrayDeque<FinPoint>()
	val visitedRegions = mutableSetOf<Int>()
	var ripple = 0f
		private set
	var splashX = 0f
		private set
	var splashY = 0f
		private set

	private var pool = SharkFinTitlePool(SharkFinTitles.fallback, random)
	private var nextId = 1
	private var regions = emptyList<FinPoint>()
	private var regionOrder = emptyList<Int>()
	private var regionCursor = 0
	private var phase = Phase.SWIM
	private var phaseTime = 0f
	private var path = emptyList<FinPoint>()
	private var traveled = 0f
	private var pendingTitle: String? = null
	private var pendingAt = 0f
	private var measure: (String) -> Pair<Float, Float> = { it.length * 18f to 36f }

	fun resize(
		width: Float,
		height: Float,
		finWidth: Float,
		finHeight: Float,
		measure: (String) -> Pair<Float, Float>,
	) {
		this.measure = measure
		if (width <= 0f || height <= 0f) return
		val changed = this.width != width || this.height != height ||
			this.finWidth != finWidth || this.finHeight != finHeight
		this.width = width
		this.height = height
		this.finWidth = finWidth
		this.finHeight = finHeight
		regions = SharkFinMotion.regionCenters(width, height)
		if (changed || titles.isEmpty()) resetScene()
	}

	fun setTitles(titles: List<String>) {
		pool = SharkFinTitlePool(titles.ifEmpty { SharkFinTitles.fallback }, random)
		if (width > 0f) resetScene()
	}

	fun step(dt: Float) {
		if (width <= 0f) return
		phaseTime += dt
		when (phase) {
			Phase.SWIM -> stepSwim()
			Phase.LUNGE -> stepLunge()
			Phase.SPLASH -> stepSplash()
		}
		stepLetters(dt)
		stepDrops(dt)
		if (pendingTitle != null) {
			pendingAt -= dt
			if (pendingAt <= 0f) spawnReplacement()
		}
		targetPulse = if (showNextWatch) 0.55f + 0.45f * sin(phaseTime * 8f) else 0f
		visitedRegions += SharkFinMotion.regionIndex(FinPoint(finX, finY), width, height)
	}

	private fun resetScene() {
		titles.clear()
		letters.clear()
		drops.clear()
		wake.clear()
		visitedRegions.clear()
		regionOrder = SharkFinMotion.shuffledRegions(random)
		regionCursor = 0
		dipFraction = 0f
		repeat(SharkFinTitles.DISPLAY_COUNT) {
			placeNextTitle(preferred = null)
		}
		val start = SharkFinMotion.clampFinCenter(width * 0.5f, height * 0.5f, finWidth, finHeight, width, height)
		finX = start.x
		finY = start.y
		beginHunt()
	}

	private fun beginHunt() {
		if (regionCursor >= regionOrder.size) {
			regionOrder = SharkFinMotion.shuffledRegions(random)
			regionCursor = 0
		}
		val region = regions[regionOrder[regionCursor++]]
		val target = titles.minByOrNull { slot ->
			val cx = slot.x + slot.width / 2f
			val cy = slot.y + slot.height / 2f
			val dx = cx - region.x
			val dy = cy - region.y
			dx * dx + dy * dy
		} ?: return
		targetId = target.id
		val end = SharkFinMotion.clampFinCenter(
			target.x + target.width / 2f,
			target.y + target.height / 2f,
			finWidth,
			finHeight,
			width,
			height,
		)
		val start = FinPoint(finX, finY)
		val mid = FinPoint((start.x + end.x) / 2f, (start.y + end.y) / 2f - height * 0.06f)
		path = listOf(
			FinPoint(start.x - (end.x - start.x) * 0.15f, start.y),
			start,
			mid,
			end,
			FinPoint(end.x + (end.x - start.x) * 0.15f, end.y),
		)
		traveled = 0f
		phase = Phase.SWIM
		phaseTime = 0f
		showNextWatch = false
		dipFraction = 0f
	}

	private fun stepSwim() {
		val duration = 2.4f
		traveled = (phaseTime / duration).coerceIn(0f, 1f)
		val point = pointOnPath(traveled)
		val ahead = pointOnPath((traveled + 0.02f).coerceAtMost(1f))
		moveFin(point, ahead)
		showNextWatch = traveled > 0.72f
		if (traveled >= 1f) {
			phase = Phase.LUNGE
			phaseTime = 0f
		}
	}

	private fun stepLunge() {
		val target = titles.firstOrNull { it.id == targetId }
		if (target != null) {
			val dip = (phaseTime / 0.45f).coerceIn(0f, 1f)
			val center = SharkFinMotion.clampFinCenter(
				target.x + target.width / 2f,
				target.y + target.height / 2f + dip * finHeight * 0.18f,
				finWidth,
				finHeight,
				width,
				height,
			)
			finX = center.x
			finY = center.y
			dipFraction = dip * 0.45f
		}
		if (phaseTime >= 0.45f) {
			breakTarget()
			phase = Phase.SPLASH
			phaseTime = 0f
			ripple = 0f
		}
	}

	private fun stepSplash() {
		ripple = (phaseTime / 0.9f).coerceIn(0f, 1f)
		dipFraction = (1f - (phaseTime / 0.35f).coerceIn(0f, 1f)) * 0.45f
		if (phaseTime >= 1.15f) {
			dipFraction = 0f
			beginHunt()
		}
	}

	private fun breakTarget() {
		val target = titles.firstOrNull { it.id == targetId } ?: return
		titles.remove(target)
		splashX = target.x + target.width / 2f
		splashY = target.y + target.height / 2f
		var cursor = target.x
		target.text.forEach { char ->
			val glyph = char.toString()
			val size = measure(glyph)
			letters += LetterParticle(
				text = glyph,
				x = cursor,
				y = target.y,
				vx = (random.nextFloat() - 0.5f) * 180f,
				vy = -40f - random.nextFloat() * 80f,
				alpha = 1f,
			)
			cursor += size.first
		}
		repeat(10) {
			drops += SplashDrop(
				x = splashX,
				y = splashY,
				vx = (random.nextFloat() - 0.5f) * 220f,
				vy = -120f - random.nextFloat() * 140f,
				alpha = 1f,
			)
		}
		pendingTitle = pool.next(visibleSources())
		pendingAt = 1f
		showNextWatch = false
		targetId = -1
	}

	private fun spawnReplacement() {
		val reserved = pendingTitle
		pendingTitle = null
		val region = regions.getOrNull(regionOrder.getOrElse(regionCursor) { 0 })
		placeNextTitle(preferred = region, reserved = reserved)
	}

	private fun placeNextTitle(preferred: FinPoint?, reserved: String? = null) {
		for (attempt in 0 until sourceCount()) {
			val raw = if (attempt == 0 && reserved != null && reserved !in visibleSources()) {
				reserved
			} else {
				pool.next(visibleSources()) ?: return
			}
			val fitted = SharkFinMotion.ellipsize(raw, SharkFinMotion.maxTitleWidth(width)) { measure(it).first }
			if (titles.any { it.text == fitted }) continue
			val size = measure(fitted)
			val occupied = titles.toMutableList()
			titles.firstOrNull { it.id == targetId }?.let { occupied += it }
			val placed = SharkFinMotion.placeTitle(
				id = nextId,
				text = fitted,
				width = size.first,
				height = size.second,
				screenWidth = width,
				screenHeight = height,
				occupied = occupied,
				preferred = preferred,
				random = random,
			) ?: continue
			nextId += 1
			titles += placed.copy(source = raw)
			return
		}
	}

	private fun visibleSources(): Set<String> = titles.map { it.source }.toSet()

	private fun sourceCount(): Int = SharkFinTitles.DISPLAY_COUNT + 4

	private fun stepLetters(dt: Float) {
		val iterator = letters.iterator()
		while (iterator.hasNext()) {
			val letter = iterator.next()
			letter.vy += 220f * dt
			letter.x += letter.vx * dt
			letter.y += letter.vy * dt
			letter.alpha -= dt * 0.7f
			if (letter.alpha <= 0f || letter.y > height) iterator.remove()
		}
	}

	private fun stepDrops(dt: Float) {
		val iterator = drops.iterator()
		while (iterator.hasNext()) {
			val drop = iterator.next()
			drop.vy += 380f * dt
			drop.x += drop.vx * dt
			drop.y += drop.vy * dt
			drop.alpha -= dt * 0.9f
			if (drop.alpha <= 0f) iterator.remove()
		}
	}

	private fun moveFin(point: FinPoint, ahead: FinPoint) {
		val clamped = SharkFinMotion.clampFinCenter(point.x, point.y, finWidth, finHeight, width, height)
		finX = clamped.x
		finY = clamped.y
		val dx = ahead.x - point.x
		val dy = ahead.y - point.y
		if (dx * dx + dy * dy > 0.4f) {
			facingRight = dx >= 0f
			finTilt = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat().coerceIn(-16f, 16f)
			if (!facingRight) finTilt = -finTilt
		}
		wake.addLast(clamped)
		if (wake.size > 16) wake.removeFirst()
	}

	private fun pointOnPath(t: Float): FinPoint {
		val segments = path.size - 3
		if (segments <= 0) return FinPoint(finX, finY)
		val scaled = t.coerceIn(0f, 0.999f) * segments
		val index = scaled.toInt().coerceIn(0, segments - 1)
		val local = scaled - index
		return SharkFinMotion.centripetalCatmullRom(
			path[index],
			path[index + 1],
			path[index + 2],
			path[index + 3],
			local,
		)
	}

	private enum class Phase { SWIM, LUNGE, SPLASH }
}
