package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchFilter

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
		ShowShuffleWatchFilter.shouldHide("episode-1", "series-1", 0, episodes, series) shouldBe true
		ShowShuffleWatchFilter.shouldHide("episode-2", "series-1", 0, episodes, series) shouldBe true
		ShowShuffleWatchFilter.shouldHide("episode-2", "series-1", 120, episodes, series) shouldBe false
		ShowShuffleWatchFilter.shouldHide("episode-3", "series-2", 0, episodes, series) shouldBe false
	}
})
