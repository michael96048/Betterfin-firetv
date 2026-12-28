package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.search.SearchResultFilter

class SearchResultFilterTests : FunSpec({
	test("global search keeps Gilmore Girls for mixed-case multi-word queries") {
		SearchResultFilter.matches("Gilmore girls", "Gilmore Girls") shouldBe true
		SearchResultFilter.matches("Gilmore girls", "Gilmore Girls", "Gilmore Girls") shouldBe true
		SearchResultFilter.score("Gilmore girls", "Gilmore Girls") shouldBe 100
	}

	test("original title can satisfy a TV show query when the display name differs") {
		SearchResultFilter.matches("Gilmore girls", "Les Girls", "Gilmore Girls") shouldBe true
	}

	test("fallback queries continue until matching titles are collected") {
		SearchResultFilter.shouldContinueFallbackQueries(matchedCount = 0, queryLimit = 40) shouldBe true
		SearchResultFilter.shouldContinueFallbackQueries(matchedCount = 40, queryLimit = 40) shouldBe false
	}

	test("unrelated movie titles do not hide a matching series") {
		val movieMatches = SearchResultFilter.matches("Gilmore girls", "The Matrix")
		val seriesMatches = SearchResultFilter.matches("Gilmore girls", "Gilmore Girls")
		movieMatches shouldBe false
		seriesMatches shouldBe true
	}
})
