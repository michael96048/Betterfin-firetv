package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.screensaver.FinPoint
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinLook
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinMotion
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinRoutes
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinSimulation
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitlePool
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitles
import org.jellyfin.androidtv.betterfin.screensaver.TitleSlot
import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import kotlin.math.hypot
import kotlin.random.Random

class SharkFinScreensaverTests : FunSpec({
	test("empty title cache uses the generic fallback list") {
		SharkFinTitles.choose(emptyList()) shouldBe SharkFinTitles.fallback
		SharkFinTitles.choose(listOf("  ", "")) shouldBe SharkFinTitles.fallback
	}

	test("cached movie and series names are used without duplicates") {
		val chosen = SharkFinTitles.choose(listOf("Harbor Lights", "Harbor Lights", "Open Water"))
		chosen.shouldContainAll(listOf("Harbor Lights", "Open Water"))
		chosen.distinct().size shouldBe chosen.size
		(chosen.size >= SharkFinTitles.DISPLAY_COUNT) shouldBe true
	}

	test("long titles wrap to two lines and are never cut with an ellipsis") {
		val wrapped = SharkFinMotion.wrapTitle(
			text = "The Long Library Title",
			maxWidth = 160f,
			lineHeight = 32f,
			measureWidth = { it.length * 12f },
		)
		(wrapped != null) shouldBe true
		wrapped!!.text.contains("…") shouldBe false
		wrapped.text.contains('\n') shouldBe true
		(wrapped.text.replace("\n", " ").contains("Library")) shouldBe true
	}

	test("title placement stays inside the safe area with no overlaps across random layouts") {
		repeat(40) { seed ->
			val random = Random(seed)
			val placed = mutableListOf<TitleSlot>()
			repeat(SharkFinTitles.DISPLAY_COUNT) { index ->
				val raw = if (index % 3 == 0) "A longer library title $index" else "Title $index"
				val layout = SharkFinMotion.wrapTitle(raw, SharkFinMotion.maxTitleWidth(1920f), 34f) { it.length * 12f }!!
				val slot = SharkFinMotion.placeTitle(
					id = index,
					layout = layout,
					source = raw,
					fontSize = 28f,
					screenWidth = 1920f,
					screenHeight = 1080f,
					occupied = placed,
					preferred = null,
					usedAnchors = placed.map { it.anchorIndex }.toSet(),
					random = random,
				)
				(slot != null) shouldBe true
				placed += slot!!
			}
			placed.forEach { slot ->
				SharkFinMotion.insideSafeArea(slot, 1920f, 1080f) shouldBe true
				slot.text.contains("…") shouldBe false
			}
			for (i in placed.indices) {
				for (j in i + 1 until placed.size) {
					SharkFinMotion.overlaps(placed[i], placed[j]) shouldBe false
				}
			}
		}
	}

	test("every shared layout clears text, encloses the lit title, and highlights once per visit") {
		val routes = SharkFinRoutes.parse(sharedRoutes())
		routes.layouts.size shouldBe 6
		routes.playbackRate shouldBe 0.75f
		val measure = interMeasure()
		routes.layouts.indices.forEach { layoutIndex ->
			val simulation = SharkFinSimulation(Random(20 + layoutIndex), routes)
			simulation.resize(1920f, 1080f, measure)
			simulation.setTitles(longAndShortTitles())
			simulation.setRoutes(routes)
			simulation.showLayout(layoutIndex)
			val layout = routes.layouts[layoutIndex]
			val realLoopSeconds = SharkFinRoutes.durationMs(layout) / 1000f / routes.playbackRate
			val steps = (realLoopSeconds * 60f).toInt() + 2
			var previous = FinPoint(simulation.finX, simulation.finY)
			val litSlots = mutableSetOf<Int>()
			var activeLit = -1
			val orbit = mutableListOf<FinPoint>()
			repeat(steps) {
				simulation.step(1f / 60f)
				val here = FinPoint(simulation.finX, simulation.finY)
				(hypot(here.x - previous.x, here.y - previous.y) < 12f) shouldBe true
				if (simulation.turning) {
					(simulation.widthScale >= 0.25f) shouldBe true
				} else {
					(simulation.widthScale >= 0.55f) shouldBe true
				}
				SharkFinLook.finDraw(simulation).spriteCount shouldBe 1
				if (simulation.velocityX > 0.5f) simulation.mirroredFin() shouldBe true
				if (simulation.velocityX < -0.5f) simulation.mirroredFin() shouldBe false
				(simulation.narrowPhaseMs <= 400f) shouldBe true
				val names = simulation.titles.map { it.source }
				names.distinct().size shouldBe names.size
				simulation.titles.forEach { slot ->
					slot.text.contains("…") shouldBe false
					val spec = layout.slots[slot.id]
					if (spec.target) (slot.text.contains('\n')) shouldBe false
					(slot.text.lines().size <= 2) shouldBe true
				}
				val drawnWidth = simulation.finWidth * simulation.widthScale
				val fin = SharkFinMotion.finBounds(here, drawnWidth, simulation.finHeight)
				simulation.titles.filter { it.alpha >= 0.35f }.forEach { title ->
					val box = textBox(title, simulation.height)
					SharkFinMotion.rectsOverlap(fin.left, fin.top, fin.right, fin.bottom, box[0], box[1], box[2], box[3]) shouldBe false
				}
				val lit = simulation.titles.filter { it.highlight > 0.2f }
				(lit.size <= 1) shouldBe true
				if (lit.isEmpty()) {
					if (activeLit >= 0) {
						val title = simulation.titles.first { it.id == activeLit }
						titleEnclosed(orbit, title) shouldBe true
					}
					activeLit = -1
					orbit.clear()
				} else {
					val title = lit.single()
					if (activeLit != title.id) {
						(title.id in litSlots) shouldBe false
						litSlots += title.id
						activeLit = title.id
						orbit.clear()
					}
					orbit += here
				}
				previous = here
			}
			if (activeLit >= 0) {
				val title = simulation.titles.first { it.id == activeLit }
				titleEnclosed(orbit, title) shouldBe true
			}
			litSlots shouldBe layout.visits.map { it.slot }.toSet()
		}
	}

	test("a turn draws one fin and the narrow phase stays under 400 ms") {
		val routes = SharkFinRoutes.parse(sharedRoutes())
		val simulation = SharkFinSimulation(Random(8), routes)
		simulation.resize(1920f, 1080f, interMeasure())
		simulation.setRoutes(routes)
		simulation.showLayout(0)
		var longestNarrow = 0f
		var sawTurn = false
		repeat(1800) {
			simulation.step(1f / 60f)
			SharkFinLook.finDraw(simulation).spriteCount shouldBe 1
			if (simulation.turning) sawTurn = true
			longestNarrow = maxOf(longestNarrow, simulation.narrowPhaseMs)
			if (!simulation.turning) (simulation.widthScale >= 0.55f) shouldBe true
		}
		sawTurn shouldBe true
		(longestNarrow <= 400f) shouldBe true
		(longestNarrow > 0f) shouldBe true
	}

	test("titles too long for a narrow slot move to a wider slot or are skipped") {
		val routes = SharkFinRoutes.parse(sharedRoutes())
		val simulation = SharkFinSimulation(Random(4), routes)
		simulation.resize(1920f, 1080f, interMeasure())
		simulation.setTitles(listOf("A Very Long Library Title That Needs Room", "Open Water", "Harbor Lights") + SharkFinTitles.fallback)
		simulation.setRoutes(routes)
		simulation.showLayout(0)
		simulation.titles.map { it.source }.distinct().size shouldBe simulation.titles.size
		simulation.titles.forEach { slot ->
			slot.text.contains("…") shouldBe false
			(slot.width <= routes.layouts[0].slots[slot.id].maxWidth + 1f) shouldBe true
		}
	}

	test("title pool does not redraw a title that is already visible") {
		val pool = SharkFinTitlePool(listOf("One", "Two", "Three", "Four"), Random(2))
		val visible = mutableSetOf<String>()
		repeat(4) {
			val next = pool.next(visible)!!
			(next in visible) shouldBe false
			visible += next
		}
		visible.size shouldBe 4
	}
})

