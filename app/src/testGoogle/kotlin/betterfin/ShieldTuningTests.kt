package org.jellyfin.androidtv.betterfin

import android.view.KeyEvent
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.betterfin.shield.TvRemoteKeys

class ShieldTuningTests : FunSpec({
	test("android tv flavor defaults to 120 Mbps and shield tuning") {
		BuildConfig.DEFAULT_MAX_BITRATE shouldBe "120"
		BuildConfig.SHIELD_TUNING shouldBe true
		BuildConfig.TRIAL_GATE shouldBe false
	}

	test("shield remote and controller buttons map to TV keys") {
		TvRemoteKeys.translate(KeyEvent.KEYCODE_BUTTON_A) shouldBe KeyEvent.KEYCODE_DPAD_CENTER
		TvRemoteKeys.translate(KeyEvent.KEYCODE_BUTTON_B) shouldBe KeyEvent.KEYCODE_BACK
		TvRemoteKeys.translate(KeyEvent.KEYCODE_BUTTON_START) shouldBe KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
		TvRemoteKeys.translate(KeyEvent.KEYCODE_BUTTON_R1) shouldBe KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
		TvRemoteKeys.translate(KeyEvent.KEYCODE_BUTTON_L1) shouldBe KeyEvent.KEYCODE_MEDIA_REWIND
		TvRemoteKeys.translate(KeyEvent.KEYCODE_MENU) shouldBe KeyEvent.KEYCODE_MENU
		TvRemoteKeys.translate(KeyEvent.KEYCODE_DPAD_LEFT) shouldBe KeyEvent.KEYCODE_DPAD_LEFT
	}
})
