package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.screensaver.FinPoint
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinLook
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinMotion
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinPath
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinSimulation
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitlePool
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitles
import org.jellyfin.androidtv.betterfin.screensaver.TitleSlot
import org.jellyfin.androidtv.betterfin.screensaver.finClearOfHighlight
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

	test("visible screensaver titles stay unique and the fin never eats a title") {
		val simulation = SharkFinSimulation(Random(11))
		simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
		simulation.setTitles(SharkFinTitles.fallback)
		repeat(1200) {
			simulation.step(0.05f)
			val names = simulation.titles.map { it.source }
			names.distinct().size shouldBe names.size
			simulation.titles.forEach { slot ->
				slot.text.contains("…") shouldBe false
				(slot.text.isNotBlank()) shouldBe true
			}
			(simulation.titles.size >= 10) shouldBe true
		}
		(simulation.visitedTargets.distinct().size > 2) shouldBe true
	}

	test("fin stays in the water safe area and covers the water regions") {
		val screens = listOf(1920f to 1080f, 1280f to 720f, 960f to 540f)
		repeat(8) { seed ->
			screens.forEach { (screenWidth, screenHeight) ->
				val simulation = SharkFinSimulation(Random(seed + 4))
				simulation.resize(screenWidth, screenHeight) { text, size -> text.length * size * 0.5f }
				simulation.setTitles(SharkFinTitles.fallback)
				repeat(4800) {
					simulation.step(0.05f)
					SharkFinMotion.finInsideWater(
						center = FinPoint(simulation.finX, simulation.finY),
						finWidth = simulation.finWidth,
						finHeight = simulation.finHeight,
						screenWidth = screenWidth,
						screenHeight = screenHeight,
					) shouldBe true
					(simulation.finY > SharkFinLook.horizonY(screenHeight)) shouldBe true
				}
				if (screenWidth == 1920f) {
					simulation.visitedRegions shouldBe (0 until 12).toSet()
				}
			}
		}
	}

	test("highlighted title and label stay clear of the fin") {
		val simulation = SharkFinSimulation(Random(9))
		simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
		simulation.setTitles(
			listOf(
				"The Twilight Zone",
				"Planet Earth",
				"Singin in the Rain",
				"The Office",
				"Friends",
				"Casablanca",
				"Jurassic Park",
				"Seinfeld",
				"Toy Story",
				"Back to the Future",
				"The Wizard of Oz",
				"Spirited Away",
			),
		)
		var checked = 0
		repeat(900) {
			simulation.step(1f / 30f)
			val highlighted = simulation.titles.any { it.id == simulation.targetId && it.highlight > 0.05f }
			if (highlighted || simulation.labelVisible) {
				finClearOfHighlight(simulation) shouldBe true
				checked += 1
			}
		}
		(checked > 10) shouldBe true
	}

	test("fin swims forward, turns within its limit, and never crosses a visible title") {
		val layouts = listOf(
			SharkFinTitles.fallback,
			listOf(
				"The Twilight Zone",
				"Planet Earth",
				"Singin in the Rain",
				"The Office",
				"Friends",
				"Casablanca",
				"Jurassic Park",
				"Seinfeld",
				"Toy Story",
				"Back to the Future",
				"The Wizard of Oz",
				"Spirited Away",
			),
			listOf(
				"A Very Long Wrapped Library Title",
				"Harbor Lights Over Quiet Water",
				"Open Water",
				"North Pier",
				"Glass Harbor",
				"Late Ferry",
				"Blue Current",
				"Salt Road",
				"Night Channel",
				"Low Tide",
				"Far Beacon",
				"Still Bay",
			),
		)
		layouts.forEachIndexed { layoutIndex, titles ->
			repeat(8) { seed ->
				val simulation = SharkFinSimulation(Random(seed + 30 + layoutIndex * 17))
				simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
				simulation.setTitles(titles)
				var previous = FinPoint(simulation.finX, simulation.finY)
				var previousHeading = simulation.headingAngle
				var previousMirrored = simulation.mirroredFin()
				repeat(5400) {
					simulation.step(1f / 30f)
					val here = FinPoint(simulation.finX, simulation.finY)
					val moved = SharkFinPath.distance(previous, here)
					(moved < 12f) shouldBe true
					val headingX = kotlin.math.cos(simulation.headingAngle)
					val headingY = kotlin.math.sin(simulation.headingAngle)
					val along = simulation.velocityX * headingX + simulation.velocityY * headingY
					(along > 100f) shouldBe true
					if (moved > 0.8f) {
						val travelAlong = (here.x - previous.x) * headingX + (here.y - previous.y) * headingY
						(travelAlong > moved * 0.72f) shouldBe true
					}
					(simulation.facing * simulation.velocityX <= 0.5f) shouldBe true
					if (kotlin.math.abs(simulation.velocityX) > 20f) {
						(simulation.facing * simulation.velocityX < 0f) shouldBe true
						simulation.mirroredFin() shouldBe (simulation.velocityX > 0f)
					}
					if (simulation.mirroredFin() != previousMirrored) {
						(kotlin.math.abs(simulation.facing) < 0.2f) shouldBe true
					}
					(simulation.turnRate <= 2.2f) shouldBe true
					(SharkFinPath.angleDelta(previousHeading, simulation.headingAngle) <= 2.2f / 30f + 0.001f) shouldBe true
					val fin = SharkFinMotion.finBounds(here, simulation.finWidth, simulation.finHeight)
					simulation.titles.filter { it.alpha >= 0.35f }.forEach { title ->
						SharkFinMotion.rectsOverlap(
							fin.left,
							fin.top,
							fin.right,
							fin.bottom,
							title.x,
							title.y,
							title.x + title.width,
							title.y + title.height,
						) shouldBe false
					}
					previous = here
					previousHeading = simulation.headingAngle
					previousMirrored = simulation.mirroredFin()
				}
			}
		}
	}

	test("highlight draws one title size and the wake stays out of the highlighted text") {
		SharkFinLook.titleCopies() shouldBe 1
		val low = SharkFinLook.titleScale(0.2f, 32f, 1080f)
		val high = SharkFinLook.titleScale(1f, 32f, 1080f)
		(high > low) shouldBe true
		val simulation = SharkFinSimulation(Random(4))
		simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
		simulation.setTitles(SharkFinTitles.fallback)
		repeat(900) {
			simulation.step(1f / 30f)
			val target = simulation.titles.firstOrNull { it.id == simulation.targetId && it.highlight > 0.2f } ?: return@repeat
			simulation.wake.forEach { point ->
				val inside = point.x in target.x..(target.x + target.width) &&
					point.y in target.y..(target.y + target.height)
				inside shouldBe false
			}
		}
	}

	test("fin keeps a gap from the highlighted title across a full orbit") {
		val layouts = listOf(
			FinPoint(960f, 540f),
			FinPoint(280f, 620f),
			FinPoint(1640f, 620f),
		)
		layouts.forEach { _ ->
			val simulation = SharkFinSimulation(Random(8))
			simulation.resize(1920f, 1080f) { text, size -> text.length * size * 0.52f }
			simulation.setTitles(listOf("A Very Long Wrapped Library Title", "Toy Story", "Casablanca") + SharkFinTitles.fallback)
			repeat(1200) {
				simulation.step(1f / 30f)
				if (simulation.titles.any { it.id == simulation.targetId && it.highlight > 0.6f }) {
					finClearOfHighlight(simulation) shouldBe true
				}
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
