package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.playback.PlaybackQualityOptions

class PlaybackQualityOptionsTests : FunSpec({
	test("exposes Auto, Original, and resolution ladder choices") {
		PlaybackQualityOptions.choices.map { it.label } shouldBe listOf("Auto", "Original", "1080p", "720p", "480p")
	}

	test("matches the current bitrate and auto quality state") {
		PlaybackQualityOptions.matchCurrent("100", autoQualityEnabled = true) shouldBe PlaybackQualityOptions.AUTO
		PlaybackQualityOptions.matchCurrent("200", autoQualityEnabled = false) shouldBe PlaybackQualityOptions.ORIGINAL
		PlaybackQualityOptions.matchCurrent("10", autoQualityEnabled = false) shouldBe PlaybackQualityOptions.P1080
		PlaybackQualityOptions.matchCurrent("4", autoQualityEnabled = false) shouldBe PlaybackQualityOptions.P720
		PlaybackQualityOptions.matchCurrent("2", autoQualityEnabled = false) shouldBe PlaybackQualityOptions.P480
	}
})
