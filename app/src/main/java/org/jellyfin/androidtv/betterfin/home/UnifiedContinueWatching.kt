package org.jellyfin.androidtv.betterfin.home

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.time.ZoneOffset

object UnifiedContinueWatching {
	fun merge(
		resumeItems: List<BaseItemDto>,
		nextUpItems: List<BaseItemDto>,
	): List<BaseItemDto> {
		val resumeSeriesIds = resumeItems.mapNotNull { seriesKey(it) }.toSet()
		val dedupedNextUp = nextUpItems.filter { item ->
			val key = seriesKey(item)
			key == null || key !in resumeSeriesIds
		}
		return (resumeItems + dedupedNextUp).sortedByDescending { lastPlayedEpochMs(it) }
	}

	fun seriesKey(item: BaseItemDto): String? = when (item.type) {
		BaseItemKind.EPISODE -> item.seriesId?.toString()?.lowercase()
		BaseItemKind.SERIES -> item.id.toString().lowercase()
		else -> null
	}

	fun lastPlayedEpochMs(item: BaseItemDto): Long {
		val played = item.userData?.lastPlayedDate ?: return 0L
		return played.toInstant(ZoneOffset.UTC).toEpochMilli()
	}
}
