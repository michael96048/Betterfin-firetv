package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class SharkFinSimulation(
	private val random: Random = Random.Default,
	routes: SharkFinRouteBook? = null,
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
	var headingAngle = Math.PI.toFloat()
		private set
	var velocityX = 0f
		private set
	var velocityY = 0f
		private set
	var turnRate = 0f
		private set
	var widthScale = 1f
		private set
	var mirrored = false
		private set
	var turning = false
		private set
	var narrowPhaseMs = 0f
		private set
	var targetId = -1
		private set
	var highlight = 0f
		private set
	var labelVisible = false
		private set
	var layoutIndex = 0
		private set
	var layoutAlpha = 1f
		private set
	var routeTimeMs = 0f
		private set
	val titles = mutableListOf<TitleSlot>()
	val wake = ArrayDeque<FinPoint>()
	val visitedTargets = mutableListOf<Int>()

	private var book = routes
	private var pool = SharkFinTitlePool(SharkFinTitles.fallback, random)
	private var measure: (String, Float) -> Float = { text, size -> text.length * size * 0.52f }
	private var loopsOnLayout = 0
	private var fade = Fade.NONE
	private var fadeAge = 0f
	private var activeVisitSlot = -1
	private var smoothedVx = 0f
	private var turnAge = 0f
	private var turnFromWidth = 1f
	private var turnTargetMirror = false
	private var mirrorReady = false
	private val slotTitles = mutableMapOf<Int, String>()
	private val replacedThisLoop = mutableSetOf<Int>()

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
		if (changed || titles.isEmpty()) resetScene()
	}

	fun setTitles(titles: List<String>) {
		pool = SharkFinTitlePool(titles.ifEmpty { SharkFinTitles.fallback }, random)
		if (width > 0f) resetScene()
	}

	fun setRoutes(routes: SharkFinRouteBook) {
		book = routes
		if (width > 0f) resetScene()
	}

	fun showLayout(index: Int) {
		val routes = book ?: return
		layoutIndex = index.coerceIn(0, routes.layouts.lastIndex)
		routeTimeMs = 0f
		loopsOnLayout = 0
		fade = Fade.NONE
		layoutAlpha = 1f
		activeVisitSlot = -1
		slotTitles.clear()
		replacedThisLoop.clear()
		wake.clear()
		turning = false
		turnAge = 0f
		mirrorReady = false
		narrowPhaseMs = 0f
		placeLayoutTitles()
		applyPose(currentLayout(), 0.016f)
	}

	fun mirroredFin(): Boolean = mirrored

	fun step(dt: Float) {
		val routes = book ?: return
		if (width <= 0f) return
		val layout = currentLayout()
		val duration = SharkFinRoutes.durationMs(layout).toFloat()
		time += dt
		routeTimeMs += dt * 1000f * routes.playbackRate
		if (routeTimeMs >= duration) {
			routeTimeMs -= duration
			loopsOnLayout += 1
			replacedThisLoop.clear()
			if (fade == Fade.NONE && loopsOnLayout >= LOOPS_BEFORE_FADE && routes.layouts.size > 1) {
				fade = Fade.OUT
				fadeAge = 0f
			}
		}
		updateFade(dt)
		applyPose(currentLayout(), dt)
		replaceTitles(currentLayout())
		updateHighlight(currentLayout())
		applyDrift()
		recordWake()
		pruneWake()
		labelVisible = highlight > 0.2f
	}

	private fun resetScene() {
		val routes = book ?: return
		titles.clear()
		wake.clear()
		visitedTargets.clear()
		slotTitles.clear()
		replacedThisLoop.clear()
		time = 0f
		routeTimeMs = 0f
		loopsOnLayout = 0
		layoutIndex = random.nextInt(routes.layouts.size)
		layoutAlpha = 1f
		fade = Fade.NONE
		fadeAge = 0f
		activeVisitSlot = -1
		highlight = 0f
		targetId = -1
		mirrored = false
		turning = false
		turnAge = 0f
		turnFromWidth = 1f
		mirrorReady = false
		narrowPhaseMs = 0f
		smoothedVx = 0f
		placeLayoutTitles()
		applyPose(currentLayout(), 0.016f)
	}

	private fun currentLayout(): SharkFinRouteLayout {
		val routes = book ?: error("routes missing")
		return routes.layouts[layoutIndex.coerceIn(0, routes.layouts.lastIndex)]
	}

	private fun applyPose(layout: SharkFinRouteLayout, dt: Float) {
		val routes = book ?: return
		val scaleX = width / routes.canvasWidth
		val scaleY = height / routes.canvasHeight
		val pose = SharkFinRoutes.poseAt(layout, routeTimeMs, scaleX, scaleY)
		val previous = headingAngle
		finX = pose.x
		finY = pose.y
		headingAngle = pose.heading
		facing = -cos(headingAngle)
		velocityX = pose.vx
		velocityY = sin(headingAngle) * pose.speed
		turnRate = if (dt <= 0f) 0f else abs(wrap(headingAngle - previous)) / dt
		smoothedVx += (pose.vx - smoothedVx) * (dt / 0.12f).coerceIn(0f, 1f)
		val normalWidth = SharkFinRoutes.widthScale(smoothedVx, pose.speed, routes.narrowFloor)
		val previousMirror = mirrored
		val wantsMirror = when {
			pose.vx > 0.5f -> true
			pose.vx < -0.5f -> false
			else -> mirrored
		}
		mirrored = wantsMirror
		if (!mirrorReady) {
			mirrorReady = true
			turnTargetMirror = mirrored
		} else if (!turning && wantsMirror != previousMirror) {
			turning = true
			turnAge = 0f
			turnFromWidth = widthScale.coerceAtLeast(normalWidth)
			turnTargetMirror = wantsMirror
		}
		if (turning) {
			turnAge += dt
			val u = (turnAge / TURN_SECONDS).coerceIn(0f, 1f)
			widthScale = if (u < 0.5f) {
				val e = smooth(u * 2f)
				turnFromWidth + (TURN_NARROW - turnFromWidth) * e
			} else {
				val e = smooth((u - 0.5f) * 2f)
				TURN_NARROW + (normalWidth - TURN_NARROW) * e
			}
			if (u >= 1f) {
				turning = false
				widthScale = normalWidth
				turnTargetMirror = mirrored
			}
		} else {
			widthScale = normalWidth
			turnTargetMirror = mirrored
		}
		if (widthScale < routes.narrowFloor) narrowPhaseMs += dt * 1000f else narrowPhaseMs = 0f
		finWidth = SharkFinLook.finWidth(finY, height)
		finHeight = SharkFinLook.finHeight(finWidth)
	}

	private fun smooth(value: Float): Float {
		val x = value.coerceIn(0f, 1f)
		return x * x * (3f - 2f * x)
	}

	private fun updateHighlight(layout: SharkFinRouteLayout) {
		val duration = SharkFinRoutes.durationMs(layout)
		val visit = SharkFinRoutes.visitAt(layout, routeTimeMs)
		if (visit == null) {
			activeVisitSlot = -1
			targetId = -1
			highlight = 0f
			titles.indices.forEach { index ->
				titles[index] = titles[index].copy(highlight = 0f)
			}
			applyTitleAlpha()
			return
		}
		if (activeVisitSlot != visit.slot) visitedTargets += visit.slot
		activeVisitSlot = visit.slot
		targetId = visit.slot
		highlight = SharkFinRoutes.highlightAmount(visit, routeTimeMs, duration)
		titles.indices.forEach { index ->
			val slot = titles[index]
			val glow = if (slot.id == visit.slot) highlight else 0f
			titles[index] = slot.copy(highlight = glow)
		}
		applyTitleAlpha()
	}

	private fun applyTitleAlpha() {
		titles.indices.forEach { index ->
			titles[index] = titles[index].copy(alpha = layoutAlpha)
		}
	}

	private fun applyDrift() {
		val scale = SharkFinLook.scaleY(height)
		titles.indices.forEach { index ->
			val slot = titles[index]
			val phase = SharkFinLook.TAU * time / 9f + slot.id * 1.7f
			val dx = (2.4f * sin(phase) * scale).coerceIn(-MAX_DRIFT * scale, MAX_DRIFT * scale)
			val dy = (1.8f * sin(phase * 1.3f) * scale).coerceIn(-MAX_DRIFT * scale, MAX_DRIFT * scale)
			titles[index] = slot.copy(x = slot.baseX + dx, y = slot.baseY + dy)
		}
	}

	private fun updateFade(dt: Float) {
		if (fade == Fade.NONE) {
			layoutAlpha = 1f
			return
		}
		fadeAge += dt
		if (fade == Fade.OUT) {
			layoutAlpha = (1f - fadeAge / FADE_SECONDS).coerceIn(0f, 1f)
			if (layoutAlpha <= 0f) {
				val routes = book ?: return
				layoutIndex = (layoutIndex + 1) % routes.layouts.size
				loopsOnLayout = 0
				routeTimeMs = 0f
				activeVisitSlot = -1
				slotTitles.clear()
				replacedThisLoop.clear()
				placeLayoutTitles()
				fade = Fade.IN
				fadeAge = 0f
			}
		} else {
			layoutAlpha = (fadeAge / FADE_SECONDS).coerceIn(0f, 1f)
			if (layoutAlpha >= 1f) {
				fade = Fade.NONE
				layoutAlpha = 1f
			}
		}
		applyTitleAlpha()
	}

	private fun replaceTitles(layout: SharkFinRouteLayout) {
		if (fade != Fade.NONE) return
		var changed = false
		layout.visits.forEach { visit ->
			if (routeTimeMs + 0.01f < visit.replaceMs) return@forEach
			if (visit.slot == activeVisitSlot || visit.slot in replacedThisLoop) return@forEach
			val current = slotTitles[visit.slot] ?: return@forEach
			replacedThisLoop += visit.slot
			val next = pool.next(slotTitles.values.toSet()) ?: return@forEach
			if (next == current) return@forEach
			slotTitles[visit.slot] = next
			changed = true
		}
		if (changed) placeLayoutTitles()
	}

	private fun placeLayoutTitles() {
		val routes = book ?: return
		val layout = currentLayout()
		val scaleX = width / routes.canvasWidth
		val scaleY = height / routes.canvasHeight
		assignTitles(layout, scaleX, scaleY)
		titles.clear()
		layout.slots.forEach { slot ->
			val source = slotTitles[slot.index] ?: return@forEach
			val fontSize = slot.fontSize * scaleY
			val wrapped = fitText(source, slot, fontSize, scaleX) ?: return@forEach
			val cx = slot.x * scaleX
			val cy = slot.y * scaleY
			titles += TitleSlot(
				id = slot.index,
				text = wrapped.text,
				source = source,
				baseX = cx - wrapped.width / 2f,
				baseY = cy - wrapped.height / 2f,
				x = cx - wrapped.width / 2f,
				y = cy - wrapped.height / 2f,
				width = wrapped.width,
				height = wrapped.height,
				fontSize = fontSize,
				opacity = SharkFinLook.titleOpacity(cy, height),
				alpha = layoutAlpha,
				highlight = 0f,
				anchorIndex = slot.index,
				maxHighlightScale = highlightCap(slot, wrapped, scaleY),
			)
		}
	}

	private fun assignTitles(layout: SharkFinRouteLayout, scaleX: Float, scaleY: Float) {
		val used = slotTitles.values.toMutableSet()
		val pending = mutableListOf<String>()
		layout.slots.forEach { slot ->
			val current = slotTitles[slot.index]
			if (current != null && fitText(current, slot, slot.fontSize * scaleY, scaleX) != null) return@forEach
			if (current != null) {
				used.remove(current)
				pending += current
				slotTitles.remove(slot.index)
			}
		}
		val open = layout.slots.filter { it.index !in slotTitles }.sortedByDescending { it.maxWidth }
		for (slot in open) {
			val fontSize = slot.fontSize * scaleY
			val candidate = pending.firstOrNull { fitText(it, slot, fontSize, scaleX) != null }
				?: nextFitting(slot, fontSize, scaleX, used)
			if (candidate == null) continue
			pending.remove(candidate)
			slotTitles[slot.index] = candidate
			used += candidate
		}
	}

	private fun nextFitting(
		slot: SharkFinRouteSlot,
		fontSize: Float,
		scaleX: Float,
		used: Set<String>,
	): String? {
		repeat(24) {
			val next = pool.next(used) ?: return null
			if (fitText(next, slot, fontSize, scaleX) != null) return next
		}
		return null
	}

	private fun highlightCap(slot: SharkFinRouteSlot, wrapped: TitleLayout, scaleY: Float): Float {
		if (slot.highlightBox.size < 4) return 99f
		val boxHeight = (slot.highlightBox[3] - slot.highlightBox[1]) * scaleY
		val caption = 46f * scaleY
		val textRoom = (boxHeight - caption).coerceAtLeast(wrapped.height)
		return (textRoom / wrapped.height.coerceAtLeast(1f)).coerceAtLeast(1f)
	}

	private fun fitText(text: String, slot: SharkFinRouteSlot, fontSize: Float, scaleX: Float): TitleLayout? {
		val maxWidth = slot.maxWidth * scaleX
		val lineHeight = fontSize * 1.15f
		if (slot.lines <= 1 || slot.target) {
			val width = measure(text, fontSize)
			if (width <= maxWidth) return TitleLayout(text, width, lineHeight)
			return null
		}
		val wrapped = SharkFinMotion.wrapTitle(text, maxWidth, lineHeight) { measure(it, fontSize) } ?: return null
		if (wrapped.text.lines().size > 2) return null
		return wrapped
	}

	private fun recordWake() {
		val back = finWidth * widthScale * 0.34f
		wake.addLast(
			FinPoint(
				finX - cos(headingAngle) * back,
				finY - sin(headingAngle) * back * 0.35f,
			),
		)
		val keep = if (highlight > 0.2f) 36 else 64
		while (wake.size > keep) wake.removeFirst()
	}

	private fun pruneWake() {
		wake.removeAll { point -> titles.any { title -> wakeHitsTitle(point, title) } }
	}

	fun wakeHitsTitle(point: FinPoint, title: TitleSlot): Boolean {
		val scale = SharkFinLook.titleScale(title.highlight, title.fontSize, height, title.maxHighlightScale)
		val halfW = title.width * scale / 2f + 28f * SharkFinLook.scaleX(width)
		val halfH = title.height * scale / 2f + 36f * SharkFinLook.scaleY(height)
		val cx = title.x + title.width / 2f
		val cy = title.y + title.height / 2f
		return point.x in (cx - halfW)..(cx + halfW) && point.y in (cy - halfH)..(cy + halfH)
	}

	private fun wrap(angle: Float): Float {
		var wrapped = angle
		while (wrapped > Math.PI) wrapped -= (Math.PI * 2.0).toFloat()
		while (wrapped < -Math.PI) wrapped += (Math.PI * 2.0).toFloat()
		return wrapped
	}

	private enum class Fade { NONE, OUT, IN }

	companion object {
		const val LOOPS_BEFORE_FADE = 3
		const val FADE_SECONDS = 1.6f
		const val TURN_SECONDS = 0.30f
		const val TURN_NARROW = 0.25f
		const val MAX_DRIFT = 2f
	}
}

