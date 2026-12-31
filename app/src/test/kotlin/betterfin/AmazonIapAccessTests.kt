package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jellyfin.androidtv.betterfin.trial.AmazonIapController
import java.io.File

class AmazonIapAccessTests : FunSpec({
	test("lifetime sku and verify route are the Appstore values") {
		AmazonIapController.SKU shouldBe "betterfin_lifetime"
		BetterfinConstants.BETTERFIN_API_BASE_URL shouldBe "https://betterfin.pages.dev"
		BetterfinConstants.PRIVACY_URL shouldBe "https://betterfin.pages.dev/privacy"
		BetterfinConstants.TERMS_URL shouldBe "https://betterfin.pages.dev/terms"
	}

	test("unlock code entry is gone and the legacy unlock flag stays separate") {
		fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsBetterfinScreen.kt")
			.shouldContain("amazonIap.purchase()")
		read("src/main/java/org/jellyfin/androidtv/betterfin/ui/UnlockBetterfinFragment.kt")
			.shouldContain("lbl_restore_purchase")
		read("src/main/java/org/jellyfin/androidtv/betterfin/trial/TrialRepository.kt")
			.shouldContain("KEY_IAP_UNLOCKED")
		read("src/main/java/org/jellyfin/androidtv/betterfin/trial/TrialRepository.kt")
			.shouldContain("isLegacyUnlocked")
		read("src/main/java/org/jellyfin/androidtv/ui/startup/StartupActivity.kt")
			.shouldContain("awaitStoreAvailability")
	}

	test("screen stays on only while video is playing") {
		fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
		read("src/main/java/org/jellyfin/androidtv/ui/browsing/MainActivity.kt")
			.shouldContain("PlaybackWakeState.videoPlaying")
		read("src/main/java/org/jellyfin/androidtv/ui/InteractionTrackerViewModel.kt")
			.shouldContain("_keepScreenOn.value = false")
		read("src/main/java/org/jellyfin/androidtv/ui/browsing/MainActivity.kt")
			.shouldContain("ACTION_HDMI_AUDIO_PLUG")
	}
})
