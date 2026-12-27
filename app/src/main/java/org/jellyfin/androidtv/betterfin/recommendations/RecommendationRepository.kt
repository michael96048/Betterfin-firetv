package org.jellyfin.androidtv.betterfin.recommendations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.moviesApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber

data class RecommendedItem(
	val item: BaseItemDto,
	val reason: String,
)

class RecommendationRepository(
	private val api: ApiClient,
) {
	suspend fun loadRecommendations(): List<RecommendedItem> = coroutineScope {
		try {
			val resumeIds = loadResumeIds()
			val seeds = loadSeeds()
			val collected = mutableListOf<Pair<BaseItemDto, String>>()

			val movieRecommendations = runCatching {
				withContext(Dispatchers.IO) {
					api.moviesApi.getMovieRecommendations(
						categoryLimit = 4,
						itemLimit = 8,
						fields = ItemRepository.browseFields,
					).content
				}
			}.getOrDefault(emptyList())

			for (category in movieRecommendations) {
				val reason = RecommendationEngine.reasonForRecommendationType(
					category.recommendationType?.serialName,
					category.baselineItemName,
				)
				category.items.orEmpty().forEach { collected += it to reason }
			}

			val similar = seeds.take(5).map { seed ->
				async {
					val items = runCatching {
						withContext(Dispatchers.IO) {
							api.libraryApi.getSimilarItems(
								itemId = seed.item.id,
								limit = 6,
								fields = ItemRepository.browseFields,
							).content.items
						}
					}.getOrDefault(emptyList())
					val reason = if (seed.liked) {
						"Because you watched ${seed.item.name.orEmpty()}".trim()
					} else {
						RecommendationEngine.reasonForRecommendationType("SimilarToRecentlyPlayed", seed.item.name)
					}
					items.map { it to reason }
				}
			}.awaitAll().flatten()
			collected.addAll(similar)

			val candidates = collected.map { (item, reason) ->
				RecommendationCandidate(
					id = item.id.toString(),
					name = item.name.orEmpty(),
					type = item.type?.serialName ?: item.type?.name.orEmpty(),
					year = item.productionYear,
					played = item.userData?.played == true,
					playbackPositionTicks = item.userData?.playbackPositionTicks ?: 0L,
					reason = reason,
				)
			}
			val selected = RecommendationEngine.dedupeAndLimit(candidates, resumeIds)
			val byId = collected.associateBy { it.first.id.toString().lowercase() }
			selected.mapNotNull { candidate ->
				val item = byId[candidate.id.lowercase()]?.first ?: return@mapNotNull null
				RecommendedItem(item, candidate.reason)
			}
		} catch (error: ApiClientException) {
			Timber.e(error, "Unable to load recommendations")
			emptyList()
		}
	}

	private suspend fun loadResumeIds(): Set<String> = try {
		withContext(Dispatchers.IO) {
			api.itemsApi.getResumeItems(limit = 50, mediaTypes = setOf(org.jellyfin.sdk.model.api.MediaType.VIDEO))
				.content.items.map { it.id.toString().lowercase() }.toSet()
		}
	} catch (_: Exception) {
		emptySet()
	}

	private data class Seed(val item: BaseItemDto, val liked: Boolean)

	private suspend fun loadSeeds(): List<Seed> {
		val recent = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					filters = setOf(ItemFilter.IS_PLAYED),
					sortBy = setOf(ItemSortBy.DATE_PLAYED),
					sortOrder = setOf(SortOrder.DESCENDING),
					limit = 5,
					fields = ItemRepository.browseFields,
				).content.items
			}
		}.getOrDefault(emptyList())

		val favorites = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					filters = setOf(ItemFilter.IS_FAVORITE),
					sortBy = setOf(ItemSortBy.DATE_PLAYED),
					sortOrder = setOf(SortOrder.DESCENDING),
					limit = 5,
					fields = ItemRepository.browseFields,
				).content.items
			}
		}.getOrDefault(emptyList())

		return recent.map { Seed(it, liked = false) } + favorites.map { Seed(it, liked = true) }
	}
}
