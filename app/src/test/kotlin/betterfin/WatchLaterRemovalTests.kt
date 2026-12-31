package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRemoval
import org.jellyfin.androidtv.util.profile.codec.MediaCodecQuery
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class WatchLaterRemovalTests : FunSpec({
	val itemId = UUID.fromString("11111111-1111-1111-1111-111111111111")

	fun playlistItem(playlistItemId: String?) = BaseItemDto(
		id = itemId,
		type = BaseItemKind.MOVIE,
		playlistItemId = playlistItemId,
	)

	test("removal uses the playlist entry id") {
		WatchLaterRemoval.entryIds(listOf(playlistItem("entry-1")), itemId)!! shouldContainExactly listOf("entry-1")
	}

	test("empty or missing playlist entry ids are a failure") {
		WatchLaterRemoval.entryIds(listOf(playlistItem(null)), itemId) shouldBe null
		WatchLaterRemoval.entryIds(listOf(playlistItem("")), itemId) shouldBe null
		WatchLaterRemoval.entryIds(emptyList(), itemId) shouldBe null
	}

	test("emulator and software decoder names are not hardware") {
		MediaCodecQuery.isVirtualDecoder("c2.goldfish.h264.decoder") shouldBe true
		MediaCodecQuery.isVirtualDecoder("OMX.google.h264.decoder") shouldBe true
		MediaCodecQuery.isVirtualDecoder("c2.android.avc.decoder") shouldBe true
		MediaCodecQuery.isVirtualDecoder("OMX.amlogic.avc.decoder.awesome") shouldBe false
	}
})
