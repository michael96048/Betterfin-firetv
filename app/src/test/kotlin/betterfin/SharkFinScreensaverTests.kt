package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.screensaver.FinPoint
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinMotion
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
		chosen.size shouldBe SharkFinTitles.DISPLAY_COUNT
		chosen.shouldContainAll(listOf("Harbor Lights", "Open Water"))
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

	test("region cycle visits every corner, edge, and the center") {
		val regions = SharkFinMotion.shuffledRegions(Random(7))
		regions.toSet() shouldBe (0 until 12).toSet()
		val centers = SharkFinMotion.regionCenters(1920f, 1080f)
		centers.size shouldBe 12
		centers.first().x shouldBe (1920f * 0.05f + 1920f * 0.9f * 0.125f plusOrMinus 0.1f)
	}

	test("title placement stays inside the overscan safe area and avoids overlap") {
		val first = TitleSlot(1, "Open Water", 100f, 80f, 180f, 36f)
		val placed = SharkFinMotion.placeTitle(
			id = 2,
			text = "Northbound",
			width = 160f,
			height = 36f,
			screenWidth = 1920f,
			screenHeight = 1080f,
			occupied = listOf(first),
			preferred = FinPoint(180f, 100f),
			random = Random(3),
		)
		(placed.x >= 1920f * 0.05f) shouldBe true
		(placed.y >= 1080f * 0.05f) shouldBe true
		(placed.x + placed.width <= 1920f * 0.95f) shouldBe true
		(placed.y + placed.height <= 1080f * 0.95f) shouldBe true
		SharkFinMotion.overlaps(first, placed, gap = 12f) shouldBe false
	}
})
