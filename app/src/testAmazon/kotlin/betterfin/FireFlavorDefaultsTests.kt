package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.BuildConfig

class FireFlavorDefaultsTests : FunSpec({
	test("fire flavor keeps the 100 Mbps default and does not enable shield tuning") {
		BuildConfig.DEFAULT_MAX_BITRATE shouldBe "100"
		BuildConfig.SHIELD_TUNING shouldBe false
		BuildConfig.TRIAL_GATE shouldBe true
	}
})
