package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.playback.ResumeStart

class ResumeStartTests : FunSpec({
	test("tick conversion stays in Long past the 32-bit limit") {
		val ticks = 3_000_000_000L
		ResumeStart.ticksToMs(ticks) shouldBe 300_000L
		ResumeStart.msToTicks(300_000L) shouldBe ticks
		ResumeStart.msToTicks(ResumeStart.ticksToMs(2_200_000_000L)) shouldBe 2_200_000_000L
	}

	test("direct play requests the exact saved position") {
		ResumeStart.requestStartMs(300_000L, directPlay = true) shouldBe 300_000L
		ResumeStart.requestStartMs(240_000L, directPlay = true) shouldBe 240_000L
		ResumeStart.timelineRelativeToRequest(true, 1_200_000L, 1_200_000L, 300_000L) shouldBe false
		ResumeStart.playerSeekTargetMs(300_000L, 300_000L, relativeTimeline = false) shouldBe 300_000L
	}

	test("remux and transcode request resume ten seconds early") {
		ResumeStart.requestStartMs(600_000L, directPlay = false) shouldBe 590_000L
		ResumeStart.requestStartMs(4_000L, directPlay = false) shouldBe 0L
	}

	test("a remux timeline that starts at the request seeks by the early offset") {
		ResumeStart.timelineRelativeToRequest(false, 610_000L, 1_200_000L, 590_000L) shouldBe true
		ResumeStart.playerSeekTargetMs(600_000L, 590_000L, relativeTimeline = true) shouldBe 10_000L
	}

	test("an absolute remux timeline seeks to the saved position") {
		ResumeStart.timelineRelativeToRequest(false, 1_200_000L, 1_200_000L, 590_000L) shouldBe false
		ResumeStart.playerSeekTargetMs(600_000L, 590_000L, relativeTimeline = false) shouldBe 600_000L
	}

	test("resume seek corrects a start that landed after the saved point") {
		ResumeStart.shouldSeekToSaved(602_000L, 600_000L) shouldBe true
		ResumeStart.shouldSeekToSaved(590_000L, 600_000L) shouldBe true
		ResumeStart.shouldSeekToSaved(600_000L, 600_000L) shouldBe false
	}

	test("direct-play MKV resume and seeks use a remux stream") {
		ResumeStart.shouldRemuxDirectPlay(true, "mkv", seekableKnown = false, seekable = false, positionMs = 300_000L) shouldBe false
		ResumeStart.shouldRemuxDirectPlay(true, "matroska,webm", seekableKnown = true, seekable = true, positionMs = 240_000L) shouldBe false
		ResumeStart.shouldRemuxDirectPlay(true, "mkv", seekableKnown = true, seekable = false, positionMs = 0L) shouldBe false
		ResumeStart.shouldRemuxDirectPlay(true, "mkv", seekableKnown = true, seekable = false, positionMs = 300_000L) shouldBe true
		ResumeStart.shouldRemuxDirectPlay(true, "mp4", seekableKnown = true, seekable = true, positionMs = 300_000L) shouldBe false
		ResumeStart.shouldRemuxDirectPlay(true, "mp4", seekableKnown = true, seekable = false, positionMs = 91_000L) shouldBe true
		ResumeStart.shouldRemuxDirectPlay(false, "mkv", seekableKnown = true, seekable = false, positionMs = 300_000L) shouldBe false
		ResumeStart.requestStartMs(300_000L, directPlay = false) shouldBe 290_000L
	}

	test("manual HLS seek corrects only a landing more than three seconds early, once") {
		ResumeStart.shouldCorrectEarlySeek(10_000L, 14_000L, alreadyCorrected = false) shouldBe true
		ResumeStart.shouldCorrectEarlySeek(12_000L, 14_000L, alreadyCorrected = false) shouldBe false
		ResumeStart.shouldCorrectEarlySeek(10_000L, 14_000L, alreadyCorrected = true) shouldBe false
	}
})
