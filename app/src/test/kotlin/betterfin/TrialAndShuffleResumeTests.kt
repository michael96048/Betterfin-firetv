package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchStore

class TrialAndShuffleResumeTests : FunSpec({
	test("an earlier shuffle landing does not replace a later resume point") {
		ShowShuffleWatchStore.shouldKeepExistingResume(existingTicks = 80_000_000L, incomingTicks = 10_000_000L) shouldBe true
		ShowShuffleWatchStore.shouldKeepExistingResume(existingTicks = 80_000_000L, incomingTicks = 90_000_000L) shouldBe false
	}

	test("trial length is 14 days") {
		org.jellyfin.androidtv.betterfin.BetterfinConstants.TRIAL_DAYS shouldBe 14
	}
})
