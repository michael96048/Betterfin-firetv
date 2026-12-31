package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.quality.LowQualityDetector
import org.jellyfin.androidtv.betterfin.quality.QualityUpgradePinning
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class LowQualityDetectorTests : FunSpec({
	fun movie(path: String) = BaseItemDto(
		id = UUID.fromString("11111111-1111-1111-1111-111111111111"),
		type = BaseItemKind.MOVIE,
		name = "Example",
		path = path,
	)

	test("detects CAM TS HDCAM and DVDSCR release tokens") {
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/Film.2024.HDCAM.mkv")) shouldBe true
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/Film.2024.HDTS.mkv")) shouldBe true
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/Film.2024.CAM.mkv")) shouldBe true
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/Film.2024.DVDSCR.mkv")) shouldBe true
	}

	test("does not flag normal movies or tricky titles") {
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/Camp Rock/Camp Rock.1080p.mkv")) shouldBe false
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/Camera/Camera.2160p.mkv")) shouldBe false
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/Cats/Cats.mkv")) shouldBe false
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/The Catch/The Catch.mkv")) shouldBe false
		LowQualityDetector.containsLowQualityToken("Camp Rock") shouldBe false
		LowQualityDetector.containsLowQualityToken("The Catch") shouldBe false
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/MacArthur (1977)/MacArthur.1080p.mkv")) shouldBe false
		LowQualityDetector.isLowQualityCamMovie(movie("/movies/MacArthur (1977)/MacArthur.ts")) shouldBe false
		LowQualityDetector.isLowQualityCamMovie(
			BaseItemDto(
				id = UUID.fromString("22222222-2222-2222-2222-222222222222"),
				type = BaseItemKind.EPISODE,
				name = "Episode",
				path = "/shows/Example/S01E01.HDCAM.mkv",
			),
		) shouldBe false
	}

	test("upgraded movies are pinned to the front without duplicates") {
		val pinned = QualityUpgradePinning.prependUpgraded(
			recommendations = listOf("a", "b", "c"),
			upgraded = listOf("b", "d"),
			idOf = { it },
		)
		pinned shouldBe listOf("b", "d", "a", "c")
	}
})
