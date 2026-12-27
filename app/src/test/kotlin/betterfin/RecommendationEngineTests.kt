package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationCandidate
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationEngine

class RecommendationEngineTests : FunSpec({
	fun candidate(
		id: String,
		name: String,
		type: String = "Movie",
		year: Int? = 2001,
		played: Boolean = false,
	) = RecommendationCandidate(id, name, type, year, played, 0, "Because you watched Seed")

	test("reason labels match recommendation kinds") {
		RecommendationEngine.reasonForRecommendationType("SimilarToRecentlyPlayed", "Alien") shouldBe "Because you watched Alien"
		RecommendationEngine.reasonForRecommendationType("HasDirectorFromRecentlyPlayed", "Ridley Scott") shouldBe "Directed by Ridley Scott"
		RecommendationEngine.reasonForRecommendationType("HasActorFromRecentlyPlayed", "Sigourney Weaver") shouldBe "Starring Sigourney Weaver"
	}

	test("dedupes by id and normalized title plus year") {
		val items = RecommendationEngine.dedupeAndLimit(
			listOf(
				candidate("1", "Alien", year = 1979),
				candidate("1", "Alien", year = 1979),
				candidate("2", "Alien", year = 1979),
				candidate("3", "Aliens", type = "Series", year = 1986),
			)
		)
		items shouldHaveSize 2
		items.map { it.id } shouldBe listOf("1", "3")
	}
})
