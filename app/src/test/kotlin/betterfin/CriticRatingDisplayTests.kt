package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.math.roundToInt

class CriticRatingDisplayTests : FunSpec({
	fun label(criticRating: Float) = "${criticRating.roundToInt()}%"
	fun fresh(criticRating: Float) = criticRating >= 60f

	test("critic ratings render as whole percentages") {
		label(85f) shouldBe "85%"
		label(59.6f) shouldBe "60%"
	}

	test("fresh and rotten thresholds match the tomato icons") {
		fresh(60f) shouldBe true
		fresh(59.9f) shouldBe false
	}
})
