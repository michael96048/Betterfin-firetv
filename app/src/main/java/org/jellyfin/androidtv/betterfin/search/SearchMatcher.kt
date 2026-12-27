package org.jellyfin.androidtv.betterfin.search

/**
 * Punctuation-insensitive and typo-tolerant title matching for Movies and TV Shows.
 * `"bobs burgers"` matches `"Bob's Burgers"`.
 */
object SearchMatcher {
	fun normalizeSearchText(value: String?): String {
		if (value.isNullOrBlank()) return ""
		val cleaned = buildString {
			for (ch in value.lowercase()) {
				if (ch.isLetterOrDigit()) append(ch)
				else if (isNotEmpty() && last() != ' ') append(' ')
			}
		}.trim()

		val tokens = cleaned.split(' ').filter { it.isNotBlank() }
		val rebuilt = mutableListOf<String>()
		for (token in tokens) {
			if (token == "s" && rebuilt.isNotEmpty()) continue
			rebuilt += token
		}
		return rebuilt.joinToString(" ")
	}

	fun compactSearchText(value: String?): String = normalizeSearchText(value).replace(" ", "")

	fun searchEditDistance(left: String, right: String): Int {
		if (left == right) return 0
		if (left.isEmpty()) return right.length
		if (right.isEmpty()) return left.length

		var previous = IntArray(right.length + 1) { it }
		for (i in 1..left.length) {
			val current = IntArray(right.length + 1)
			current[0] = i
			for (j in 1..right.length) {
				val cost = if (left[i - 1] == right[j - 1]) 0 else 1
				current[j] = minOf(
					current[j - 1] + 1,
					previous[j] + 1,
					previous[j - 1] + cost,
				)
			}
			previous = current
		}
		return previous[right.length]
	}

	fun searchTitleScore(query: String, title: String): Int {
		val normalizedQuery = normalizeSearchText(query)
		val normalizedTitle = normalizeSearchText(title)
		if (normalizedQuery.isEmpty() || normalizedTitle.isEmpty()) return 0

		if (normalizedQuery == normalizedTitle) return 100
		if (normalizedTitle.contains(normalizedQuery)) return 90

		val compactQuery = compactSearchText(query)
		val compactTitle = compactSearchText(title)
		if (compactQuery == compactTitle) return 95
		if (compactTitle.contains(compactQuery)) return 85

		val queryTokens = normalizedQuery.split(' ').filter { it.isNotBlank() }
		val titleTokens = normalizedTitle.split(' ').filter { it.isNotBlank() }
		var matchedTokens = 0
		for (queryToken in queryTokens) {
			val tokenMatched = titleTokens.any { titleToken ->
				titleToken == queryToken || titleToken.startsWith(queryToken) || run {
					val allowed = if (queryToken.length >= 6) 2 else 1
					searchEditDistance(queryToken, titleToken) <= allowed
				}
			}
			if (tokenMatched) matchedTokens++
		}

		if (queryTokens.isNotEmpty() && matchedTokens == queryTokens.size) return 75

		val allowedFull = if (compactQuery.length >= 6) 2 else 1
		val distance = searchEditDistance(compactQuery, compactTitle)
		if (distance <= allowedFull) return 70 - distance

		if (matchedTokens > 0) return 40 + (matchedTokens * 5)
		return 0
	}

	fun searchTitleMatches(query: String, title: String): Boolean = searchTitleScore(query, title) >= 40

	fun distinctiveSearchTokens(query: String): List<String> {
		val tokens = normalizeSearchText(query).split(' ').filter { it.isNotBlank() }
		val distinctive = tokens.filter { it.length >= 4 }
		return distinctive.ifEmpty { tokens }
	}

	fun fallbackQueries(query: String): List<String> {
		val trimmed = query.trim()
		if (trimmed.isEmpty()) return emptyList()
		val queries = linkedSetOf(trimmed)
		val normalized = normalizeSearchText(trimmed)
		if (normalized.isNotBlank()) queries += normalized
		val compact = compactSearchText(trimmed)
		if (compact.isNotBlank()) queries += compact
		queries += distinctiveSearchTokens(trimmed)
		return queries.filter { it.isNotBlank() }
	}
}
