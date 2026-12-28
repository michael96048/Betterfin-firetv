package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.search.SearchMatcher

class SearchMatcherTests : FunSpec({
	test("apostrophes and punctuation are ignored") {
		SearchMatcher.searchTitleMatches("bobs burgers", "Bob's Burgers") shouldBe true
		SearchMatcher.normalizeSearchText("Bob's Burgers") shouldBe "bob burgers"
	}

	test("compact matching still finds titles") {
		SearchMatcher.searchTitleMatches("startrek", "Star Trek") shouldBe true
	}

	test("small typos still match") {
		SearchMatcher.searchTitleMatches("bob burger", "Bob's Burgers") shouldBe true
	}

	test("unrelated titles do not match") {
		SearchMatcher.searchTitleMatches("planet earth", "Bob's Burgers") shouldBe false
	}

	test("multi-word mixed-case TV show queries match") {
		SearchMatcher.searchTitleMatches("Gilmore girls", "Gilmore Girls") shouldBe true
		SearchMatcher.searchTitleMatches("gilmore girls", "Gilmore Girls") shouldBe true
		SearchMatcher.fallbackQueries("Gilmore girls").contains("gilmore") shouldBe true
	}
})
