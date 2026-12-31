package org.jellyfin.androidtv.betterfin

import android.view.KeyEvent
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureCatalog
import org.jellyfin.androidtv.betterfin.profile.WhoWatchingSignIn
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WhoWatchingSignInTests {
	@Test
	fun onlyCenterOrEnterOnKeyUpSignsIn() {
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP) shouldBe true
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_ENTER, KeyEvent.ACTION_UP) shouldBe true
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN) shouldBe false
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.ACTION_UP) shouldBe false
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.ACTION_UP) shouldBe false
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.ACTION_UP) shouldBe false
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.ACTION_UP) shouldBe false
		WhoWatchingSignIn.acceptsSelect(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP) shouldBe false
	}

	@Test
	fun focusChangeAndTimerNeverSignIn() {
		WhoWatchingSignIn.acceptsFocusChange() shouldBe false
		WhoWatchingSignIn.acceptsTimer() shouldBe false
	}

	@Test
	fun coldLaunchShowsWhoWatchingWhenTheSettingIsOn() {
		WhoWatchingSignIn.coldLaunchDestination(
			enabled = true,
			storedUserCount = 1,
			hasSession = true,
			completed = false,
		) shouldBe org.jellyfin.androidtv.betterfin.profile.StartupDestination.WHO_WATCHING
		WhoWatchingSignIn.coldLaunchDestination(
			enabled = true,
			storedUserCount = 0,
			hasSession = true,
			completed = false,
		) shouldBe org.jellyfin.androidtv.betterfin.profile.StartupDestination.HOME
	}

	@Test
	fun savedSessionDoesNotResumeWhileThePickerIsShowing() {
		WhoWatchingSignIn.shouldPresentPicker(enabled = true, storedUserCount = 2, completed = false) shouldBe true
		WhoWatchingSignIn.blocksSavedSessionResume(pickerVisible = true, explicitSelect = false) shouldBe true
		WhoWatchingSignIn.blocksSavedSessionResume(pickerVisible = true, explicitSelect = true) shouldBe false
		WhoWatchingSignIn.shouldPresentPicker(enabled = true, storedUserCount = 2, completed = true) shouldBe false
	}

	@Test
	fun profilePictureCatalogListsBundledGroups() {
		val groups = ProfilePictureCatalog.load(RuntimeEnvironment.getApplication().assets)
		groups.map { it.title } shouldBe listOf("People", "Animals", "Planets")
		groups.all { it.assets.isNotEmpty() } shouldBe true
	}
}
