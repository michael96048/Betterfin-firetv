package org.jellyfin.androidtv.betterfin

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.profile.AutoSignInStore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutoSignInStoreTests {
	@Test
	fun automaticSignInIsOffUntilAUserIsSavedForThatServer() {
		val store = AutoSignInStore(RuntimeEnvironment.getApplication())
		store.userId("server-a").shouldBeNull()

		store.enable("server-a", "user-1")
		store.userId("server-a") shouldBe "user-1"
		store.userId("server-b").shouldBeNull()
		store.isEnabled("server-a", "user-1") shouldBe true
	}

	@Test
	fun switchingUsersOrSigningOutClearsAutomaticSignIn() {
		val store = AutoSignInStore(RuntimeEnvironment.getApplication())
		store.enable("server-a", "user-1")

		store.onUserActivated("server-a", "user-1")
		store.userId("server-a") shouldBe "user-1"

		store.onUserActivated("server-a", "user-2")
		store.userId("server-a").shouldBeNull()

		store.enable("server-a", "user-1")
		store.onSignedOut("server-a", "user-1")
		store.userId("server-a").shouldBeNull()
	}

	@Test
	fun theSignInCheckboxSavesTheUserOnlyWhenItWasChecked() {
		val store = AutoSignInStore(RuntimeEnvironment.getApplication())
		store.setPending(false)
		store.consumePending("server-a", "user-1")
		store.userId("server-a").shouldBeNull()

		store.setPending(true)
		store.consumePending("server-a", "user-1")
		store.userId("server-a") shouldBe "user-1"
	}
}
