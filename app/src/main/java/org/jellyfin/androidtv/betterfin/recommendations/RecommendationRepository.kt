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
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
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
	private val recommendationFields = ItemRepository.browseFields + setOf(
		ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
	)

	suspend fun loadRecommendations(): List<RecommendedItem> = coroutineScope {
		try {
			val resumeIds = loadResumeIds()
			val seeds = RecommendationEngine.preferFeatureLengthMovieSeeds(loadSeeds())
			val collected = mutableListOf<Pair<BaseItemDto, RecommendationCandidate>>()

			val movieRecommendations = runCatching {
				withContext(Dispatchers.IO) {
					api.moviesApi.getMovieRecommendations(
						categoryLimit = 4,
						itemLimit = 8,
						fields = recommendationFields,
					).content
				}
			}.getOrDefault(emptyList())

			for (category in movieRecommendations) {
				val seedName = category.baselineItemName
				val seedId = category.categoryId?.toString()
				val reason = RecommendationEngine.reasonForRecommendationType(
					category.recommendationType?.serialName ?: category.recommendationType?.name,
					seedName,
				)
				val key = RecommendationEngine.seedKey(seedName, seedId)
				category.items.orEmpty().forEach { item ->
					collected += item to item.toCandidate(reason, key)
				}
			}

			val similar = seeds.take(5).map { seed ->
				async {
					val items = runCatching {
						withContext(Dispatchers.IO) {
							api.libraryApi.getSimilarItems(
								itemId = java.util.UUID.fromString(seed.id),
								limit = 6,
								fields = recommendationFields,
							).content.items
						}
					}.getOrDefault(emptyList())
					val reason = RecommendationEngine.reasonForRecommendationType(
						if (seed.liked) "SimilarToLikedItem" else "SimilarToRecentlyPlayed",
						seed.name,
					)
					val key = RecommendationEngine.seedKey(seed.name, seed.id)
					items.map { item -> item to item.toCandidate(reason, key) }
				}
			}.awaitAll().flatten()
			collected.addAll(similar)

			val selected = RecommendationEngine.collectBalanced(
				collected.map { it.second },
				resumeIds,
			)
			val byId = collected.associateBy { it.first.id.toString().lowercase() }
			selected.mapNotNull { candidate ->
				val item = byId[candidate.id.lowercase()]?.first ?: return@mapNotNull null
				RecommendedItem(ensurePosterArtwork(item), candidate.reason)
			}
		} catch (error: ApiClientException) {
			Timber.e(error, "Unable to load recommendations")
			emptyList()
		}
	}

	private suspend fun ensurePosterArtwork(item: BaseItemDto): BaseItemDto {
		if (hasPosterArtwork(item)) return item
		val hydrated = runCatching {
			withContext(Dispatchers.IO) { api.userLibraryApi.getItem(item.id).content }
		}.getOrNull() ?: item
		if (hasPosterArtwork(hydrated)) return hydrated

		val seriesId = hydrated.seriesId ?: return hydrated
		val series = runCatching {
			withContext(Dispatchers.IO) { api.userLibraryApi.getItem(seriesId).content }
		}.getOrNull() ?: return hydrated
		return if (hasPosterArtwork(series)) {
			hydrated.copy(
				seriesPrimaryImageTag = series.imageTags?.get(ImageType.PRIMARY) ?: series.seriesPrimaryImageTag,
			)
		} else {
			hydrated
		}
	}

	private fun hasPosterArtwork(item: BaseItemDto): Boolean {
		if (!item.imageTags?.get(ImageType.PRIMARY).isNullOrBlank()) return true
		if (!item.imageTags?.get(ImageType.THUMB).isNullOrBlank()) return true
		if (!item.backdropImageTags.isNullOrEmpty()) return true
		if (!item.seriesPrimaryImageTag.isNullOrBlank()) return true
		return false
	}

	private suspend fun loadResumeIds(): Set<String> = try {
		withContext(Dispatchers.IO) {
			api.itemsApi.getResumeItems(limit = 50, mediaTypes = setOf(org.jellyfin.sdk.model.api.MediaType.VIDEO))
				.content.items.map { it.id.toString().lowercase() }.toSet()
		}
	} catch (_: Exception) {
		emptySet()
	}

	private suspend fun loadSeeds(): List<RecommendationSeed> {
		val recent = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					filters = setOf(ItemFilter.IS_PLAYED),
					sortBy = setOf(ItemSortBy.DATE_PLAYED),
					sortOrder = setOf(SortOrder.DESCENDING),
					limit = 10,
					fields = recommendationFields,
					enableImageTypes = setOf(ImageType.PRIMARY, ImageType.BACKDROP, ImageType.THUMB),
					imageTypeLimit = 1,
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
					fields = recommendationFields,
					enableImageTypes = setOf(ImageType.PRIMARY, ImageType.BACKDROP, ImageType.THUMB),
					imageTypeLimit = 1,
				).content.items
			}
		}.getOrDefault(emptyList())

		return (recent + favorites).map { item ->
			RecommendationSeed(
				id = item.id.toString(),
				name = item.name.orEmpty(),
				type = item.type?.serialName ?: item.type?.name.orEmpty(),
				runTimeTicks = item.runTimeTicks ?: 0L,
				liked = favorites.any { it.id == item.id },
			)
		}
	}

	private fun BaseItemDto.toCandidate(reason: String, seedKey: String) = RecommendationCandidate(
		id = id.toString(),
		name = name.orEmpty(),
		type = type?.serialName ?: type?.name.orEmpty(),
		year = productionYear,
		played = userData?.played == true,
		playbackPositionTicks = userData?.playbackPositionTicks ?: 0L,
		reason = reason,
		seedKey = seedKey,
	)
}
