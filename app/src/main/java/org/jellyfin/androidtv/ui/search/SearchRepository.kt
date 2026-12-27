package org.jellyfin.androidtv.ui.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.search.SearchMatcher
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import timber.log.Timber

interface SearchRepository {
	suspend fun search(
		searchTerm: String,
		itemTypes: Collection<BaseItemKind>,
	): Result<List<BaseItemDto>>
}

class SearchRepositoryImpl(
	private val apiClient: ApiClient
) : SearchRepository {
	companion object {
		private const val QUERY_LIMIT = 40
	}

	override suspend fun search(
		searchTerm: String,
		itemTypes: Collection<BaseItemKind>,
	): Result<List<BaseItemDto>> = try {
		val moviesOrSeries = itemTypes.any { it == BaseItemKind.MOVIE || it == BaseItemKind.SERIES }
		val queries = if (moviesOrSeries) SearchMatcher.fallbackQueries(searchTerm) else listOf(searchTerm)
		val collected = linkedMapOf<String, BaseItemDto>()

		for (query in queries) {
			var request = GetItemsRequest(
				searchTerm = query,
				limit = QUERY_LIMIT,
				imageTypeLimit = 1,
				includeItemTypes = itemTypes,
				fields = ItemRepository.itemFields,
				recursive = true,
				enableTotalRecordCount = false,
			)

			if (itemTypes.size == 1 && itemTypes.first() == BaseItemKind.VIDEO) {
				request = request.copy(
					mediaTypes = setOf(MediaType.VIDEO),
					includeItemTypes = null,
					excludeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE, BaseItemKind.TV_CHANNEL)
				)
			}

			val result = withContext(Dispatchers.IO) {
				apiClient.itemsApi.getItems(request).content
			}
			result.items.forEach { item -> collected.putIfAbsent(item.id.toString(), item) }
			if (collected.size >= QUERY_LIMIT) break
		}

		val ranked = if (moviesOrSeries) {
			collected.values
				.filter { item -> SearchMatcher.searchTitleMatches(searchTerm, item.name.orEmpty()) }
				.sortedByDescending { item -> SearchMatcher.searchTitleScore(searchTerm, item.name.orEmpty()) }
		} else {
			collected.values.toList()
		}

		Result.success(ranked.take(QUERY_LIMIT))
	} catch (e: ApiClientException) {
		Timber.e(e, "Failed to search for items")
		Result.failure(e)
	}
}
