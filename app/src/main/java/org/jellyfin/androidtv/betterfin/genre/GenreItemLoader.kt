package org.jellyfin.androidtv.betterfin.genre

import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.request.GetItemsRequest

object GenreItemLoader {
	suspend fun load(
		api: ApiClient,
		query: GetItemsRequest,
		startIndex: Int,
		batchSize: Int,
	): BaseItemDtoQueryResult {
		val selected = query.genres.orEmpty()
		val fields = query.fields.orEmpty() + setOf(ItemFields.GENRES, ItemFields.TAGS)
		val animeOnly = selected.size == 1 && selected.any { it.equals("Anime", ignoreCase = true) }
		val animationOnly = selected.any { it.equals("Animation", ignoreCase = true) } &&
			selected.none { it.equals("Anime", ignoreCase = true) }

		if (animeOnly) {
			val byGenre = api.itemsApi.getItems(query.copy(fields = fields, startIndex = 0, limit = 200)).content.items
			val byTag = api.itemsApi.getItems(
				query.copy(genres = null, tags = setOf("anime"), fields = fields, startIndex = 0, limit = 200)
			).content.items
			val merged = (byGenre + byTag)
				.distinctBy { it.id }
				.filter { GenreFilter.isAnime(it.genres, it.tags) }
			val page = merged.drop(startIndex).take(batchSize)
			return BaseItemDtoQueryResult(items = page, totalRecordCount = merged.size, startIndex = startIndex)
		}

		val response = api.itemsApi.getItems(
			query.copy(fields = fields, startIndex = startIndex, limit = batchSize)
		).content
		if (!animationOnly) return response
		val filtered = response.items.filter {
			GenreFilter.matchesSelectedGenre("Animation", it.genres, it.tags, selected)
		}
		return response.copy(items = filtered, totalRecordCount = filtered.size)
	}
}
