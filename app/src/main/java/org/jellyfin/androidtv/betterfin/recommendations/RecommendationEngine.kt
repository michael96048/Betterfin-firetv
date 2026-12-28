package org.jellyfin.androidtv.betterfin.recommendations

data class RecommendationCandidate(
	val id: String,
	val name: String,
	val type: String,
	val year: Int?,
	val played: Boolean,
	val playbackPositionTicks: Long,
	val reason: String,
	val seedKey: String = "",
)

data class RecommendationSeed(
	val id: String,
	val name: String,
	val type: String,
	val runTimeTicks: Long,
	val liked: Boolean,
)

data class PlayedEpisodeSeed(
	val seriesId: String,
	val seriesName: String,
)

data class SeriesSeedState(
	val id: String,
	val name: String,
	val played: Boolean,
	val playedPercentage: Double?,
	val unplayedItemCount: Int?,
)

object RecommendationEngine {
	const val MOVIE_POOL_LIMIT = 12
	const val SERIES_POOL_LIMIT = 12
	const val ROW_LIMIT = 18
	const val PER_SEED_CAP = 3
	const val FEATURE_LENGTH_TICKS = 12_000_000_000L // 20 minutes

	fun normalizeTitleYear(name: String?, year: Int?): String {
		val title = name.orEmpty().trim().lowercase()
		return "$title|${year ?: 0}"
	}

	fun seedKey(seedName: String?, seedId: String?): String {
		val trimmed = seedName?.trim().orEmpty()
		if (trimmed.isNotEmpty()) return trimmed.lowercase()
		return seedId?.trim()?.lowercase().orEmpty()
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
		val kind = type.orEmpty()
			.replace("_", "")
			.lowercase()
		return when {
			kind.contains("director") ->
				if (seed.isBlank()) "Directed by a favorite filmmaker" else "Directed by $seed"
			kind.contains("actor") ->
				if (seed.isBlank()) "Starring a favorite actor" else "Starring $seed"
			kind.contains("liked") ->
				if (seed.isBlank()) "Because you liked a similar title" else "Because you liked $seed"
			else ->
				if (seed.isBlank()) "Recommended for you" else "Because you watched $seed"
		}
	}

	fun isFeatureLengthMovieSeed(type: String?, runTimeTicks: Long?): Boolean {
		if (!type.equals("movie", ignoreCase = true) && !type.equals("Movie", ignoreCase = true)) {
			return true
		}
		return (runTimeTicks ?: 0L) >= FEATURE_LENGTH_TICKS
	}

	fun isSeriesFullyCompleted(series: SeriesSeedState): Boolean {
		if (series.played) return true
		if ((series.playedPercentage ?: 0.0) >= 100.0) return true
		if (series.unplayedItemCount == 0) return true
		return false
	}

	fun seriesSeedsFromPlayedEpisodes(
		episodes: List<PlayedEpisodeSeed>,
		seriesById: Map<String, SeriesSeedState>,
	): List<RecommendationSeed> {
		val seeds = mutableListOf<RecommendationSeed>()
		val seen = mutableSetOf<String>()
		for (episode in episodes) {
			val seriesId = episode.seriesId.trim()
			if (seriesId.isBlank()) continue
			val key = seriesId.lowercase()
			if (!seen.add(key)) continue
			val series = seriesById[key]
			if (series != null && isSeriesFullyCompleted(series)) continue
			seeds += RecommendationSeed(
				id = series?.id ?: seriesId,
				name = series?.name?.ifBlank { episode.seriesName } ?: episode.seriesName,
				type = "Series",
				runTimeTicks = 0L,
				liked = false,
			)
		}
		return seeds
	}

	fun mergeSeeds(primary: List<RecommendationSeed>, extra: List<RecommendationSeed>): List<RecommendationSeed> {
		val merged = mutableListOf<RecommendationSeed>()
		val seen = mutableSetOf<String>()
		for (seed in primary + extra) {
			val key = seed.id.trim().lowercase()
			if (key.isBlank() || !seen.add(key)) continue
			merged += seed
		}
		return merged
	}

	fun preferFeatureLengthMovieSeeds(seeds: List<RecommendationSeed>): List<RecommendationSeed> {
		val features = mutableListOf<RecommendationSeed>()
		val shorts = mutableListOf<RecommendationSeed>()
		for (seed in seeds) {
			if (isFeatureLengthMovieSeed(seed.type, seed.runTimeTicks)) features += seed
			else shorts += seed
		}
		return features + shorts
	}

	fun collectBalanced(
		candidates: List<RecommendationCandidate>,
		resumeIds: Set<String> = emptySet(),
		moviePoolLimit: Int = MOVIE_POOL_LIMIT,
		seriesPoolLimit: Int = SERIES_POOL_LIMIT,
		rowLimit: Int = ROW_LIMIT,
		perSeedCap: Int = PER_SEED_CAP,
	): List<RecommendationCandidate> {
		val seenIds = mutableSetOf<String>()
		val seenTitleYears = mutableSetOf<String>()
		val seedCounts = mutableMapOf<String, Int>()
		val movies = mutableListOf<RecommendationCandidate>()
		val series = mutableListOf<RecommendationCandidate>()

		for (candidate in candidates) {
			if (!isRecommendable(candidate, resumeIds)) continue
			val idKey = candidate.id.lowercase()
			if (idKey in seenIds) continue
			val titleKey = normalizeTitleYear(candidate.name, candidate.year)
			if (titleKey != "|0" && titleKey in seenTitleYears) continue

			val seed = candidate.seedKey
			if (seed.isNotBlank() && (seedCounts[seed] ?: 0) >= perSeedCap) continue

			val isSeries = candidate.type.equals("series", ignoreCase = true)
			if (isSeries) {
				if (series.size >= seriesPoolLimit) continue
			} else if (movies.size >= moviePoolLimit) {
				continue
			}

			seenIds += idKey
			if (titleKey != "|0") seenTitleYears += titleKey
			if (seed.isNotBlank()) seedCounts[seed] = (seedCounts[seed] ?: 0) + 1
			if (isSeries) series += candidate else movies += candidate
		}

		return interleave(movies, series, rowLimit)
	}

	fun interleave(
		movies: List<RecommendationCandidate>,
		series: List<RecommendationCandidate>,
		limit: Int = ROW_LIMIT,
	): List<RecommendationCandidate> {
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

	fun dedupeAndLimit(
		candidates: List<RecommendationCandidate>,
		resumeIds: Set<String> = emptySet(),
		limit: Int = ROW_LIMIT,
	): List<RecommendationCandidate> = collectBalanced(candidates, resumeIds, rowLimit = limit)
}