fun finClearOfHighlight(simulation: SharkFinSimulation): Boolean {
	val target = simulation.titles.firstOrNull { it.id == simulation.targetId } ?: return true
	val scale = SharkFinLook.highlightSize(target.fontSize, simulation.height) / target.fontSize.coerceAtLeast(1f)
	val titleWidth = target.width * scale
	val titleHeight = target.height * scale
	val cx = target.x + target.width / 2f
	val cy = target.y + target.height / 2f
	val caption = 42f * SharkFinLook.scaleY(simulation.height)
	val gap = SharkFinLook.FIN_TITLE_GAP * SharkFinLook.scaleY(simulation.height)
	val fin = SharkFinMotion.finBounds(FinPoint(simulation.finX, simulation.finY), simulation.finWidth, simulation.finHeight)
	val titleClear = !SharkFinMotion.rectsOverlap(
		fin.left,
		fin.top,
		fin.right,
		fin.bottom,
		cx - titleWidth / 2f - gap,
		cy - titleHeight / 2f - gap,
		cx + titleWidth / 2f + gap,
		cy + titleHeight / 2f + gap,
	)
	val labelClear = !SharkFinMotion.rectsOverlap(
		fin.left,
		fin.top,
		fin.right,
		fin.bottom,
		cx - titleWidth / 2f - gap,
		cy - titleHeight / 2f - caption - gap,
		cx + titleWidth / 2f + gap,
		cy - titleHeight / 2f,
	)
	return titleClear && labelClear
}
