package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationCandidate
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationEngine
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationSeed

class RecommendationEngineTests : FunSpec({
	fun candidate(
		id: String,
		name: String,
		type: String = "Movie",
		year: Int? = 2001,
		seedKey: String = "seed",
	) = RecommendationCandidate(id, name, type, year, false, 0, "Because you watched Seed", seedKey)

	test("director and actor recommendation types never use because-you-watched labels") {
		RecommendationEngine.reasonForRecommendationType("HasDirectorFromRecentlyPlayed", "Ridley Scott") shouldBe "Directed by Ridley Scott"
		RecommendationEngine.reasonForRecommendationType("HasLikedDirector", "Greta Gerwig") shouldBe "Directed by Greta Gerwig"
		RecommendationEngine.reasonForRecommendationType("HAS_DIRECTOR_FROM_RECENTLY_PLAYED", "Ridley Scott") shouldBe "Directed by Ridley Scott"
		RecommendationEngine.reasonForRecommendationType("HasActorFromRecentlyPlayed", "Sigourney Weaver") shouldBe "Starring Sigourney Weaver"
		RecommendationEngine.reasonForRecommendationType("HasLikedActor", "Zendaya") shouldBe "Starring Zendaya"
		RecommendationEngine.reasonForRecommendationType("HasDirectorFromRecentlyPlayed", "Ridley Scott") shouldNotContain "Because you watched"
		RecommendationEngine.reasonForRecommendationType("HasActorFromRecentlyPlayed", "Sigourney Weaver") shouldNotContain "Because you watched"
		RecommendationEngine.reasonForRecommendationType("SimilarToRecentlyPlayed", "Alien") shouldBe "Because you watched Alien"
	}

	test("dedupes by id and normalized title plus year") {
		val items = RecommendationEngine.collectBalanced(
			listOf(
				candidate("1", "Alien", year = 1979, seedKey = "a"),
				candidate("1", "Alien", year = 1979, seedKey = "b"),
				candidate("2", "Alien", year = 1979, seedKey = "c"),
				candidate("3", "Aliens", type = "Series", year = 1986, seedKey = "d"),
			)
		)
		items shouldHaveSize 2
		items.map { it.id } shouldBe listOf("1", "3")
	}

	test("caps each normalized seed at three items across recommendation sources") {
		val seed = RecommendationEngine.seedKey("  Alien  ", "seed-id")
		seed shouldBe "alien"
		val items = RecommendationEngine.collectBalanced(
			(1..6).map { index ->
				candidate("m$index", "Movie $index", year = 2000 + index, seedKey = seed)
			} + (1..4).map { index ->
				candidate("s$index", "Show $index", type = "Series", year = 2010 + index, seedKey = seed)
			}
		)
		items shouldHaveSize 3
		items.all { it.seedKey == "alien" } shouldBe true
	}

	test("falls back to seed id when the seed name is blank") {
		RecommendationEngine.seedKey("   ", "ABC-123") shouldBe "abc-123"
	}

	test("collects movie and series pools separately before interleaving") {
		val movies = (1..15).map { index ->
			candidate("m$index", "Movie $index", year = 1990 + index, seedKey = "movie-seed-$index")
		}
		val series = (1..15).map { index ->
			candidate("s$index", "Show $index", type = "Series", year = 2000 + index, seedKey = "series-seed-$index")
		}
		val items = RecommendationEngine.collectBalanced(movies + series)
		items shouldHaveSize 18
		items.count { it.type.equals("Movie", ignoreCase = true) } shouldBe 9
		items.count { it.type.equals("Series", ignoreCase = true) } shouldBe 9
		items.first().type shouldBe "Movie"
		items[1].type shouldBe "Series"
	}

	test("prefers feature-length movie seeds ahead of shorts") {
		val ordered = RecommendationEngine.preferFeatureLengthMovieSeeds(
			listOf(
				RecommendationSeed("short", "Short Film", "Movie", 5 * 60 * 10_000_000L, false),
				RecommendationSeed("feature", "Feature Film", "Movie", 120 * 60 * 10_000_000L, false),
				RecommendationSeed("series", "A Show", "Series", 0L, false),
			)
		)
		ordered.map { it.id } shouldBe listOf("feature", "series", "short")
		RecommendationEngine.isFeatureLengthMovieSeed("Movie", RecommendationEngine.FEATURE_LENGTH_TICKS) shouldBe true
		RecommendationEngine.isFeatureLengthMovieSeed("Movie", RecommendationEngine.FEATURE_LENGTH_TICKS - 1) shouldBe false
	}

	test("liked similar items keep because-you-liked wording") {
		RecommendationEngine.reasonForRecommendationType("SimilarToLikedItem", "Arrival") shouldStartWith "Because you liked"
	}
})
