package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.showshuffle.ShowShuffleEngine
import org.jellyfin.androidtv.betterfin.showshuffle.ShuffleEpisode
import kotlin.random.Random

class ShowShuffleEngineTests : FunSpec({
	fun episode(id: String, series: String, season: Int? = 1, playedAt: Long = 0L) =
		ShuffleEpisode(id, series, season, playedAt)

	test("parse and encode playlist series ids") {
		ShowShuffleEngine.parseIdList("""["a","b","a"]""") shouldContainExactly listOf("a", "b")
		ShowShuffleEngine.encodeIdList(listOf("A", "a", "B")) shouldBe """["A","B"]"""
	}

	test("native playlist items contribute series ids") {
		ShowShuffleEngine.seriesIdFromPlaylistItem("Series", "s1", null) shouldBe "s1"
		ShowShuffleEngine.seriesIdFromPlaylistItem("Episode", "e1", "s2") shouldBe "s2"
		ShowShuffleEngine.seriesIdFromPlaylistItem("Movie", "m1", null) shouldBe null
	}

	test("specials are skipped and recently played episodes are avoided") {
		val now = 1_800_000_000L
		val episodes = listOf(
			episode("special", "s1", season = 0),
			episode("recent", "s1", playedAt = now - 1_000),
			episode("old", "s1", playedAt = now - 40 * 86_400),
		)
		ShowShuffleEngine.eligibleEpisodesForShow(episodes, now).map { it.id } shouldContainExactly listOf("old")
	}

	test("fully watched shows fall back to least recently played episodes") {
		val now = 1_800_000_000L
		val episodes = (1..12).map { index ->
			episode("e$index", "s1", playedAt = now - index)
		}
		val eligible = ShowShuffleEngine.eligibleEpisodesForShow(episodes, now)
		eligible.size shouldBe 10
		eligible.first().id shouldBe "e12"
	}

	test("equal odds queue includes every show") {
		val now = 1_800_000_000L
		val queue = ShowShuffleEngine.buildFairShowQueue(
			mapOf(
				"short" to listOf(episode("a1", "short"), episode("a2", "short")),
				"long" to (1..20).map { episode("b$it", "long") },
			),
			now,
			Random(7),
			maxQueueEpisodes = 40,
		)
		queue.size shouldBeGreaterThan 10
		queue.map { it.seriesId }.toSet() shouldBe setOf("short", "long")
		queue.none { it.seasonNumber == 0 } shouldBe true
	}
})
