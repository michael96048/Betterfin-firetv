package org.jellyfin.androidtv.betterfin

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchStore
import org.jellyfin.androidtv.betterfin.trial.LifetimePrice
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShuffleResumeStoreTests {
	@Test
	fun progressSaveCanBeLookedUpAfterTheSessionEnds() {
		val store = ShowShuffleWatchStore(RuntimeEnvironment.getApplication())
		store.rememberActiveShuffle("playlist-1", "episode-10")
		store.saveShuffleResume("playlist-1", "episode-10", 400_000_000L)

		val point = store.shuffleResume("playlist-1")
		point.shouldNotBeNull()
		point.episodeId shouldBe "episode-10"
		point.positionTicks shouldBe 400_000_000L
		store.activeShufflePlaylist() shouldBe "playlist-1"
	}

	@Test
	fun aZeroStopDoesNotEraseAProgressResumePoint() {
		val store = ShowShuffleWatchStore(RuntimeEnvironment.getApplication())
		store.saveShuffleResume("playlist-1", "episode-10", 400_000_000L)
		store.saveShuffleResume("playlist-1", "episode-10", 0L)

		store.shuffleResume("playlist-1")?.positionTicks shouldBe 400_000_000L
	}

	@Test
	fun finishingAnEpisodeClearsTheShuffleResumePoint() {
		val store = ShowShuffleWatchStore(RuntimeEnvironment.getApplication())
		store.saveShuffleResume("playlist-1", "episode-10", 400_000_000L)
		store.clearShuffleResume("playlist-1")
		store.clearActiveShuffle()

		store.shuffleResume("playlist-1").shouldBeNull()
		store.activeShufflePlaylist().shouldBeNull()
	}

	@Test
	fun missingAmazonPriceUsesTheDefaultOneTimePrice() {
		LifetimePrice.display(null) shouldBe "$2.99"
		LifetimePrice.display(" ") shouldBe "$2.99"
		LifetimePrice.display("$4.99") shouldBe "$4.99"
	}
}
