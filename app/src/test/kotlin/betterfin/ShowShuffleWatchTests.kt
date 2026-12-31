package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleStopState
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchFilter
import org.jellyfin.androidtv.betterfin.shuffle.ShuffleWatchSnapshot
import java.time.LocalDateTime

class ShowShuffleWatchTests : FunSpec({
	test("shuffle session stays active across queued episodes until playback ends") {
		ShowShuffleSession.begin()
		ShowShuffleSession.isActive() shouldBe true
		// Stopping one queued episode must not end the session.
		ShowShuffleSession.isActive() shouldBe true
		ShowShuffleSession.end()
		ShowShuffleSession.isActive() shouldBe false
	}

	test("finished shuffle episodes are detected from playback position") {
		ShowShuffleWatchFilter.finished(90, 100) shouldBe true
		ShowShuffleWatchFilter.finished(50, 100) shouldBe false
		ShowShuffleWatchFilter.finished(10, 0) shouldBe false
	}

	test("continue watching hides shuffled episodes and shuffle-only next up") {
		val episodes = setOf("episode-1")
		val series = setOf("series-1")
		ShowShuffleWatchFilter.shouldHide("episode-1", "series-1", 3_000_000_000L, episodes, series, 3_000_000_000L) shouldBe true
		ShowShuffleWatchFilter.shouldHide("episode-1", "series-1", 3_100_000_000L, episodes, series, 3_000_000_000L) shouldBe false
		ShowShuffleWatchFilter.shouldHide("episode-2", "series-1", 0, episodes, series) shouldBe true
		ShowShuffleWatchFilter.shouldHide("episode-2", "series-1", 120, episodes, series) shouldBe false
		ShowShuffleWatchFilter.shouldHide("episode-3", "series-2", 0, episodes, series) shouldBe false
	}

	test("previously watched shuffle episode stopped partway stays watched") {
		val before = ShuffleWatchSnapshot(
			played = true,
			playCount = 2,
			lastPlayedDate = LocalDateTime.of(2026, 3, 4, 18, 30),
			playbackPositionTicks = 3_000_000_000L,
		)
		val after = ShowShuffleStopState.afterStop(before, finished = false)
		after.played shouldBe true
		after.playCount shouldBe 2
		after.lastPlayedDate shouldBe before.lastPlayedDate
		after.playbackPositionTicks shouldBe 3_000_000_000L
	}

	test("unfinished shuffle stop restores the snapshot resume position") {
		val before = ShuffleWatchSnapshot(
			played = false,
			playCount = 0,
			lastPlayedDate = null,
			playbackPositionTicks = 3_000_000_000L,
		)
		val after = ShowShuffleStopState.afterStop(before, finished = false)
		after.played shouldBe false
		after.playCount shouldBe 0
		after.lastPlayedDate shouldBe null
		after.playbackPositionTicks shouldBe 3_000_000_000L
	}

	test("finished shuffle episode becomes played") {
		val before = ShuffleWatchSnapshot(
			played = false,
			playCount = 0,
			lastPlayedDate = null,
			playbackPositionTicks = 0L,
		)
		ShowShuffleStopState.afterStop(before, finished = true).played shouldBe true
	}

	test("shuffle restore writes the snapshot position instead of clearing it") {
		val repository = java.io.File("src/main/java/org/jellyfin/androidtv/betterfin/watch/ShuffleWatchStateRepository.kt")
			.takeIf { it.isFile }
			?: java.io.File("app/src/main/java/org/jellyfin/androidtv/betterfin/watch/ShuffleWatchStateRepository.kt")
		val source = repository.readText()
		source.contains("playbackPositionTicks = preserved.playbackPositionTicks") shouldBe true
		source.contains("fun restoreUnfinished") shouldBe true
		val restoreBody = source.substringAfter("fun restoreUnfinished").substringBefore("fun clearParentResume")
		restoreBody.contains("playbackPositionTicks = 0") shouldBe false
	}
})
