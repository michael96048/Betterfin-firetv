package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jellyfin.androidtv.betterfin.parents.ParentsGuide
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class ParentsGuideTests : FunSpec({
	test("missing ratings explain that Jellyfin has no content rating") {
		ParentsGuide.explainRating(null) shouldBe "Not Rated — no content rating is set in Jellyfin metadata."
		ParentsGuide.explainRating("NR") shouldBe "Not Rated — no content rating is set in Jellyfin metadata."
	}

	test("US movie and TV ratings include plain-English guidance") {
		ParentsGuide.explainRating("PG-13") shouldContain "Parents Strongly Cautioned"
		ParentsGuide.explainRating("TV-14 D L") shouldContain "parents are strongly cautioned"
		ParentsGuide.explainRating("TV-14 D L") shouldContain "suggestive dialogue"
		ParentsGuide.explainRating("TV-Y7-FV") shouldContain "fantasy violence"
	}

	test("IMDb parental guide links use the title id only") {
		ParentsGuide.imdbParentalGuideUrl(mapOf("Imdb" to "tt1234567")) shouldBe
			"https://www.imdb.com/title/tt1234567/parentalguide"
		ParentsGuide.imdbParentalGuideUrl(mapOf("Imdb" to "not-an-id")) shouldBe null
	}

	test("parents guide includes genres tags and a distinct custom rating") {
		val item = BaseItemDto(
			id = UUID.fromString("11111111-1111-1111-1111-111111111111"),
			type = BaseItemKind.MOVIE,
			officialRating = "PG",
			customRating = "PG-Edited",
			genres = listOf("Family"),
			tags = listOf("mild peril"),
			providerIds = mapOf("Imdb" to "tt7654321"),
		)
		val guide = ParentsGuide.build(item)
		guide.ratingLabel shouldBe "PG"
		guide.customRatingNote shouldBe "Custom rating: PG-Edited"
		guide.genres shouldBe listOf("Family")
		guide.tags shouldBe listOf("mild peril")
		guide.imdbGuideUrl shouldBe "https://www.imdb.com/title/tt7654321/parentalguide"
	}
})
