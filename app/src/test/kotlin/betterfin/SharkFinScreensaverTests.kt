package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinLook
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinMotion
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinRoutes
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinSimulation
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitlePool
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitles
import org.jellyfin.androidtv.betterfin.screensaver.TitleSlot
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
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

	test("sample routes play back with tangent heading, visit highlights, and a width floor") {
		val routes = SharkFinRoutes.parse(sampleRoutes())
		val simulation = SharkFinSimulation(Random(11), routes)
		simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
		simulation.setTitles(SharkFinTitles.fallback)
		simulation.setRoutes(routes)

		val layout = routes.layouts.first()
		var previousX = simulation.finX
		var previousY = simulation.finY
		var litVisits = 0
		var wasLit = false
		repeat(240) { step ->
			simulation.step(1f / 30f)
			val pose = SharkFinRoutes.poseAt(layout, step / 30f + 1f / 30f, 1f, 1f)
			(abs(simulation.finX - pose.x) < 1.5f) shouldBe true
			(abs(simulation.finY - pose.y) < 1.5f) shouldBe true
			val travelHeading = atan2(simulation.finY - previousY, simulation.finX - previousX)
			if (kotlin.math.hypot(simulation.finX - previousX, simulation.finY - previousY) > 0.8f) {
				(abs(SharkFinRoutes.wrapForTest(travelHeading - simulation.headingAngle)) < 0.35f) shouldBe true
			}
			(simulation.facing * simulation.velocityX <= 0.5f) shouldBe true
			(simulation.widthScale >= SharkFinRoutes.WIDTH_FLOOR) shouldBe true
			(simulation.finWidth > 100f) shouldBe true
			val lit = simulation.titles.filter { it.highlight > 0.05f }
			(lit.size <= 1) shouldBe true
			val visit = SharkFinRoutes.visitAt(layout, simulation.time)
			if (visit == null) {
				lit.size shouldBe 0
				wasLit = false
			} else {
				simulation.targetId shouldBe visit.slot
				if (lit.isNotEmpty()) {
					lit.single().id shouldBe visit.slot
					if (!wasLit) litVisits += 1
					wasLit = true
				}
			}
			simulation.titles.forEach { slot ->
				val spec = layout.slots.first { it.id == slot.id }
				(slot.width <= spec.maxWidth + 1f) shouldBe true
				(slot.text.lines().size <= 2) shouldBe true
				slot.text.contains("…") shouldBe false
			}
			previousX = simulation.finX
			previousY = simulation.finY
		}
		(litVisits >= 2) shouldBe true
		SharkFinLook.titleCopies() shouldBe 1
	}

	test("a title is replaced only after its visit ends") {
		val routes = SharkFinRoutes.parse(sampleRoutes())
		val simulation = SharkFinSimulation(Random(3), routes)
		simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
		simulation.setTitles(SharkFinTitles.fallback)
		simulation.setRoutes(routes)
		val slot = 1
		var during: String? = null
		repeat(90) {
			simulation.step(1f / 30f)
			val title = simulation.titles.first { it.id == slot }.source
			if (simulation.targetId == slot && simulation.highlight > 0.5f) {
				if (during == null) during = title
				title shouldBe during
			}
		}
		(during != null) shouldBe true
		repeat(90) { simulation.step(1f / 30f) }
		val after = simulation.titles.first { it.id == slot }.source
		(after != during) shouldBe true
	}

	test("layouts fade to the next route after a few loops") {
		val routes = SharkFinRoutes.parse(sampleRoutes())
		val simulation = SharkFinSimulation(Random(5), routes)
		simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
		simulation.setRoutes(routes)
		simulation.layoutIndex shouldBe 0
		repeat(30 * 8 * SharkFinSimulation.LOOPS_BEFORE_FADE + 10) {
			simulation.step(1f / 30f)
		}
		var sawFade = false
		repeat(90) {
			simulation.step(1f / 30f)
			if (simulation.layoutAlpha < 0.95f) sawFade = true
		}
		sawFade shouldBe true
		repeat(60) { simulation.step(1f / 30f) }
		simulation.layoutIndex shouldBe 1
		(simulation.layoutAlpha > 0.9f) shouldBe true
	}

	test("vertical travel keeps the fin at least 55 percent wide") {
		(SharkFinRoutes.widthScale(0f) >= 0.55f) shouldBe true
		(SharkFinRoutes.widthScale(0.2f) >= 0.55f) shouldBe true
		(SharkFinRoutes.widthScale(1f) >= 0.99f) shouldBe true
		val routes = SharkFinRoutes.parse(sampleRoutes())
		val simulation = SharkFinSimulation(Random(2), routes)
		simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
		simulation.setRoutes(routes)
		repeat(240) {
			simulation.step(1f / 30f)
			(simulation.widthScale >= 0.55f) shouldBe true
			if (abs(cos(simulation.headingAngle)) < 0.2f) {
				(simulation.widthScale >= 0.55f) shouldBe true
			}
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

private fun sampleRoutes(): String {
	val stream = checkNotNull(SharkFinScreensaverTests::class.java.classLoader)
		.getResourceAsStream("betterfin/sample_routes.json")
	return stream.bufferedReader().use { it.readText() }
}

private fun SharkFinRoutes.wrapForTest(angle: Float): Float {
	var wrapped = angle
	while (wrapped > Math.PI) wrapped -= (Math.PI * 2.0).toFloat()
	while (wrapped < -Math.PI) wrapped += (Math.PI * 2.0).toFloat()
	return wrapped
}
