package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.quality.AutoQualityEngine
import org.jellyfin.androidtv.betterfin.quality.SessionBitrateStore

class AutoQualityEngineTests : FunSpec({
	test("ladder steps down without going below 2 Mbps") {
		AutoQualityEngine.nextAutoQualityBitrate(25_000_000) shouldBe 20_000_000
		AutoQualityEngine.nextAutoQualityBitrate(20_000_000) shouldBe 10_000_000
		AutoQualityEngine.nextAutoQualityBitrate(2_000_000) shouldBe 2_000_000
	}

	test("buffering thresholds trigger a session step down") {
		AutoQualityEngine.shouldStepDownForBuffering(false, 12, 0, 8_000_000, false) shouldBe true
		AutoQualityEngine.shouldStepDownForBuffering(true, 6, 0, 8_000_000, false) shouldBe true
		AutoQualityEngine.shouldStepDownForBuffering(true, 2, 2, 8_000_000, false) shouldBe true
		AutoQualityEngine.shouldStepDownForBuffering(true, 2, 0, 8_000_000, false) shouldBe false
	}

	test("remote-only scope skips local servers") {
		AutoQualityEngine.isLocalServerUrl("http://192.168.1.20:8096") shouldBe true
		AutoQualityEngine.autoQualityAllowed(true, true, "https://media.example.com") shouldBe true
		AutoQualityEngine.autoQualityAllowed(true, true, "http://10.0.0.8:8096") shouldBe false
		AutoQualityEngine.autoQualityAllowed(false, false, "https://media.example.com") shouldBe false
	}

	test("session bitrate store never raises the configured cap") {
		SessionBitrateStore.reset()
		SessionBitrateStore.apply(8_000_000) shouldBe 8_000_000
		SessionBitrateStore.stepDown(8_000_000)
		SessionBitrateStore.apply(100_000_000) shouldBe 6_000_000
		SessionBitrateStore.reset()
	}

	test("placeholder stream bitrates fall back instead of blocking step-down") {
		AutoQualityEngine.currentPlayingBitrate(128_000, 8_000_000, 0) shouldBe 8_000_000
		AutoQualityEngine.currentPlayingBitrate(128_000, 0, 6_000_000) shouldBe 6_000_000
		AutoQualityEngine.currentPlayingBitrateOrFallback(128_000, 0, 0, true) shouldBe 20_000_000
		AutoQualityEngine.shouldStepDownForBuffering(
			playbackStarted = false,
			bufferSeconds = 12,
			stallsInWindow = 0,
			streamBitrate = AutoQualityEngine.currentPlayingBitrateOrFallback(128_000, 0, 0, true),
			reloading = false,
		) shouldBe true
	}

	test("measured bandwidth jumps to the matching ladder rung in one step") {
		AutoQualityEngine.targetAutoQualityBitrate(20_000_000, 2_468_312) shouldBe 2_000_000
		AutoQualityEngine.targetAutoQualityBitrate(8_000_000, 2_468_312) shouldBe 2_000_000
		AutoQualityEngine.targetAutoQualityBitrate(8_000_000, 0) shouldBe 6_000_000
		SessionBitrateStore.reset()
		SessionBitrateStore.stepDown(20_000_000, 2_468_312) shouldBe 2_000_000
		SessionBitrateStore.reset()
	}
})
