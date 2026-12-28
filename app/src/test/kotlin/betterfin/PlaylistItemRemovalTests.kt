package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.showshuffle.PlaylistEntryRef
import org.jellyfin.androidtv.betterfin.showshuffle.PlaylistItemRemoval

class PlaylistItemRemovalTests : FunSpec({
	test("movie removal uses playlistItemId rather than the media id") {
		val entries = listOf(
			PlaylistEntryRef(
				id = "movie-1",
				playlistItemId = "entry-movie-1",
				type = "Movie",
				seriesId = null,
			),
		)

		PlaylistItemRemoval.entryIdsForRemoval(
			entries = entries,
			targetId = "movie-1",
			targetType = "Movie",
		) shouldContainExactly listOf("entry-movie-1")
	}

	test("series removal collects series and episode playlist entry ids") {
		val entries = listOf(
			PlaylistEntryRef("series-1", "entry-series-1", "Series", null),
			PlaylistEntryRef("episode-1", "entry-episode-1", "Episode", "series-1"),
			PlaylistEntryRef("episode-2", "entry-episode-2", "Episode", "series-1"),
			PlaylistEntryRef("episode-9", "entry-episode-9", "Episode", "series-9"),
			PlaylistEntryRef("movie-1", "entry-movie-1", "Movie", null),
		)

		PlaylistItemRemoval.entryIdsForRemoval(
			entries = entries,
			targetId = "series-1",
			targetType = "Series",
		) shouldContainExactly listOf("entry-series-1", "entry-episode-1", "entry-episode-2")
	}

	test("media ids are never treated as playlist entry ids") {
		val entries = listOf(
			PlaylistEntryRef("movie-1", null, "Movie", null),
		)

		PlaylistItemRemoval.entryIdsForRemoval(
			entries = entries,
			targetId = "movie-1",
			targetType = "Movie",
		).isEmpty() shouldBe true
	}
})
