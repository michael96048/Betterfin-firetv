package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class SharkFinSimulation(
	private val random: Random = Random.Default,
	routes: SharkFinRouteBook = SharkFinRoutes.parse(SAMPLE_ROUTES),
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
	var mirrorBlend = 0f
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
	val titles = mutableListOf<TitleSlot>()
	val wake = ArrayDeque<FinPoint>()
	val visitedTargets = mutableListOf<Int>()

	private var book = routes
	private var pool = SharkFinTitlePool(SharkFinTitles.fallback, random)
	private var measure: (String, Float) -> Float = { text, size -> text.length * size * 0.52f }
	private var routeTime = 0f
	private var loopsOnLayout = 0
	private var fade = Fade.NONE
	private var fadeAge = 0f
	private var activeVisitSlot = -1
	private val pendingReplace = mutableSetOf<Int>()
	private val slotTitles = mutableMapOf<Int, String>()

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

	fun mirroredFin(): Boolean = mirrorBlend >= 0.5f

	fun step(dt: Float) {
		if (width <= 0f) return
		val layout = currentLayout()
		val duration = SharkFinRoutes.duration(layout)
		time += dt
		routeTime += dt
		if (routeTime >= duration) {
			routeTime -= duration
			loopsOnLayout += 1
			if (fade == Fade.NONE && loopsOnLayout >= LOOPS_BEFORE_FADE && book.layouts.size > 1) {
				fade = Fade.OUT
				fadeAge = 0f
			}
		}
		updateFade(dt)
		applyPose(layout, dt)
		replaceFinishedTitles()
		updateHighlight(layout)
		recordWake()
		pruneWake()
		labelVisible = highlight > 0.2f
	}

	private fun resetScene() {
		titles.clear()
		wake.clear()
		visitedTargets.clear()
		slotTitles.clear()
		pendingReplace.clear()
		time = 0f
		routeTime = 0f
		loopsOnLayout = 0
		layoutIndex = 0
		layoutAlpha = 1f
		fade = Fade.NONE
		fadeAge = 0f
		activeVisitSlot = -1
		highlight = 0f
		targetId = -1
		mirrorBlend = 0f
		placeLayoutTitles()
		applyPose(currentLayout(), 0.016f)
	}

	private fun currentLayout(): SharkFinRouteLayout = book.layouts[layoutIndex.coerceIn(0, book.layouts.lastIndex)]

	private fun applyPose(layout: SharkFinRouteLayout, dt: Float) {
		val scaleX = width / book.refWidth
		val scaleY = height / book.refHeight
		val pose = SharkFinRoutes.poseAt(layout, routeTime, scaleX, scaleY)
		val previous = headingAngle
		finX = pose.x
		finY = pose.y
		headingAngle = pose.heading
		facing = -cos(headingAngle)
		velocityX = cos(headingAngle) * pose.speed
		velocityY = sin(headingAngle) * pose.speed
		turnRate = if (dt <= 0f) 0f else abs(wrap(headingAngle - previous)) / dt
		widthScale = SharkFinRoutes.widthScale(facing)
		val targetMirror = SharkFinRoutes.mirrorTarget(headingAngle)
		val blendStep = (dt / MIRROR_BLEND_SECONDS).coerceIn(0f, 1f)
		mirrorBlend += (targetMirror - mirrorBlend) * blendStep
		if (abs(targetMirror - mirrorBlend) < 0.02f) mirrorBlend = targetMirror
		finWidth = SharkFinLook.finWidth(finY, height)
		finHeight = SharkFinLook.finHeight(finWidth)
	}

	private fun updateHighlight(layout: SharkFinRouteLayout) {
		val duration = SharkFinRoutes.duration(layout)
		val visit = SharkFinRoutes.visitAt(layout, routeTime)
		if (visit == null) {
			if (activeVisitSlot >= 0) pendingReplace += activeVisitSlot
			activeVisitSlot = -1
			targetId = -1
			highlight = 0f
			titles.indices.forEach { index ->
				titles[index] = titles[index].copy(highlight = 0f)
			}
			applyTitleAlpha()
			return
		}
		if (activeVisitSlot >= 0 && activeVisitSlot != visit.slot) pendingReplace += activeVisitSlot
		if (activeVisitSlot != visit.slot) visitedTargets += visit.slot
		activeVisitSlot = visit.slot
		targetId = visit.slot
		highlight = SharkFinRoutes.highlightAmount(visit, routeTime, duration)
		titles.indices.forEach { index ->
			val slot = titles[index]
			val glow = if (slot.id == visit.slot) highlight else 0f
			titles[index] = slot.copy(highlight = glow)
		}
		applyTitleAlpha()
	}

	private fun applyTitleAlpha() {
		titles.indices.forEach { index ->
			val slot = titles[index]
			titles[index] = slot.copy(alpha = layoutAlpha)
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
				layoutIndex = (layoutIndex + 1) % book.layouts.size
				loopsOnLayout = 0
				routeTime = 0f
				pendingReplace.clear()
				activeVisitSlot = -1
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

	private fun replaceFinishedTitles() {
		if (fade != Fade.NONE || pendingReplace.isEmpty()) return
		val layout = currentLayout()
		val upcoming = layout.visits.firstOrNull { visit ->
			val duration = SharkFinRoutes.duration(layout)
			val t = routeTime
			(visit.start >= t && visit.start - t < 1.2f) || (visit.start + duration - t < 1.2f)
		}?.slot
		val done = pendingReplace.filter { it != activeVisitSlot && it != upcoming }
		done.forEach { slotId ->
			pendingReplace.remove(slotId)
			val next = pool.next(slotTitles.values.toSet()) ?: return@forEach
			slotTitles[slotId] = next
		}
		if (done.isNotEmpty()) placeLayoutTitles()
	}

	private fun placeLayoutTitles() {
		val layout = currentLayout()
		val scaleX = width / book.refWidth
		val scaleY = height / book.refHeight
		titles.clear()
		layout.slots.forEach { slot ->
			val fontSize = SharkFinLook.titleSize(slot.y * scaleY, height)
			val maxWidth = slot.maxWidth * scaleX
			val fitted = fitTitle(slot.id, maxWidth, fontSize) ?: return@forEach
			val source = fitted.first
			val wrapped = fitted.second
			val cx = slot.x * scaleX
			val cy = slot.y * scaleY
			titles += TitleSlot(
				id = slot.id,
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
				anchorIndex = slot.id,
			)
		}
	}

	private fun fitTitle(slotId: Int, maxWidth: Float, fontSize: Float): Pair<String, TitleLayout>? {
		repeat(12) {
			val source = slotTitles[slotId] ?: pool.next(slotTitles.values.toSet()) ?: return null
			val wrapped = SharkFinMotion.wrapTitle(
				text = source,
				maxWidth = maxWidth,
				lineHeight = fontSize * 1.15f,
				measureWidth = { measure(it, fontSize) },
			)
			if (wrapped != null && wrapped.text.lines().size <= 2) {
				slotTitles[slotId] = source
				return source to wrapped
			}
			slotTitles.remove(slotId)
		}
		return null
	}

	private fun recordWake() {
		wake.addLast(FinPoint(finX, finY))
		val keep = if (highlight > 0.2f) 40 else 78
		while (wake.size > keep) wake.removeFirst()
	}

	private fun pruneWake() {
		val target = titles.firstOrNull { it.id == targetId && it.highlight > 0.05f } ?: return
		wake.removeAll { point -> wakeInsideTitle(point, target) }
	}

	private fun wakeInsideTitle(point: FinPoint, target: TitleSlot): Boolean {
		val scale = SharkFinLook.titleScale(target.highlight, target.fontSize, height)
		val halfW = target.width * scale / 2f + 12f
		val halfH = target.height * scale / 2f + 22f
		val cx = target.x + target.width / 2f
		val cy = target.y + target.height / 2f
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
		const val LOOPS_BEFORE_FADE = 2
		const val FADE_SECONDS = 1.2f
		const val MIRROR_BLEND_SECONDS = 0.18f

		// Used only until the shared routes asset is loaded by the screensaver.
		const val SAMPLE_ROUTES = """
			{"refWidth":1920,"refHeight":1080,"layouts":[{"duration":8,"slots":[{"id":0,"x":420,"y":360,"maxWidth":240},{"id":1,"x":1200,"y":420,"maxWidth":220}],"waypoints":[{"t":0,"x":700,"y":500},{"t":2,"x":1100,"y":500},{"t":4,"x":1100,"y":760},{"t":6,"x":700,"y":760}],"visits":[{"slot":1,"start":1,"end":3.5}]}]}
		"""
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
