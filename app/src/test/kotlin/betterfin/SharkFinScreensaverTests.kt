package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.screensaver.FinPoint
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinMotion
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinSimulation
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitlePool
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitles
import org.jellyfin.androidtv.betterfin.screensaver.TitleSlot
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

	test("centripetal Catmull-Rom passes through the segment endpoints") {
		val start = SharkFinMotion.centripetalCatmullRom(
			FinPoint(0f, 0f),
			FinPoint(10f, 0f),
			FinPoint(20f, 10f),
			FinPoint(30f, 10f),
			0f,
		)
		val end = SharkFinMotion.centripetalCatmullRom(
			FinPoint(0f, 0f),
			FinPoint(10f, 0f),
			FinPoint(20f, 10f),
			FinPoint(30f, 10f),
			1f,
		)
		start.x shouldBe (10f plusOrMinus 0.01f)
		start.y shouldBe (0f plusOrMinus 0.01f)
		end.x shouldBe (20f plusOrMinus 0.01f)
		end.y shouldBe (10f plusOrMinus 0.01f)
	}

	test("title placement stays inside the safe area with no overlaps across random layouts") {
		repeat(40) { seed ->
			val random = Random(seed)
			val placed = mutableListOf<TitleSlot>()
			repeat(SharkFinTitles.DISPLAY_COUNT) { index ->
				val raw = "A very long library title number $index that should be shortened"
				val text = SharkFinMotion.ellipsize(raw, SharkFinMotion.maxTitleWidth(1920f)) { it.length * 14f }
				val width = text.length * 14f
				val slot = SharkFinMotion.placeTitle(
					id = index,
					text = text,
					width = width,
					height = 36f,
					screenWidth = 1920f,
					screenHeight = 1080f,
					occupied = placed,
					preferred = null,
					random = random,
				)
				(slot != null) shouldBe true
				placed += slot!!
			}
			placed.forEach { slot ->
				SharkFinMotion.insideSafeArea(slot, 1920f, 1080f) shouldBe true
			}
			for (i in placed.indices) {
				for (j in i + 1 until placed.size) {
					SharkFinMotion.overlaps(placed[i], placed[j]) shouldBe false
				}
			}
		}
	}

	test("visible screensaver titles stay unique while replacements are drawn") {
		val simulation = SharkFinSimulation(Random(11))
		simulation.resize(1920f, 1080f, 280f, 86f) { text -> text.length * 14f to 36f }
		simulation.setTitles(SharkFinTitles.fallback)
		repeat(900) {
			simulation.step(0.05f)
			val names = simulation.titles.map { it.text }
			names.distinct().size shouldBe names.size
		}
	}

	test("fin path covers all 12 cells and the fin stays fully visible") {
		val simulation = SharkFinSimulation(Random(5))
		val finWidth = 280f
		val finHeight = 86f
		simulation.resize(1920f, 1080f, finWidth, finHeight) { text -> text.length * 14f to 36f }
		simulation.setTitles(SharkFinTitles.fallback)
		repeat(1600) {
			simulation.step(0.05f)
			SharkFinMotion.finFullyVisible(
				center = FinPoint(simulation.finX, simulation.finY),
				finWidth = finWidth,
				finHeight = finHeight,
				screenWidth = 1920f,
				screenHeight = 1080f,
				tiltDegrees = simulation.finTilt,
			) shouldBe true
		}
		simulation.visitedRegions shouldBe (0 until 12).toSet()
	}

	test("rotated fin bounds stay inside the safe area across long runs and while eating") {
		val screens = listOf(1920f to 1080f, 1280f to 720f, 960f to 540f)
		repeat(12) { seed ->
			screens.forEach { (screenWidth, screenHeight) ->
				val finWidth = screenWidth * 0.16f
				val finHeight = finWidth * 86f / 280f
				val simulation = SharkFinSimulation(Random(seed + 20))
				simulation.resize(screenWidth, screenHeight, finWidth, finHeight) { text -> text.length * 12f to 32f }
				simulation.setTitles(SharkFinTitles.fallback)
				repeat(1200) {
					simulation.step(0.05f)
					SharkFinMotion.finFullyVisible(
						center = FinPoint(simulation.finX, simulation.finY),
						finWidth = finWidth,
						finHeight = finHeight,
						screenWidth = screenWidth,
						screenHeight = screenHeight,
						tiltDegrees = simulation.finTilt,
					) shouldBe true
				}
			}
		}
	}

	test("left and right travel at the same slope give mirrored equal tilt") {
		val right = SharkFinMotion.tiltDegrees(12f, 5f)
		val left = SharkFinMotion.tiltDegrees(-12f, 5f)
		right shouldBe (-left plusOrMinus 0.01f)
		(kotlin.math.abs(right) > 0f) shouldBe true
		SharkFinMotion.tiltDegrees(12f, -5f) shouldBe (-SharkFinMotion.tiltDegrees(-12f, -5f) plusOrMinus 0.01f)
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
