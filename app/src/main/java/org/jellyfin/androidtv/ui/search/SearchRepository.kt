package org.jellyfin.androidtv.ui.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.search.SearchMatcher
import org.jellyfin.androidtv.betterfin.search.SearchResultFilter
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
			collectQuery(collected, query, itemTypes, searchTerm = query)
			val matchedCount = matchingCount(collected, searchTerm, moviesOrSeries)
			if (!SearchResultFilter.shouldContinueFallbackQueries(matchedCount, QUERY_LIMIT)) break
		}

		if (moviesOrSeries && matchingCount(collected, searchTerm, true) == 0) {
			val prefix = SearchMatcher.distinctiveSearchTokens(searchTerm).firstOrNull()
			if (!prefix.isNullOrBlank()) {
				collectQuery(collected, query = null, itemTypes = itemTypes, nameStartsWith = prefix)
			}
		}

		val ranked = if (moviesOrSeries) {
			collected.values
				.filter { item -> SearchResultFilter.matches(searchTerm, item.name, item.originalTitle) }
				.sortedByDescending { item -> SearchResultFilter.score(searchTerm, item.name, item.originalTitle) }
		} else {
			collected.values.toList()
		}

		Result.success(ranked.take(QUERY_LIMIT))
	} catch (e: kotlinx.coroutines.CancellationException) {
		throw e
	} catch (e: ApiClientException) {
		Timber.e(e, "Failed to search for items")
		Result.failure(e)
	} catch (e: Exception) {
		Timber.e(e, "Failed to search for items")
		Result.failure(e)
	}

	private suspend fun collectQuery(
		collected: MutableMap<String, BaseItemDto>,
		query: String?,
		itemTypes: Collection<BaseItemKind>,
		searchTerm: String? = query,
		nameStartsWith: String? = null,
	) {
		var request = GetItemsRequest(
			searchTerm = searchTerm,
			nameStartsWith = nameStartsWith,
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
	}

	private fun matchingCount(
		collected: Map<String, BaseItemDto>,
		searchTerm: String,
		moviesOrSeries: Boolean,
	): Int = if (!moviesOrSeries) {
		collected.size
	} else {
		collected.values.count { item -> SearchResultFilter.matches(searchTerm, item.name, item.originalTitle) }
	}
}
