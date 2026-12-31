package org.jellyfin.androidtv.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.search.SearchDebounce
import org.jellyfin.androidtv.betterfin.search.SearchIndexMerge
import org.jellyfin.androidtv.betterfin.search.SearchIndexRepository
import org.jellyfin.sdk.model.api.BaseItemKind
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class SearchViewModel(
	private val searchRepository: SearchRepository,
	private val searchIndexRepository: SearchIndexRepository,
) : ViewModel() {
	companion object {
		private val debounceDuration = SearchDebounce.PAUSE_MS.milliseconds

		private val groups = mapOf(
			R.string.lbl_movies to setOf(BaseItemKind.MOVIE),
			R.string.lbl_series to setOf(BaseItemKind.SERIES),
		)
	}

	private var searchJob: Job? = null
	private var searchGeneration = 0
	private var previousQuery: String? = null

	private val _searchResultsFlow = MutableStateFlow<Collection<SearchResultGroup>>(emptyList())
	val searchResultsFlow = _searchResultsFlow.asStateFlow()

	fun suggestions(query: String, limit: Int = 8): List<String> {
		val trimmed = query.trim()
		if (trimmed.isEmpty()) return emptyList()
		return searchIndexRepository.localSearch(trimmed)
			.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) }
			.distinct()
			.take(limit)
	}

	fun searchImmediately(query: String) = searchDebounced(query, 0.milliseconds)

	fun searchDebounced(query: String, debounce: Duration = debounceDuration): Boolean {
		val trimmed = query.trim()
		if (trimmed == previousQuery) return false
		previousQuery = trimmed

		val generation = ++searchGeneration
		searchJob?.cancel()

		if (!SearchDebounce.shouldSearch(trimmed)) {
			_searchResultsFlow.value = emptyList()
			return true
		}

		searchJob = viewModelScope.launch {
			try {
				delay(debounce)
				if (generation != searchGeneration) return@launch

				publish(generation, localGroups(trimmed))

				val serverGroups = groups.map { (stringRes, itemKinds) ->
					async {
						val result = searchRepository.search(trimmed, itemKinds)
						stringRes to result.getOrNull().orEmpty()
					}
				}.awaitAll()

				if (generation != searchGeneration) return@launch
				publish(generation, mergedGroups(trimmed, serverGroups))
			} catch (cancelled: CancellationException) {
				throw cancelled
			}
		}

		return true
	}

	private fun localGroups(query: String): List<SearchResultGroup> {
		val local = searchIndexRepository.localSearch(query)
		return groups.map { (stringRes, kinds) ->
			SearchResultGroup(stringRes, local.filter { it.type in kinds })
		}
	}

	private fun mergedGroups(
		query: String,
		serverGroups: List<Pair<Int, List<org.jellyfin.sdk.model.api.BaseItemDto>>>,
	): List<SearchResultGroup> = groups.keys.map { stringRes ->
		val local = localGroups(query).firstOrNull { it.labelRes == stringRes }?.items.orEmpty().toList()
		val server = serverGroups.firstOrNull { it.first == stringRes }?.second.orEmpty()
		SearchResultGroup(stringRes, SearchIndexMerge.mergeResults(local, server, query))
	}

	private fun publish(generation: Int, groups: Collection<SearchResultGroup>) {
		if (generation != searchGeneration) return
		_searchResultsFlow.value = groups.filter { it.items.isNotEmpty() }
	}
}
