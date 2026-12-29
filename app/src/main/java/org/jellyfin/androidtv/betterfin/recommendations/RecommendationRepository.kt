package org.jellyfin.androidtv.betterfin.recommendations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.auth.repository.SessionRepository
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
import org.jellyfin.sdk.model.api.RecommendationDto
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber
import java.util.UUID

data class RecommendedItem(
	val item: BaseItemDto,
	val reason: String,
)

class RecommendationRepository(
	private val api: ApiClient,
	private val sessionRepository: SessionRepository,
	private val cache: RecommendationCacheRepository,
	private val qualityUpgradeWatchRepository: org.jellyfin.androidtv.betterfin.quality.QualityUpgradeWatchRepository,
) {
	private val recommendationFields = ItemRepository.browseFields + setOf(
		ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
	)

	fun loadCachedRecommendations(): List<RecommendedItem> {
		val session = sessionRepository.currentSession.value ?: return emptyList()
		return cache.load(session.serverId.toString(), session.userId.toString())
	}

	suspend fun applyQualityUpgradePins(items: List<RecommendedItem>): List<RecommendedItem> {
		val watchIds = qualityUpgradeWatchRepository.watchedIds()
		if (watchIds.isEmpty()) return items
		val fetched = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					ids = watchIds.mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() },
					fields = setOf(ItemFields.MEDIA_SOURCES, ItemFields.MEDIA_STREAMS, ItemFields.PATH),
					enableTotalRecordCount = false,
				).content.items
			}
		}.getOrDefault(emptyList())

		val upgraded = mutableListOf<RecommendedItem>()
		for (item in fetched) {
			val id = item.id.toString()
			if (item.userData?.played == true) {
				qualityUpgradeWatchRepository.remove(id)
				continue
			}
			if (!org.jellyfin.androidtv.betterfin.quality.LowQualityDetector.isLowQualityCamMovie(item)) {
				upgraded += RecommendedItem(item, "Full quality now available")
			}
		}
		return org.jellyfin.androidtv.betterfin.quality.QualityUpgradePinning.prependUpgraded(
			recommendations = items,
			upgraded = upgraded,
			idOf = { it.item.id.toString() },
		)
	}

	suspend fun loadRecommendations(): List<RecommendedItem> {
		var latest = emptyList<RecommendedItem>()
		loadRecommendationsProgressively { result -> latest = result.items }
		return latest
	}

	suspend fun loadRecommendationsProgressively(
		onUpdate: suspend (RecommendationPhaseResult) -> Unit,
	): List<RecommendedItem> = coroutineScope {
		val collectedFast = mutableListOf<Pair<BaseItemDto, RecommendationCandidate>>()
		val enrichmentDeferred = async { loadMovieRecommendations() }

		RecommendationLoadPlanner.load(
			source = object : RecommendationLoadSource {
				override suspend fun loadCached(): List<RecommendedItem> = loadCachedRecommendations()

				override suspend fun loadFastPhase(): List<RecommendedItem> {
					return try {
						val resumeIds = loadResumeIds()
						val seeds = RecommendationEngine.preferFeatureLengthMovieSeeds(loadSeeds())
						collectedFast.clear()
						collectedFast.addAll(loadSimilarCandidates(seeds.take(FAST_SEED_LIMIT)))
						if (collectedFast.isEmpty()) collectedFast.addAll(loadGenreFallback(seeds, resumeIds))
						shapeRecommendations(collectedFast, resumeIds)
					} catch (error: ApiClientException) {
						Timber.e(error, "Unable to load fast recommendations")
						emptyList()
					}
				}

				override suspend fun loadEnrichment(fastItems: List<RecommendedItem>): List<RecommendedItem> {
					return try {
						val movieRecommendations = enrichmentDeferred.await()
						if (movieRecommendations.isEmpty()) return fastItems
						val resumeIds = loadResumeIds()
						val collected = collectedFast.toMutableList()
						collected.addAll(movieRecommendations.toCollected())
						shapeRecommendations(collected, resumeIds).ifEmpty { fastItems }
					} catch (error: Exception) {
						Timber.e(error, "Unable to enrich recommendations")
						fastItems
					}
				}

				override fun persist(items: List<RecommendedItem>) {
					val session = sessionRepository.currentSession.value ?: return
					cache.save(session.serverId.toString(), session.userId.toString(), items)
				}
			},
			emit = onUpdate,
		)
	}

	private suspend fun loadMovieRecommendations(): List<RecommendationDto> = runCatching {
		withContext(Dispatchers.IO) {
			api.moviesApi.getMovieRecommendations(
				categoryLimit = MOVIE_CATEGORY_LIMIT,
				itemLimit = MOVIE_ITEM_LIMIT,
				fields = recommendationFields,
			).content
		}
	}.getOrDefault(emptyList())

	private fun List<RecommendationDto>.toCollected(): List<Pair<BaseItemDto, RecommendationCandidate>> {
		val collected = mutableListOf<Pair<BaseItemDto, RecommendationCandidate>>()
		for (category in this) {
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
		return collected
	}

	private suspend fun loadSimilarCandidates(
		seeds: List<RecommendationSeed>,
	): List<Pair<BaseItemDto, RecommendationCandidate>> = coroutineScope {
		seeds.map { seed ->
			async {
				val items = runCatching {
					withContext(Dispatchers.IO) {
						api.libraryApi.getSimilarItems(
							itemId = UUID.fromString(seed.id),
							limit = SIMILAR_ITEM_LIMIT,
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
	}

	private suspend fun shapeRecommendations(
		collected: List<Pair<BaseItemDto, RecommendationCandidate>>,
		resumeIds: Set<String>,
	): List<RecommendedItem> {
		val selected = RecommendationEngine.collectBalanced(
			collected.map { it.second },
			resumeIds,
		)
		val byId = collected.associateBy { it.first.id.toString().lowercase() }
		return selected.mapNotNull { candidate ->
			val item = byId[candidate.id.lowercase()]?.first ?: return@mapNotNull null
			RecommendedItem(ensurePosterArtwork(item), candidate.reason)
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

	private suspend fun loadSeeds(): List<RecommendationSeed> = coroutineScope {
		val movies = async { loadPlayedOrFavorite(BaseItemKind.MOVIE, ItemFilter.IS_PLAYED, 8) }
		val series = async { loadPlayedOrFavorite(BaseItemKind.SERIES, ItemFilter.IS_PLAYED, 8) }
		val favorites = async {
			loadPlayedOrFavorite(BaseItemKind.MOVIE, ItemFilter.IS_FAVORITE, 4) +
				loadPlayedOrFavorite(BaseItemKind.SERIES, ItemFilter.IS_FAVORITE, 4)
		}
		val episodes = async { loadRecentPlayedEpisodes() }

		val favoriteItems = favorites.await()
		val favoriteIds = favoriteItems.map { it.id }.toSet()
		val primary = (movies.await() + series.await() + favoriteItems).map { item ->
			RecommendationSeed(
				id = item.id.toString(),
				name = item.name.orEmpty(),
				type = item.type?.serialName ?: item.type?.name.orEmpty(),
				runTimeTicks = item.runTimeTicks ?: 0L,
				liked = item.id in favoriteIds,
			)
		}
		RecommendationEngine.mergeSeeds(primary, episodeParentSeeds(episodes.await()))
	}

	private suspend fun loadPlayedOrFavorite(
		kind: BaseItemKind,
		filter: ItemFilter,
		limit: Int,
	): List<BaseItemDto> = runCatching {
		withContext(Dispatchers.IO) {
			api.itemsApi.getItems(
				includeItemTypes = setOf(kind),
				recursive = true,
				filters = setOf(filter),
				sortBy = setOf(ItemSortBy.DATE_PLAYED),
				sortOrder = setOf(SortOrder.DESCENDING),
				limit = limit,
				fields = recommendationFields + ItemFields.GENRES,
				enableImageTypes = setOf(ImageType.PRIMARY, ImageType.BACKDROP, ImageType.THUMB),
				imageTypeLimit = 1,
				enableTotalRecordCount = false,
			).content.items
		}
	}.getOrDefault(emptyList())

	private suspend fun loadRecentPlayedEpisodes(): List<BaseItemDto> = runCatching {
		withContext(Dispatchers.IO) {
			api.itemsApi.getItems(
				includeItemTypes = setOf(BaseItemKind.EPISODE),
				recursive = true,
				filters = setOf(ItemFilter.IS_PLAYED),
				sortBy = setOf(ItemSortBy.DATE_PLAYED),
				sortOrder = setOf(SortOrder.DESCENDING),
				limit = 12,
				fields = recommendationFields,
				enableTotalRecordCount = false,
			).content.items
		}
	}.getOrDefault(emptyList())

	private suspend fun episodeParentSeeds(episodes: List<BaseItemDto>): List<RecommendationSeed> {
		val refs = episodes.mapNotNull { episode ->
			val seriesId = episode.seriesId?.toString() ?: return@mapNotNull null
			PlayedEpisodeSeed(seriesId, episode.seriesName.orEmpty())
		}
		if (refs.isEmpty()) return emptyList()

		val seriesIds = refs.map { it.seriesId }.distinct().mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
		val seriesItems = if (seriesIds.isEmpty()) {
			emptyList()
		} else {
			runCatching {
				withContext(Dispatchers.IO) {
					api.itemsApi.getItems(
						ids = seriesIds,
						includeItemTypes = setOf(BaseItemKind.SERIES),
						enableTotalRecordCount = false,
					).content.items
				}
			}.getOrDefault(emptyList())
		}
		val seriesById = seriesItems.associate { item ->
			item.id.toString().lowercase() to SeriesSeedState(
				id = item.id.toString(),
				name = item.name.orEmpty(),
				played = item.userData?.played == true,
				playedPercentage = item.userData?.playedPercentage,
				unplayedItemCount = item.userData?.unplayedItemCount,
			)
		}
		return RecommendationEngine.seriesSeedsFromPlayedEpisodes(refs, seriesById)
	}

	private suspend fun loadGenreFallback(
		seeds: List<RecommendationSeed>,
		resumeIds: Set<String>,
	): List<Pair<BaseItemDto, RecommendationCandidate>> {
		val genres = recentSeedGenres()
		if (genres.isEmpty()) return emptyList()
		val items = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					filters = setOf(ItemFilter.IS_UNPLAYED),
					genres = genres,
					fields = recommendationFields + ItemFields.GENRES,
					limit = 18,
					enableTotalRecordCount = false,
				).content.items
			}
		}.getOrDefault(emptyList())
		val seedName = seeds.firstOrNull()?.name ?: genres.first()
		return items.mapNotNull { item ->
			val id = item.id.toString().lowercase()
			if (item.userData?.played == true || id in resumeIds) return@mapNotNull null
			item to item.toCandidate(
				RecommendationEngine.reasonForRecommendationType("SimilarToRecentlyPlayed", seedName),
				RecommendationEngine.seedKey(seedName, item.id.toString()),
			)
		}
	}

	private suspend fun recentSeedGenres(): List<String> {
		val movies = loadPlayedOrFavorite(BaseItemKind.MOVIE, ItemFilter.IS_PLAYED, 8)
		val series = loadPlayedOrFavorite(BaseItemKind.SERIES, ItemFilter.IS_PLAYED, 8)
		return (movies + series)
			.flatMap { it.genres.orEmpty() }
			.groupingBy { it }
			.eachCount()
			.entries
			.sortedByDescending { it.value }
			.map { it.key }
			.take(3)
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

	companion object {
		const val FAST_SEED_LIMIT = 5
		const val SIMILAR_ITEM_LIMIT = 6
		const val MOVIE_CATEGORY_LIMIT = 2
		const val MOVIE_ITEM_LIMIT = 6
	}
}
