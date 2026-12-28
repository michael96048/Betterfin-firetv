package org.jellyfin.androidtv.betterfin.recommendations

data class RecommendationPhaseResult(
	val items: List<RecommendedItem>,
	val phase: RecommendationPhase,
)

enum class RecommendationPhase {
	CACHE,
	FAST,
	ENRICHED,
}

interface RecommendationLoadSource {
	suspend fun loadCached(): List<RecommendedItem>
	suspend fun loadFastPhase(): List<RecommendedItem>
	suspend fun loadEnrichment(fastItems: List<RecommendedItem>): List<RecommendedItem>
	fun persist(items: List<RecommendedItem>)
}

object RecommendationLoadPlanner {
	suspend fun load(
		source: RecommendationLoadSource,
		emit: suspend (RecommendationPhaseResult) -> Unit,
	): List<RecommendedItem> {
		val cached = source.loadCached()
		if (cached.isNotEmpty()) {
			emit(RecommendationPhaseResult(cached, RecommendationPhase.CACHE))
		}

		val fastItems = source.loadFastPhase()
		if (fastItems.isNotEmpty()) {
			source.persist(fastItems)
			emit(RecommendationPhaseResult(fastItems, RecommendationPhase.FAST))
		}

		val enriched = source.loadEnrichment(fastItems)
		val finalItems = enriched.ifEmpty { fastItems.ifEmpty { cached } }
		if (finalItems.isNotEmpty()) source.persist(finalItems)
		emit(RecommendationPhaseResult(finalItems, RecommendationPhase.ENRICHED))
		return finalItems
	}
}
