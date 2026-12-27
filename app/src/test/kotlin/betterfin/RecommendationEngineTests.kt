package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import org.jellyfin.androidtv.betterfin.recommendations.MemoryRecommendationCacheStore
import org.jellyfin.androidtv.betterfin.recommendations.PlayedEpisodeSeed
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationCache
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationCacheRepository
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationCandidate
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationEngine
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationLoadPlanner
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationLoadSource
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationPhase
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationSeed
import org.jellyfin.androidtv.betterfin.recommendations.RecommendedItem
import org.jellyfin.androidtv.betterfin.recommendations.SeriesSeedState
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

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

	test("recently played episodes seed unfinished parent series") {
		val seeds = RecommendationEngine.seriesSeedsFromPlayedEpisodes(
			episodes = listOf(
				PlayedEpisodeSeed("series-a", "Show A"),
				PlayedEpisodeSeed("series-a", "Show A"),
				PlayedEpisodeSeed("series-b", "Show B"),
			),
			seriesById = mapOf(
				"series-a" to SeriesSeedState("series-a", "Show A", played = false, playedPercentage = 40.0, unplayedItemCount = 6),
				"series-b" to SeriesSeedState("series-b", "Show B", played = true, playedPercentage = 100.0, unplayedItemCount = 0),
			),
		)
		seeds.map { it.id } shouldBe listOf("series-a")
		seeds.single().type shouldBe "Series"
	}

	test("recommendation cache persists and reloads per user") {
		val store = MemoryRecommendationCacheStore()
		val cache = RecommendationCacheRepository(store)
		val item = RecommendedItem(
			item = BaseItemDto(
				id = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"),
				name = "Alien",
				type = BaseItemKind.MOVIE,
				productionYear = 1979,
			),
			reason = "Because you watched Alien",
		)
		cache.save("server-1", "user-1", listOf(item))
		cache.load("server-1", "user-1").single().item.name shouldBe "Alien"
		cache.load("server-1", "user-2") shouldHaveSize 0
		RecommendationCache.cacheKey("Server-1", "User-1") shouldBe "server-1|user-1"
	}

	test("fast phase emits before enrichment finishes") {
		val phases = mutableListOf<RecommendationPhase>()
		val source = object : RecommendationLoadSource {
			override suspend fun loadCached() = emptyList<RecommendedItem>()
			override suspend fun loadFastPhase() = listOf(
				RecommendedItem(
					BaseItemDto(id = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"), name = "Fast", type = BaseItemKind.MOVIE),
					"Because you watched Seed",
				)
			)
			override suspend fun loadEnrichment(fastItems: List<RecommendedItem>) = fastItems + RecommendedItem(
				BaseItemDto(id = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"), name = "Enriched", type = BaseItemKind.SERIES),
				"Directed by Someone",
			)
			override fun persist(items: List<RecommendedItem>) = Unit
		}
		kotlinx.coroutines.runBlocking {
			RecommendationLoadPlanner.load(source) { result -> phases += result.phase }
		}
		phases shouldBe listOf(RecommendationPhase.FAST, RecommendationPhase.ENRICHED)
	}
})
