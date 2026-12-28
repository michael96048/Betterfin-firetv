package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.util.sdk.TrailerUtils
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaUrl
import java.util.UUID

class TrailerUtilsTests : FunSpec({
	fun movie(
		localTrailerCount: Int? = null,
		remoteTrailers: List<MediaUrl>? = null,
	) = BaseItemDto(
		id = UUID.fromString("11111111-1111-1111-1111-111111111111"),
		type = BaseItemKind.MOVIE,
		localTrailerCount = localTrailerCount,
		remoteTrailers = remoteTrailers,
	)

	test("local trailers make the Trailer action available") {
		TrailerUtils.hasPlayableTrailers(movie(localTrailerCount = 1)) shouldBe true
	}

	test("remote trailers make the Trailer action available even without a handler app") {
		val item = movie(remoteTrailers = listOf(MediaUrl(url = "https://example.invalid/trailer", name = "Trailer")))
		TrailerUtils.hasRemoteTrailers(item) shouldBe true
		TrailerUtils.hasPlayableTrailers(item) shouldBe true
		TrailerUtils.firstRemoteTrailerUrl(item) shouldBe "https://example.invalid/trailer"
	}

	test("movies without trailers hide the Trailer action") {
		TrailerUtils.hasPlayableTrailers(movie()) shouldBe false
	}
})
