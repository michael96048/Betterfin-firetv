package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.watch.WatchEpisode
import org.jellyfin.androidtv.betterfin.watch.WatchStateEngine

class WatchStateEngineTests : FunSpec({
	fun episode(id: String, season: Int, number: Int, played: Boolean = false, position: Long = 0) =
		WatchEpisode(id, season, number, played, position)

	test("jump prompt appears when skipping two or more episodes") {
		val ordered = WatchStateEngine.orderedRegularEpisodes(
			listOf(
				episode("s0", 0, 1),
				episode("e1", 1, 1, played = true),
				episode("e2", 1, 2),
				episode("e3", 1, 3),
				episode("e4", 1, 4),
			)
		)
		ordered.map { it.id } shouldBe listOf("e1", "e2", "e3", "e4")
		WatchStateEngine.detectEpisodeJump(ordered, "e2").shouldPrompt shouldBe false
		WatchStateEngine.detectEpisodeJump(ordered, "e4").shouldPrompt shouldBe true
		WatchStateEngine.detectEpisodeJump(ordered, "e4").direction shouldBe "forward"
	}

	test("forward jump marks prior unplayed episodes") {
		val ordered = listOf(
			episode("e1", 1, 1, played = true),
			episode("e2", 1, 2),
			episode("e3", 1, 3),
		)
		WatchStateEngine.episodesNeedingPlayedMark(ordered, 2) shouldBe listOf("e2")
	}
})
