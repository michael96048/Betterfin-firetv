package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.genre.GenreFilter

class GenreFilterTests : FunSpec({
	test("Animation filter excludes Anime genre and anime tags") {
		GenreFilter.matchesSelectedGenre("Animation", listOf("Animation", "Anime"), emptyList()) shouldBe false
		GenreFilter.matchesSelectedGenre("Animation", listOf("Animation"), listOf("anime")) shouldBe false
		GenreFilter.matchesSelectedGenre("Animation", listOf("Animation", "Family"), emptyList()) shouldBe true
	}

	test("Anime filter matches Anime genre or anime tag") {
		GenreFilter.matchesSelectedGenre("Anime", listOf("Animation", "Anime"), emptyList()) shouldBe true
		GenreFilter.matchesSelectedGenre("Anime", listOf("Animation"), listOf("Anime")) shouldBe true
		GenreFilter.matchesSelectedGenre("Anime", listOf("Animation"), emptyList()) shouldBe false
	}

	test("Anime is added as its own genre option when anime items exist") {
		GenreFilter.ensureAnimeOption(listOf("Animation", "Comedy"), hasAnimeItems = true) shouldBe
			listOf("Animation", "Anime", "Comedy")
	}
})
