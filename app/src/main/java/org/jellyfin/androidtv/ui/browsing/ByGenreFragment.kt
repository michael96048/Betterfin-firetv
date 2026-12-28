package org.jellyfin.androidtv.ui.browsing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.genresApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import org.koin.android.ext.android.inject

class ByGenreFragment : BrowseFolderFragment() {
	private val apiClient by inject<ApiClient>()

	override suspend fun setupQueries(rowLoader: RowLoader) {
		val childCount = folder?.childCount ?: 0
		if (childCount <= 0) return

		// Get all genres for this folder
		val genresResponse = withContext(Dispatchers.IO) {
			apiClient.genresApi.getGenres(
				parentId = folder?.id,
				sortBy = setOf(ItemSortBy.SORT_NAME),
			).content
		}

		val genreNames = genresResponse.items.mapNotNull { it.name }
		val hasAnimeItems = withContext(Dispatchers.IO) {
			val animeByGenre = apiClient.itemsApi.getItems(
				parentId = folder?.id,
				includeItemTypes = includeType?.let(BaseItemKind::fromNameOrNull)?.let(::setOf),
				genres = setOf("Anime"),
				recursive = true,
				limit = 1,
				fields = setOf(org.jellyfin.sdk.model.api.ItemFields.GENRES, org.jellyfin.sdk.model.api.ItemFields.TAGS),
			).content.items
			val animeByTag = apiClient.itemsApi.getItems(
				parentId = folder?.id,
				includeItemTypes = includeType?.let(BaseItemKind::fromNameOrNull)?.let(::setOf),
				tags = setOf("anime"),
				recursive = true,
				limit = 1,
				fields = setOf(org.jellyfin.sdk.model.api.ItemFields.GENRES, org.jellyfin.sdk.model.api.ItemFields.TAGS),
			).content.items
			(animeByGenre + animeByTag).any {
				org.jellyfin.androidtv.betterfin.genre.GenreFilter.isAnime(it.genres, it.tags)
			}
		}

		for (genreName in org.jellyfin.androidtv.betterfin.genre.GenreFilter.ensureAnimeOption(genreNames, hasAnimeItems)) {
			val itemsRequest = GetItemsRequest(
				parentId = folder?.id,
				sortBy = setOf(ItemSortBy.SORT_NAME),
				includeItemTypes = includeType?.let(BaseItemKind::fromNameOrNull)?.let(::setOf),
				genres = setOf(genreName),
				recursive = true,
				fields = ItemRepository.itemFields + setOf(org.jellyfin.sdk.model.api.ItemFields.TAGS),
			)
			rows.add(BrowseRowDef(genreName, itemsRequest, 40))
		}

		rowLoader.loadRows(rows)
	}
}
