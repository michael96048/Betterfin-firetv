package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.playback.AudioTrackLabels

class AudioTrackLabelsTests : FunSpec({
	test("maps common language ids to compact uppercase badges") {
		AudioTrackLabels.badgeLabel("eng", 1) shouldBe "EN"
		AudioTrackLabels.badgeLabel("jpn", 2) shouldBe "JP"
		AudioTrackLabels.badgeLabel("ja", 2) shouldBe "JP"
		AudioTrackLabels.badgeLabel("spa", 3) shouldBe "SP"
		AudioTrackLabels.badgeLabel("es", 3) shouldBe "SP"
		AudioTrackLabels.badgeLabel("fra", 1) shouldBe "FR"
		AudioTrackLabels.badgeLabel("deu", 1) shouldBe "DE"
		AudioTrackLabels.badgeLabel("en-US", 1) shouldBe "EN"
	}

	test("falls back to the 1-based track number when language is missing") {
		AudioTrackLabels.badgeLabel(null, 1) shouldBe "1"
		AudioTrackLabels.badgeLabel("", 2) shouldBe "2"
		AudioTrackLabels.badgeLabel("und", 3) shouldBe "3"
	}
})
