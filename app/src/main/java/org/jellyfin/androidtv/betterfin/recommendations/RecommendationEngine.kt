package org.jellyfin.androidtv.betterfin.recommendations

data class RecommendationCandidate(
	val id: String,
	val name: String,
	val type: String,
	val year: Int?,
	val played: Boolean,
	val playbackPositionTicks: Long,
	val reason: String,
)

object RecommendationEngine {
	fun normalizeTitleYear(name: String?, year: Int?): String {
		val title = name.orEmpty().lowercase().filter { it.isLetterOrDigit() }
		return "$title|${year ?: 0}"
	}

	fun isRecommendable(
		candidate: RecommendationCandidate,
		resumeIds: Set<String>,
	): Boolean {
		val type = candidate.type.lowercase()
		if (type != "movie" && type != "series") return false
		if (candidate.id.isBlank()) return false
		if (resumeIds.contains(candidate.id.lowercase())) return false
		if (candidate.played) return false
		if (candidate.playbackPositionTicks > 0L) return false
		return true
	}

	fun reasonForRecommendationType(type: String?, seedName: String?): String {
		val seed = seedName.orEmpty()
		return when (type) {
			"HasDirectorFromRecentlyPlayed", "HasLikedDirector" ->
				if (seed.isBlank()) "Directed by a favorite filmmaker" else "Directed by $seed"
			"HasActorFromRecentlyPlayed", "HasLikedActor" ->
				if (seed.isBlank()) "Starring a favorite actor" else "Starring $seed"
			"SimilarToLikedItem" ->
				if (seed.isBlank()) "Because you liked a similar title" else "Because you watched $seed"
			else ->
				if (seed.isBlank()) "Recommended for you" else "Because you watched $seed"
		}
	}

	fun dedupeAndLimit(
		candidates: List<RecommendationCandidate>,
		resumeIds: Set<String> = emptySet(),
		limit: Int = 18,
	): List<RecommendationCandidate> {
		val seenIds = mutableSetOf<String>()
		val seenTitleYears = mutableSetOf<String>()
		val movies = mutableListOf<RecommendationCandidate>()
		val series = mutableListOf<RecommendationCandidate>()

		for (candidate in candidates) {
			if (!isRecommendable(candidate, resumeIds)) continue
			val idKey = candidate.id.lowercase()
			if (!seenIds.add(idKey)) continue
			val titleKey = normalizeTitleYear(candidate.name, candidate.year)
			if (!seenTitleYears.add(titleKey)) continue
			if (candidate.type.equals("series", ignoreCase = true)) series += candidate
			else movies += candidate
		}

		val mixed = mutableListOf<RecommendationCandidate>()
		var movieIndex = 0
		var seriesIndex = 0
		while (mixed.size < limit && (movieIndex < movies.size || seriesIndex < series.size)) {
			if (movieIndex < movies.size) mixed += movies[movieIndex++]
			if (mixed.size >= limit) break
			if (seriesIndex < series.size) mixed += series[seriesIndex++]
		}
		return mixed
	}
}
