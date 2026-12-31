package org.jellyfin.androidtv.betterfin.search

import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import java.util.UUID

@Serializable
data class SearchIndexEntry(
	val id: String,
	val name: String,
	val originalTitle: String? = null,
	val sortName: String? = null,
	val year: Int? = null,
	val type: String,
	val primaryImageTag: String? = null,
)

@Serializable
data class SearchIndexSnapshot(
	val serverId: String,
	val userId: String,
	val lastSyncEpochMs: Long = 0L,
	val entries: List<SearchIndexEntry> = emptyList(),
)

fun BaseItemDto.toSearchIndexEntry(): SearchIndexEntry? {
	val kind = when (type) {
		BaseItemKind.MOVIE -> "Movie"
		BaseItemKind.SERIES -> "Series"
		else -> return null
	}
	return SearchIndexEntry(
		id = id.toString(),
		name = name.orEmpty(),
		originalTitle = originalTitle,
		sortName = sortName,
		year = productionYear,
		type = kind,
		primaryImageTag = imageTags?.get(ImageType.PRIMARY),
	)
}

fun SearchIndexEntry.toBaseItem(): BaseItemDto? {
	val itemId = runCatching { UUID.fromString(id) }.getOrNull() ?: return null
	val kind = when (type) {
		"Series" -> BaseItemKind.SERIES
		"Movie" -> BaseItemKind.MOVIE
		else -> return null
	}
	return BaseItemDto(
		id = itemId,
		name = name,
		originalTitle = originalTitle,
		sortName = sortName,
		productionYear = year,
		type = kind,
		imageTags = primaryImageTag?.let { mapOf(ImageType.PRIMARY to it) },
	)
}
