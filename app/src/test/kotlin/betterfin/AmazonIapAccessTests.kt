package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jellyfin.androidtv.betterfin.trial.LifetimeStore
import java.io.File

class AmazonIapAccessTests : FunSpec({
	test("lifetime sku and verify route are the Appstore values") {
		LifetimeStore.SKU shouldBe "betterfin_lifetime"
		BetterfinConstants.BETTERFIN_API_BASE_URL shouldBe "https://betterfin.pages.dev"
		BetterfinConstants.PRIVACY_URL shouldBe "https://betterfin.pages.dev/privacy"
		BetterfinConstants.TERMS_URL shouldBe "https://betterfin.pages.dev/terms"
	}

	test("unlock code entry is gone and the legacy unlock flag stays separate") {
		fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsBetterfinScreen.kt")
			.shouldContain("lifetimeStore.purchase()")
		read("src/main/java/org/jellyfin/androidtv/betterfin/ui/UnlockBetterfinFragment.kt")
			.shouldContain("lbl_restore_purchase")
		read("src/main/res/values/strings.xml")
			.shouldContain("Restore my purchase")
		read("src/main/java/org/jellyfin/androidtv/betterfin/BetterfinConstants.kt")
			.shouldContain("TRIAL_DAYS = 14")
		read("src/main/java/org/jellyfin/androidtv/betterfin/trial/TrialRepository.kt")
			.shouldContain("KEY_IAP_UNLOCKED")
		read("src/main/java/org/jellyfin/androidtv/betterfin/trial/TrialRepository.kt")
			.shouldContain("isLegacyUnlocked")
		read("src/main/java/org/jellyfin/androidtv/ui/startup/StartupActivity.kt")
			.shouldContain("awaitStoreAvailability")
		read("src/main/java/org/jellyfin/androidtv/ui/startup/StartupActivity.kt")
			.shouldContain("trialGateEnabled")
	}

	test("microphone permission and unlock-code redemption are absent") {
		fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
		val manifest = read("src/main/AndroidManifest.xml")
		manifest.shouldContain("android.permission.RECORD_AUDIO")
		manifest.shouldContain("tools:node=\"remove\"")
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsFeedbackScreen.kt")
			.contains("RecognizerIntent") shouldBe false
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsFeedbackScreen.kt")
			.contains("lbl_voice_input") shouldBe false
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsBetterfinScreen.kt")
			.contains("Redeem Unlock Code") shouldBe false
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsBetterfinScreen.kt")
			.contains("lbl_redeem_unlock_code") shouldBe false
		read("src/main/res/values/strings.xml")
			.contains("Redeem Unlock Code") shouldBe false
		read("src/main/java/org/jellyfin/androidtv/betterfin/BetterfinConstants.kt")
			.contains("garner6583") shouldBe false
		read("src/main/java/org/jellyfin/androidtv/betterfin/BetterfinConstants.kt")
			.contains("workers.dev") shouldBe false
		listOf(
			File("src/main/java/org/jellyfin/androidtv/util/speech"),
			File("app/src/main/java/org/jellyfin/androidtv/util/speech"),
		).none { dir -> dir.isDirectory && dir.listFiles()?.isNotEmpty() == true } shouldBe true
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
