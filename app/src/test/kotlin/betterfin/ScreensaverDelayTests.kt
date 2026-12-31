package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.screensaver.ScreensaverDelay
import kotlin.time.Duration.Companion.minutes

class ScreensaverDelayTests : FunSpec({
	test("default delay is five minutes") {
		ScreensaverDelay.choiceMs(enabled = true, storedTimeoutMs = 5.minutes.inWholeMilliseconds) shouldBe 5.minutes.inWholeMilliseconds
		ScreensaverDelay.timeout(enabled = true, storedTimeoutMs = 5.minutes.inWholeMilliseconds) shouldBe 5.minutes
	}

	test("off disables the screensaver and keeps the previous delay") {
		ScreensaverDelay.timeout(enabled = false, storedTimeoutMs = 15.minutes.inWholeMilliseconds) shouldBe null
		ScreensaverDelay.timeoutAfterChoice(ScreensaverDelay.OFF_MS, 15.minutes.inWholeMilliseconds) shouldBe 15.minutes.inWholeMilliseconds
		ScreensaverDelay.choiceMs(enabled = false, storedTimeoutMs = 15.minutes.inWholeMilliseconds) shouldBe ScreensaverDelay.OFF_MS
	}

	test("unknown stored delays fall back to five minutes") {
		ScreensaverDelay.choiceMs(enabled = true, storedTimeoutMs = 30_000L) shouldBe 5.minutes.inWholeMilliseconds
	}
})
