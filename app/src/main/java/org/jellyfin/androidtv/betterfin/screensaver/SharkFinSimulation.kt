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
	var finTilt = 0f
		private set
	var facingRight = true
		private set
	var waterline = 0f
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
	var ripple = 0f
		private set
	var splashX = 0f
		private set
	var splashY = 0f
		private set

	private var pool = emptyList<String>()
	private var poolIndex = 0
	private var nextId = 1
	private var regions = emptyList<FinPoint>()
	private var regionOrder = emptyList<Int>()
	private var regionCursor = 0
	private var phase = Phase.SWIM
	private var phaseTime = 0f
	private var path = emptyList<FinPoint>()
	private var pathLength = 1f
	private var traveled = 0f
	private var pendingTitle: String? = null
	private var pendingAt = 0f
	private var measure: (String) -> Pair<Float, Float> = { it.length * 18f to 36f }

	fun resize(width: Float, height: Float, measure: (String) -> Pair<Float, Float>) {
		this.measure = measure
		if (width <= 0f || height <= 0f) return
		val changed = this.width != width || this.height != height
		this.width = width
		this.height = height
		waterline = height * 0.62f
		regions = SharkFinMotion.regionCenters(width, height)
		if (changed || titles.isEmpty()) resetScene()
	}

	fun setTitles(titles: List<String>) {
		pool = titles.ifEmpty { SharkFinTitles.fallback }
		poolIndex = 0
		if (width > 0f) resetScene()
	}

	fun step(dt: Float) {
		if (width <= 0f) return
		phaseTime += dt
		when (phase) {
			Phase.SWIM -> stepSwim(dt)
			Phase.LUNGE -> stepLunge(dt)
			Phase.SPLASH -> stepSplash(dt)
		}
		stepLetters(dt)
		stepDrops(dt)
		if (pendingTitle != null) {
			pendingAt -= dt
			if (pendingAt <= 0f) spawnReplacement()
		}
		targetPulse = if (showNextWatch) 0.55f + 0.45f * sin(phaseTime * 8f) else 0f
	}

	private fun resetScene() {
		titles.clear()
		letters.clear()
		drops.clear()
		wake.clear()
		regionOrder = SharkFinMotion.shuffledRegions(random)
		regionCursor = 0
		repeat(SharkFinTitles.DISPLAY_COUNT) {
			val text = nextTitle()
			val size = measure(text)
			titles += SharkFinMotion.placeTitle(
				id = nextId++,
				text = text,
				width = size.first,
				height = size.second,
				screenWidth = width,
				screenHeight = height,
				occupied = titles,
				preferred = null,
				random = random,
			)
		}
		finX = width * 0.5f
		finY = height * 0.55f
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
		val end = FinPoint(target.x + target.width / 2f, target.y + target.height / 2f)
		val start = FinPoint(finX, finY)
		val mid = FinPoint((start.x + end.x) / 2f, (start.y + end.y) / 2f - height * 0.08f)
		path = listOf(
			FinPoint(start.x - (end.x - start.x) * 0.15f, start.y),
			start,
			mid,
			end,
			FinPoint(end.x + (end.x - start.x) * 0.15f, end.y),
		)
		pathLength = 1f
		traveled = 0f
		phase = Phase.SWIM
		phaseTime = 0f
		showNextWatch = false
	}

	private fun stepSwim(dt: Float) {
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

	private fun stepLunge(dt: Float) {
		val target = titles.firstOrNull { it.id == targetId }
		if (target != null) {
			finX = target.x + target.width / 2f
			finY = target.y + target.height * 0.2f + phaseTime * height * 0.18f
		}
		if (phaseTime >= 0.45f) {
			breakTarget()
			phase = Phase.SPLASH
			phaseTime = 0f
			ripple = 0f
		}
	}

	private fun stepSplash(dt: Float) {
		ripple = (phaseTime / 0.9f).coerceIn(0f, 1f)
		if (phaseTime >= 1.15f) beginHunt()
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
		pendingTitle = nextTitle()
		pendingAt = 1f
		showNextWatch = false
		targetId = -1
	}

	private fun spawnReplacement() {
		val text = pendingTitle ?: return
		pendingTitle = null
		val size = measure(text)
		val region = regions.getOrNull(regionOrder.getOrElse(regionCursor) { 0 })
		titles += SharkFinMotion.placeTitle(
			id = nextId++,
			text = text,
			width = size.first,
			height = size.second,
			screenWidth = width,
			screenHeight = height,
			occupied = titles,
			preferred = region,
			random = random,
		)
	}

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
		val insetX = SharkFinMotion.safeInset(width)
		val insetY = SharkFinMotion.safeInset(height)
		finX = point.x.coerceIn(insetX, width - insetX)
		finY = point.y.coerceIn(insetY, height - insetY)
		val dx = ahead.x - point.x
		val dy = ahead.y - point.y
		if (dx * dx + dy * dy > 0.4f) {
			facingRight = dx >= 0f
			finTilt = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat().coerceIn(-16f, 16f)
			if (!facingRight) finTilt = -finTilt
		}
		wake.addLast(point)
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

	private fun nextTitle(): String {
		if (pool.isEmpty()) pool = SharkFinTitles.fallback
		val title = pool[poolIndex % pool.size]
		poolIndex += 1
		return title
	}

	private enum class Phase { SWIM, LUNGE, SPLASH }
}
