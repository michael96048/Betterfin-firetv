package org.jellyfin.androidtv.betterfin.home

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID

@Serializable
data class HomeRowSnapshotItem(
	val id: String,
	val type: String,
	val name: String,
	val seriesId: String? = null,
	val seriesName: String? = null,
	val parentIndexNumber: Int? = null,
	val indexNumber: Int? = null,
	val productionYear: Int? = null,
	val playbackPositionTicks: Long = 0L,
	val playedPercentage: Double? = null,
	val played: Boolean = false,
	val favorite: Boolean = false,
	val lastPlayedEpochMs: Long = 0L,
	val primaryImageTag: String? = null,
	val seriesPrimaryImageTag: String? = null,
	val reason: String? = null,
)

object HomeRowSnapshot {
	private val json = Json {
		ignoreUnknownKeys = true
		encodeDefaults = true
	}

	fun encode(items: List<BaseItemDto>, reasons: Map<String, String> = emptyMap()): String =
		json.encodeToString(items.map { fromItem(it, reasons[it.id.toString()]) })

	fun decode(raw: String?): List<BaseItemDto> =
		decodeItems(raw).mapNotNull { item -> runCatching { item.toBaseItem() }.getOrNull() }

	fun decodeItems(raw: String?): List<HomeRowSnapshotItem> {
		if (raw.isNullOrBlank()) return emptyList()
		return runCatching { json.decodeFromString<List<HomeRowSnapshotItem>>(raw) }.getOrDefault(emptyList())
	}

	fun fromItem(item: BaseItemDto, reason: String? = null) = HomeRowSnapshotItem(
		id = item.id.toString(),
		type = item.type?.serialName ?: item.type?.name ?: "Movie",
		name = item.name.orEmpty(),
		seriesId = item.seriesId?.toString(),
		seriesName = item.seriesName,
		parentIndexNumber = item.parentIndexNumber,
		indexNumber = item.indexNumber,
		productionYear = item.productionYear,
		playbackPositionTicks = item.userData?.playbackPositionTicks ?: 0L,
		playedPercentage = item.userData?.playedPercentage,
		played = item.userData?.played == true,
		favorite = item.userData?.isFavorite == true,
		lastPlayedEpochMs = UnifiedContinueWatching.lastPlayedEpochMs(item),
		primaryImageTag = item.imageTags?.get(ImageType.PRIMARY),
		seriesPrimaryImageTag = item.seriesPrimaryImageTag,
		reason = reason,
	)
}

fun HomeRowSnapshotItem.toBaseItem(): BaseItemDto {
	val itemId = UUID.fromString(id)
	val kind = when (type.lowercase()) {
		"episode" -> BaseItemKind.EPISODE
		"series" -> BaseItemKind.SERIES
		else -> BaseItemKind.MOVIE
	}
	val lastPlayed = lastPlayedEpochMs.takeIf { it > 0L }?.let {
		LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneOffset.UTC)
	}
	return BaseItemDto(
		id = itemId,
		type = kind,
		name = name,
		seriesId = seriesId?.let { runCatching { UUID.fromString(it) }.getOrNull() },
		seriesName = seriesName,
		parentIndexNumber = parentIndexNumber,
		indexNumber = indexNumber,
		productionYear = productionYear,
		seriesPrimaryImageTag = seriesPrimaryImageTag,
		imageTags = primaryImageTag?.let { mapOf(ImageType.PRIMARY to it) },
		userData = UserItemDataDto(
			playbackPositionTicks = playbackPositionTicks,
			playCount = if (played) 1 else 0,
			isFavorite = favorite,
			played = played,
			playedPercentage = playedPercentage,
			lastPlayedDate = lastPlayed,
			key = id,
			itemId = itemId,
		),
	)
}
