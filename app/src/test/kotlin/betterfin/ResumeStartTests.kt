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

	test("server streams request resume ten seconds early") {
		ResumeStart.requestStartMs(600_000L, serverStream = true) shouldBe 590_000L
		ResumeStart.requestStartMs(4_000L, serverStream = true) shouldBe 0L
		ResumeStart.requestStartMs(600_000L, serverStream = false) shouldBe 600_000L
	}

	test("resume seek corrects a start that landed after the saved point") {
		ResumeStart.shouldSeekToSaved(602_000L, 600_000L) shouldBe true
		ResumeStart.shouldSeekToSaved(590_000L, 600_000L) shouldBe true
		ResumeStart.shouldSeekToSaved(600_000L, 600_000L) shouldBe false
	}

	test("manual HLS seek corrects only a landing more than three seconds early, once") {
		ResumeStart.shouldCorrectEarlySeek(10_000L, 14_000L, alreadyCorrected = false) shouldBe true
		ResumeStart.shouldCorrectEarlySeek(12_000L, 14_000L, alreadyCorrected = false) shouldBe false
		ResumeStart.shouldCorrectEarlySeek(10_000L, 14_000L, alreadyCorrected = true) shouldBe false
	}
})
