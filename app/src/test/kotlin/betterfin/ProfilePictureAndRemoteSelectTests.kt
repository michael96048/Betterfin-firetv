package org.jellyfin.androidtv.betterfin

import android.view.KeyEvent
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureStore
import org.jellyfin.androidtv.betterfin.ui.RemoteSelectKeys
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfilePictureAndRemoteSelectTests {
	@Test
	fun clearingALocalPictureRestoresTheDefaultChoice() {
		val store = ProfilePictureStore(RuntimeEnvironment.getApplication())
		store.setChoice("user-1", "avatars/people/example.webp")
		store.choice("user-1") shouldBe "avatars/people/example.webp"

		store.setChoice("user-1", null)

		store.choice("user-1") shouldBe null
	}

	@Test
	fun dpadCenterAndEnterSelectTiles() {
		RemoteSelectKeys.isSelectKey(KeyEvent.KEYCODE_DPAD_CENTER) shouldBe true
		RemoteSelectKeys.isSelectKey(KeyEvent.KEYCODE_ENTER) shouldBe true
		RemoteSelectKeys.isSelectKey(KeyEvent.KEYCODE_BACK) shouldBe false
	}
}
