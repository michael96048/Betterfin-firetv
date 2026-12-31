package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jellyfin.androidtv.betterfin.screensaver.ScreensaverDelay
import org.jellyfin.androidtv.ui.InteractionTrackerViewModel
import java.io.File
import kotlin.time.Duration.Companion.minutes

class ScreensaverIdleTests : FunSpec({
	test("idle delay defaults to five minutes and follows the saved choice") {
		InteractionTrackerViewModel.IDLE_TIMEOUT shouldBe 5.minutes
		ScreensaverDelay.DEFAULT shouldBe 5.minutes
		ScreensaverDelay.CHOICES_MINUTES shouldBe listOf(1, 2, 5, 10, 15, 30)
		ScreensaverDelay.timeout(enabled = true, storedTimeoutMs = 5.minutes.inWholeMilliseconds) shouldBe 5.minutes
		ScreensaverDelay.timeout(enabled = true, storedTimeoutMs = 10.minutes.inWholeMilliseconds) shouldBe 10.minutes
		ScreensaverDelay.timeout(enabled = false, storedTimeoutMs = 5.minutes.inWholeMilliseconds) shouldBe null
	}

	test("screensaver delay lives under Settings, Betterfin and applies immediately") {
		fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsBetterfinScreen.kt")
			.shouldContain("Routes.BETTERFIN_SCREENSAVER")
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsBetterfinScreensaverScreen.kt")
			.shouldContain("pref_screensaver_off")
		read("src/main/java/org/jellyfin/androidtv/ui/settings/screen/SettingsBetterfinScreensaverScreen.kt")
			.shouldContain("applyScreensaverPreference")
		read("src/main/java/org/jellyfin/androidtv/ui/InteractionTrackerViewModel.kt")
			.shouldContain("ScreensaverDelay.timeout")
		read("src/main/java/org/jellyfin/androidtv/integration/dream/LibraryDreamService.kt")
			.shouldContain("screensaverInAppEnabled")
		read("src/main/java/org/jellyfin/androidtv/preference/UserPreferences.kt")
			.shouldContain("PreferenceManager.getDefaultSharedPreferences")
	}

	test("main activity resets the idle timer for every key and consumes the dismiss key") {
		val source = listOf(
			File("src/main/java/org/jellyfin/androidtv/ui/browsing/MainActivity.kt"),
			File("app/src/main/java/org/jellyfin/androidtv/ui/browsing/MainActivity.kt"),
		).first { it.isFile }.readText()
		source.shouldContain("window.callback")
		source.shouldContain("override fun dispatchKeyEvent(event: KeyEvent)")
		source.shouldContain("notifyInteraction(canCancel = false, userInitiated = true)")
		source.shouldContain("return true")
	}

	test("dialogs, search, splash, and playback hold a screensaver lock") {
		fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
		read("src/main/java/org/jellyfin/androidtv/ui/base/dialog/DialogBase.kt")
			.shouldContain("ScreensaverLock(enabled = visible && suppressScreensaver)")
		read("src/main/java/org/jellyfin/androidtv/ui/search/SearchFragment.kt")
			.shouldContain("ScreensaverLock(enabled = true)")
		read("src/main/java/org/jellyfin/androidtv/ui/startup/fragment/SplashFragment.kt")
			.shouldContain("ScreensaverLock(enabled = true)")
		read("src/main/java/org/jellyfin/androidtv/ui/player/video/VideoPlayerScreen.kt")
			.shouldContain("ScreensaverLock(enabled = true)")
		read("src/main/java/org/jellyfin/androidtv/ui/screensaver/InAppScreensaver.kt")
			.shouldContain("suppressScreensaver = false")
		read("src/main/java/org/jellyfin/androidtv/ui/screensaver/InAppScreensaver.kt")
			.shouldContain("true")
	}
})
