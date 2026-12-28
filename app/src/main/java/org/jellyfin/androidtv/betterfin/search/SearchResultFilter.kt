package org.jellyfin.androidtv.betterfin.search

/**
 * Shared title matching for global Search so Movies and TV Shows use the same
 * forgiving rules as a library title lookup.
 */
object SearchResultFilter {
	fun candidateTitles(name: String?, originalTitle: String?): List<String> =
		listOfNotNull(name, originalTitle)
			.map { it.trim() }
			.filter { it.isNotEmpty() }
			.distinct()

	fun matches(query: String, name: String?, originalTitle: String? = null): Boolean =
		candidateTitles(name, originalTitle).any { SearchMatcher.searchTitleMatches(query, it) }

	fun score(query: String, name: String?, originalTitle: String? = null): Int =
		candidateTitles(name, originalTitle).maxOfOrNull { SearchMatcher.searchTitleScore(query, it) } ?: 0

	fun shouldContinueFallbackQueries(matchedCount: Int, queryLimit: Int): Boolean =
		matchedCount < queryLimit
}