private fun sharedRoutes(): String {
	val candidates = listOf(
		File("src/main/assets/betterfin/screensaver_routes.json"),
		File("app/src/main/assets/betterfin/screensaver_routes.json"),
	)
	return candidates.first { it.isFile }.readText()
}

private fun longAndShortTitles(): List<String> = listOf(
	"Harbor Lights",
	"Northbound",
	"The Quiet Reef",
	"Evening Tide",
	"Signal Fire",
	"Blue Meridian",
	"Last Ferry",
	"Open Water",
	"Cedar Lane",
	"Midnight Atlas",
	"Copper Sky",
	"Second Wind",
	"A Longer Wrapped Library Title",
)

private fun interMeasure(): (String, Float) -> Float {
	val file = listOf(
		File("src/main/res/font/inter_regular.ttf"),
		File("app/src/main/res/font/inter_regular.ttf"),
	).first { it.isFile }
	val base = Font.createFont(Font.TRUETYPE_FONT, file)
	val context = FontRenderContext(null, true, true)
	return { text, size ->
		base.deriveFont(size).getStringBounds(text, context).width.toFloat()
	}
}

private fun textBox(title: TitleSlot, screenHeight: Float): FloatArray {
	val scale = SharkFinLook.titleScale(title.highlight, title.fontSize, screenHeight, title.maxHighlightScale)
	val cx = title.x + title.width / 2f
	val cy = title.y + title.height / 2f
	val halfW = title.width * scale / 2f
	val halfH = title.fontSize * scale * title.text.lines().size / 2f
	val caption = if (title.highlight > 0.55f) 42f * SharkFinLook.scaleY(screenHeight) else 0f
	return floatArrayOf(cx - halfW, cy - halfH - caption, cx + halfW, cy + halfH)
}

private fun titleEnclosed(orbit: List<FinPoint>, title: TitleSlot): Boolean {
	if (orbit.size < 8) return false
	val cx = title.baseX + title.width / 2f
	val cy = title.baseY + title.height / 2f
	val left = orbit.any { it.x < cx - 8f }
	val right = orbit.any { it.x > cx + 8f }
	val above = orbit.any { it.y < cy - 8f }
	val below = orbit.any { it.y > cy + 8f }
	return left && right && above && below
}
