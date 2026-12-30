package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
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
	var headingAngle = Math.PI.toFloat()
		private set
	var velocityX = 0f
		private set
	var velocityY = 0f
		private set
	var turnRate = 0f
		private set
	var dimmedTitleId = -1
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
	private var orbitCenter = FinPoint(0f, 0f)
	private var orbitStart = 45f
	private var orbitSweep = -320f
	private var orbitAngle = 45f
	private var route = emptyList<FinPoint>()
	private var routeIndex = 0
	private var fadeId = -1
	private var skipCruise = false
	private var fadeAge = 0f
	private var leftTargetAt = 0f
	private var hasLeftTarget = false
	private var mirrored = false
	private var cruiseRegion = -1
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

	fun mirroredFin(): Boolean = mirrored

	fun step(dt: Float) {
		if (width <= 0f) return
		time += dt
		phaseTime += dt
		stepMotion(dt)
		updateTitleMotion()
		if (highlight > 0f && !finClearOfHighlight(this)) {
			highlight = 0f
			updateTitleMotion()
		}
		updateFade(dt)
		val drifted = titles.firstOrNull { title ->
			title.alpha >= 0.35f && SharkFinPath.hitsTitle(FinPoint(finX, finY), finWidth, finHeight, title, 0f)
		}
		if (drifted != null) dimTitle(drifted.id)
		restoreDimmedTitle()
		pruneWake()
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
		dimmedTitleId = -1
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
		headingAngle = Math.PI.toFloat()
		facing = 1f
		mirrored = false
		velocityX = -swimSpeed()
		velocityY = 0f
		nudgeOffTitles()
		beginVisit()
	}

	private fun beginVisit() {
		if (beginCruise()) return
		if (regionCursor >= regionOrder.size) {
			regionOrder = SharkFinMotion.shuffledRegions(random)
			regionCursor = 0
		}
		val missing = regions.indices.filter { it !in visitedRegions }
		val regionIndex = if (missing.isNotEmpty() && time > 24f) missing.first() else regionOrder[regionCursor++]
		val region = regions[regionIndex]
		val recent = visitedTargets.takeLast(4).toSet()
		val candidates = titles.filter { it.alpha > 0.85f && it.id != fadeId }
		val fresh = candidates.filter { it.id !in recent }.ifEmpty { candidates }
		val ordered = fresh.sortedBy { slot ->
			val dx = slot.x + slot.width / 2f - region.x
			val dy = slot.y + slot.height / 2f - region.y
			dx * dx + dy * dy
		}
		for (target in ordered) {
			if (beginTarget(target, allowBlocked = false)) return
		}
		ordered.firstOrNull()?.let { beginTarget(it, allowBlocked = true) }
	}

	private fun beginTarget(target: TitleSlot, allowBlocked: Boolean): Boolean {
		targetId = target.id
		route = emptyList()
		prepareOrbit(target)
		val entries = listOf(orbitStart, orbitStart + 180f, 90f, 270f)
		for (entryDegrees in entries) {
			if (tryRoute(target, entryDegrees)) return true
		}
		if (!allowBlocked) {
			targetId = -1
			return false
		}
		val blocker = firstBlocker()
		if (blocker != null) dimTitle(blocker.id)
		tryRoute(target, orbitStart)
		if (route.isEmpty()) {
			route = listOf(FinPoint(finX, finY), orbitPoint(orbitStart))
		}
		visitedTargets += target.id
		phase = Phase.APPROACH
		phaseTime = 0f
		highlight = 0f
		labelVisible = false
		return true
	}

	private fun tryRoute(target: TitleSlot, entryDegrees: Float): Boolean {
		orbitStart = entryDegrees
		orbitSweep = if (orbitStart < 180f) -320f else 320f
		orbitAngle = orbitStart
		val entry = orbitPoint(orbitStart)
		val tangent = SharkFinPath.headingTo(entry, orbitPoint(orbitStart + if (orbitSweep < 0f) -10f else 10f))
		val planned = SharkFinPath.planRoute(
			RouteQuery(
				start = FinPoint(finX, finY),
				startHeading = headingAngle,
				end = entry,
				endHeading = tangent,
				titles = planningTitles(target),
				ignoreId = -1,
				finWidth = finWidth,
				finHeight = finHeight,
				margin = routeMargin(),
				screenWidth = width,
				screenHeight = height,
			),
		) ?: return false
		val cruised = cruiseMissingRegion(planned, entry, tangent, target)
		if (!SharkFinPath.orbitClear(
				orbitCenter,
				orbitRadiusX,
				orbitBack,
				orbitFront,
				titles,
				target.id,
				finWidth,
				finHeight,
				routeMargin(),
				width,
				height,
			)
		) {
			return false
		}
		if (!orbitFitsHighlight()) return false
		val rawX = target.x + target.width / 2f
		val rawY = target.y + target.height / 2f
		if (abs(orbitCenter.x - rawX) > 28f * scale() || abs(orbitCenter.y - rawY) > 20f * scale()) return false
		if (rawY < SharkFinMotion.waterTop(height, finHeight) + orbitBack + 8f * scale()) return false
		route = cruised
		routeIndex = 0
		if (visitedTargets.lastOrNull() != target.id) visitedTargets += target.id
		phase = Phase.APPROACH
		phaseTime = 0f
		highlight = 0f
		labelVisible = false
		return true
	}

	private fun prepareOrbit(target: TitleSlot) {
		val scale = SharkFinLook.highlightSize(target.fontSize, height) / target.fontSize.coerceAtLeast(1f)
		val highlightWidth = target.width * scale
		val highlightHeight = target.height * scale
		val radii = SharkFinMotion.orbitRadii(highlightWidth, highlightHeight, finWidth, finHeight, width, height)
		orbitRadiusX = radii.first
		orbitBack = radii.second
		orbitFront = radii.third
		val rawX = target.x + target.width / 2f
		val rawY = target.y + target.height / 2f
		val halfFin = finWidth / 2f
		val left = SharkFinMotion.safeInset(width) + halfFin + orbitRadiusX
		val right = width - SharkFinMotion.safeInset(width) - halfFin - orbitRadiusX
		val top = SharkFinMotion.waterTop(height, finHeight) + orbitBack
		val bottom = height - SharkFinMotion.safeInset(height) - finHeight * 0.42f - orbitFront
		orbitCenter = FinPoint(
			if (left <= right) rawX.coerceIn(left, right) else rawX,
			if (top <= bottom) rawY.coerceIn(top, bottom) else rawY,
		)
		shiftOrbitFromNeighbors(target.id)
		orbitStart = if (regionCursor % 2 == 0) 45f else 225f
	}

	private fun shiftOrbitFromNeighbors(ignoreId: Int) {
		repeat(4) {
			val hit = titles.firstOrNull { title ->
				title.id != ignoreId && title.alpha >= 0.35f && orbitHitsTitle(title)
			} ?: return
			val hx = hit.x + hit.width / 2f
			val hy = hit.y + hit.height / 2f
			val dx = orbitCenter.x - hx
			val dy = orbitCenter.y - hy
			orbitCenter = FinPoint(
				orbitCenter.x + dx.coerceIn(-28f, 28f),
				orbitCenter.y + dy.coerceIn(-18f, 18f),
			)
		}
	}

	private fun orbitHitsTitle(title: TitleSlot): Boolean {
		for (step in 0 until 16) {
			val point = orbitPoint(step * 22.5f)
			if (SharkFinPath.hitsTitle(point, finWidth, finHeight, title, routeMargin())) return true
		}
		return false
	}

	private fun stepMotion(dt: Float) {
		when (phase) {
			Phase.APPROACH -> stepApproach(dt)
			Phase.CIRCLE -> stepCircle(dt)
			Phase.CRUISE -> stepCruise(dt)
		}
	}

	private fun beginCruise(): Boolean {
		if (skipCruise) {
			skipCruise = false
			return false
		}
		if (time <= 4f) return false
		val missing = regions.indices.filter { it !in visitedRegions }
		if (missing.isEmpty()) return false
		var planned: List<FinPoint>? = null
		cruiseRegion = -1
		for (regionIndex in missing) {
			val via = cruisePoint(regionIndex) ?: continue
			planned = SharkFinPath.planRoute(
				RouteQuery(
					start = FinPoint(finX, finY),
					startHeading = headingAngle,
					end = via,
					endHeading = headingAngle,
					titles = titles,
					ignoreId = -1,
					finWidth = finWidth,
					finHeight = finHeight,
					margin = routeMargin(),
					screenWidth = width,
					screenHeight = height,
				),
			)
			if (planned != null) {
				cruiseRegion = regionIndex
				break
			}
		}
		if (planned == null) {
			val missingIndex = missing.firstOrNull() ?: return false
			val via = cruisePoint(missingIndex) ?: return false
			planned = listOf(FinPoint(finX, finY), via)
			cruiseRegion = missingIndex
		}
		route = planned
		routeIndex = 0
		phase = Phase.CRUISE
		phaseTime = 0f
		highlight = 0f
		return true
	}

	private fun stepCruise(dt: Float) {
		if (pathBlockedAhead()) replanCruise()
		val look = SharkFinPath.lookahead(route, routeIndex, FinPoint(finX, finY), SharkFinPath.LOOKAHEAD * scale())
		routeIndex = look.second
		swimToward(look.first, dt)
		val end = route.lastOrNull() ?: return
		val inRegion = cruiseRegion >= 0 &&
			SharkFinMotion.regionIndex(FinPoint(finX, finY), width, height) == cruiseRegion
		val arrived = inRegion || SharkFinPath.distance(FinPoint(finX, finY), end) < 90f * scale()
		if (arrived || phaseTime > 14f) {
			skipCruise = true
			phase = Phase.APPROACH
			beginVisit()
		}
	}

	private fun stepApproach(dt: Float) {
		if (pathBlockedAhead()) replanApproach()
		val look = SharkFinPath.lookahead(route, routeIndex, FinPoint(finX, finY), SharkFinPath.LOOKAHEAD * scale())
		routeIndex = look.second
		swimToward(look.first, dt)
		val entry = route.lastOrNull() ?: orbitPoint(orbitStart)
		val remaining = SharkFinPath.distance(FinPoint(finX, finY), entry)
		highlight = 0f
		val arrive = 72f * scale()
		val nearOrbit = SharkFinPath.distance(FinPoint(finX, finY), orbitPoint(nearestOrbitAngle())) < 64f * scale()
		if (remaining < arrive || (phaseTime > 1.2f && nearOrbit)) {
			phase = Phase.CIRCLE
			phaseTime = 0f
			orbitAngle = nearestOrbitAngle()
		} else if (phaseTime > 16f) {
			beginVisit()
		}
	}

	private fun stepCircle(dt: Float) {
		val direction = if (orbitSweep < 0f) -1f else 1f
		val radius = ((orbitRadiusX + orbitFront) / 2f).coerceAtLeast(SharkFinPath.MIN_TURN_RADIUS * scale())
		val nearest = nearestOrbitAngle()
		val onOrbit = SharkFinPath.distance(FinPoint(finX, finY), orbitPoint(nearest)) < 36f * scale()
		orbitAngle += direction * (swimSpeed() / radius) * dt * (180f / Math.PI.toFloat())
		val traveled = abs(orbitAngle - orbitStart)
		val look = if (onOrbit) orbitPoint(nearest + direction * 16f) else orbitPoint(nearest)
		swimToward(look, dt)
		val nearOrbit = SharkFinPath.distance(FinPoint(finX, finY), orbitPoint(nearestOrbitAngle())) < 70f * scale()
		highlight = when {
			!nearOrbit || !finClearOfHighlight(this) -> 0f
			traveled < 250f -> 1f
			else -> (1f - (traveled - 250f) / 70f).coerceIn(0f, 1f)
		}
		if (traveled >= 320f) {
			leftTargetAt = time
			hasLeftTarget = true
			highlight = 0f
			labelVisible = false
			beginVisit()
		}
	}

	private fun swimToward(target: FinPoint, dt: Float) {
		val desired = guidedHeading(target)
		val previous = headingAngle
		val maxStep = SharkFinPath.maxTurnStep(swimSpeed(), SharkFinPath.MIN_TURN_RADIUS * scale(), dt)
		headingAngle = SharkFinPath.wrapAngle(SharkFinPath.turnToward(headingAngle, desired, maxStep))
		turnRate = SharkFinPath.angleDelta(previous, headingAngle) / dt.coerceAtLeast(0.001f)
		facing = SharkFinPath.facingForHeading(headingAngle)
		updateMirror()
		velocityX = cos(headingAngle) * swimSpeed()
		velocityY = sin(headingAngle) * swimSpeed()
		val next = advanceAlongHeading(dt)
		finX = next.x
		finY = next.y
		finWidth = SharkFinLook.finWidth(finY, height)
		finHeight = SharkFinLook.finHeight(finWidth)
		if (!SharkFinMotion.finInsideWater(FinPoint(finX, finY), finWidth, finHeight, width, height)) {
			val pulled = pullBackIntoWater()
			finX = pulled.x
			finY = pulled.y
			finWidth = SharkFinLook.finWidth(finY, height)
			finHeight = SharkFinLook.finHeight(finWidth)
		}
		val hit = titles.firstOrNull { title ->
			title.alpha >= 0.35f && SharkFinPath.hitsTitle(FinPoint(finX, finY), finWidth, finHeight, title, 0f)
		}
		if (hit != null) dimTitle(hit.id)
		recordWake()
	}

	private fun guidedHeading(target: FinPoint): Float {
		var desired = SharkFinPath.headingTo(FinPoint(finX, finY), target)
		if (phase == Phase.CIRCLE) desired = circleHeading(desired)
		val lookAhead = if (phase == Phase.CIRCLE) 48f else 108f
		val probe = SharkFinPath.offset(FinPoint(finX, finY), desired, lookAhead * scale())
		if (!SharkFinPath.poseClear(probe, titles, ignoreForAvoidance(), finWidth, finHeight, 6f * scale())) {
			val left = SharkFinPath.sideClear(
				FinPoint(finX, finY),
				headingAngle - 0.8f,
				titles,
				ignoreForAvoidance(),
				finWidth,
				finHeight,
				6f * scale(),
			)
			val right = SharkFinPath.sideClear(
				FinPoint(finX, finY),
				headingAngle + 0.8f,
				titles,
				ignoreForAvoidance(),
				finWidth,
				finHeight,
				6f * scale(),
			)
			desired = SharkFinPath.nearerSide(headingAngle, left, right)
		}
		return wallHeading(desired)
	}

	private fun wallHeading(desired: Float): Float {
		val ahead = SharkFinPath.offset(FinPoint(finX, finY), headingAngle, 150f * scale())
		if (inWater(ahead)) return desired
		val options = floatArrayOf(
			headingAngle + 0.45f,
			headingAngle - 0.45f,
			headingAngle + 0.9f,
			headingAngle - 0.9f,
			headingAngle + 1.35f,
			headingAngle - 1.35f,
			0f,
			Math.PI.toFloat(),
			1.2f,
			-1.2f,
			desired,
		)
		for (option in options) {
			val probe = SharkFinPath.offset(FinPoint(finX, finY), option, 120f * scale())
			if (!inWater(probe)) continue
			if (!SharkFinPath.poseClear(probe, titles, -1, finWidth, finHeight, 8f * scale())) continue
			if (phase == Phase.CIRCLE && !wallKeepsHighlightClear(probe)) continue
			return option
		}
		return SharkFinPath.headingTo(FinPoint(finX, finY), FinPoint(width / 2f, height * 0.55f))
	}

	private fun wallKeepsHighlightClear(point: FinPoint): Boolean {
		val previousX = finX
		val previousY = finY
		finX = point.x
		finY = point.y
		val clear = finClearOfHighlight(this)
		finX = previousX
		finY = previousY
		return clear
	}

	private fun ignoreForAvoidance(): Int = -1

	private fun recordWake() {
		val point = FinPoint(finX, finY)
		val target = titles.firstOrNull { it.id == targetId && it.highlight > 0.05f }
		if (target != null && wakeInsideTitle(point, target)) {
			if (wake.isNotEmpty()) wake.removeLast()
			return
		}
		wake.addLast(point)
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

	private fun updateTitleMotion() {
		for (index in titles.indices) {
			val moved = SharkFinMotion.moved(titles[index], time, width, height)
			val glow = when {
				moved.id == targetId && labelVisible -> highlight
				moved.id == targetId -> highlight * 0.35f
				else -> 0f
			}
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
				val occupied = titles.map { SharkFinMotion.regionIndex(FinPoint(it.x, it.y), width, height) }.toSet()
				val free = regions.indices.filter { it !in occupied }
				val regionIndex = free.randomOrNull(random) ?: regions.indices.random(random)
				placeNextTitle(preferred = regions.getOrNull(regionIndex), alpha = 0f)
			}
			return
		}
		titles.filter { it.alpha < 1f && it.id != fadeId && it.id != dimmedTitleId }.forEach { slot ->
			val nextAlpha = (slot.alpha + dt / 1.4f).coerceAtMost(1f)
			if (titleBlocksLane(slot)) return@forEach
			setAlpha(slot.id, nextAlpha)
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
		repeat(SharkFinTitles.DISPLAY_COUNT + 8) {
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
			if (titleBlocksLane(placed)) return@repeat
			nextId += 1
			titles += placed
			return
		}
	}

	private fun titleBlocksLane(slot: TitleSlot): Boolean {
		if (SharkFinPath.hitsTitle(FinPoint(finX, finY), finWidth, finHeight, slot, 48f * scale(), ignoreAlpha = true)) {
			return true
		}
		if (route.any { SharkFinPath.hitsTitle(it, finWidth, finHeight, slot, 28f * scale(), ignoreAlpha = true) }) {
			return true
		}
		if (phase == Phase.CIRCLE) {
			for (step in 0 until 12) {
				val orbit = orbitPoint(orbitAngle + step * 30f)
				if (SharkFinPath.hitsTitle(orbit, finWidth, finHeight, slot, 24f * scale(), ignoreAlpha = true)) {
					return true
				}
			}
		}
		return false
	}

	private fun pathBlockedAhead(): Boolean {
		val from = routeIndex.coerceAtMost((route.size - 1).coerceAtLeast(0))
		val until = (from + 8).coerceAtMost(route.size)
		for (index in from until until) {
			if (!SharkFinPath.poseClear(route[index], titles, -1, finWidth, finHeight, 8f * scale())) return true
		}
		return false
	}

	private fun replanApproach() {
		val target = titles.firstOrNull { it.id == targetId } ?: return
		tryRoute(target, orbitStart)
	}

	private fun replanCruise() {
		val end = route.lastOrNull() ?: return
		val planned = SharkFinPath.planRoute(
			RouteQuery(
				start = FinPoint(finX, finY),
				startHeading = headingAngle,
				end = end,
				endHeading = headingAngle,
				titles = titles,
				ignoreId = -1,
				finWidth = finWidth,
				finHeight = finHeight,
				margin = routeMargin(),
				screenWidth = width,
				screenHeight = height,
			),
		) ?: return
		route = planned
		routeIndex = 0
	}

	private fun firstBlocker(): TitleSlot? {
		return titles.firstOrNull { title ->
			title.id != targetId && title.alpha >= 0.35f &&
				route.any { SharkFinPath.hitsTitle(it, finWidth, finHeight, title, routeMargin()) }
		} ?: titles.firstOrNull { it.id != targetId && it.alpha >= 0.35f }
	}

	private fun dimTitle(id: Int) {
		dimmedTitleId = id
		setAlpha(id, 0.28f)
	}

	private fun restoreDimmedTitle() {
		if (dimmedTitleId < 0) return
		val slot = titles.firstOrNull { it.id == dimmedTitleId } ?: run {
			dimmedTitleId = -1
			return
		}
		if (SharkFinPath.hitsTitle(FinPoint(finX, finY), finWidth, finHeight, slot, 28f * scale(), ignoreAlpha = true)) return
		setAlpha(dimmedTitleId, (slot.alpha + 0.08f).coerceAtMost(1f))
		if (slot.alpha >= 0.98f) dimmedTitleId = -1
	}

	private fun updateMirror() {
		if (facing > 0.08f) mirrored = false
		if (facing < -0.08f) mirrored = true
	}

	private fun nudgeOffTitles() {
		repeat(8) {
			val hit = titles.firstOrNull { SharkFinPath.hitsTitle(FinPoint(finX, finY), finWidth, finHeight, it, 8f) }
				?: return
			finY = (finY + 18f).coerceAtMost(height * 0.9f)
			val placed = SharkFinMotion.clampFin(finX, finY, finWidth, finHeight, width, height)
			finX = placed.x
			finY = placed.y
		}
	}

	private fun cruiseMissingRegion(
		planned: List<FinPoint>,
		entry: FinPoint,
		tangent: Float,
		target: TitleSlot,
	): List<FinPoint> {
		val missing = regions.indices.firstOrNull { it !in visitedRegions } ?: return planned
		if (time <= 8f) return planned
		val via = cruisePoint(missing) ?: return planned
		val first = SharkFinPath.planRoute(
			RouteQuery(
				start = FinPoint(finX, finY),
				startHeading = headingAngle,
				end = via,
				endHeading = SharkFinPath.headingTo(via, entry),
				titles = planningTitles(target),
				ignoreId = -1,
				finWidth = finWidth,
				finHeight = finHeight,
				margin = routeMargin(),
				screenWidth = width,
				screenHeight = height,
			),
		) ?: return planned
		val second = SharkFinPath.planRoute(
			RouteQuery(
				start = via,
				startHeading = SharkFinPath.headingTo(via, entry),
				end = entry,
				endHeading = tangent,
				titles = planningTitles(target),
				ignoreId = -1,
				finWidth = finWidth,
				finHeight = finHeight,
				margin = routeMargin(),
				screenWidth = width,
				screenHeight = height,
			),
		) ?: return planned
		return first + second.drop(1)
	}

	private fun cruisePoint(regionIndex: Int): FinPoint? {
		val center = regions.getOrNull(regionIndex) ?: return null
		for (dx in -80..80 step 20) {
			for (dy in -60..60 step 20) {
				val via = SharkFinMotion.clampFin(
					center.x + dx,
					center.y + dy,
					finWidth,
					finHeight,
					width,
					height,
				)
				if (SharkFinMotion.regionIndex(via, width, height) != regionIndex) continue
				if (SharkFinPath.poseClear(via, titles, -1, finWidth, finHeight, routeMargin())) return via
			}
		}
		return SharkFinMotion.clampFin(center.x, center.y, finWidth, finHeight, width, height)
	}

	private fun planningTitles(target: TitleSlot): List<TitleSlot> {
		val scale = SharkFinLook.highlightSize(target.fontSize, height) / target.fontSize.coerceAtLeast(1f)
		val width = target.width * scale
		val heightPx = target.height * scale + 48f * scale()
		val cx = target.x + target.width / 2f
		val cy = target.y + target.height / 2f
		return titles.map { slot ->
			if (slot.id != target.id) slot
			else slot.copy(
				x = cx - width / 2f,
				y = cy - heightPx / 2f,
				width = width,
				height = heightPx,
				alpha = 1f,
			)
		}
	}

	private fun orbitFitsHighlight(): Boolean {
		val previousX = finX
		val previousY = finY
		for (step in 0 until 24) {
			val point = orbitPoint(step * 15f)
			finX = point.x
			finY = point.y
			if (!finClearOfHighlight(this)) {
				finX = previousX
				finY = previousY
				return false
			}
		}
		finX = previousX
		finY = previousY
		return true
	}

	private fun circleHeading(desired: Float): Float {
		val target = titles.firstOrNull { it.id == targetId } ?: return desired
		if (finClearOfHighlight(this) && outsideKeepOut(target)) return desired
		return SharkFinPath.headingTo(
			FinPoint(target.x + target.width / 2f, target.y + target.height / 2f),
			FinPoint(finX, finY),
		)
	}

	private fun outsideKeepOut(target: TitleSlot): Boolean {
		val scale = SharkFinLook.titleScale(1f, target.fontSize, height)
		val padX = target.width * scale / 2f + finWidth / 2f + SharkFinLook.FIN_TITLE_GAP * this.scale()
		val padY = target.height * scale / 2f + finHeight * SharkFinLook.FIN_ANCHOR + 56f * this.scale()
		val cx = target.x + target.width / 2f
		val cy = target.y + target.height / 2f
		return abs(finX - cx) >= padX || abs(finY - cy) >= padY
	}

	private fun nearestOrbitAngle(): Float {
		var best = orbitStart
		var bestDist = Float.POSITIVE_INFINITY
		for (step in 0 until 24) {
			val degrees = step * 15f
			val dist = SharkFinPath.distance(FinPoint(finX, finY), orbitPoint(degrees))
			if (dist < bestDist) {
				bestDist = dist
				best = degrees
			}
		}
		return best
	}

	private fun orbitPoint(degrees: Float): FinPoint {
		val raw = SharkFinMotion.orbitPoint(orbitCenter, degrees, width, height, orbitRadiusX, orbitBack, orbitFront)
		return SharkFinMotion.clampFin(raw.x, raw.y, finWidth, finHeight, width, height)
	}

	private fun setAlpha(id: Int, alpha: Float) {
		val index = titles.indexOfFirst { it.id == id }
		if (index >= 0) titles[index] = titles[index].copy(alpha = alpha)
	}

	private fun advanceAlongHeading(dt: Float): FinPoint {
		val step = swimSpeed() * dt
		val proposed = SharkFinPath.offset(FinPoint(finX, finY), headingAngle, step)
		if (inWater(proposed)) return proposed
		var low = 0f
		var high = step
		repeat(8) {
			val mid = (low + high) / 2f
			val point = SharkFinPath.offset(FinPoint(finX, finY), headingAngle, mid)
			if (inWater(point)) low = mid else high = mid
		}
		return SharkFinPath.offset(FinPoint(finX, finY), headingAngle, low)
	}

	private fun inWater(point: FinPoint): Boolean {
		val widthAtPoint = SharkFinLook.finWidth(point.y, height)
		val heightAtPoint = SharkFinLook.finHeight(widthAtPoint)
		return SharkFinMotion.finInsideWater(point, widthAtPoint, heightAtPoint, width, height)
	}

	private fun pullBackIntoWater(): FinPoint {
		var travel = 0f
		repeat(10) {
			travel += 0.6f
			val point = SharkFinPath.offset(FinPoint(finX, finY), headingAngle + Math.PI.toFloat(), travel)
			val widthAtPoint = SharkFinLook.finWidth(point.y, height)
			val heightAtPoint = SharkFinLook.finHeight(widthAtPoint)
			if (SharkFinMotion.finInsideWater(point, widthAtPoint, heightAtPoint, width, height)) return point
		}
		return SharkFinMotion.clampFin(finX, finY, finWidth, finHeight, width, height)
	}

	private fun swimSpeed(): Float = SharkFinPath.SPEED * scale()

	private fun routeMargin(): Float = 18f * scale()

	private fun scale(): Float = SharkFinLook.scaleY(height)

	private enum class Phase { APPROACH, CIRCLE, CRUISE }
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
